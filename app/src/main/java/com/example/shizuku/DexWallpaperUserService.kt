package com.example.shizuku

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.os.IBinder
import android.os.Process
import android.util.Log
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import kotlin.system.exitProcess

/**
 * Shizuku UserService executed in a privileged shell (UID 2000) process.
 * Performs reflection against android.app.IWallpaperManager ("wallpaper")
 * to apply a live wallpaper ONLY to Samsung DeX (FLAG_DISPLAY_DEX | FLAG_SYSTEM)
 * and verifies both DeX and phone wallpaper states with semGetWallpaperComponent.
 */
class DexWallpaperUserService : IDexWallpaperService.Stub {

    @Suppress("unused")
    private var serviceContext: Context? = null

    constructor(context: Context) {
        serviceContext = context
        Log.i(TAG, "DexWallpaperUserService initialized with Context, UID=${Process.myUid()}")
    }

    constructor() {
        Log.i(TAG, "DexWallpaperUserService initialized without Context, UID=${Process.myUid()}")
    }

    override fun getUid(): Int = Process.myUid()

    override fun getPid(): Int = Process.myPid()

    override fun destroy() {
        Log.i(TAG, "Destroying DexWallpaperUserService (UID=${Process.myUid()})")
        exitProcess(0)
    }

    override fun inspectWallpapers(
        packageName: String,
        serviceClassName: String,
        userId: Int,
    ): Bundle {
        val targetComponent = ComponentName(packageName, serviceClassName)
        val result = Bundle().apply {
            putInt(KEY_UID, Process.myUid())
            putInt(KEY_USER_ID, userId)
            putString(KEY_TARGET_COMPONENT, targetComponent.flattenToString())
        }

        val wmService = try {
            getWallpaperManagerService()
        } catch (t: Throwable) {
            return result.apply {
                putBoolean(KEY_SUCCESS, false)
                putString(KEY_ERROR, "Gagal mengakses service 'wallpaper': ${formatThrowable(t)}")
            }
        }

        val dexFlagResult = resolveFlagDisplayDex()
        result.putInt(KEY_FLAG_DEX_VALUE, dexFlagResult.value)
        result.putString(KEY_FLAG_SOURCE, dexFlagResult.source)

        val setSignatures = describeMethods(wmService.javaClass, "setWallpaperComponentChecked")
        val getSignatures = describeMethods(wmService.javaClass, "semGetWallpaperComponent")
        result.putString(KEY_AVAILABLE_SET_SIGNATURES, setSignatures)
        result.putString(KEY_AVAILABLE_GET_SIGNATURES, getSignatures)

        val phoneQuery = queryWallpaperComponent(wmService, WallpaperManager.FLAG_SYSTEM, userId)
        val lockQuery = queryWallpaperComponent(wmService, WallpaperManager.FLAG_LOCK, userId)
        result.putString(KEY_PHONE_AFTER, phoneQuery.componentText)
        result.putString(KEY_LOCK_AFTER, lockQuery.componentText)
        result.putBoolean(KEY_HAS_SEM_GET, phoneQuery.methodFound)

        if (dexFlagResult.value > 0) {
            val combinedFlag = dexFlagResult.value or WallpaperManager.FLAG_SYSTEM
            result.putInt(KEY_FLAG_COMBINED, combinedFlag)
            val dexQuery = queryWallpaperComponent(wmService, combinedFlag, userId)
            result.putString(KEY_DEX_AFTER, dexQuery.componentText)
            result.putBoolean(KEY_DEX_MATCHED, componentsMatch(dexQuery.component, targetComponent))
            result.putString(KEY_GET_SIGNATURE_USED, dexQuery.signatureUsed)
            if (dexQuery.error != null) {
                result.putString(KEY_ERROR, dexQuery.error)
                result.putBoolean(KEY_SUCCESS, false)
            } else {
                result.putBoolean(KEY_SUCCESS, true)
            }
        } else {
            result.putString(KEY_DEX_AFTER, "Tidak tersedia (FLAG_DISPLAY_DEX tidak ditemukan)")
            result.putBoolean(KEY_DEX_MATCHED, false)
            result.putBoolean(KEY_SUCCESS, false)
            result.putString(
                KEY_ERROR,
                "FLAG_DISPLAY_DEX tidak ditemukan di perangkat ini. Hanya Samsung One UI dengan dukungan DeX yang memiliki flag ini."
            )
        }

        return result
    }

