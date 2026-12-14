package com.toolbox.allinone.core

import android.app.Application

object CrashReporter {
    fun install(app: Application) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            AppLogger.writeCrash(app, thread.name, throwable)
            previous?.uncaughtException(thread, throwable)
        }
    }
}
