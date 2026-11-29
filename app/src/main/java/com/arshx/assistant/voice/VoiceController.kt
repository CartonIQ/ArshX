package com.arshx.assistant.voice

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

sealed interface VoiceState {
    data object Idle : VoiceState
    data class Listening(val partial: String) : VoiceState
    data object Thinking : VoiceState
    data object Speaking : VoiceState
    data class Problem(val message: String) : VoiceState
}

/** Speech in (Android SpeechRecognizer) and speech out (Android TextToSpeech), spoken sentence by sentence. Main thread only; public calls are safe from any thread. */
class VoiceController(private val app: Context) {
    private val main = Handler(Looper.getMainLooper())
    private val _state = MutableStateFlow<VoiceState>(VoiceState.Idle)
    val state: StateFlow<VoiceState> = _state
    val level = MutableStateFlow(0f)
    var onSpeechFinished: (() -> Unit)? = null
    var rate: Float = 1.0f
        set(v) { field = v; tts?.setSpeechRate(v) }

    private var recognizer: SpeechRecognizer? = null
    /** When true, only the phone's on-device recognizer is allowed; there is no silent fallback to an online service. */
    @Volatile var strictOffline = false
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var ttsFailed = false
    private val early = ArrayList<String>()
    private val pending = StringBuilder()
    private var queued = 0
    private var feedDone = true
    private var spoke = false
    private var gen = 0
    private var ttsLocale: Locale? = null
    private var counter = 0

    private fun onMain(block: () -> Unit) { if (Looper.myLooper() == Looper.getMainLooper()) block() else main.post(block) }

    fun sttNote(): String =
        if (Build.VERSION.SDK_INT >= 33 && SpeechRecognizer.isOnDeviceRecognitionAvailable(app)) "Speech recognition runs on this phone."
        else "Speech recognition uses your phone's speech service. Unless an offline language pack is installed, it can send your audio to that service's provider over the internet."

    // ------------------------------------------------------------ speaking
    fun prepare() = onMain {
        if (tts == null && !ttsFailed) {
            tts = TextToSpeech(app) { status ->
                onMain {
                    if (status == TextToSpeech.SUCCESS) setupTts()
                    else { ttsFailed = true; _state.value = VoiceState.Problem("No text-to-speech engine is available on this phone, so ArshX cannot speak. You can still type.") }
                }
            }
        }
    }

