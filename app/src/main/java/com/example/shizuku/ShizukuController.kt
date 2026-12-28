package com.example.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.IBinder
import android.os.Process
import com.example.model.LogLevel
import com.example.model.ShizukuState
import com.example.model.WallpaperVerification
import com.example.wallpaper.DexVideoWallpaperService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ShizukuController(
    private val context: Context,
    private val onLog: (LogLevel, String) -> Unit,
) {
    private val _state = MutableStateFlow<ShizukuState>(ShizukuState.Checking)
    val state: StateFlow<ShizukuState> = _state.asStateFlow()

    @Volatile
    private var userService: IDexWallpaperService? = null
    private var isBound = false

    private val userServiceArgs: Shizuku.UserServiceArgs by lazy {
        Shizuku.UserServiceArgs(ComponentName(context, DexWallpaperUserService::class.java))
            .daemon(false)
            .processNameSuffix("dex_wallpaper_shell")
            .debuggable(false)
            .version(USER_SERVICE_VERSION)
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            if (service == null || !service.pingBinder()) {
                onLog(LogLevel.ERROR, "UserService binder null atau tidak aktif.")
                _state.value = ShizukuState.Error("UserService binder tidak aktif.")
                return
            }
            val stub = IDexWallpaperService.Stub.asInterface(service)
            userService = stub
            isBound = true
            try {
                val uid = stub.uid
                val pid = stub.pid
                _state.value = ShizukuState.Connected(uid = uid, pid = pid)
                onLog(
                    if (uid == SHELL_UID || uid == 0) LogLevel.SUCCESS else LogLevel.WARN,
                    "UserService terhubung (UID=$uid, PID=$pid)."
                )
            } catch (t: Throwable) {
                _state.value = ShizukuState.Error("Gagal membaca UID UserService: ${t.message}")
                onLog(LogLevel.ERROR, "Gagal membaca UID UserService: ${t.message}")
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            userService = null
            isBound = false
            onLog(LogLevel.WARN, "UserService terputus.")
            refreshStatus()
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        onLog(LogLevel.INFO, "Binder Shizuku diterima.")
        refreshStatus()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        userService = null
        isBound = false
        onLog(LogLevel.WARN, "Binder Shizuku mati.")
        refreshStatus()
    }

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == SHIZUKU_REQUEST_CODE) {
                if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    onLog(LogLevel.SUCCESS, "Izin Shizuku diberikan.")
                    _state.value = ShizukuState.ReadyToBind
                    bindUserService()
                } else {
                    onLog(LogLevel.WARN, "Izin Shizuku ditolak oleh pengguna.")
                    _state.value = ShizukuState.PermissionRequired
                }
            }
        }

    fun startListening() {
        try {
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addRequestPermissionResultListener(permissionResultListener)
        } catch (t: Throwable) {
            onLog(LogLevel.WARN, "Tidak dapat mendaftarkan listener Shizuku: ${t.message}")
        }
        refreshStatus()
    }

    fun stopListening() {
        try {
            Shizuku.removeBinderReceivedListener(binderReceivedListener)
            Shizuku.removeBinderDeadListener(binderDeadListener)
            Shizuku.removeRequestPermissionResultListener(permissionResultListener)
        } catch (_: Throwable) {
        }
    }

    fun refreshStatus() {
        if (isBound && userService != null) {
            try {
                val uid = userService!!.uid
                val pid = userService!!.pid
                _state.value = ShizukuState.Connected(uid = uid, pid = pid)
                return
            } catch (_: Throwable) {
                userService = null
                isBound = false
            }
        }

        val installed = isShizukuInstalled()
        val binderAlive = try {
            Shizuku.pingBinder()
        } catch (_: Throwable) {
            false
        }

        if (!binderAlive) {
            _state.value = if (installed) ShizukuState.NotRunning else ShizukuState.NotInstalled
            return
        }

        val hasPermission = try {
            if (Shizuku.isPreV11()) {
                false
            } else {
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
            }
        } catch (_: Throwable) {
            false
        }

        _state.value = if (hasPermission) {
            ShizukuState.ReadyToBind
        } else {
            ShizukuState.PermissionRequired
        }
    }

    fun requestPermission() {
        try {
            if (!Shizuku.pingBinder()) {
                refreshStatus()
                return
            }
            if (Shizuku.isPreV11()) {
                _state.value = ShizukuState.Error("Versi Shizuku terlalu lama (butuh v11+).")
                onLog(LogLevel.ERROR, "Versi Shizuku terlalu lama (butuh v11+).")
                return
            }
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                _state.value = ShizukuState.ReadyToBind
                bindUserService()
            } else {
                onLog(LogLevel.INFO, "Meminta izin Shizuku…")
                Shizuku.requestPermission(SHIZUKU_REQUEST_CODE)
            }
        } catch (t: Throwable) {
            _state.value = ShizukuState.Error("Gagal meminta izin Shizuku: ${t.message}")
            onLog(LogLevel.ERROR, "Gagal meminta izin Shizuku: ${t.message}")
        }
    }

    fun bindUserService() {
        try {
            if (!Shizuku.pingBinder()) {
                refreshStatus()
                return
            }
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                _state.value = ShizukuState.PermissionRequired
                return
            }
            _state.value = ShizukuState.Binding
            onLog(LogLevel.INFO, "Menghubungkan DexWallpaperUserService via Shizuku…")
            Shizuku.bindUserService(userServiceArgs, serviceConnection)
        } catch (t: Throwable) {
            _state.value = ShizukuState.Error("Gagal bind UserService: ${t.message}")
            onLog(LogLevel.ERROR, "Gagal bind UserService: ${t.message}")
        }
    }

    fun unbindUserService() {
        try {
            userService?.let { svc ->
                try {
                    svc.destroy()
                } catch (_: Throwable) {
                }
            }
            Shizuku.unbindUserService(userServiceArgs, serviceConnection, true)
        } catch (t: Throwable) {
            onLog(LogLevel.WARN, "Unbind warning: ${t.message}")
        } finally {
            userService = null
            isBound = false
            onLog(LogLevel.INFO, "UserService diputuskan.")
            refreshStatus()
        }
    }

    suspend fun applyDexWallpaper(): WallpaperVerification = withContext(Dispatchers.IO) {
        val svc = userService ?: return@withContext failedVerification(
            "UserService belum terhubung. Jalankan Shizuku UserService terlebih dahulu.",
            isFromApply = true,
        )
        val userId = currentUserId()
        val className = DexVideoWallpaperService::class.java.name
        onLog(
            LogLevel.INFO,
            "Memanggil setWallpaperComponentChecked untuk ${context.packageName}/$className (userId=$userId, callingPackage=com.android.shell)…"
        )
        try {
            val bundle = svc.applyDexWallpaper(context.packageName, className, userId)
            val parsed = parseVerificationBundle(bundle, isFromApply = true)
            if (parsed.success) {
                onLog(
                    LogLevel.SUCCESS,
                    "Berhasil diterapkan ke DeX via ${parsed.setSignatureUsed}. Layar HP unchanged=${parsed.phoneUnchanged}."
                )
            } else {
                onLog(
                    LogLevel.ERROR,
                    parsed.errorMessage ?: "Penerapan gagal tanpa pesan detail."
                )
            }
            parsed
        } catch (t: Throwable) {
            val msg = "IPC UserService gagal: ${t.message}"
            onLog(LogLevel.ERROR, msg)
            failedVerification(msg, isFromApply = true)
        }
    }

    suspend fun inspectWallpapers(): WallpaperVerification = withContext(Dispatchers.IO) {
        val svc = userService ?: return@withContext failedVerification(
            "UserService belum terhubung.",
            isFromApply = false,
        )
        val userId = currentUserId()
        val className = DexVideoWallpaperService::class.java.name
        onLog(LogLevel.INFO, "Memeriksa status wallpaper via semGetWallpaperComponent…")
        try {
            val bundle = svc.inspectWallpapers(context.packageName, className, userId)
            val parsed = parseVerificationBundle(bundle, isFromApply = false)
            if (parsed.success) {
                onLog(
                    LogLevel.INFO,
                    "Status terbaca: DeX='${parsed.dexAfter}', HP='${parsed.phoneAfter}'."
                )
            } else {
                onLog(LogLevel.WARN, parsed.errorMessage ?: "Pemeriksaan wallpaper tidak lengkap.")
            }
            parsed
        } catch (t: Throwable) {
            val msg = "Gagal memeriksa wallpaper: ${t.message}"
            onLog(LogLevel.ERROR, msg)
            failedVerification(msg, isFromApply = false)
        }
    }

    private fun parseVerificationBundle(bundle: Bundle, isFromApply: Boolean): WallpaperVerification {
        val timeStr = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        return WallpaperVerification(
            success = bundle.getBoolean(DexWallpaperUserService.KEY_SUCCESS, false),
            uid = bundle.getInt(DexWallpaperUserService.KEY_UID, -1),
            flagDexValue = bundle.getInt(DexWallpaperUserService.KEY_FLAG_DEX_VALUE, -1),
            flagCombined = bundle.getInt(DexWallpaperUserService.KEY_FLAG_COMBINED, -1),
            flagSource = bundle.getString(DexWallpaperUserService.KEY_FLAG_SOURCE, "-"),
            setSignatureUsed = bundle.getString(DexWallpaperUserService.KEY_SET_SIGNATURE_USED, "-"),
            getSignatureUsed = bundle.getString(DexWallpaperUserService.KEY_GET_SIGNATURE_USED, "-"),
            hasSemGet = bundle.getBoolean(DexWallpaperUserService.KEY_HAS_SEM_GET, false),
            dexBefore = bundle.getString(DexWallpaperUserService.KEY_DEX_BEFORE, "-"),
            dexAfter = bundle.getString(DexWallpaperUserService.KEY_DEX_AFTER, "-"),
            phoneBefore = bundle.getString(DexWallpaperUserService.KEY_PHONE_BEFORE, "-"),
            phoneAfter = bundle.getString(DexWallpaperUserService.KEY_PHONE_AFTER, "-"),
            lockAfter = bundle.getString(DexWallpaperUserService.KEY_LOCK_AFTER, "-"),
            phoneUnchanged = bundle.getBoolean(DexWallpaperUserService.KEY_PHONE_UNCHANGED, true),
            dexMatched = bundle.getBoolean(DexWallpaperUserService.KEY_DEX_MATCHED, false),
            errorMessage = bundle.getString(DexWallpaperUserService.KEY_ERROR),
            availableSetSignatures = bundle.getString(DexWallpaperUserService.KEY_AVAILABLE_SET_SIGNATURES, "-"),
            availableGetSignatures = bundle.getString(DexWallpaperUserService.KEY_AVAILABLE_GET_SIGNATURES, "-"),
            checkedAt = timeStr,
            isFromApply = isFromApply,
        )
    }

    private fun failedVerification(message: String, isFromApply: Boolean): WallpaperVerification {
        val timeStr = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        return WallpaperVerification(
            success = false,
            uid = -1,
            flagDexValue = -1,
            flagCombined = -1,
            flagSource = "-",
            setSignatureUsed = "-",
            getSignatureUsed = "-",
            hasSemGet = false,
            dexBefore = "-",
            dexAfter = "-",
            phoneBefore = "-",
            phoneAfter = "-",
            lockAfter = "-",
            phoneUnchanged = true,
            dexMatched = false,
            errorMessage = message,
            availableSetSignatures = "-",
            availableGetSignatures = "-",
            checkedAt = timeStr,
            isFromApply = isFromApply,
        )
    }

    private fun isShizukuInstalled(): Boolean {
        return try {
            context.packageManager.getPackageInfo(SHIZUKU_MANAGER_PACKAGE, 0)
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun currentUserId(): Int {
        return try {
            Process.myUid() / 100_000
        } catch (_: Throwable) {
            0
        }
    }

    companion object {
        private const val SHIZUKU_REQUEST_CODE = 2000
        private const val SHIZUKU_MANAGER_PACKAGE = "moe.shizuku.manager"
        private const val USER_SERVICE_VERSION = 1
        const val SHELL_UID = 2000
    }
}
