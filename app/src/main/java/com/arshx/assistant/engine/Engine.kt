package com.arshx.assistant.engine

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

sealed interface ModelState {
    data object Unloaded : ModelState
    data class Loading(val progress: Float) : ModelState
    data class Ready(val name: String, val arch: String, val ctx: Int, val threads: Int) : ModelState
    data class Error(val message: String) : ModelState
}

/** Memory-aware limits. These are conservative estimates, not measurements. */
object MemoryAdvisor {
    const val GB = 1024.0 * 1024 * 1024

    /** How risky a model is for a phone. 0 = recommended, 1 = slower and needs more RAM, 2 = very likely to be killed by Android. */
    fun sizeClass(modelBytes: Long): Int = when {
        modelBytes <= 2_700_000_000L -> 0
        modelBytes <= 4_500_000_000L -> 1
        else -> 2
    }

    fun sizeNote(modelBytes: Long): String = when (sizeClass(modelBytes)) {
        0 -> "Small model (about 1B to 2.5B). Fast and reliable on phones. Recommended."
        1 -> "Medium model (about 3B to 4B). Slower and needs more free RAM. Close other apps first."
        else -> "🚨 Models >4B will crash Android due to RAM limits. Models above about 4B (7B, 9B) are often killed by Android when memory runs low, and the app closes."
    }

    class Advice(val headroomGb: Double, val recommendedCtx: Int, val maxCtx: Int, val tooLarge: Boolean, val sizeClass: Int) {
        val label get() = when { tooLarge -> "Too large for this device"; sizeClass == 2 -> "Risky"; headroomGb < 1.0 -> "Tight"; else -> "Comfortable" }
    }

    /**
     * Android does not let one app use all of the RAM, so only about 55% of it is counted as usable.
     * (v1.2.0 counted all of it, which showed "comfortable" for a 6.6 GB model on a phone where it then crashed.)
     */
    fun advise(totalMem: Long, modelBytes: Long): Advice {
        val h = (totalMem * 0.55 - modelBytes) / GB
        val cls = sizeClass(modelBytes)
        var rec = when { h >= 2.0 -> 4096; h >= 1.0 -> 2048; h >= 0.3 -> 1024; h >= -0.8 -> 1024; else -> 0 }
        var max = when { h >= 3.5 -> 8192; h >= 2.0 -> 4096; h >= 1.0 -> 2048; h >= 0.3 -> 1024; else -> 1024 }
        if (cls == 2) { rec = minOf(rec, 1024); max = minOf(max, 2048) }
        return Advice(h, rec, max, rec == 0, cls)
    }

    /**
     * Number of fast CPU cores. Phones mix fast and slow cores, and waiting for the slow ones makes replies slower.
     * Reads each core's top speed from the system; if that is not allowed, falls back to three quarters of all cores.
     */
    fun performanceCores(): Int {
        val total = Runtime.getRuntime().availableProcessors()
        val freqs = (0 until total).mapNotNull { i ->
            try { java.io.File("/sys/devices/system/cpu/cpu$i/cpufreq/cpuinfo_max_freq").readText().trim().toLongOrNull() } catch (_: Exception) { null }
        }
        if (freqs.size < total || freqs.isEmpty()) return (total * 3 / 4).coerceIn(2, 8)
        val top = freqs.max()
        return freqs.count { it >= top * 0.70 }.coerceIn(2, 6)
    }

    fun defaultThreads(fastCoresOnly: Boolean = true): Int =
        if (fastCoresOnly) performanceCores() else (Runtime.getRuntime().availableProcessors() * 3 / 4).coerceIn(2, 8)
}

object ChatTemplate {
    /** An empty thinking block. Putting it before the reply tells Qwen3-style models to answer straight away. */
    private const val NO_THINK = "<think>\n\n</think>\n\n"

    /** Only Qwen3 and other "thinking" families understand the empty thinking block. Qwen2.5 and others do not, and it confuses small ones. */
    fun thinkCapable(modelName: String?): Boolean {
        val n = (modelName ?: "").lowercase()
        return family == Family.ChatML && (n.contains("qwen3") || n.contains("qwq") || n.contains("deepseek-r1") || n.contains("r1-distill"))
    }

    /** Stops user text or memories from forging ChatML control tags. */
    private val control = listOf("<|im_start|>", "<|im_end|>", "<|endoftext|>", "<|im_sep|>", "<|begin_of_text|>", "<|eot_id|>", "<|start_header_id|>", "<|end_header_id|>",
        "<start_of_turn>", "<end_of_turn>", "[INST]", "[/INST]", "<s>", "</s>", "<bos>", "<eos>", "<|system|>", "<|user|>", "<|assistant|>", "<|end|>")
    fun clean(t: String): String { var r = t; for (c in control) r = r.replace(c, ""); return r }

