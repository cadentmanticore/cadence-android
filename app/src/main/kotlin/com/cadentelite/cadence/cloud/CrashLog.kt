package com.cadentelite.cadence.cloud

import android.content.Context
import java.io.File

/** Keeps the last crash on the device. It leaves the phone only if the user sends diagnostics. */
object CrashLog {
    private fun file(context: Context) = File(context.filesDir, "last-crash.txt")

    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { file(app).writeText("${System.currentTimeMillis()}\n${error.stackTraceToString().take(6000)}") }
            previous?.uncaughtException(thread, error)
        }
    }

    fun read(context: Context): String = runCatching { file(context).readText() }.getOrDefault("")
}
