// ArshX native engine: thin JNI wrapper around llama.cpp (model load, streaming generation, cancel, cleanup).
#include <jni.h>
#include <android/log.h>

#include <unistd.h>

#include <algorithm>
#include <cstdio>
#include <atomic>
#include <mutex>
#include <string>
#include <vector>

#include "llama.h"

#define TAG "ArshX"

namespace {

struct Engine {
    llama_model *model = nullptr;
    llama_context *ctx = nullptr;
    std::vector<llama_token> cached;  // tokens currently in the KV/state memory
    // Checkpoint for hybrid/recurrent models (Qwen3.5): their memory cannot be rolled back to the middle of a chat, so
    // without this every message re-reads the whole conversation. We snapshot the state just before the last prompt token.
    std::vector<uint8_t> ck;
    std::vector<llama_token> ck_toks;
};

Engine g;
std::mutex g_mu;
std::atomic<bool> g_cancel{false};
bool g_backend_ready = false;

std::mutex g_log_mu;
std::string g_last_err;  // recent llama.cpp error lines, shown to the user when loading fails

void log_cb(enum ggml_log_level level, const char *text, void *) {
    __android_log_print(level == GGML_LOG_LEVEL_ERROR ? ANDROID_LOG_ERROR : ANDROID_LOG_INFO, TAG, "%s", text);
    if (level == GGML_LOG_LEVEL_ERROR) {
        std::string t(text);
        while (!t.empty() && (t.back() == '\n' || t.back() == '\r')) t.pop_back();
        if (t.empty()) return;
        std::lock_guard<std::mutex> lk(g_log_mu);
        if (!g_last_err.empty()) g_last_err += " | ";
        g_last_err += t;
        if (g_last_err.size() > 700) g_last_err.erase(0, g_last_err.size() - 700);
    }
}

std::string ascii_only(std::string s) {
    for (auto &c : s) if ((unsigned char) c < 32 || (unsigned char) c > 126) c = '?';
    return s;
}

bool abort_cb(void *) { return g_cancel.load(); }

void reset_cache() {
    if (g.ctx) llama_memory_clear(llama_get_memory(g.ctx), true);
    g.cached.clear();
}

void free_all() {
    if (g.ctx) { llama_free(g.ctx); g.ctx = nullptr; }
    if (g.model) { llama_model_free(g.model); g.model = nullptr; }
    g.cached.clear();
    g.ck.clear(); g.ck.shrink_to_fit(); g.ck_toks.clear();
}

jstring js(JNIEnv *env, const std::string &s) { return env->NewStringUTF(s.c_str()); }  // ASCII messages only

// Length of the longest prefix of s that does not end in the middle of a UTF-8 character.
size_t utf8_complete_len(const std::string &s) {
    const size_t n = s.size();
    for (size_t back = 1; back <= 3 && back <= n; ++back) {
        const unsigned char c = (unsigned char) s[n - back];
        if ((c & 0xC0) == 0x80) continue;  // continuation byte, keep looking back
        const size_t need = c >= 0xF0 ? 4 : c >= 0xE0 ? 3 : c >= 0xC0 ? 2 : 1;
        return need > back ? n - back : n;
    }
    return n;
}

struct Progress { JNIEnv *env; jobject cb; jmethodID mid; };

bool progress_cb(float p, void *ud) {
    auto *pr = (Progress *) ud;
    if (!pr->cb || !pr->mid) return true;
    const jboolean keep = pr->env->CallBooleanMethod(pr->cb, pr->mid, (jfloat) p);
    if (pr->env->ExceptionCheck()) { pr->env->ExceptionClear(); return true; }
    return keep == JNI_TRUE;
}

}  // namespace