    /**
     * Strict ChatML (used by Qwen models): <|im_start|>role\ncontent<|im_end|>\n, ending with an open assistant turn.
     * quick = true skips the model's long "thinking" step, but only for models that support it. Every assistant turn
     * in the history gets the same empty thinking block, so the start of the prompt stays identical from one message
     * to the next and the phone does not have to read the whole chat again.
     */
    enum class Family { ChatML, Llama3, Gemma, Mistral, Phi3 }
    @Volatile var family: Family = Family.ChatML
        private set

    /** Picks the prompt format from the model's architecture and file name. Unknown models keep ChatML. Generation stops on the model's own end token. */
    fun select(modelName: String?, arch: String?) {
        val n = (modelName ?: "").lowercase().replace('_', '-')
        val a = (arch ?: "").lowercase()
        family = when {
            a.startsWith("gemma") || n.contains("gemma") -> Family.Gemma
            n.contains("mistral") || n.contains("mixtral") -> Family.Mistral
            a.startsWith("phi") || n.contains("phi-3") || n.contains("phi3") || n.contains("phi-4") -> Family.Phi3
            n.contains("llama-3") || n.contains("llama3") -> Family.Llama3
            else -> Family.ChatML
        }
    }

    fun familyLabel(): String = when (family) {
        Family.ChatML -> "ChatML (Qwen and similar)"; Family.Llama3 -> "Llama 3"; Family.Gemma -> "Gemma"; Family.Mistral -> "Mistral"; Family.Phi3 -> "Phi-3"
    }

    fun build(system: String, turns: List<Pair<String, String>>, quick: Boolean = false): String = when (family) {
        Family.ChatML -> buildChatMl(system, turns, quick)
        Family.Llama3 -> {
            val sb = StringBuilder("<|start_header_id|>system<|end_header_id|>\n\n").append(clean(system).trim()).append("<|eot_id|>")
            for ((role, text) in turns) sb.append("<|start_header_id|>").append(if (role == "assistant") "assistant" else "user").append("<|end_header_id|>\n\n").append(clean(text).trim()).append("<|eot_id|>")
            sb.append("<|start_header_id|>assistant<|end_header_id|>\n\n").toString()
        }
        Family.Gemma -> {
            val sb = StringBuilder()
            var first = true
            for ((role, text) in turns) {
                val user = role != "assistant"
                sb.append("<start_of_turn>").append(if (user) "user" else "model").append('\n')
                if (user && first) sb.append(clean(system).trim()).append("\n\n")
                if (user) first = false
                sb.append(clean(text).trim()).append("<end_of_turn>\n")
            }
            sb.append("<start_of_turn>model\n").toString()
        }
        Family.Mistral -> {
            val sb = StringBuilder()
            var first = true
            for ((role, text) in turns) {
                if (role == "assistant") sb.append(' ').append(clean(text).trim()).append("</s>")
                else { sb.append("[INST] "); if (first) sb.append(clean(system).trim()).append("\n\n"); first = false; sb.append(clean(text).trim()).append(" [/INST]") }
            }
            sb.toString()
        }
        Family.Phi3 -> {
            val sb = StringBuilder("<|system|>\n").append(clean(system).trim()).append("<|end|>\n")
            for ((role, text) in turns) sb.append(if (role == "assistant") "<|assistant|>\n" else "<|user|>\n").append(clean(text).trim()).append("<|end|>\n")
            sb.append("<|assistant|>\n").toString()
        }
    }

    private fun buildChatMl(system: String, turns: List<Pair<String, String>>, quick: Boolean): String {
        val sb = StringBuilder("<|im_start|>system\n").append(clean(system).trim()).append("<|im_end|>\n")
        for ((role, text) in turns) {
            sb.append("<|im_start|>").append(if (role == "assistant") "assistant" else "user").append('\n')
            if (quick && role == "assistant") sb.append(NO_THINK)
            sb.append(clean(text).trim()).append("<|im_end|>\n")
        }
        sb.append("<|im_start|>assistant\n")
        if (quick) sb.append(NO_THINK)
        return sb.toString()
    }
}

