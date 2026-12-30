package com.islandos.app

import android.app.Application
import android.content.Context
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Application entry point that records the last uncaught crash stack trace to internal
 * storage so users on locked-down OEM phones can view/copy crash details without ADB.
 */
class DynamicIslandApp : Application() {

    override fun onCreate() {
        super.onCreate()
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            saveCrashLog(this, thread.name, throwable)
            previousHandler?.uncaughtException(thread, throwable)
        }
    }

    companion object {
        private const val CRASH_FILE = "last_crash.txt"

        private fun saveCrashLog(context: Context, threadName: String, throwable: Throwable) {
            runCatching {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                val content = "[$timestamp] Thread: $threadName\n$sw"
                File(context.filesDir, CRASH_FILE).writeText(content.take(8_000))
            }
        }

        fun readLastCrashLog(context: Context): String? = runCatching {
            val file = File(context.filesDir, CRASH_FILE)
            if (file.exists()) file.readText().takeIf { it.isNotBlank() } else null
        }.getOrNull()

        fun clearLastCrashLog(context: Context) {
            runCatching {
                File(context.filesDir, CRASH_FILE).delete()
            }
        }
    }
}
