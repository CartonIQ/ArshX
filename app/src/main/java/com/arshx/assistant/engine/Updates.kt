package com.arshx.assistant.engine

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Update check for people who install the APK directly. You host a tiny file on your website, for example:
 *   {"version": "2.0.0", "url": "https://yoursite/ArshX.apk", "notes": "What changed"}
 * ArshX only asks for it when the user taps Check for Updates (never in Strict Offline Mode), sends nothing, and never installs by itself.
 */
object Updates {
    class Info(val version: String, val url: String, val notes: String)

    fun fetch(address: String): Info {
        val c = URL(address).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 8000; c.readTimeout = 8000; c.requestMethod = "GET"
            if (c.responseCode != 200) throw java.io.IOException("HTTP ${c.responseCode}")
            val text = c.inputStream.use { it.readBytes().take(20000).toByteArray().toString(Charsets.UTF_8) }
            val o = JSONObject(text)
            return Info(o.getString("version").trim(), o.optString("url").trim(), o.optString("notes").trim().take(600))
        } finally { c.disconnect() }
    }

    /** True when [remote] is a higher version than [local] (numbers compared part by part, like 2.0.1 > 2.0.0). */
    fun isNewer(remote: String, local: String): Boolean {
        val a = remote.split('.').map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val b = local.split('.').map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }
}