    override fun applyDexWallpaper(
        packageName: String,
        serviceClassName: String,
        userId: Int,
    ): Bundle {
        val targetComponent = ComponentName(packageName, serviceClassName)
        val result = Bundle().apply {
            putInt(KEY_UID, Process.myUid())
            putInt(KEY_USER_ID, userId)
            putString(KEY_CALLING_PACKAGE, CALLING_PACKAGE_SHELL)
            putString(KEY_TARGET_COMPONENT, targetComponent.flattenToString())
        }

        // 1. Acquire IWallpaperManager ("wallpaper") via ServiceManager reflection
        val wmService = try {
            getWallpaperManagerService()
        } catch (t: Throwable) {
            return result.apply {
                putBoolean(KEY_SUCCESS, false)
                putString(KEY_ERROR, "Gagal mengakses IWallpaperManager: ${formatThrowable(t)}")
            }
        }

        val setSignatures = describeMethods(wmService.javaClass, "setWallpaperComponentChecked")
        val getSignatures = describeMethods(wmService.javaClass, "semGetWallpaperComponent")
        result.putString(KEY_AVAILABLE_SET_SIGNATURES, setSignatures)
        result.putString(KEY_AVAILABLE_GET_SIGNATURES, getSignatures)

        // 2. Resolve WallpaperManager.FLAG_DISPLAY_DEX strictly — NEVER fall back to bare FLAG_SYSTEM!
        val dexFlagResult = resolveFlagDisplayDex()
        result.putInt(KEY_FLAG_DEX_VALUE, dexFlagResult.value)
        result.putString(KEY_FLAG_SOURCE, dexFlagResult.source)

        if (dexFlagResult.value <= 0) {
            return result.apply {
                putBoolean(KEY_SUCCESS, false)
                putString(
                    KEY_ERROR,
                    "WallpaperManager.FLAG_DISPLAY_DEX tidak ditemukan. Operasi dibatalkan demi melindungi wallpaper layar HP."
                )
            }
        }

        val combinedFlag = dexFlagResult.value or WallpaperManager.FLAG_SYSTEM
        result.putInt(KEY_FLAG_COMBINED, combinedFlag)

        // 3. Snapshot BEFORE states via semGetWallpaperComponent
        val phoneBeforeQuery = queryWallpaperComponent(wmService, WallpaperManager.FLAG_SYSTEM, userId)
        val dexBeforeQuery = queryWallpaperComponent(wmService, combinedFlag, userId)
        val lockBeforeQuery = queryWallpaperComponent(wmService, WallpaperManager.FLAG_LOCK, userId)
        result.putBoolean(KEY_HAS_SEM_GET, phoneBeforeQuery.methodFound)
        result.putString(KEY_PHONE_BEFORE, phoneBeforeQuery.componentText)
        result.putString(KEY_DEX_BEFORE, dexBeforeQuery.componentText)
        result.putString(KEY_LOCK_BEFORE, lockBeforeQuery.componentText)

        // 4. Invoke setWallpaperComponentChecked handling WallpaperDescription vs ComponentName signatures
        val invokeResult = invokeSetWallpaperComponentChecked(
            wmService = wmService,
            component = targetComponent,
            callingPackage = CALLING_PACKAGE_SHELL,
            whichFlag = combinedFlag,
            userId = userId,
        )
        result.putString(KEY_SET_SIGNATURE_USED, invokeResult.signatureUsed)

        if (!invokeResult.success) {
            return result.apply {
                putBoolean(KEY_SUCCESS, false)
                putString(KEY_ERROR, invokeResult.error ?: "Gagal memanggil setWallpaperComponentChecked")
            }
        }

        // Brief wait to let WallpaperManagerService commit state before verification read
        try {
            Thread.sleep(250)
        } catch (_: InterruptedException) {
        }

        // 5. Verify AFTER states via semGetWallpaperComponent
        val phoneAfterQuery = queryWallpaperComponent(wmService, WallpaperManager.FLAG_SYSTEM, userId)
        val dexAfterQuery = queryWallpaperComponent(wmService, combinedFlag, userId)
        val lockAfterQuery = queryWallpaperComponent(wmService, WallpaperManager.FLAG_LOCK, userId)

        val phoneUnchanged = if (phoneBeforeQuery.methodFound && phoneAfterQuery.methodFound) {
            componentsEqualNullable(phoneBeforeQuery.component, phoneAfterQuery.component)
        } else {
            true
        }
        val dexMatched = dexAfterQuery.methodFound && componentsMatch(dexAfterQuery.component, targetComponent)

        result.putString(KEY_PHONE_AFTER, phoneAfterQuery.componentText)
        result.putString(KEY_DEX_AFTER, dexAfterQuery.componentText)
        result.putString(KEY_LOCK_AFTER, lockAfterQuery.componentText)
        result.putString(KEY_GET_SIGNATURE_USED, dexAfterQuery.signatureUsed)
        result.putBoolean(KEY_PHONE_UNCHANGED, phoneUnchanged)
        result.putBoolean(KEY_DEX_MATCHED, dexMatched)

        val overallSuccess = phoneUnchanged && (dexMatched || !dexAfterQuery.methodFound)
        result.putBoolean(KEY_SUCCESS, overallSuccess)

        if (!phoneUnchanged) {
            result.putString(
                KEY_ERROR,
                "PERINGATAN: Wallpaper layar HP berubah dari '${phoneBeforeQuery.componentText}' menjadi '${phoneAfterQuery.componentText}'!"
            )
        } else if (dexAfterQuery.methodFound && !dexMatched) {
            result.putString(
                KEY_ERROR,
                "setWallpaperComponentChecked berhasil dipanggil, namun semGetWallpaperComponent DeX mengembalikan '${dexAfterQuery.componentText}' (diharapkan '${targetComponent.flattenToShortString()}')."
            )
        } else if (!dexAfterQuery.methodFound) {
            result.putString(
                KEY_ERROR,
                "Perintah terkirim tanpa error, tetapi metode semGetWallpaperComponent tidak ditemukan untuk verifikasi."
            )
        }

        return result
    }

