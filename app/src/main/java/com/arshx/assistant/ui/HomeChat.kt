package com.arshx.assistant.ui

import androidx.compose.foundation.combinedClickable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.getValue
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import android.text.format.DateUtils
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import com.arshx.assistant.engine.DownloadCatalog
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshx.assistant.AppViewModel
import com.arshx.assistant.data.ConversationEntity
import com.arshx.assistant.data.Settings
import com.arshx.assistant.engine.ModelState
import com.arshx.assistant.engine.Personas
import com.arshx.assistant.engine.splitThink
import java.util.Calendar

// ---------------------------------------------------------------- shared small pieces

@Composable
private fun IconTap(kind: String, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color = Ax.Text, enabled: Boolean = true) {
    Box(
        modifier.size(48.dp).alpha(if (enabled) 1f else 0.4f).clickable(enabled = enabled, role = Role.Button, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { LineIcon(kind, tint) }
}

@Composable
private fun Composer(
    value: String, onValue: (String) -> Unit, hint: String, canSend: Boolean, generating: Boolean, showMic: Boolean,
    onSend: () -> Unit, onStop: () -> Unit, onVoice: () -> Unit, modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().glass(RoundedCornerShape(28.dp)).heightIn(min = 56.dp).padding(start = 20.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f).padding(vertical = 10.dp)) {
            if (value.isEmpty()) Text(hint, color = Ax.Muted, fontSize = 16.sp)
            BasicTextField(
                value, onValue, maxLines = 5, textStyle = TextStyle(color = Ax.Text, fontSize = 16.sp), cursorBrush = SolidColor(Ax.Text),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (showMic && !generating && !canSend) {
            Box(Modifier.size(48.dp).clickable(role = Role.Button, onClick = onVoice).semantics { contentDescription = "Talk instead of typing" }, contentAlignment = Alignment.Center) { MicIcon(Ax.Text) }
        }
        if (generating) {
            Box(Modifier.size(48.dp).background(Ax.Signal, CircleShape).clickable(role = Role.Button, onClick = onStop).semantics { contentDescription = "Stop generating" }, contentAlignment = Alignment.Center) {
                LineIcon("stop", Ax.OnSignal)
            }
        } else {
            Box(
                Modifier.size(48.dp).alpha(if (canSend) 1f else 0.4f).background(Ax.Signal, CircleShape)
                    .clickable(enabled = canSend, role = Role.Button, onClick = onSend).semantics { contentDescription = "Send" },
                contentAlignment = Alignment.Center,
            ) { LineIcon("send", Ax.OnSignal) }
        }
    }
}

@Composable
private fun ToolTile(label: String, icon: @Composable () -> Unit, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.heightIn(min = 76.dp).glass().clickable(role = Role.Button, onClick = onClick).padding(vertical = 14.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        icon()
        Text(label, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, maxLines = 1, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
fun HomeScreen(vm: AppViewModel, onChat: (Long?) -> Unit, onModel: () -> Unit, onSettings: () -> Unit, onVoice: () -> Unit, onTool: (Screen) -> Unit, onMenu: () -> Unit) {
    val convs = vm.conversations.collectAsStateWithLifecycle().value
    val ms = vm.modelState.collectAsStateWithLifecycle().value
    val st = vm.settings.collectAsStateWithLifecycle().value
    val q = vm.query.collectAsStateWithLifecycle().value
    val speed = vm.lastSpeed.collectAsStateWithLifecycle().value
    var delete by remember { mutableStateOf<ConversationEntity?>(null) }
    var menu by remember { mutableStateOf<ConversationEntity?>(null) }
    val folders = vm.folders.collectAsStateWithLifecycle().value
    val folderNow = vm.folderFilter.collectAsStateWithLifecycle().value
    val clip = LocalClipboardManager.current
    var draft by rememberSaveable { mutableStateOf("") }
    val ask = {
        val t = draft.trim()
        if (t.isNotEmpty()) { onChat(null); vm.send(t); draft = "" }
    }
    val rawName = (if (ms is ModelState.Ready) ms.name else st.modelName)
    val modelName = rawName?.removeSuffix(".gguf")

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).glass(CircleShape).clickable(role = Role.Button, onClick = onMenu).semantics { contentDescription = "Open menu" }, contentAlignment = Alignment.Center) { LineIcon("menu", Ax.Text) }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { ArshLogo(46.dp, round = true) }
            Box(Modifier.size(48.dp).glass(CircleShape).clickable(role = Role.Button, onClick = onSettings).semantics { contentDescription = "Open settings" }, contentAlignment = Alignment.Center) { LineIcon("gear", Ax.Text) }
        }
        val crash = vm.crashLog.collectAsStateWithLifecycle().value
        val dbProblem = vm.dbProblem.collectAsStateWithLifecycle().value
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (crash != null) item {
                val hctx = LocalContext.current
                Column(Modifier.fillMaxWidth().glass().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("ArshX closed unexpectedly last time", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("A short error note was saved on this phone. It has no chats in it. If you want, send it to the developer so it can be fixed. Nothing is sent unless you press send in your email app.", color = Ax.Muted, lineHeight = 21.sp)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassChip("Email it", { if (!hctx.sendMail(com.arshx.assistant.core.Actions.BUG_REPORT_EMAIL, "ArshX crash note", crash)) vm.notice.value = "No email app was found." })
                        GlassChip("Copy", { clip.setText(AnnotatedString(crash)) })
                        GlassChip("Dismiss", { vm.dismissCrash() })
                    }
                }
            }
            if (dbProblem != null) item {
                Column(Modifier.fillMaxWidth().glass().border(1.dp, Ax.Accent, RoundedCornerShape(20.dp)).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Your chat database cannot be opened", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(dbProblem, color = Ax.Muted, lineHeight = 22.sp)
                    GlassChip("Keep the old file aside and start fresh", { vm.startFreshDatabase() })
                }
            }
            // ---- model card: always says which model, and whether it can answer right now
            item {
                Column(
                    Modifier.fillMaxWidth().glass().clickable(role = Role.Button, onClick = onModel).padding(18.dp)
                        .semantics { contentDescription = "Model ${modelName ?: "none"}. Open model screen" },
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).background(when (ms) { is ModelState.Ready -> Color(0xFF2FBF4A); is ModelState.Error -> Color(0xFFE5484D); else -> Ax.Muted }, CircleShape))
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(modelName ?: "No model yet", fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                when (ms) {
                                    is ModelState.Ready -> "Ready" + (if (speed != null) " · %.1f tokens/s".format(speed) else "") + " · context ${ms.ctx}"
                                    is ModelState.Loading -> "Loading… ${(ms.progress * 100).toInt()}%"
                                    is ModelState.Error -> ms.message
                                    ModelState.Unloaded -> if (st.modelUri != null) "Saved on this phone, not loaded yet" else "Download or choose one to start chatting. It runs fully on this phone."
                                },
                                color = Ax.Muted, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                        LineIcon("chevron", Ax.Muted, 20.dp)
                    }
                    if (ms is ModelState.Loading) Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Ax.Glass)) {
                        Box(Modifier.fillMaxWidth(ms.progress.coerceIn(0.02f, 1f)).fillMaxHeight().background(Ax.Signal))
                    }
                    if (ms is ModelState.Unloaded && st.modelUri != null) Row { GlassChip("Load model", { vm.loadModel() }, selected = true) }
                    if (st.modelUri == null) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassChip("Download ${DownloadCatalog.items[0].title}", { vm.downloadModel(DownloadCatalog.items[0]); onModel() }, selected = true)
                        GlassChip("Choose a file", onModel)
                    }
                }
            }
            // ---- four shortcuts, equal width, nothing cut off
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ToolTile("Voice", { LineIcon("mic", Ax.Accent, 24.dp) }, { if (st.voiceOn) onVoice() else vm.notice.value = "Voice is turned off in Settings, Voice & actions." }, Modifier.weight(1f))
                    ToolTile("Files", { LineIcon("doc", Ax.Accent, 24.dp) }, { onTool(Screen.Files) }, Modifier.weight(1f))
                    ToolTile("Prompts", { LineIcon("code", Ax.Accent, 24.dp) }, { onTool(Screen.Library) }, Modifier.weight(1f))
                    ToolTile("Briefing", { LineIcon("clock", Ax.Accent, 24.dp) }, { onChat(null); vm.send("brief me") }, Modifier.weight(1f))
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Recent", fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.weight(1f))
                    if (convs.isNotEmpty()) Text("${convs.size} ${if (convs.size == 1) "chat" else "chats"}", color = Ax.Muted, fontSize = 13.sp)
                }
            }
            item {
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).glass(RoundedCornerShape(24.dp)).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    LineIcon("search", Ax.Muted, 18.dp)
                    Box(Modifier.weight(1f).padding(start = 10.dp)) {
                        if (q.isEmpty()) Text("Search chats", color = Ax.Muted)
                        BasicTextField(q, { vm.query.value = it }, singleLine = true, textStyle = TextStyle(color = Ax.Text, fontSize = 16.sp), cursorBrush = SolidColor(Ax.Text), modifier = Modifier.fillMaxWidth())
                    }
                }
                if (folders.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassChip("All", { vm.folderFilter.value = "" }, selected = folderNow.isEmpty())
                        for (f in folders) GlassChip(f, { vm.folderFilter.value = f }, selected = folderNow == f)
                    }
                }
            }
            if (convs.isEmpty()) item {
                Column(Modifier.fillMaxWidth().padding(vertical = 28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(52.dp).background(Ax.Accent.copy(alpha = 0.12f), CircleShape), contentAlignment = Alignment.Center) { LineIcon("chat", Ax.Accent, 24.dp) }
                    Text(if (q.isBlank()) "No conversations yet" else "Nothing found", fontWeight = FontWeight.SemiBold)
                    if (q.isBlank()) Text("Type in the box below to start.", color = Ax.Muted, fontSize = 13.sp)
                }
            } else itemsIndexed(convs, key = { _, c -> c.id }) { _, c ->
                Column {
                    ConvRow(c, onOpen = { onChat(c.id) }, onMenu = { menu = c }, onDelete = { delete = c })
                    Rule()
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    LineIcon("lock", Ax.Accent, 16.dp)
                    Text("Chats stay on this phone · encrypted", color = Ax.Muted, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
        Composer(
            draft, { draft = it }, if (ms is ModelState.Ready) "Message ArshX" else "Load a model to start", draft.isNotBlank(), false, st.voiceOn,
            ask, {}, onVoice, Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 12.dp),
        )
    }
    menu?.let { c ->
        ConvMenu(c, onSave = { p, f, t -> vm.updateChat(c.id, p, f, t); menu = null }, onDelete = { delete = c; menu = null }, onDismiss = { menu = null })
    }
    delete?.let { c ->
        AlertDialog(
            onDismissRequest = { delete = null }, containerColor = Ax.Surface, titleContentColor = Ax.Text, textContentColor = Ax.Muted,
            title = { Text("Delete this chat?", style = HeadStyle, fontSize = 24.sp) }, text = { Text("\"${c.title}\" and all its messages will be removed from this phone.") },
            confirmButton = { TextButton({ vm.deleteChat(c.id); delete = null }) { Text("Delete", color = Ax.Accent, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton({ delete = null }) { Text("Cancel", color = Ax.Text) } },
        )
    }
}

private class MenuAction(val icon: String, val label: String, val danger: Boolean = false, val onClick: () -> Unit)

/** Long-press menu for a message: a small card that fades and scales in. Tap outside to close. */
@Composable
private fun MessageMenu(preview: String, actions: List<MenuAction>, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        var shown by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { shown = true }
        val a by animateFloatAsState(if (shown) 1f else 0f, tween(180), label = "menu")
        val none = remember { MutableInteractionSource() }
        Box(Modifier.fillMaxSize().clickable(interactionSource = none, indication = null, onClick = onDismiss), contentAlignment = Alignment.Center) {
            Column(
                Modifier.padding(horizontal = 28.dp).widthIn(max = 340.dp).fillMaxWidth()
                    .graphicsLayer { alpha = a; scaleX = 0.9f + 0.1f * a; scaleY = 0.9f + 0.1f * a; translationY = (1f - a) * 24f }
                    .clip(RoundedCornerShape(24.dp)).background(Ax.Surface).border(1.dp, Ax.Line, RoundedCornerShape(24.dp))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .padding(vertical = 8.dp),
            ) {
                Text(preview, color = Ax.Muted, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
                Rule()
                for (act in actions) Row(
                    Modifier.fillMaxWidth().heightIn(min = 54.dp).clickable(role = Role.Button) { onDismiss(); act.onClick() }.padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LineIcon(act.icon, if (act.danger) Color(0xFFE5484D) else Ax.Accent, 22.dp)
                    Text(act.label, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = if (act.danger) Color(0xFFE5484D) else Ax.Text, modifier = Modifier.padding(start = 16.dp))
                }
            }
        }
    }
}

/** One chat in the history list. Swipe left past the middle, or press and hold, to delete (always asks first). */
@Composable
private fun ConvRow(c: ConversationEntity, onOpen: () -> Unit, onMenu: () -> Unit, onDelete: () -> Unit) {
    var dx by remember { mutableFloatStateOf(0f) }
    Box(Modifier.fillMaxWidth()) {
        if (dx < -4f) Box(Modifier.matchParentSize().background(Color(0xFFC62828), RoundedCornerShape(16.dp)), contentAlignment = Alignment.CenterEnd) {
            Text("Delete", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(end = 20.dp))
        }
        Row(
            Modifier.fillMaxWidth().offset { IntOffset(dx.roundToInt(), 0) }.background(LocalPal.current.bg)
                .pointerInput(c.id) {
                    detectHorizontalDragGestures(
                        onDragEnd = { if (dx < -170f) onDelete(); dx = 0f },
                        onDragCancel = { dx = 0f },
                        onHorizontalDrag = { _, d -> dx = (dx + d).coerceIn(-340f, 0f) },
                    )
                }
                .combinedClickable(role = Role.Button, onClick = onOpen, onLongClick = onDelete).heightIn(min = 60.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(36.dp).background(Ax.Accent.copy(alpha = 0.12f), CircleShape), contentAlignment = Alignment.Center) { LineIcon("chat", Ax.Accent, 18.dp) }
            Column(Modifier.weight(1f).padding(start = 12.dp, top = 8.dp, bottom = 8.dp)) {
                Text((if (c.pinned) "★ " else "") + c.title, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val extra = listOf(c.folder, c.tags).filter { it.isNotBlank() }.joinToString(" · ")
                Text(
                    DateUtils.getRelativeTimeSpanString(c.updatedAt, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString() + if (extra.isNotEmpty()) " · $extra" else "",
                    color = Ax.Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp),
                )
            }
            IconTap("dots", "Chat options", onMenu, tint = Ax.Muted)
        }
    }
}

// ---------------------------------------------------------------- Chat

@Composable
fun ChatScreen(vm: AppViewModel, l: Launchers, onBack: () -> Unit, onModel: () -> Unit, onVoice: () -> Unit) {
    val msgs = vm.messages.collectAsStateWithLifecycle().value
    val streaming = vm.streaming.collectAsStateWithLifecycle().value
    val generating = vm.generating.collectAsStateWithLifecycle().value
    val ms = vm.modelState.collectAsStateWithLifecycle().value
    val speed = vm.lastSpeed.collectAsStateWithLifecycle().value
    val title = vm.title.collectAsStateWithLifecycle().value
    val st = vm.settings.collectAsStateWithLifecycle().value
    val voiceOn = st.voiceOn
    val vinfo = vm.variantInfo.collectAsStateWithLifecycle().value
    DisposableEffect(Unit) { onDispose { vm.saveResume() } }
    val clip = LocalClipboardManager.current
    var text by rememberSaveable { mutableStateOf("") }
    var showExport by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (text.isEmpty()) text = vm.loadDraft() }                    // a message you were typing comes back after a restart
    LaunchedEffect(text) { delay(500); vm.saveDraft(text) }                                 // saved a moment after you stop typing
    var memDraft by remember { mutableStateOf<String?>(null) }
    var actionId by remember { mutableStateOf<Long?>(null) }
    var selectText by remember { mutableStateOf<String?>(null) }
    val haptic = LocalHapticFeedback.current
    val buzz = LocalHaptics.current
    val ready = ms is ModelState.Ready
    val list = rememberLazyListState()
    val count = msgs.size + if (streaming != null) 1 else 0
    val scope = rememberCoroutineScope()
    val atEnd by remember { derivedStateOf { val li = list.layoutInfo; (li.visibleItemsInfo.lastOrNull()?.index ?: 0) >= li.totalItemsCount - 2 } }
    // follow new text only while you are at the bottom; if you scroll up to read, ArshX stays where you are
    LaunchedEffect(count, (streaming?.length ?: 0) / 30) { if (count > 0 && (atEnd || msgs.lastOrNull()?.role == "user")) list.scrollToItem(count - 1) }
    var reportTarget by remember { mutableStateOf<String?>(null) }
    val suggest = vm.memorySuggest.collectAsStateWithLifecycle().value
    val copy: (String) -> Unit = { clip.setText(AnnotatedString(it)) }
    val persona = Personas.byId(st.personality).name

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).glass(CircleShape).clickable(role = Role.Button, onClick = onBack).semantics { contentDescription = "Back" }, contentAlignment = Alignment.Center) { LineIcon("back", Ax.Text) }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(title?.title ?: "New chat", fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                    Box(Modifier.size(7.dp).background(if (ready) Color(0xFF2FBF4A) else Ax.Muted, CircleShape))
                    Text(
                        (if (ready) "On this phone" else "Model not loaded") + " · $persona" + if (speed != null) " · %.1f t/s".format(speed) else "",
                        color = Ax.Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 6.dp),
                    )
                }
            }
            if (voiceOn && !generating) Box(Modifier.size(48.dp).clickable(role = Role.Button, onClick = onVoice).semantics { contentDescription = "Talk instead of typing" }, contentAlignment = Alignment.Center) { MicIcon(Ax.Text) }
            if (count > 0 && !generating) IconTap("dots", "Export this chat", { showExport = true }, tint = Ax.Text)
        }
        val focusDoc = vm.focusDoc.collectAsStateWithLifecycle().value
        if (focusDoc != null) Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
            GlassChip("File: " + focusDoc.name.take(26) + "   ✕", { vm.clearDocFocus() })
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (count == 0) {
                Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Orb(120.dp)
                    Spacer(Modifier.height(16.dp))
                    Text("Ask me anything.", style = HeadStyle, fontSize = 30.sp)
                    Text(if (ready) "Everything stays on this phone." else "Import and load your model to begin.", color = Ax.Muted, modifier = Modifier.padding(top = 6.dp))
                }
            } else {
                val assistantNo = remember(msgs) { var n = 0; msgs.map { if (it.role == "assistant") ++n else 0 } }
                LazyColumn(state = list, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    itemsIndexed(msgs, key = { _, m -> m.id }) { i, m ->
                        val hold = Modifier.combinedClickable(onClick = {}, onLongClick = {
                            if (!generating) { if (buzz) haptic.performHapticFeedback(HapticFeedbackType.LongPress); actionId = m.id }
                        })
                        if (m.role == "user") UserSlab(m.content, hold)
                        else AssistantBlock(assistantNo[i], m.content, false, copy, hold)
                    }
                    if (streaming != null) item(key = "streaming") { AssistantBlock(0, streaming, true, copy) }
                }
                if (!atEnd) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp)) {
                    Row(
                        Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp)).background(Ax.Surface).border(1.dp, Ax.Line, RoundedCornerShape(24.dp))
                            .clickable(role = Role.Button) { scope.launch { list.animateScrollToItem(count - 1) } }.padding(horizontal = 18.dp)
                            .semantics { contentDescription = "Jump to the latest message" },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LineIcon("down", Ax.Text, 16.dp)
                        Text("Jump to latest", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        }
        if (!ready) Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp).glass().padding(start = 16.dp, top = 4.dp, bottom = 4.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (ms is ModelState.Loading) "Loading model…" else "Model not loaded", Modifier.weight(1f), color = Ax.Muted)
            GlassChip("Open Model", onModel)
        }
        val slash = vm.slashNames.collectAsStateWithLifecycle().value
        if (text.startsWith("/") && !text.contains(' ')) {
            val typed = text.drop(1).lowercase()
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (n in slash.filter { it.startsWith(typed) }.take(8)) GlassChip("/$n", { text = "/$n " })
            }
        }
        val pend = vm.pending.collectAsStateWithLifecycle().value
        if (pend != null) Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).glass().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Needs your OK", style = LabelStyle)
            Text(pend.summary + "?", style = HeadStyle, fontSize = 20.sp, lineHeight = 24.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp)).background(Ax.Signal)
                        .clickable(role = Role.Button) { vm.confirmAction() }, contentAlignment = Alignment.Center,
                ) { Text("Confirm", color = Ax.OnSignal, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
                Box(Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp)).border(1.dp, Ax.Line, RoundedCornerShape(24.dp)).clickable(role = Role.Button) { vm.cancelAction() }, contentAlignment = Alignment.Center) {
                    Text("Cancel", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                }
            }
        }
        val canSend = text.isNotBlank()
        if (generating) Box(Modifier.fillMaxWidth().padding(top = 6.dp), contentAlignment = Alignment.Center) {
            Row(
                Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp)).background(Ax.Text).clickable(role = Role.Button) { vm.stop() }.padding(horizontal = 24.dp)
                    .semantics { contentDescription = "Stop generating now" },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LineIcon("stop", LocalPal.current.bg, 16.dp)
                Text("Stop", color = LocalPal.current.bg, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(start = 8.dp))
            }
        }
        Composer(
            text, { text = it }, if (ready) "Message ArshX" else "Type a command, or load your model", canSend, generating, voiceOn,
            { vm.send(text); text = "" }, { vm.stop() }, onVoice, Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 12.dp),
        )
    }
    if (showExport) AlertDialog(
        onDismissRequest = { showExport = false }, containerColor = Ax.Surface, titleContentColor = Ax.Text, textContentColor = Ax.Muted,
        title = { Text("Export this chat", style = HeadStyle, fontSize = 26.sp) },
        text = { Text("Save it as a file you choose. Reasoning text is left out.") },
        confirmButton = { TextButton({ showExport = false; l.exportChat(true) }) { Text("PDF", color = Ax.Accent, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton({ showExport = false; l.exportChat(false) }) { Text("Markdown", color = Ax.Accent, fontWeight = FontWeight.Bold) } },
    )
    msgs.firstOrNull { it.id == actionId }?.let { am ->
        val idx = msgs.indexOf(am)
        val last = idx == msgs.lastIndex
        val isUser = am.role == "user"
        val body = if (isUser) am.content else splitThink(am.content).second
        val acts = buildList {
            add(MenuAction("copy", "Copy") { copy(body) })
            if (!isUser) add(MenuAction("doc", "Select text") { selectText = body })
            if (isUser && idx == msgs.indexOfLast { it.role == "user" }) add(MenuAction("edit", "Edit and resend") { vm.editLastUser { text = it } })
            if (!isUser && last && ready) add(MenuAction("redo", "Regenerate") { vm.regenerate() })
            if (isUser) add(MenuAction("bulb", "Remember this") { memDraft = am.content })
            else if (last) add(MenuAction("bulb", "Remember this chat's question") { memDraft = msgs.lastOrNull { it.role == "user" }?.content ?: "" })
            if (!isUser && last && vinfo != null && vinfo.second > 1) {
                add(MenuAction("back", "Previous version (${vinfo.first} of ${vinfo.second})") { vm.switchVariant(-1) })
                add(MenuAction("chevron", "Next version") { vm.switchVariant(1) })
            }
            if (!isUser) add(MenuAction("flag", "Report this answer", danger = true) { reportTarget = body })
        }
        MessageMenu(body.replace('\n', ' '), acts) { actionId = null }
    }
    selectText?.let { t ->
        AlertDialog(
            onDismissRequest = { selectText = null }, containerColor = Ax.Surface, titleContentColor = Ax.Text, textContentColor = Ax.Text,
            title = { Text("Select text", style = HeadStyle, fontSize = 24.sp) },
            text = { SelectionContainer { Text(t, modifier = Modifier.verticalScroll(rememberScrollState())) } },
            confirmButton = { TextButton({ selectText = null }) { Text("Done", color = Ax.Accent, fontWeight = FontWeight.Bold) } },
        )
    }
    if (suggest.isNotEmpty()) AlertDialog(
        onDismissRequest = { vm.dismissSuggestions() }, containerColor = Ax.Surface, titleContentColor = Ax.Text, textContentColor = Ax.Muted,
        title = { Text("Remember this about you?", style = HeadStyle, fontSize = 24.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (n in suggest) Text("• $n", color = Ax.Text)
                Text("Saved only on this phone. You can review or delete it in Memory Bank. You can also turn this question off in Settings, Memory Bank.", fontSize = 13.sp)
            }
        },
        confirmButton = { TextButton({ vm.acceptSuggestions() }) { Text("Save", color = Ax.Accent, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton({ vm.dismissSuggestions() }) { Text("Not now", color = Ax.Text) } },
    )
    reportTarget?.let { reply ->
        val rctx = LocalContext.current
        val reasons = listOf("Harmful or dangerous instructions", "Sexual content or content involving minors", "Harassment or hate", "Encourages self-harm", "False or dangerous misinformation", "Scam or deception", "Exposes private information", "Something else")
        var reason by remember(reply) { mutableStateOf(0) }
        var include by remember(reply) { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { reportTarget = null }, containerColor = Ax.Surface, titleContentColor = Ax.Text, textContentColor = Ax.Muted,
            title = { Text("Report this answer", style = HeadStyle, fontSize = 24.sp) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Pick a reason. This opens your email app with the text below. Nothing is sent until you press send there. ArshX has no server and does not attach your chat.", fontSize = 13.sp)
                    for ((i, r) in reasons.withIndex()) Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.RadioButton) { reason = i }, verticalAlignment = Alignment.CenterVertically) {
                        Text(if (reason == i) "●" else "○", color = Ax.Accent, fontSize = 18.sp)
                        Text(r, color = Ax.Text, modifier = Modifier.padding(start = 12.dp))
                    }
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Checkbox) { include = !include }, verticalAlignment = Alignment.CenterVertically) {
                        Text(if (include) "☑" else "☐", color = Ax.Accent, fontSize = 20.sp)
                        Text("Include this reply in the email", color = Ax.Text, modifier = Modifier.padding(start = 12.dp))
                    }
                    if (include) Text(reply.take(1200) + if (reply.length > 1200) "…" else "", fontSize = 12.sp, modifier = Modifier.glass().padding(10.dp))
                }
            },
            confirmButton = {
                TextButton({
                    val body = "Reason: ${reasons[reason]}\n\n" + (if (include) "Reply:\n" + reply.take(4000) else "(reply text not included)") + "\n\nApp: ${com.arshx.assistant.core.Actions.APP_NAME} ${com.arshx.assistant.core.Actions.VERSION_NAME}"
                    if (!rctx.sendMail(com.arshx.assistant.core.Actions.BUG_REPORT_EMAIL, "ArshX AI answer report", body)) vm.notice.value = "No email app was found."
                    reportTarget = null
                }) { Text("Open email", color = Ax.Accent, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton({ reportTarget = null }) { Text("Cancel", color = Ax.Text) } },
        )
    }
    memDraft?.let { d ->
        var t by remember(d) { mutableStateOf(d) }
        AlertDialog(
            onDismissRequest = { memDraft = null }, containerColor = Ax.Surface, titleContentColor = Ax.Text, textContentColor = Ax.Muted,
            title = { Text("Remember this?", style = HeadStyle, fontSize = 26.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("It is saved only on this phone. You can review and delete it in Settings, Personal memory.")
                    Box(Modifier.fillMaxWidth().glass().padding(14.dp)) {
                        BasicTextField(t, { t = it }, textStyle = TextStyle(color = Ax.Text, fontSize = 16.sp), cursorBrush = SolidColor(Ax.Text))
                    }
                }
            },
            confirmButton = { TextButton({ vm.addMemory(t); memDraft = null }) { Text("Save", color = Ax.Accent, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton({ memDraft = null }) { Text("Cancel", color = Ax.Text) } },
        )
    }
}

@Composable
private fun UserSlab(content: String, modifier: Modifier = Modifier) {
    Row(Modifier.fillMaxWidth().padding(start = 48.dp), horizontalArrangement = Arrangement.End) {
        Box(
            Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(22.dp, 22.dp, 6.dp, 22.dp)).background(LocalPal.current.slab).then(modifier)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(content, color = Ax.Ink, fontSize = 16.sp, lineHeight = 22.sp)
        }
    }
}

/** An assistant reply: plain text with a small avatar, no bubble, a quiet reasoning fold. */
@Composable
private fun AssistantBlock(no: Int, raw: String, streaming: Boolean, onCopyCode: (String) -> Unit, modifier: Modifier = Modifier) {
    val (think, answer) = remember(raw) { splitThink(raw) }
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().then(modifier)) {
        Box(Modifier.width(38.dp).padding(top = 2.dp)) {
            if (streaming) Orb(30.dp, active = true) else ArshLogo(30.dp, round = true)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (think.isNotEmpty()) {
                Column(Modifier.fillMaxWidth().clickable(role = Role.Button) { open = !open }) {
                    Rule()
                    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (streaming && answer.isEmpty()) "Thinking…" else "Reasoning", style = LabelStyle, modifier = Modifier.weight(1f))
                        LineIcon(if (open) "up" else "down", Ax.Muted, 18.dp)
                    }
                    Rule()
                }
                if (open) Text(think, color = Ax.Muted, fontSize = 13.sp, lineHeight = 19.sp)
            }
            if (answer.isNotEmpty()) MarkdownText(answer, onCopyCode)
            else if (streaming && think.isEmpty()) Text("…", color = Ax.Muted)
        }
    }
}
