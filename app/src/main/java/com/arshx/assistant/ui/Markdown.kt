package com.arshx.assistant.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private sealed interface Block {
    data class Code(val text: String) : Block
    data class Line(val text: String) : Block
}

private fun parse(src: String): List<Block> {
    val out = ArrayList<Block>()
    var code: StringBuilder? = null
    for (line in src.split("\n")) {
        if (line.trimStart().startsWith("```")) {
            val open = code
            if (open == null) code = StringBuilder() else { out.add(Block.Code(open.toString().trimEnd('\n'))); code = null }
        } else if (code != null) {
            code.append(line).append('\n')
        } else out.add(Block.Line(line))
    }
    code?.let { out.add(Block.Code(it.toString().trimEnd('\n'))) }  // still streaming: unfinished fence
    return out
}

private fun inline(s: String, codeBg: Color): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < s.length) {
        if (s.startsWith("**", i)) {
            val e = s.indexOf("**", i + 2)
            if (e > 0) { withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(s.substring(i + 2, e)) }; i = e + 2; continue }
        } else if (s[i] == '`') {
            val e = s.indexOf('`', i + 1)
            if (e > 0) {
                withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = codeBg)) { append(s.substring(i + 1, e)) }
                i = e + 1; continue
            }
        }
        append(s[i]); i++
    }
}

private val KEYWORDS = setOf(
    "fun", "val", "var", "class", "object", "interface", "if", "else", "when", "for", "while", "do", "return", "import", "package", "def", "in", "is", "as", "null", "None",
    "true", "false", "True", "False", "new", "this", "self", "const", "let", "function", "async", "await", "try", "catch", "except", "finally", "throw", "raise", "public",
    "private", "protected", "static", "void", "int", "long", "double", "float", "boolean", "string", "String", "Int", "Long", "Boolean", "from", "with", "lambda", "elif",
    "switch", "case", "break", "continue", "enum", "struct", "extends", "implements", "override", "suspend", "data", "sealed", "SELECT", "FROM", "WHERE", "INSERT", "UPDATE", "DELETE",
)

/** Light colouring for code: keywords, strings, numbers and comments. Works for most languages without knowing which one it is. */
private fun highlight(src: String, kw: Color, str: Color, num: Color, com: Color): AnnotatedString = buildAnnotatedString {
    val lines = src.split("\n")
    for ((li, line) in lines.withIndex()) {
        var i = 0
        val trimmed = line.trimStart()
        if (trimmed.startsWith("//") || (trimmed.startsWith("# ") ) || trimmed.startsWith("#!")) {
            withStyle(SpanStyle(color = com, fontStyle = FontStyle.Italic)) { append(line) }
        } else while (i < line.length) {
            val c = line[i]
            when {
                c == '"' || c == '\'' -> {
                    var e = i + 1
                    while (e < line.length && line[e] != c) { if (line[e] == '\\') e++; e++ }
                    e = minOf(e + 1, line.length)
                    withStyle(SpanStyle(color = str)) { append(line.substring(i, e)) }; i = e
                }
                c == '/' && line.startsWith("//", i) -> { withStyle(SpanStyle(color = com, fontStyle = FontStyle.Italic)) { append(line.substring(i)) }; i = line.length }
                c.isDigit() && (i == 0 || !(line[i - 1].isLetterOrDigit() || line[i - 1] == '_')) -> {
                    var e = i
                    while (e < line.length && (line[e].isLetterOrDigit() || line[e] == '.')) e++
                    withStyle(SpanStyle(color = num)) { append(line.substring(i, e)) }; i = e
                }
                c.isLetter() || c == '_' -> {
                    var e = i
                    while (e < line.length && (line[e].isLetterOrDigit() || line[e] == '_')) e++
                    val w = line.substring(i, e)
                    if (w in KEYWORDS) withStyle(SpanStyle(color = kw, fontWeight = FontWeight.Bold)) { append(w) } else append(w)
                    i = e
                }
                else -> { append(c); i++ }
            }
        }
        if (li < lines.lastIndex) append('\n')
    }
}

@Composable
fun MarkdownText(text: String, onCopyCode: (String) -> Unit) {
    val codeBg = Ax.GlassDeep
    val dark = LocalPal.current.dark
    val kw = Ax.Accent
    val str = if (dark) Color(0xFFE6B673) else Color(0xFF9A5B00)
    val num = if (dark) Color(0xFF8FD3FF) else Color(0xFF0B5CAD)
    val com = Ax.Muted
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (b in parse(text)) when (b) {
            is Block.Code -> Column(Modifier.fillMaxWidth().background(codeBg, RoundedCornerShape(14.dp)).padding(14.dp)) {
                val colored = remember(b.text, dark, kw) { highlight(b.text, kw, str, num, com) }
                Text(colored, fontFamily = FontFamily.Monospace, fontSize = 12.5.sp, lineHeight = 19.sp, color = Ax.Text,
                    modifier = Modifier.horizontalScroll(rememberScrollState()))
                Text("Copy code", color = Ax.Accent, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.heightIn(min = 48.dp).clickable(role = Role.Button) { onCopyCode(b.text) }.padding(top = 12.dp))
            }
            is Block.Line -> {
                val l = b.text
                when {
                    l.isBlank() -> Spacer(Modifier.height(4.dp))
                    l.startsWith("- ") || l.startsWith("* ") -> Text(inline("•  " + l.drop(2), codeBg), color = Ax.Text, lineHeight = 22.sp)
                    l.startsWith("#") -> Text(inline(l.trimStart('#', ' '), codeBg), color = Ax.Text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    else -> Text(inline(l, codeBg), color = Ax.Text, lineHeight = 22.sp)
                }
            }
        }
    }
}