    private fun getWallpaperManagerService(): Any {
        val serviceManagerClass = Class.forName("android.os.ServiceManager")
        val getServiceMethod = serviceManagerClass.getMethod("getService", String::class.java)
        val binder = getServiceMethod.invoke(null, "wallpaper") as? IBinder
            ?: throw IllegalStateException("ServiceManager.getService(\"wallpaper\") mengembalikan null")
        val stubClass = Class.forName("android.app.IWallpaperManager\$Stub")
        val asInterfaceMethod = stubClass.getMethod("asInterface", IBinder::class.java)
        return asInterfaceMethod.invoke(null, binder)
            ?: throw IllegalStateException("IWallpaperManager.Stub.asInterface() mengembalikan null")
    }

    private data class FlagResolution(val value: Int, val source: String)

    private fun resolveFlagDisplayDex(): FlagResolution {
        val candidateClasses = listOf(
            "android.app.WallpaperManager",
            "com.samsung.android.wallpaper.SemWallpaperManager",
            "com.samsung.android.wallpaper.utils.SemWallpaperProperties",
        )
        val candidateFields = listOf(
            "FLAG_DISPLAY_DEX",
            "SEM_FLAG_DISPLAY_DEX",
        )
        for (className in candidateClasses) {
            val clazz = try {
                Class.forName(className)
            } catch (_: ClassNotFoundException) {
                continue
            }
            for (fieldName in candidateFields) {
                try {
                    val field = clazz.getDeclaredField(fieldName).apply { isAccessible = true }
                    val value = field.getInt(null)
                    if (value > 0) {
                        return FlagResolution(value, "${clazz.simpleName}.$fieldName (0x${value.toString(16)})")
                    }
                } catch (_: Throwable) {
                    // Try next candidate
                }
            }
        }
        return FlagResolution(-1, "Tidak ditemukan")
    }