    private fun setupTts() {
        val t = tts ?: return
        val loc = ttsLocale ?: Locale.getDefault()
        val r = t.setLanguage(loc)
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
            _state.value = VoiceState.Problem("Your phone has no spoken voice installed for ${Locale.getDefault().displayLanguage}. Install one in Android settings, Text-to-speech.")
        }
        t.setSpeechRate(rate)
        try {
            t.voices?.firstOrNull { it.locale.language == loc.language && !it.isNetworkConnectionRequired && !it.features.contains("notInstalled") }?.let { t.voice = it }
        } catch (_: Exception) {}
        t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = onMain { if (id?.startsWith("g$gen-") == true) _state.value = VoiceState.Speaking }
            override fun onDone(id: String?) = onMain { done(id) }
            @Suppress("OVERRIDE_DEPRECATION")
            override fun onError(id: String?) = onMain { done(id) }
            override fun onError(id: String?, errorCode: Int) = onMain { done(id) }
        })
        ttsReady = true
        val waiting = early.toList(); early.clear()
        waiting.forEach { speakNow(it) }
    }

    private fun done(id: String?) {
        if (id == null || !id.startsWith("g$gen-")) return
        queued = (queued - 1).coerceAtLeast(0)
        checkFinished()
    }

    private fun checkFinished() {
        if (queued == 0 && feedDone && pending.isBlank()) {
            val s = _state.value
            if (s is VoiceState.Speaking || s is VoiceState.Thinking) {
                _state.value = VoiceState.Idle
                if (spoke) { spoke = false; onSpeechFinished?.invoke() }
            }
        }
    }

    private fun clean(s: String): String = s
        .replace(Regex("```[\\s\\S]*?```"), " code omitted. ")
        .replace(Regex("[*_`#>~]"), "")
        .replace(Regex("(?m)^\\s*[-•]\\s+"), "")
        .replace(Regex("\\s+"), " ").trim()

    private fun speakNow(raw: String) {
        val text = clean(raw)
        if (text.isEmpty()) return
        if (!ttsReady) { early.add(raw); return }
        spoke = true
        queued++
        tts?.speak(text, TextToSpeech.QUEUE_ADD, null, "g$gen-${counter++}")
    }

    private fun sentenceEnd(): Int {
        for (i in pending.indices) {
            val c = pending[i]
            if (c == '\n') return i + 1
            if ((c == '.' || c == '!' || c == '?') && i + 1 < pending.length && pending[i + 1].isWhitespace()) return i + 2
        }
        return -1
    }

    private fun drain(final: Boolean) {
        while (true) {
            val end = sentenceEnd()
            if (end < 0) break
            val s = pending.substring(0, end); pending.delete(0, end); speakNow(s)
        }
        if (final) { if (pending.isNotBlank()) speakNow(pending.toString()); pending.clear() }
    }

    /** Language for spoken output (translator). Pass null to go back to the phone's language. */
    fun useLocale(l: Locale?) = onMain { ttsLocale = l; if (ttsReady) tts?.setLanguage(l ?: Locale.getDefault()) }
    fun sayIn(text: String, l: Locale) = onMain { useLocale(l); say(text) }

    fun setThinking() = onMain { spoke = false; feedDone = false; _state.value = VoiceState.Thinking }
    fun feed(piece: String) = onMain { feedDone = false; pending.append(piece); drain(false) }
    fun finishFeed() = onMain { feedDone = true; drain(true); checkFinished() }
    fun say(text: String) = onMain { spoke = false; _state.value = VoiceState.Thinking; feedDone = true; pending.append(text); drain(true); checkFinished() }

    fun stopAll() = onMain {
        gen++; pending.clear(); queued = 0; feedDone = true; early.clear(); spoke = false
        tts?.stop()
        destroyRecognizer()
        level.value = 0f
        _state.value = VoiceState.Idle
    }

    fun shutdown() = onMain {
        destroyRecognizer(); tts?.stop(); tts?.shutdown(); tts = null; ttsReady = false
    }

    // ------------------------------------------------------------ listening
    private fun destroyRecognizer() { try { recognizer?.cancel(); recognizer?.destroy() } catch (_: Exception) {}; recognizer = null }

    fun listen(locale: Locale? = null, onFinal: (String) -> Unit) = onMain {
        gen++; pending.clear(); queued = 0; early.clear(); tts?.stop()
        if (!SpeechRecognizer.isRecognitionAvailable(app)) {
            _state.value = VoiceState.Problem("Speech recognition is not available on this phone. Install a speech service (for example Google), or type instead.")
            return@onMain
        }
        destroyRecognizer()
        val onDevice = Build.VERSION.SDK_INT >= 33 && SpeechRecognizer.isOnDeviceRecognitionAvailable(app)
        if (strictOffline && !onDevice) {
            _state.value = VoiceState.Problem("Strict Offline Mode is on, and this phone has no on-device speech recognizer, so voice input is off. Type instead, or turn Strict Offline Mode off in Settings, Vault & privacy.")
            return@onMain
        }
        val r = if (onDevice) SpeechRecognizer.createOnDeviceSpeechRecognizer(app) else SpeechRecognizer.createSpeechRecognizer(app)
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(p: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(t: Int, p: Bundle?) {}
            override fun onRmsChanged(rms: Float) { level.value = level.value * 0.6f + ((rms + 2f) / 12f).coerceIn(0f, 1f) * 0.4f }
            override fun onPartialResults(b: Bundle?) {
                val t = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (t.isNotBlank()) _state.value = VoiceState.Listening(t)
            }
            override fun onResults(b: Bundle?) {
                val t = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
                destroyRecognizer(); level.value = 0f
                if (t.isBlank()) _state.value = VoiceState.Idle else { _state.value = VoiceState.Thinking; onFinal(t) }
            }
            override fun onError(code: Int) {
                destroyRecognizer(); level.value = 0f
                _state.value = when (code) {
                    6, 7 -> VoiceState.Idle                      // nothing heard
                    5 -> VoiceState.Idle                         // cancelled by us
                    9 -> VoiceState.Problem("Microphone permission is off. Allow it for ArshX in Android Settings, or type instead.")
                    1, 2, 4 -> VoiceState.Problem("The speech service needs the internet on this phone. Install an offline language pack in your speech service settings, or type instead.")
                    8 -> VoiceState.Problem("The speech service is busy. Try again in a moment.")
                    12, 13 -> VoiceState.Problem("Your speech service does not support this language here. Try another language pack, or type instead.")
                    else -> VoiceState.Problem("Speech recognition failed (code $code). Try again, or type instead.")
                }
            }
        })
        recognizer = r
        _state.value = VoiceState.Listening("")
        r.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, app.packageName)
                .also { i -> if (locale != null) i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale.toLanguageTag()) },
        )
    }
}
