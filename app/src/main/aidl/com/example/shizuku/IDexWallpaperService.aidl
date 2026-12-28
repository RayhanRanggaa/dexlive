package com.example.shizuku;

import android.os.Bundle;

interface IDexWallpaperService {
    int getUid();
    int getPid();
    Bundle applyDexWallpaper(String packageName, String serviceClassName, int userId);
    Bundle inspectWallpapers(String packageName, String serviceClassName, int userId);
    void destroy();
}