    private data class InvokeResult(
        val success: Boolean,
        val signatureUsed: String,
        val error: String? = null,
    )

    private fun invokeSetWallpaperComponentChecked(
        wmService: Any,
        component: ComponentName,
        callingPackage: String,
        whichFlag: Int,
        userId: Int,
    ): InvokeResult {
        val methods = wmService.javaClass.methods
            .filter { it.name == "setWallpaperComponentChecked" }
            .sortedByDescending { method ->
                // Prefer 4-arg WallpaperDescription (newer Android) or 4-arg ComponentName (older Android)
                val params = method.parameterTypes
                when {
                    params.size == 4 && isWallpaperDescription(params[0]) -> 100
                    params.size == 4 && params[0] == ComponentName::class.java -> 90
                    params.size == 3 && isWallpaperDescription(params[0]) -> 80
                    params.size == 3 && params[0] == ComponentName::class.java -> 70
                    else -> 10
                }
            }

        if (methods.isEmpty()) {
            return InvokeResult(
                success = false,
                signatureUsed = "-",
                error = "Metode setWallpaperComponentChecked tidak ditemukan pada IWallpaperManager (${wmService.javaClass.name})."
            )
        }

        val errors = mutableListOf<String>()

        for (method in methods) {
            val params = method.parameterTypes
            val sig = formatMethodSignature(method)

            // Safety check: ONLY invoke signatures that accept an explicit `which` flag
            // so we NEVER accidentally call a phone-only overload!
            val targetArg = try {
                when {
                    params[0] == ComponentName::class.java -> component
                    isWallpaperDescription(params[0]) -> buildWallpaperDescription(params[0], component)
                    else -> {
                        errors.add("Skip $sig (tipe parameter 0 tidak didukung)")
                        continue
                    }
                }
            } catch (t: Throwable) {
                errors.add("Gagal membuat argumen untuk $sig: ${formatThrowable(t)}")
                continue
            }

            val args: Array<Any?>? = when {
                // Standard 4-arg: (ComponentName|WallpaperDescription, String callingPackage, int which, int userId)
                params.size == 4 &&
                    params[1] == String::class.java &&
                    params[2] == Int::class.javaPrimitiveType &&
                    params[3] == Int::class.javaPrimitiveType -> {
                    arrayOf(targetArg, callingPackage, whichFlag, userId)
                }

                // Variant 4-arg where userId comes before which? Rare, handled only if parameter count is 3 below
                // 3-arg: (ComponentName|WallpaperDescription, String callingPackage, int which)
                params.size == 3 &&
                    params[1] == String::class.java &&
                    params[2] == Int::class.javaPrimitiveType -> {
                    arrayOf(targetArg, callingPackage, whichFlag)
                }

                // 5-arg variant seen on some OEM builds: (target, String callingPackage, int which, int userId, boolean/Bundle)
                params.size == 5 &&
                    params[1] == String::class.java &&
                    params[2] == Int::class.javaPrimitiveType &&
                    params[3] == Int::class.javaPrimitiveType -> {
                    val lastArg: Any? = when (params[4]) {
                        Boolean::class.javaPrimitiveType -> false
                        Int::class.javaPrimitiveType -> 0
                        Bundle::class.java -> null
                        else -> null
                    }
                    arrayOf(targetArg, callingPackage, whichFlag, userId, lastArg)
                }

                else -> {
                    errors.add("Skip $sig (signature tidak memiliki parameter which/callingPackage yang aman)")
                    null
                }
            }

            if (args == null) continue

            return try {
                method.isAccessible = true
                method.invoke(wmService, *args)
                Log.i(TAG, "Successfully invoked $sig with which=$whichFlag userId=$userId")
                InvokeResult(success = true, signatureUsed = sig)
            } catch (t: Throwable) {
                val msg = formatThrowable(t)
                Log.e(TAG, "Failed invoking $sig: $msg")
                errors.add("$sig -> $msg")
                // Keep trying another safe overload if available
                if (errors.size == methods.size) {
                    InvokeResult(success = false, signatureUsed = sig, error = errors.joinToString("\n"))
                } else {
                    continue
                }
            }
        }

        return InvokeResult(
            success = false,
            signatureUsed = "-",
            error = if (errors.isEmpty()) {
                "Tidak ada overload setWallpaperComponentChecked yang cocok."
            } else {
                errors.joinToString("\n")
            }
        )
    }

