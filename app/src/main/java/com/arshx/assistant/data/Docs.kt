package com.arshx.assistant.data

import android.content.Context
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.util.zip.Inflater

class Hit(val docName: String, val part: Int, val text: String)

/** Reads the user's own files, cuts them into passages, and finds the passages that match a question. Fully offline. */
object Docs {
    private const val MAX_BYTES = 15_000_000
    private val STOP = setOf("the", "and", "for", "are", "but", "not", "you", "all", "can", "had", "her", "was", "one", "our", "out", "has", "have",
        "with", "this", "that", "from", "they", "what", "when", "where", "which", "would", "there", "their", "about", "into", "than", "then", "them",
        "your", "how", "why", "who", "does", "did", "will", "just", "tell", "give", "show")

    /** Plain text for the file, or null if it could not be read (too big, scanned PDF, unknown encoding). */
    fun extract(ctx: Context, uri: Uri, name: String): String? {
        val buf = ByteArrayOutputStream()
        ctx.contentResolver.openInputStream(uri)?.use { s ->
            val tmp = ByteArray(64 * 1024)
            while (true) {
                val n = s.read(tmp)
                if (n < 0) break
                buf.write(tmp, 0, n)
                if (buf.size() > MAX_BYTES) return null
            }
        } ?: return null
        val bytes = buf.toByteArray()
        val ext = name.substringAfterLast('.', "").lowercase()
        val text = when {
            ext == "pdf" || (bytes.size > 4 && String(bytes, 0, 4, Charsets.ISO_8859_1) == "%PDF") -> pdfText(bytes)
            ext == "html" || ext == "htm" -> String(bytes, Charsets.UTF_8).replace(Regex("(?is)<(script|style).*?</\\1>"), " ").replace(Regex("<[^>]+>"), " ")
            else -> String(bytes, Charsets.UTF_8)
        }
        val letters = text.count { it.isLetter() }
        return if (letters < 20) null else text.take(1_200_000)
    }

    // ---- a small PDF text reader: works for ordinary text PDFs; scanned PDFs and special font encodings are not supported
    private fun inflate(raw: ByteArray): ByteArray? = try {
        val inf = Inflater()
        inf.setInput(raw)
        val out = ByteArrayOutputStream()
        val b = ByteArray(32 * 1024)
        while (!inf.finished() && out.size() < 20_000_000) {
            val n = inf.inflate(b)
            if (n == 0 && (inf.needsInput() || inf.needsDictionary())) break
            out.write(b, 0, n)
        }
        inf.end()
        out.toByteArray()
    } catch (_: Exception) { null }

    private fun pdfText(b: ByteArray): String {
        val s = String(b, Charsets.ISO_8859_1)  // one byte = one char, so indexes match the byte array
        val out = StringBuilder()
        var i = 0
        while (true) {
            val a = s.indexOf("stream", i)
            if (a < 0) break
            var st = a + 6
            if (s.startsWith("\r\n", st)) st += 2 else if (st < s.length && (s[st] == '\n' || s[st] == '\r')) st += 1
            val e = s.indexOf("endstream", st)
            if (e < 0) break
            val objStart = s.lastIndexOf("obj", a)
            val dict = if (objStart >= 0) s.substring(objStart, a) else ""
            val raw = b.copyOfRange(st, e)
            val data = if (dict.contains("FlateDecode")) inflate(raw) else raw
            if (data != null) textOps(String(data, Charsets.ISO_8859_1), out)
            i = e + 9
        }
        return out.toString()
    }

    private fun textOps(t: String, out: StringBuilder) {
        var inText = false
        var j = 0
        while (j < t.length) {
            val c = t[j]
            if (c == 'B' && t.startsWith("BT", j)) { inText = true; j += 2; continue }
            if (c == 'E' && t.startsWith("ET", j)) { inText = false; out.append('\n'); j += 2; continue }
            if (inText && c == '(') {
                var depth = 1
                j++
                while (j < t.length && depth > 0) {
                    val d = t[j]
                    when {
                        d == '\\' && j + 1 < t.length -> {
                            val n = t[j + 1]
                            when {
                                n == 'n' || n == 'r' -> out.append(' ')
                                n == 't' -> out.append(' ')
                                n in '0'..'7' -> {
                                    var k = j + 1; var v = 0; var cnt = 0
                                    while (k < t.length && cnt < 3 && t[k] in '0'..'7') { v = v * 8 + (t[k] - '0'); k++; cnt++ }
                                    if (v in 32..255) out.append(v.toChar())
                                    j = k - 2
                                }
                                else -> out.append(n)
                            }
                            j += 2
                        }
                        d == '(' -> { depth++; out.append(d); j++ }
                        d == ')' -> { depth--; if (depth > 0) out.append(d); j++ }
                        else -> { out.append(d); j++ }
                    }
                }
                continue
            }
            if (inText && c == 'T' && j + 1 < t.length && (t[j + 1] == 'd' || t[j + 1] == 'D' || t[j + 1] == '*')) { out.append('\n'); j += 2; continue }
            if (inText && c == '-' && j + 1 < t.length && t[j + 1].isDigit()) {
                var k = j + 1
                while (k < t.length && (t[k].isDigit() || t[k] == '.')) k++
                if ((t.substring(j + 1, k).toDoubleOrNull() ?: 0.0) > 200) out.append(' ')
                j = k
                continue
            }
            j++
        }
    }

    fun chunk(text: String, size: Int = 800): List<String> {
        val clean = text.replace(Regex("[ \t]+"), " ").replace(Regex("\n{3,}"), "\n\n").trim()
        val out = ArrayList<String>()
        var i = 0
        while (i < clean.length) {
            var end = minOf(i + size, clean.length)
            if (end < clean.length) {
                val cut = clean.lastIndexOfAny(charArrayOf('\n', '.', '!', '?'), end - 1)
                if (cut > i + size / 2) end = cut + 1
            }
            out.add(clean.substring(i, end).trim())
            i = if (end >= clean.length) end else maxOf(end - 80, i + 1)
        }
        return out.filter { it.length > 20 }
    }

    suspend fun search(dao: ChatDao, query: String, k: Int = 3, docId: Long? = null, minScore: Double = 2.0): List<Hit> {
        val words = Regex("[\\p{L}\\p{N}]{3,}").findAll(query.lowercase()).map { it.value }.filter { it !in STOP }.distinct().take(8).toList()
        if (words.isEmpty()) return emptyList()
        val seen = HashMap<Long, ChunkEntity>()
        for (w in words) for (c in (if (docId == null) dao.chunksContaining(w) else dao.chunksContainingIn(docId, w))) seen[c.id] = c
        val scored = seen.values.map { c ->
            val t = c.text.lowercase()
            c to words.sumOf { w -> minOf(Regex(Regex.escape(w)).findAll(t).count(), 3) * (1.0 + w.length / 8.0) }
        }.filter { it.second >= minScore }.sortedByDescending { it.second }.take(k)
        return scored.map { (c, _) -> Hit(dao.documentName(c.docId) ?: "file", c.idx + 1, c.text) }
    }
}
