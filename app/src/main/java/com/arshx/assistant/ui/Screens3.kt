package com.arshx.assistant.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshx.assistant.AppViewModel
import com.arshx.assistant.data.ConversationEntity
import com.arshx.assistant.engine.ModelState
import com.arshx.assistant.engine.Slash
import com.arshx.assistant.voice.VoiceState
import java.util.Locale

// ---------------------------------------------------------------- vault lock

@Composable
fun LockScreen(l: Launchers) {
    LaunchedEffect(Unit) { l.authenticate() }
    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(32.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ArshLogo(150.dp)
        Spacer(Modifier.height(24.dp))
        Text("ArshX is locked", style = HeadStyle, fontSize = 32.sp)
        Text("Unlock with your fingerprint or screen lock.", color = Ax.Muted, textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        MetalButton("Unlock", l.authenticate)
    }
}

@Composable
fun VaultScreen(vm: AppViewModel, l: Launchers, onBack: () -> Unit) {
    val st = vm.settings.collectAsStateWithLifecycle().value
    Page("Vault & privacy", onBack) {
        Text("Lock ArshX", style = HeadStyle, fontSize = 28.sp)
        SwitchRow(
            "Lock with fingerprint or screen lock",
            "ArshX asks you to unlock when you open it, or when you come back after 30 seconds away. It also hides its screen in the recent apps list and blocks screenshots.",
            st.vaultLock,
        ) { on ->
            if (on && !l.canLock()) { vm.notice.value = "Set a screen lock or fingerprint in Android settings first." } else { vm.setVaultLock(on) }
        }
        SwitchRow(
            "Strict Offline Mode",
            "ArshX makes no network requests: model downloads are off, and voice input uses only the phone's on-device recognizer (it stays off if the phone has none). Chatting is not affected. ArshX cannot control Android or other apps.",
            st.strictOffline, vm::setStrictOffline,
        )
        SwitchRow(
            "Block screenshots and hide in recent apps",
            "Screenshots and screen recording show a black screen, and the recent apps list shows no preview of ArshX. Works without the fingerprint lock.",
            st.blockCapture, vm::setBlockCapture,
        )
        Column(Modifier.fillMaxWidth().glass().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("GOOD TO KNOW", style = LabelStyle)
            Text(
                "The lock uses Android's own fingerprint and screen-lock check. ArshX never sees your fingerprint. If you forget your phone's screen lock you will not be able to open ArshX. " +
                    "Backups can be protected with a passphrase in Storage & backup. Your chats, memories and files are stored in an encrypted database. Its key is locked inside the Android Keystore of this phone. Settings and the optional resume files (off by default) are not encrypted, and exports are plain files you create. The lock is an app lock; it does not protect a rooted or compromised phone.",
                color = Ax.Muted, fontSize = 13.sp, lineHeight = 20.sp,
            )
        }
    }
}

@Composable
fun PassDialog(title: String, text: String, action: String, onDismiss: () -> Unit, allowEmpty: Boolean = false, onOk: (String) -> Unit) {
    var p by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = Ax.Surface, titleContentColor = Ax.Text, textContentColor = Ax.Muted,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(text)
                Box(Modifier.fillMaxWidth().glass(RoundedCornerShape(16.dp)).padding(14.dp)) {
                    BasicTextField(p, { p = it }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
                        textStyle = TextStyle(color = Ax.Text, fontSize = 16.sp), cursorBrush = SolidColor(Ax.Text), modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = { TextButton({ if (allowEmpty || p.isNotEmpty()) { onOk(p); onDismiss() } }) { Text(action, color = Ax.Accent) } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel", color = Ax.Text) } },
    )
}

// ---------------------------------------------------------------- chat options: pin, folder, tags

@Composable
fun ConvMenu(c: ConversationEntity, onSave: (Boolean, String, String) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    var pinned by remember(c.id) { mutableStateOf(c.pinned) }
    var folder by remember(c.id) { mutableStateOf(c.folder) }
    var tags by remember(c.id) { mutableStateOf(c.tags) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = Ax.Surface, titleContentColor = Ax.Text, textContentColor = Ax.Muted,
        title = { Text(c.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassChip(if (pinned) "Pinned. Tap to unpin" else "Pin to the top", { pinned = !pinned }, selected = pinned)
                Text("FOLDER", style = LabelStyle)
                Field(folder, { if (it.length <= 30) folder = it }, "For example: Work")
                Text("TAGS", style = LabelStyle)
                Field(tags, { if (it.length <= 60) tags = it }, "Comma separated: ideas, trip")
                GlassChip("Delete this chat", onDelete)
            }
        },
        confirmButton = { TextButton({ onSave(pinned, folder, tags) }) { Text("Save", color = Ax.Accent) } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel", color = Ax.Text) } },
    )
}

// ---------------------------------------------------------------- chat with your files

@Composable
fun FilesScreen(vm: AppViewModel, l: Launchers, onBack: () -> Unit, onChat: () -> Unit = {}) {
    val docs = vm.documents.collectAsStateWithLifecycle().value
    val st = vm.settings.collectAsStateWithLifecycle().value
    Page("My files", onBack) {
        Text("Ask about your own files", style = HeadStyle, fontSize = 28.sp)
        Text(
            "Add text files, Markdown, CSV, JSON, HTML or simple PDFs. ArshX cuts them into passages on this phone and, when you ask a question, gives the best matches to the model. Answers list which passages were used.",
            color = Ax.Muted, fontSize = 13.sp,
        )
        SwitchRow("Use my files in answers", "Searches your files for each normal chat question.", st.useFiles, vm::setUseFiles)
        MetalButton("Add a file", l.pickFile, Modifier.fillMaxWidth())
        val work = vm.docWork.collectAsStateWithLifecycle().value
        if (work != null) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(work, color = Ax.Muted, modifier = Modifier.weight(1f))
            GlassChip("Stop", { vm.stopDocWork() })
        }
        if (docs.isEmpty()) Text("No files yet.", color = Ax.Muted)
        for (d in docs) {
            Row(Modifier.fillMaxWidth().glass(RoundedCornerShape(18.dp)).padding(start = 18.dp, top = 6.dp, bottom = 6.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                    Text(d.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                    Text("%,d characters".format(d.chars), color = Ax.Muted, fontSize = 12.sp)
                }
                Box(Modifier.size(48.dp).clickable(role = Role.Button) { vm.deleteDocument(d.id) }.semantics { contentDescription = "Remove file" }, contentAlignment = Alignment.Center) {
                    Text("✕", color = Ax.Muted)
                }
            }
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassChip("Ask", { vm.askAboutDocument(d); onChat() })
                GlassChip("Summary", { vm.summarizeDocument(d, false) })
                GlassChip("Key points", { vm.summarizeDocument(d, true) })
            }
        }
        Text("Scanned PDFs and PDFs with special fonts cannot be read. Your files stay on this phone.", color = Ax.Muted, fontSize = 12.sp)
    }
}

// ---------------------------------------------------------------- prompt library and custom personalities

@Composable
fun LibraryScreen(vm: AppViewModel, onBack: () -> Unit) {
    val prompts = vm.prompts.collectAsStateWithLifecycle().value
    var kind by remember { mutableStateOf(0) }
    var name by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    Page("Prompts & personalities", onBack) {
        Text("SLASH COMMANDS", style = LabelStyle)
        Column(Modifier.fillMaxWidth().glass().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for ((n, t) in Slash.builtIn) Text("/$n  " + t.removeSuffix(":"), color = Ax.Muted, fontSize = 13.sp)
            Text("/remember  saves a note to memory", color = Ax.Muted, fontSize = 13.sp)
            Text("Type a command, a space, then your text.", fontSize = 13.sp)
        }
        Text("YOUR SAVED ITEMS", style = LabelStyle)
        if (prompts.isEmpty()) Text("Nothing saved yet.", color = Ax.Muted)
        for (p in prompts) {
            Row(Modifier.fillMaxWidth().glass(RoundedCornerShape(18.dp)).padding(start = 18.dp, top = 6.dp, bottom = 6.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                    Text((if (p.kind == 0) "/" else "") + p.name + if (p.kind == 1) "  (personality)" else "", fontWeight = FontWeight.Bold)
                    Text(p.text, color = Ax.Muted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Box(Modifier.size(48.dp).clickable(role = Role.Button) { vm.deletePrompt(p.id) }.semantics { contentDescription = "Delete" }, contentAlignment = Alignment.Center) {
                    Text("✕", color = Ax.Muted)
                }
            }
        }
        Text("ADD NEW", style = LabelStyle)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassChip("Prompt", { kind = 0 }, selected = kind == 0)
            GlassChip("Personality", { kind = 1 }, selected = kind == 1)
        }
        Field(name, { name = it }, if (kind == 0) "Command name, for example: email" else "Personality name, for example: Coach")
        Field(body, { body = it }, if (kind == 0) "What to ask. Use {input} where your text goes." else "How this personality should behave.", 100)
        MetalButton("Save", { vm.addPrompt(kind, name, body); name = ""; body = "" }, Modifier.fillMaxWidth(), enabled = name.isNotBlank() && body.isNotBlank())
    }
}