    private fun isWallpaperDescription(clazz: Class<*>): Boolean {
        return clazz.name == "android.app.wallpaper.WallpaperDescription" ||
            clazz.simpleName == "WallpaperDescription"
    }

    private fun buildWallpaperDescription(descClass: Class<*>, component: ComponentName): Any {
        // Primary path for Android 16+: WallpaperDescription.Builder().setComponent(component).build()
        val builderClass = try {
            Class.forName("${descClass.name}\$Builder")
        } catch (_: ClassNotFoundException) {
            null
        }

        if (builderClass != null) {
            val builder = try {
                builderClass.getDeclaredConstructor().newInstance()
            } catch (_: NoSuchMethodException) {
                builderClass.getDeclaredConstructor(ComponentName::class.java).newInstance(component)
            }

            val setComponentMethod = builderClass.methods.firstOrNull {
                it.name == "setComponent" &&
                    it.parameterTypes.size == 1 &&
                    it.parameterTypes[0] == ComponentName::class.java
            }
            setComponentMethod?.invoke(builder, component)

            val buildMethod = builderClass.getMethod("build")
            return buildMethod.invoke(builder)
                ?: throw IllegalStateException("WallpaperDescription.Builder.build() mengembalikan null")
        }

        // Fallback: direct constructor taking ComponentName
        val ctor = descClass.getDeclaredConstructor(ComponentName::class.java).apply {
            isAccessible = true
        }
        return ctor.newInstance(component)
    }

    private data class QueryResult(
        val methodFound: Boolean,
        val component: ComponentName?,
        val componentText: String,
        val signatureUsed: String,
        val error: String? = null,
    )