/** Splits a raw reply into (reasoning, answer). Works whether or not the model opens with <think>. */
fun splitThink(raw: String): Pair<String, String> {
    val end = raw.indexOf("</think>")
    if (end >= 0) return raw.substring(0, end).replace("<think>", "").trim() to raw.substring(end + 8).trim()
    val t = raw.trimStart()
    return if (t.startsWith("<think>")) t.removePrefix("<think>").trim() to "" else "" to raw
}

class EngineController(private val app: Context) {
    private val _state = MutableStateFlow<ModelState>(ModelState.Unloaded)
    val state: StateFlow<ModelState> = _state
    private val exec = Executors.newSingleThreadExecutor { Thread(it, "arshx-native") }
    private val dispatcher = exec.asCoroutineDispatcher()
    private var pfd: ParcelFileDescriptor? = null

    private fun closePfd() { try { pfd?.close() } catch (_: Exception) {}; pfd = null }

    private fun hasGgufMagic(uri: Uri): Boolean = try {
        app.contentResolver.openInputStream(uri)?.use { s ->
            val b = ByteArray(4)
            s.read(b) == 4 && String(b, Charsets.US_ASCII) == "GGUF"
        } ?: false
    } catch (_: Exception) { false }

    suspend fun load(uri: Uri, name: String, nCtx: Int, threads: Int, allowNoMmap: Boolean = false): Boolean = withContext(dispatcher) {
        _state.value = ModelState.Loading(0f)
        LlamaEngine.nativeUnload(); closePfd()
        if (!hasGgufMagic(uri)) {
            _state.value = ModelState.Error("This file is not a GGUF model, or access to it was lost. Choose the file again.")
            return@withContext false
        }
        val fd = try { app.contentResolver.openFileDescriptor(uri, "r") } catch (_: Exception) { null }
        if (fd == null) { _state.value = ModelState.Error("Could not open the model file. Choose it again."); return@withContext false }
        pfd = fd
        val r = LlamaEngine.nativeLoad(fd.fd, nCtx, threads, allowNoMmap, LlamaEngine.LoadProgress { p ->
            _state.value = ModelState.Loading(p); true
        })
        if (r == "OK") {
            val arch = LlamaEngine.nativeInfo().split("\t").getOrElse(4) { "unknown" }
            ChatTemplate.select(name, arch)
            _state.value = ModelState.Ready(name, arch, nCtx, threads)
            true
        } else {
            closePfd()
            _state.value = ModelState.Error(r.removePrefix("ERR:"))
            false
        }
    }

    suspend fun unload() = withContext(dispatcher) {
        LlamaEngine.nativeUnload(); closePfd(); _state.value = ModelState.Unloaded
    }

    suspend fun generate(prompt: String, maxTokens: Int, temp: Float, shouldStop: () -> Boolean = { false }, onPiece: (String) -> Unit): String =
        withContext(dispatcher) {
            LlamaEngine.nativeGenerate(prompt.toByteArray(Charsets.UTF_8), maxTokens, temp, 0.9f, 0.05f,
                LlamaEngine.TokenCallback { b -> onPiece(String(b, Charsets.UTF_8)); !shouldStop() })
        }

    suspend fun setThreads(n: Int) = withContext(dispatcher) {
        LlamaEngine.nativeSetThreads(n)
        (_state.value as? ModelState.Ready)?.let { _state.value = it.copy(threads = n) }
    }
    suspend fun cacheSize(): Int = withContext(dispatcher) { LlamaEngine.nativeCacheSize() }
    suspend fun saveState(path: String): Boolean = withContext(dispatcher) { LlamaEngine.nativeSaveState(path) }
    suspend fun loadState(path: String): Int = withContext(dispatcher) { LlamaEngine.nativeLoadState(path) }

    /** Tokens per second for a short reply with the given thread count (prompt processing is not counted). */
    suspend fun benchmark(threads: Int): Float? {
        setThreads(threads)
        var first = 0L
        var lastT = 0L
        var count = 0
        val prompt = ChatTemplate.build("You are a helpful assistant.", listOf("user" to "Count from one to twenty in words."), quick = true)
        val r = generate(prompt, 24, 0f) {
            val t = SystemClock.elapsedRealtime()
            if (count == 0) first = t
            lastT = t
            count++
        }
        resetCache()
        if (r != "OK" || count < 6 || lastT <= first) return null
        return (count - 1) * 1000f / (lastT - first)
    }

    fun cancel() = LlamaEngine.nativeCancel()
    fun resetCache() { exec.execute { LlamaEngine.nativeResetCache() } }
    fun releaseAsync() { LlamaEngine.nativeCancel(); exec.execute { LlamaEngine.nativeUnload(); closePfd() } }
}
