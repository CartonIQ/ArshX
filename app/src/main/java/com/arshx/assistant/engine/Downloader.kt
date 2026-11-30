package com.arshx.assistant.engine

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import java.io.File

/** One model the app is allowed to download. The list is fixed in the app; nothing else can be fetched. */
class DlItem(val title: String, val file: String, val url: String, val bytes: Long, val note: String, val licence: String = "", val sha256: String = "")

object DownloadCatalog {
    private const val HF = "https://huggingface.co/"
    // Sizes are the real file sizes shown on the Hugging Face pages (verified when this version was written).
    val items = listOf(
        DlItem("Qwen2.5 1.5B Instruct", "qwen2.5-1.5b-instruct-q4_k_m.gguf", HF + "Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/qwen2.5-1.5b-instruct-q4_k_m.gguf", 1_120_000_000L, "1.1 GB · fast and reliable · recommended", "Apache 2.0"),
        DlItem("Qwen3 1.7B", "Qwen3-1.7B-Q8_0.gguf", HF + "Qwen/Qwen3-1.7B-GGUF/resolve/main/Qwen3-1.7B-Q8_0.gguf", 1_830_000_000L, "1.8 GB · can think before answering", "Apache 2.0"),
        DlItem("Qwen2.5 3B Instruct", "qwen2.5-3b-instruct-q4_k_m.gguf", HF + "Qwen/Qwen2.5-3B-Instruct-GGUF/resolve/main/qwen2.5-3b-instruct-q4_k_m.gguf", 2_100_000_000L, "2.1 GB · smarter, slower, needs more RAM", "Qwen Research License"),
        DlItem("Qwen2.5 Coder 1.5B", "qwen2.5-coder-1.5b-instruct-q4_k_m.gguf", HF + "Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF/resolve/main/qwen2.5-coder-1.5b-instruct-q4_k_m.gguf", 1_120_000_000L, "1.1 GB · made for code · fast", "Apache 2.0"),
        DlItem("Llama 3.2 3B Instruct", "Llama-3.2-3B-Instruct-Q4_K_M.gguf", HF + "bartowski/Llama-3.2-3B-Instruct-GGUF/resolve/main/Llama-3.2-3B-Instruct-Q4_K_M.gguf", 2_020_000_000L, "2.0 GB · good all-rounder · needs more RAM", "Llama 3.2 Community License"),
    )
}

sealed class DlState {
    object Idle : DlState()
    class Running(val title: String, val fraction: Float, val text: String) : DlState()
    class Failed(val message: String) : DlState()
}

/** Thin wrapper over Android's DownloadManager: it keeps going if the screen turns off and shows its own notification. */
class ModelDownloader(private val ctx: Context) {
    private val dm get() = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager

    fun dir(): File = File(ctx.getExternalFilesDir(null) ?: ctx.filesDir, "models").also { it.mkdirs() }

    fun start(item: DlItem, wifiOnly: Boolean): Long {
        File(dir(), item.file).delete()
        val req = DownloadManager.Request(Uri.parse(item.url))
            .setTitle(item.title)
            .setDescription("ArshX model download")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
            .setAllowedNetworkTypes(if (wifiOnly) DownloadManager.Request.NETWORK_WIFI else DownloadManager.Request.NETWORK_WIFI or DownloadManager.Request.NETWORK_MOBILE)
            .setAllowedOverRoaming(false)
            .setDestinationInExternalFilesDir(ctx, null, "models/" + item.file)
        return dm.enqueue(req)
    }

    fun cancel(id: Long, item: DlItem?) {
        try { dm.remove(id) } catch (_: Exception) {}
        if (item != null) File(dir(), item.file).delete()
    }

    /** Returns (status, bytesSoFar, totalBytes, reason) or null if the id is unknown. */
    fun poll(id: Long): LongArray? {
        dm.query(DownloadManager.Query().setFilterById(id))?.use { c ->
            if (!c.moveToFirst()) return null
            return longArrayOf(
                c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)).toLong(),
                c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)),
                c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)),
                c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON)).toLong(),
            )
        }
        return null
    }

    /** SHA-256 of a file as lowercase hex. Runs off the main thread. */
    fun sha256(f: File): String {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        f.inputStream().use { ins -> val b = ByteArray(1 shl 16); while (true) { val n = ins.read(b); if (n < 0) break; md.update(b, 0, n) } }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /** A real GGUF file starts with the four letters GGUF. */
    fun looksLikeGguf(f: File): Boolean = try {
        f.inputStream().use { val b = ByteArray(4); it.read(b) == 4 && String(b, Charsets.ISO_8859_1) == "GGUF" }
    } catch (_: Exception) { false }
}
