package com.arshx.assistant

import android.app.Application
import com.arshx.assistant.core.Actions
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

/**
 * Keeps a short crash note on the phone if the app closes unexpectedly, so a friend can send it to the developer.
 * It holds the error trace, app version and phone model. It never holds chats or prompts. Nothing is sent by itself.
 * (A crash inside the native engine kills the process before Kotlin can write anything, so those are not caught.)
 */
class ArshApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val old = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try {
                val sw = StringWriter(); e.printStackTrace(PrintWriter(sw))
                val note = "${Actions.APP_NAME} ${Actions.VERSION_NAME} · Android ${android.os.Build.VERSION.RELEASE} · ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}\n" +
                    "Time: ${java.util.Date()}\nThread: ${t.name}\n\n" + sw.toString().take(6000)
                File(filesDir, CRASH_FILE).writeText(note)
            } catch (_: Throwable) {}
            old?.uncaughtException(t, e)
        }
    }

    companion object { const val CRASH_FILE = "last_crash.txt" }
}
