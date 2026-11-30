package com.arshx.assistant.engine

/** Thin Kotlin bridge to the native llama.cpp engine (app/src/main/cpp/engine.cpp). */
object LlamaEngine {
    init { System.loadLibrary("arshx_engine") }

    fun interface TokenCallback { fun onToken(bytes: ByteArray): Boolean }   // return false to stop
    fun interface LoadProgress { fun onProgress(progress: Float): Boolean }  // return false to abort

    /** Returns "OK" or "ERR:<message>". */
    external fun nativeLoad(fd: Int, nCtx: Int, nThreads: Int, allowNoMmap: Boolean, cb: LoadProgress?): String
    /** "description\tsizeBytes\tparams\ttrainCtx\tarchitecture", or "" when nothing is loaded. */
    external fun nativeInfo(): String
    /** Returns "OK" or "ERR:<message>" (ERR:CONTEXT_FULL means the prompt is too long). */
    external fun nativeGenerate(prompt: ByteArray, maxTokens: Int, temp: Float, topP: Float, minP: Float, cb: TokenCallback): String
    external fun nativeSetThreads(n: Int)
    external fun nativeCacheSize(): Int
    external fun nativeSaveState(path: String): Boolean
    /** Number of tokens restored, or -1 when the file does not match the loaded model and context. */
    external fun nativeLoadState(path: String): Int
    external fun nativeCancel()
    external fun nativeResetCache()
    external fun nativeUnload()
}