extern "C" {

JNIEXPORT jstring JNICALL
Java_com_arshx_assistant_engine_LlamaEngine_nativeLoad(JNIEnv *env, jobject, jint fd, jint nCtx, jint nThreads,
                                                       jboolean allowNoMmap, jobject cb) {
    std::lock_guard<std::mutex> lk(g_mu);
    free_all();
    if (!g_backend_ready) {
        llama_log_set(log_cb, nullptr);
        llama_backend_init();
        g_backend_ready = true;
    }
    { std::lock_guard<std::mutex> lg(g_log_mu); g_last_err.clear(); }

    Progress prog{env, cb, nullptr};
    if (cb) prog.mid = env->GetMethodID(env->GetObjectClass(cb), "onProgress", "(F)Z");

    llama_model_params mp = llama_model_default_params();
    mp.n_gpu_layers = 0;  // CPU only; GPU offload is enabled later only on devices where it is verified
    mp.load_mode = LLAMA_LOAD_MODE_MMAP;
    mp.progress_callback = progress_cb;
    mp.progress_callback_user_data = &prog;

    // Open through a duplicate of the descriptor Android gave us. Re-opening a /proc/self/fd path can be refused by Android's storage layer.
    auto fromFd = [&](bool mmap) -> llama_model * {
        const int d = dup(fd);
        if (d < 0) return nullptr;
        lseek(d, 0, SEEK_SET);
        FILE *f = fdopen(d, "rb");
        if (!f) { close(d); return nullptr; }
        mp.load_mode = mmap ? LLAMA_LOAD_MODE_MMAP : LLAMA_LOAD_MODE_NONE;
        llama_model *r = llama_model_load_from_file_ptr(f, mp);
        fclose(f);  // llama.cpp does not close it; a finished mmap stays valid
        return r;
    };
    g.model = fromFd(true);
    if (!g.model && allowNoMmap) g.model = fromFd(false);  // read into memory instead of mapping, only when the file fits comfortably
    if (!g.model) {
        mp.load_mode = LLAMA_LOAD_MODE_MMAP;
        const std::string path = "/proc/self/fd/" + std::to_string(fd);
        g.model = llama_model_load_from_file(path.c_str(), mp);
    }
    if (!g.model) {
        std::string reason;
        { std::lock_guard<std::mutex> lg(g_log_mu); reason = ascii_only(g_last_err); }
        if (reason.empty()) reason = "The file may be unsupported, damaged, or too large for the free memory.";
        return js(env, "ERR:Could not load the model. " + reason);
    }

    llama_context_params cp = llama_context_default_params();
    cp.n_ctx = (uint32_t) nCtx;
    cp.n_batch = 512;
    cp.n_ubatch = 512;
    cp.n_threads = nThreads;
    cp.n_threads_batch = nThreads;
    cp.abort_callback = abort_cb;
    cp.abort_callback_data = nullptr;

    g.ctx = llama_init_from_model(g.model, cp);
    if (!g.ctx) {
        free_all();
        return js(env, "ERR:Not enough memory for this context length. Lower the context length and try again.");
    }
    return js(env, "OK");
}

JNIEXPORT jstring JNICALL
Java_com_arshx_assistant_engine_LlamaEngine_nativeInfo(JNIEnv *env, jobject) {
    std::lock_guard<std::mutex> lk(g_mu);
    if (!g.model) return js(env, "");
    char desc[256] = {0};
    char arch[64] = "unknown";
    llama_model_desc(g.model, desc, sizeof(desc));
    llama_model_meta_val_str(g.model, "general.architecture", arch, sizeof(arch));
    std::string s = std::string(desc) + "\t" + std::to_string(llama_model_size(g.model)) + "\t" +
                    std::to_string(llama_model_n_params(g.model)) + "\t" +
                    std::to_string(llama_model_n_ctx_train(g.model)) + "\t" + arch;
    return js(env, s);
}

JNIEXPORT jstring JNICALL
Java_com_arshx_assistant_engine_LlamaEngine_nativeGenerate(JNIEnv *env, jobject, jbyteArray jprompt, jint maxTokens,
                                                           jfloat temp, jfloat topP, jfloat minP, jobject cb) {
    std::lock_guard<std::mutex> lk(g_mu);
    if (!g.ctx || !g.model) return js(env, "ERR:No model is loaded.");
    g_cancel = false;

    const jsize plen = env->GetArrayLength(jprompt);
    std::string prompt((size_t) plen, '\0');
    env->GetByteArrayRegion(jprompt, 0, plen, (jbyte *) prompt.data());

    const llama_vocab *vocab = llama_model_get_vocab(g.model);
    const int n = -llama_tokenize(vocab, prompt.data(), (int32_t) prompt.size(), nullptr, 0, true, true);
    if (n <= 0) return js(env, "ERR:Could not read the prompt.");
    std::vector<llama_token> toks((size_t) n);
    if (llama_tokenize(vocab, prompt.data(), (int32_t) prompt.size(), toks.data(), n, true, true) < 0) {
        return js(env, "ERR:Could not read the prompt.");
    }

    const int nctx = (int) llama_n_ctx(g.ctx);
    if (n + 8 > nctx) return js(env, "ERR:CONTEXT_FULL");
    const int budget = std::min((int) maxTokens, nctx - n - 1);

    // Reuse as much of the processed prompt as possible. If part of the old state has to be dropped and the model
    // cannot do that (hybrid/recurrent models), restore the checkpoint from the previous prompt when it still matches,
    // and only otherwise fall back to a full reset.
    const bool recurrent = llama_model_is_recurrent(g.model) || llama_model_is_hybrid(g.model);
    size_t common = 0;
    while (common < g.cached.size() && common < toks.size() && g.cached[common] == toks[common]) ++common;
    if (common >= toks.size()) common = toks.size() - 1;  // always decode at least one token to get fresh logits
    size_t start = 0;
    bool fromCk = false;
    if (common > 0) {
        if (common == g.cached.size()) {
            start = common;
        } else if (llama_memory_seq_rm(llama_get_memory(g.ctx), 0, (llama_pos) common, -1)) {
            g.cached.resize(common);
            start = common;
        } else if (recurrent && !g.ck.empty() && !g.ck_toks.empty() && g.ck_toks.size() <= common &&
                   std::equal(g.ck_toks.begin(), g.ck_toks.end(), toks.begin())) {
            reset_cache();
            if (llama_state_seq_set_data(g.ctx, g.ck.data(), g.ck.size(), 0) > 0) {
                g.cached = g.ck_toks;
                start = g.ck_toks.size();
                fromCk = true;
            } else {
                reset_cache();
            }
        }
    }
    if (start == 0) reset_cache();

    // Process everything except the last prompt token, snapshot the state there (hybrid models), then the last token.
    const size_t last = toks.size() - 1;
    for (size_t i = start; i < last;) {
        const size_t c = std::min<size_t>(512, last - i);
        llama_batch b = llama_batch_get_one(toks.data() + i, (int32_t) c);
        const int rc = llama_decode(g.ctx, b);
        if (rc != 0) {
            reset_cache();
            return js(env, g_cancel ? "OK" : "ERR:Decoding failed (" + std::to_string(rc) + ").");
        }
        i += c;
        g.cached.assign(toks.begin(), toks.begin() + (long) i);
    }
    if (recurrent && last > 0 && !(fromCk && start == last)) {
        const size_t sz = llama_state_seq_get_size(g.ctx, 0);
        if (sz > 0 && sz <= ((size_t) 700 << 20)) {
            g.ck.resize(sz);
            if (llama_state_seq_get_data(g.ctx, g.ck.data(), sz, 0) == sz) {
                g.ck_toks.assign(toks.begin(), toks.begin() + (long) last);
            } else {
                g.ck.clear(); g.ck_toks.clear();
            }
        } else {
            g.ck.clear(); g.ck_toks.clear();
        }
    }
    {
        llama_batch b = llama_batch_get_one(toks.data() + last, 1);
        const int rc = llama_decode(g.ctx, b);
        if (rc != 0) {
            reset_cache();
            return js(env, g_cancel ? "OK" : "ERR:Decoding failed (" + std::to_string(rc) + ").");
        }
        g.cached.assign(toks.begin(), toks.end());
    }

    llama_sampler *sm = llama_sampler_chain_init(llama_sampler_chain_default_params());
    if (temp <= 0.0f) {
        llama_sampler_chain_add(sm, llama_sampler_init_greedy());
    } else {
        llama_sampler_chain_add(sm, llama_sampler_init_top_k(40));
        llama_sampler_chain_add(sm, llama_sampler_init_top_p(topP, 1));
        llama_sampler_chain_add(sm, llama_sampler_init_min_p(minP, 1));
        llama_sampler_chain_add(sm, llama_sampler_init_temp(temp));
        llama_sampler_chain_add(sm, llama_sampler_init_dist(LLAMA_DEFAULT_SEED));
    }

    const jmethodID mid = env->GetMethodID(env->GetObjectClass(cb), "onToken", "([B)Z");
    std::string pending, result = "OK";

    for (int i = 0; i < budget && !g_cancel; ++i) {
        llama_token t = llama_sampler_sample(sm, g.ctx, -1);
        if (llama_vocab_is_eog(vocab, t)) break;

        char buf[256];
        const int len = llama_token_to_piece(vocab, t, buf, sizeof(buf), 0, false);
        if (len > 0) pending.append(buf, (size_t) len);

        const size_t ok = utf8_complete_len(pending);
        if (ok > 0) {
            jbyteArray arr = env->NewByteArray((jsize) ok);
            env->SetByteArrayRegion(arr, 0, (jsize) ok, (const jbyte *) pending.data());
            const jboolean go = env->CallBooleanMethod(cb, mid, arr);
            env->DeleteLocalRef(arr);
            pending.erase(0, ok);
            if (env->ExceptionCheck()) { env->ExceptionClear(); break; }
            if (!go) break;
        }

        g.cached.push_back(t);
        llama_batch b = llama_batch_get_one(&t, 1);
        if (llama_decode(g.ctx, b) != 0) {
            reset_cache();
            if (!g_cancel) result = "ERR:Decoding failed.";
            break;
        }
    }
    llama_sampler_free(sm);
    return js(env, result);
}

JNIEXPORT void JNICALL Java_com_arshx_assistant_engine_LlamaEngine_nativeSetThreads(JNIEnv *, jobject, jint n) {
    std::lock_guard<std::mutex> lk(g_mu);
    if (g.ctx && n > 0) llama_set_n_threads(g.ctx, (int32_t) n, (int32_t) n);
}

JNIEXPORT jint JNICALL Java_com_arshx_assistant_engine_LlamaEngine_nativeCacheSize(JNIEnv *, jobject) {
    std::lock_guard<std::mutex> lk(g_mu);
    return (jint) g.cached.size();
}

JNIEXPORT jboolean JNICALL Java_com_arshx_assistant_engine_LlamaEngine_nativeSaveState(JNIEnv *env, jobject, jstring jpath) {
    std::lock_guard<std::mutex> lk(g_mu);
    if (!g.ctx || g.cached.empty()) return JNI_FALSE;
    const char *c = env->GetStringUTFChars(jpath, nullptr);
    const std::string path(c);
    env->ReleaseStringUTFChars(jpath, c);
    return llama_state_save_file(g.ctx, path.c_str(), g.cached.data(), g.cached.size()) ? JNI_TRUE : JNI_FALSE;
}

/** Returns the number of tokens restored, or -1 if the file does not match this model and context. */
JNIEXPORT jint JNICALL Java_com_arshx_assistant_engine_LlamaEngine_nativeLoadState(JNIEnv *env, jobject, jstring jpath) {
    std::lock_guard<std::mutex> lk(g_mu);
    if (!g.ctx) return -1;
    const char *c = env->GetStringUTFChars(jpath, nullptr);
    const std::string path(c);
    env->ReleaseStringUTFChars(jpath, c);
    std::vector<llama_token> t((size_t) llama_n_ctx(g.ctx));
    size_t n = 0;
    if (!llama_state_load_file(g.ctx, path.c_str(), t.data(), t.size(), &n) || n == 0) { reset_cache(); return -1; }
    t.resize(n);
    g.cached = t;
    return (jint) n;
}

JNIEXPORT void JNICALL Java_com_arshx_assistant_engine_LlamaEngine_nativeCancel(JNIEnv *, jobject) { g_cancel = true; }

JNIEXPORT void JNICALL Java_com_arshx_assistant_engine_LlamaEngine_nativeResetCache(JNIEnv *, jobject) {
    std::lock_guard<std::mutex> lk(g_mu);
    reset_cache();
}

JNIEXPORT void JNICALL Java_com_arshx_assistant_engine_LlamaEngine_nativeUnload(JNIEnv *, jobject) {
    std::lock_guard<std::mutex> lk(g_mu);
    free_all();
}

}  // extern "C"