    private fun queryWallpaperComponent(
        wmService: Any,
        whichFlag: Int,
        userId: Int,
    ): QueryResult {
        val methods = wmService.javaClass.methods
            .filter { it.name == "semGetWallpaperComponent" }
            .sortedByDescending { method ->
                when (method.parameterTypes.size) {
                    2 -> 100
                    1 -> 90
                    else -> 10
                }
            }

        if (methods.isEmpty()) {
            return QueryResult(
                methodFound = false,
                component = null,
                componentText = "Metode semGetWallpaperComponent tidak tersedia",
                signatureUsed = "-",
            )
        }

        var lastError: String? = null
        for (method in methods) {
            val params = method.parameterTypes
            val sig = formatMethodSignature(method)
            val args: Array<Any?> = when {
                params.size == 2 &&
                    params[0] == Int::class.javaPrimitiveType &&
                    params[1] == Int::class.javaPrimitiveType -> arrayOf(whichFlag, userId)
                params.size == 1 &&
                    params[0] == Int::class.javaPrimitiveType -> arrayOf(whichFlag)
                params.size == 2 &&
                    params[0] == String::class.java &&
                    params[1] == Int::class.javaPrimitiveType -> arrayOf(CALLING_PACKAGE_SHELL, whichFlag)
                params.size == 3 &&
                    params[0] == String::class.java &&
                    params[1] == Int::class.javaPrimitiveType &&
                    params[2] == Int::class.javaPrimitiveType -> arrayOf(CALLING_PACKAGE_SHELL, whichFlag, userId)
                else -> null
            } ?: continue

            try {
                method.isAccessible = true
                val raw = method.invoke(wmService, *args)
                val comp = raw as? ComponentName
                return QueryResult(
                    methodFound = true,
                    component = comp,
                    componentText = comp?.flattenToShortString() ?: "Wallpaper Statis / Kosong",
                    signatureUsed = sig,
                )
            } catch (t: Throwable) {
                lastError = "$sig -> ${formatThrowable(t)}"
            }
        }

        return QueryResult(
            methodFound = true,
            component = null,
            componentText = "Gagal membaca",
            signatureUsed = "-",
            error = lastError ?: "Tidak ada overload semGetWallpaperComponent yang cocok.",
        )
    }

    private fun componentsMatch(actual: ComponentName?, expected: ComponentName): Boolean {
        if (actual == null) return false
        return actual.packageName == expected.packageName &&
            actual.className == expected.className
    }

    private fun componentsEqualNullable(a: ComponentName?, b: ComponentName?): Boolean {
        if (a == null && b == null) return true
        if (a == null || b == null) return false
        return a.packageName == b.packageName && a.className == b.className
    }

    private fun describeMethods(clazz: Class<*>, name: String): String {
        val list = clazz.methods.filter { it.name == name }.map { formatMethodSignature(it) }
        return if (list.isEmpty()) "(tidak ada)" else list.joinToString("\n")
    }

    private fun formatMethodSignature(method: Method): String {
        val params = method.parameterTypes.joinToString(", ") { it.simpleName }
        return "${method.name}($params)"
    }

    private fun formatThrowable(t: Throwable): String {
        val root = if (t is InvocationTargetException && t.targetException != null) {
            t.targetException
        } else {
            t
        }
        return "${root.javaClass.simpleName}: ${root.message ?: "tanpa pesan"}"
    }

    companion object {
        private const val TAG = "DexWallpaperUserSvc"
        const val CALLING_PACKAGE_SHELL = "com.android.shell"

        const val KEY_SUCCESS = "success"
        const val KEY_ERROR = "error"
        const val KEY_UID = "uid"
        const val KEY_USER_ID = "user_id"
        const val KEY_CALLING_PACKAGE = "calling_package"
        const val KEY_TARGET_COMPONENT = "target_component"
        const val KEY_FLAG_DEX_VALUE = "flag_dex_value"
        const val KEY_FLAG_COMBINED = "flag_combined"
        const val KEY_FLAG_SOURCE = "flag_source"
        const val KEY_SET_SIGNATURE_USED = "set_signature_used"
        const val KEY_GET_SIGNATURE_USED = "get_signature_used"
        const val KEY_HAS_SEM_GET = "has_sem_get"
        const val KEY_DEX_BEFORE = "dex_before"
        const val KEY_DEX_AFTER = "dex_after"
        const val KEY_PHONE_BEFORE = "phone_before"
        const val KEY_PHONE_AFTER = "phone_after"
        const val KEY_LOCK_BEFORE = "lock_before"
        const val KEY_LOCK_AFTER = "lock_after"
        const val KEY_PHONE_UNCHANGED = "phone_unchanged"
        const val KEY_DEX_MATCHED = "dex_matched"
        const val KEY_AVAILABLE_SET_SIGNATURES = "available_set_signatures"
        const val KEY_AVAILABLE_GET_SIGNATURES = "available_get_signatures"
    }
}
