package com.whl.quickjs.android;

import android.util.Log;

/**
 * 装载 libquickjs-android-wrapper.so（QuickJS 引擎，静态链接了 libquickjs，自带微任务驱动）。
 * 提取自 MobMusic APK（com.whl.quickjs.wrapper 包），已验证支持 async/await 脚本。
 * 必须在 QuickJSContext.create() 之前调用 init()。
 */
public final class QuickJSLoader {
    private static boolean initialized = false;

    public static void init() {
        if (initialized) return;
        System.loadLibrary("quickjs-android-wrapper");
        initialized = true;
        Log.d("QFMUSIC", "[lx] QuickJSLoader.init 完成 libquickjs-android-wrapper");
    }
}