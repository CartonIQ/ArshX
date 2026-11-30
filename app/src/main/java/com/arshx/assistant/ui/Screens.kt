package com.arshx.assistant.ui

import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.layout.width
import kotlinx.coroutines.launch
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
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
import com.arshx.assistant.TuneState
import com.arshx.assistant.data.ConversationEntity
import com.arshx.assistant.data.Settings
import com.arshx.assistant.engine.MemoryAdvisor
import com.arshx.assistant.engine.Personas
import com.arshx.assistant.engine.Profile
import com.arshx.assistant.core.Actions
import com.arshx.assistant.engine.ModelState
import com.arshx.assistant.engine.DownloadCatalog
import com.arshx.assistant.engine.DlState
import com.arshx.assistant.engine.splitThink
import java.util.Calendar
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private fun openLink(ctx: android.content.Context, url: String): Boolean = try {
    ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)); true
} catch (_: Exception) { false }

enum class Screen { Home, Chat, Model, Settings, Personality, Prompt, Memory, Appearance, Storage, Info, Voice, VoiceSettings, Files, Library, Vault }

class Launchers(
    val pickModel: () -> Unit, val exportMarkdown: () -> Unit, val backup: () -> Unit, val restore: () -> Unit,
    val exportChat: (Boolean) -> Unit, val micGranted: () -> Boolean, val requestMic: ((Boolean) -> Unit) -> Unit,
    val pickFile: () -> Unit, val authenticate: () -> Unit, val canLock: () -> Boolean, val requestCalendar: ((Boolean) -> Unit) -> Unit,
)

private fun parentOf(s: Screen, modelFrom: Screen, voiceFrom: Screen, vsFrom: Screen, infoFrom: Screen): Screen = when (s) {
    Screen.Info -> infoFrom
    Screen.Home, Screen.Chat, Screen.Settings -> Screen.Home
    Screen.Model -> modelFrom
    Screen.Voice -> voiceFrom
    Screen.VoiceSettings -> vsFrom
    else -> Screen.Settings
}

@Composable
fun App(vm: AppViewModel, l: Launchers) {
    var screen by rememberSaveable { mutableStateOf(Screen.Home) }
    val goChat = vm.goChat.collectAsStateWithLifecycle().value
    LaunchedEffect(goChat) { if (goChat) { vm.goChat.value = false; screen = Screen.Chat } }
    var modelFrom by rememberSaveable { mutableStateOf(Screen.Home) }
    var voiceFrom by rememberSaveable { mutableStateOf(Screen.Home) }
    var vsFrom by rememberSaveable { mutableStateOf(Screen.Settings) }
    var info by rememberSaveable { mutableStateOf("about") }
    var infoFrom by rememberSaveable { mutableStateOf(Screen.Settings) }
    var savedChat by rememberSaveable { mutableStateOf<Long?>(null) }
    val current = vm.currentId.collectAsStateWithLifecycle().value
    val notice = vm.notice.collectAsStateWithLifecycle().value
    val locked = vm.locked.collectAsStateWithLifecycle().value
    val wantsVoice = vm.launchVoice.collectAsStateWithLifecycle().value
    LaunchedEffect(Unit) { vm.openChat(savedChat) }          // restore after process recreation
    LaunchedEffect(wantsVoice) {                              // home-screen widget or quick tile
        if (wantsVoice) {
            vm.launchVoice.value = false
            if (vm.settings.value.voiceOn) { vm.openChat(null); voiceFrom = Screen.Home; screen = Screen.Voice }
        }
    }
    LaunchedEffect(current) { savedChat = current }
    LaunchedEffect(notice) { if (notice != null) { delay(4500); vm.clearNotice() } }
    BackHandler(enabled = screen != Screen.Home) { screen = parentOf(screen, modelFrom, voiceFrom, vsFrom, infoFrom) }
    if (locked != false) {                                    // vault: nothing is shown until unlocked
        Box(Modifier.fillMaxSize()) {
            PaintBackground()
            if (locked == true) LockScreen(l)
        }
        return
    }
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    BackHandler(enabled = drawer.isOpen) { scope.launch { drawer.close() } }
    Box(Modifier.fillMaxSize()) {
        PaintBackground()
        ModalNavigationDrawer(
            drawerState = drawer,
            gesturesEnabled = screen == Screen.Home || screen == Screen.Chat || drawer.isOpen,   // swipe from the left edge
            scrimColor = Color.Black.copy(alpha = 0.5f),
            drawerContent = {
                ModalDrawerSheet(drawerContainerColor = Ax.Surface, drawerContentColor = Ax.Text, drawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp), modifier = Modifier.widthIn(max = 320.dp)) {
                    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 18.dp, vertical = 20.dp)) {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            ArshLogo(156.dp)
                            Text("Private · On-device · ${Actions.VERSION_NAME}", color = Ax.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
                        }
                        Spacer(Modifier.height(20.dp))
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 52.dp).slab().clickable(role = Role.Button) { scope.launch { drawer.close() }; vm.openChat(null); screen = Screen.Chat },
                            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LineIcon("plus", Ax.OnSignal, 20.dp)
                            Text("New chat", color = Ax.OnSignal, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.padding(start = 8.dp))
                        }
                        Spacer(Modifier.height(14.dp))
                        val go: (Screen) -> Unit = { target ->
                            scope.launch { drawer.close() }
                            if (target == Screen.Model) modelFrom = if (screen == Screen.Chat) Screen.Chat else Screen.Home
                            screen = target
                        }
                        for ((icon, label, target) in listOf(
                            Triple("chat", "Chats", Screen.Home), Triple("chip", "Models", Screen.Model), Triple("bulb", "Personalities", Screen.Personality),
                            Triple("palette", "Appearance", Screen.Appearance), Triple("gear", "Settings", Screen.Settings),
                        )) {
                            val here = screen == target
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(26.dp))
                                    .background(if (here) Ax.Accent.copy(alpha = 0.14f) else Color.Transparent)
                                    .clickable(role = Role.Button) { go(target) }.padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                LineIcon(icon, if (here) Ax.Accent else Ax.Muted, 22.dp)
                                Text(label, fontWeight = if (here) FontWeight.Bold else FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.padding(start = 14.dp))
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Row(Modifier.fillMaxWidth().glass(RoundedCornerShape(18.dp)).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            LineIcon("lock", Ax.Accent, 20.dp)
                            Text("Encrypted on this phone.\n${Actions.FOUNDER_LINE}", color = Ax.Muted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(start = 10.dp))
                        }
                    }
                }
            },
        ) {
        Crossfade(screen, animationSpec = tween(220), label = "screen") { s ->
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                val back = { screen = parentOf(s, modelFrom, voiceFrom, vsFrom, infoFrom) }
                when (s) {
                    Screen.Home -> HomeScreen(vm, onChat = { vm.openChat(it); screen = Screen.Chat },
                        onModel = { modelFrom = Screen.Home; screen = Screen.Model }, onSettings = { screen = Screen.Settings },
                        onVoice = { vm.openChat(null); voiceFrom = Screen.Home; screen = Screen.Voice }, onTool = { if (it == Screen.Info) { info = "guide"; infoFrom = Screen.Home }; screen = it },
                        onMenu = { scope.launch { drawer.open() } })
                    Screen.Chat -> ChatScreen(vm, l, onBack = back, onModel = { modelFrom = Screen.Chat; screen = Screen.Model },
                        onVoice = { voiceFrom = Screen.Chat; screen = Screen.Voice })
                    Screen.Model -> ModelScreen(vm, l.pickModel, onBack = back)
                    Screen.Settings -> SettingsScreen(vm, onBack = back,
                        onOpen = { t -> if (t == Screen.Model) modelFrom = Screen.Settings; if (t == Screen.VoiceSettings) vsFrom = Screen.Settings; screen = t },
                        onInfo = { k -> info = k; infoFrom = Screen.Settings; screen = Screen.Info })
                    Screen.Personality -> PersonalityScreen(vm, back)
                    Screen.Prompt -> PromptScreen(vm, back)
                    Screen.Memory -> MemoryScreen(vm, back)
                    Screen.Appearance -> AppearanceScreen(vm, back)
                    Screen.Storage -> StorageScreen(vm, l, back)
                    Screen.Info -> InfoScreen(info, back, onOpen = { k -> info = k })
                    Screen.Voice -> VoiceScreen(vm, l, back, onSettings = { vsFrom = Screen.Voice; screen = Screen.VoiceSettings },
                        onModel = { modelFrom = Screen.Voice; screen = Screen.Model })
                    Screen.VoiceSettings -> VoiceSettingsScreen(vm, back)
                    Screen.Files -> FilesScreen(vm, l, back, onChat = { screen = Screen.Chat })
                    Screen.Library -> LibraryScreen(vm, back)
                    Screen.Vault -> VaultScreen(vm, l, back)
                }
            }
        }
        }
        val shared = vm.sharedText.collectAsStateWithLifecycle().value
        if (shared != null) AlertDialog(
            onDismissRequest = { vm.sharedText.value = null }, containerColor = Ax.Surface, titleContentColor = Ax.Text, textContentColor = Ax.Muted,
            title = { Text("Use ArshX on this text") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(shared.take(160) + if (shared.length > 160) "…" else "")
                    for ((label, kind) in listOf("Summarize" to 0, "Rewrite" to 1, "Explain simply" to 3)) {
                        GlassChip(label, { vm.useSharedText(kind); screen = Screen.Chat })
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton({ vm.sharedText.value = null }) { Text("Cancel", color = Ax.Text) } },
        )
        val askCal = vm.askCalendar.collectAsStateWithLifecycle().value
        if (askCal) AlertDialog(
            onDismissRequest = { vm.askCalendar.value = false }, containerColor = Ax.Surface, titleContentColor = Ax.Text, textContentColor = Ax.Muted,
            title = { Text("Include your calendar?") },
            text = { Text("ArshX can read the titles and times of today's events, on this phone only, to put them in your briefing. You can say no and still get the rest.") },
            confirmButton = { TextButton({ l.requestCalendar { ok -> vm.calendarAnswered(ok) } }) { Text("Allow", color = Ax.Accent) } },
            dismissButton = { TextButton({ vm.askCalendar.value = false }) { Text("Not now", color = Ax.Text) } },
        )
        val needPass = vm.needPass.collectAsStateWithLifecycle().value
        if (needPass != null) PassDialog("Backup passphrase", "This backup is encrypted. Enter the passphrase you chose.", "Restore", { vm.needPass.value = null }) { p -> vm.restore(needPass, p) }
        if (notice != null) {
            Box(Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.safeDrawing).padding(16.dp)
                .glass(RoundedCornerShape(16.dp)).clickable { vm.clearNotice() }.padding(horizontal = 18.dp, vertical = 12.dp)) {
                Text(notice, fontSize = 14.sp)
            }
        }
    }
}

// ---------------------------------------------------------------- Model

@Composable
fun ModelScreen(vm: AppViewModel, pick: () -> Unit, onBack: () -> Unit) {
    val st = vm.settings.collectAsStateWithLifecycle().value
    val ms = vm.modelState.collectAsStateWithLifecycle().value
    val adv = vm.advice(st)
    val tune = vm.tune.collectAsStateWithLifecycle().value
    val hasFile = st.modelUri != null
    val loading = ms is ModelState.Loading
    val effCtx = if (st.nCtx > 0) st.nCtx else adv.recommendedCtx
    val effThreads = if (st.threads > 0) st.threads else MemoryAdvisor.defaultThreads()
    var thr by remember(effThreads) { mutableFloatStateOf(effThreads.toFloat()) }
    val gb = MemoryAdvisor.GB

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).glass(CircleShape).clickable(role = Role.Button, onClick = onBack).semantics { contentDescription = "Back" }, contentAlignment = Alignment.Center) {
                Text("‹", fontSize = 26.sp)
            }
            Text("MODEL", style = LabelStyle, modifier = Modifier.padding(start = 14.dp))
        }
        Box(Modifier.fillMaxWidth().metal(RoundedCornerShape(20.dp)).padding(20.dp)) {
            Column {
                Text(st.modelName ?: "No model chosen", style = HeadStyle.copy(color = Ax.Ink), fontSize = 24.sp, lineHeight = 28.sp)
                Text(if (hasFile) "GGUF · %.2f GB".format(st.modelSize / gb) else "Choose a GGUF model file (1B to 2.5B is best for phones)", color = Ax.Ink, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
        }
        if (hasFile) {
            val cls = adv.sizeClass
            Column(Modifier.fillMaxWidth().then(if (cls == 2) Modifier.border(2.dp, Ax.Accent).background(Ax.Accent.copy(alpha = 0.12f)) else Modifier.glass()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(when (cls) { 0 -> "RECOMMENDED"; 1 -> "SLOWER · NEEDS MORE RAM"; else -> "NOT RECOMMENDED FOR PHONES" }, style = LabelStyle)
                Text(MemoryAdvisor.sizeNote(st.modelSize), fontSize = 14.sp)
            }
        }
        MetalButton(if (hasFile) "Add or change model file" else "Choose GGUF file", pick, Modifier.fillMaxWidth(), enabled = !loading)
        Column(Modifier.fillMaxWidth().glass().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val lctx = LocalContext.current
            val dl = vm.dl.collectAsStateWithLifecycle().value
            Text("GET A MODEL", style = LabelStyle)
            Text(if (st.strictOffline) "Strict Offline Mode is on, so downloads are off. Turn it off in Settings, Vault & privacy to download, or pick a model file you already have." else "Tap Download to fetch a model from huggingface.co straight into ArshX. This is the only time ArshX itself uses the internet. Your chats are never sent. After the download ArshX shows the start of the file's SHA-256 fingerprint.", color = Ax.Muted, fontSize = 12.sp)
            for (item in DownloadCatalog.items) {
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(item.title, fontWeight = FontWeight.Bold); Text(item.note, color = Ax.Muted, fontSize = 12.sp); Text("Source: Hugging Face · Licence: ${item.licence} (check the page)", color = Ax.Muted, fontSize = 12.sp) }
                    GlassChip("Download", { vm.downloadModel(item) }, enabled = dl !is DlState.Running && !loading && !st.strictOffline)
                }
                Rule()
            }
            when (dl) {
                is DlState.Running -> {
                    Text("Downloading ${dl.title}", fontWeight = FontWeight.SemiBold)
                    LinearProgressIndicator(progress = { dl.fraction }, modifier = Modifier.fillMaxWidth(), color = Ax.Signal, trackColor = Ax.Muted.copy(alpha = 0.3f))
                    Text(dl.text, color = Ax.Muted, fontSize = 12.sp)
                    GlassChip("Cancel download", { vm.cancelDownload() })
                }
                is DlState.Failed -> { Text(dl.message, color = Ax.Accent, fontSize = 13.sp); GlassChip("OK", { vm.clearDownloadError() }) }
                else -> {}
            }
            SwitchRow("Wi-Fi only", "Large files. Keep this on to protect your mobile data.", st.wifiOnly, vm::setWifiOnly)
            Text("Prefer to pick your own file? Use the button above. You can also browse Hugging Face in your browser:", color = Ax.Muted, fontSize = 12.sp)
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) { if (!openLink(lctx, "https://huggingface.co/models?library=gguf")) vm.notice.value = "No browser found." }, verticalAlignment = Alignment.CenterVertically) {
                Text("Open Hugging Face", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                Text("OPEN ↗", style = LabelStyle)
            }
        }
        val models = vm.models.collectAsStateWithLifecycle().value
        if (models.isNotEmpty()) Column(Modifier.fillMaxWidth().glass().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("YOUR MODELS", style = LabelStyle)
            for (m in models) Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(m.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                    Text("%.2f GB".format(m.size / gb), color = Ax.Muted, fontSize = 12.sp)
                }
                if (st.modelUri == m.uri) Text("ACTIVE", style = LabelStyle) else GlassChip("Use", { vm.switchModel(m) }, enabled = !loading)
                Box(Modifier.size(44.dp).clickable(role = Role.Button) { vm.removeModel(m) }.semantics { contentDescription = "Remove model from the list" }, contentAlignment = Alignment.Center) {
                    Text("✕", color = Ax.Muted)
                }
            }
            Text("Keep a small fast model next to your 9B one. Switching unloads one model and loads the other. Files are never copied.", color = Ax.Muted, fontSize = 12.sp)
        }

        if (hasFile) {
            Column(Modifier.fillMaxWidth().glass().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("CHECKS", style = LabelStyle)
                CheckRow("File", "Chosen")
                CheckRow("Architecture", when (ms) { is ModelState.Ready -> "Supported (${ms.arch})"; is ModelState.Error -> "Failed to load"; else -> "Checked when loading" })
                CheckRow("Memory headroom", adv.label + " (%.1f GB free after model)".format(adv.headroomGb))
                CheckRow("Phone temperature", vm.thermalLabel())
            }
            Column(Modifier.fillMaxWidth().glass().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("PERFORMANCE", style = LabelStyle)
                Text("Profile", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (p in Profile.entries) GlassChip(p.label, { vm.applyProfile(p) }, selected = st.profile == p.ordinal, enabled = !loading)
                }
                Text(Profile.entries.getOrElse(st.profile) { Profile.Balanced }.blurb, color = Ax.Muted, fontSize = 12.sp)
                Text("Context length", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (v in listOf(1024, 2048, 4096, 8192)) GlassChip("%,d".format(v), { vm.setCtx(v) }, selected = effCtx == v, enabled = v <= adv.maxCtx && !loading)
                }
                Text("CPU threads: ${thr.roundToInt()} of ${vm.cores}", fontWeight = FontWeight.SemiBold)
                Slider(thr, { thr = it }, valueRange = 1f..vm.cores.toFloat(), steps = (vm.cores - 2).coerceAtLeast(0),
                    onValueChangeFinished = { vm.setThreads(thr.roundToInt()) },
                    colors = SliderDefaults.colors(thumbColor = Color(0xFFDCDDDE), activeTrackColor = Ax.Signal, inactiveTrackColor = Ax.Muted.copy(alpha = 0.3f)))
                Text("Maximum reply length", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (v in listOf(256, 512, 1024)) GlassChip("$v", { vm.setMaxTokens(v) }, selected = st.maxTokens == v)
                }
                CheckRow("GPU (Vulkan)", "Not in this build. CPU only")
            }
            Column(Modifier.fillMaxWidth().glass().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("MEMORY ESTIMATE", style = LabelStyle)
                val frac = (st.modelSize.toDouble() / vm.totalMem).coerceIn(0.0, 1.0).toFloat()
                Row(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)).background(Ax.Muted.copy(alpha = 0.3f))) {
                    Box(Modifier.weight(frac.coerceAtLeast(0.01f)).fillMaxHeight().metal(RoundedCornerShape(0.dp)))
                    Spacer(Modifier.weight((1f - frac).coerceAtLeast(0.01f)))
                }
                Text("Model %.1f GB of %.1f GB total RAM. These are estimates; Android and other apps need memory too.".format(st.modelSize / gb, vm.totalMem / gb), color = Ax.Muted, fontSize = 12.sp)
            }
        }

        if (ms is ModelState.Ready) {
            Column(Modifier.fillMaxWidth().glass().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("AUTO-TUNE", style = LabelStyle)
                when (tune) {
                    is TuneState.Running -> { Text(tune.label); GlassChip("Stop", { vm.stopAutoTune() }) }
                    is TuneState.Done -> {
                        Text("Fastest on this phone: ${tune.best} threads. " + tune.results.joinToString("  ·  ") { "${it.first}: %.1f tok/s".format(it.second) }, color = Ax.Muted, fontSize = 13.sp)
                        MetalButton("Run again", { vm.runAutoTune() }, Modifier.fillMaxWidth())
                    }
                    is TuneState.Failed -> { Text(tune.message, color = Ax.Accent); MetalButton("Try again", { vm.runAutoTune() }, Modifier.fillMaxWidth()) }
                    else -> {
                        Text("Tries a few thread counts with a short reply (about a minute) and keeps the fastest. Your phone may get warm, and ArshX stops if it does.", color = Ax.Muted, fontSize = 13.sp)
                        MetalButton("Run auto-tune", { vm.runAutoTune() }, Modifier.fillMaxWidth())
                    }
                }
            }
        }

        when (ms) {
            is ModelState.Loading -> {
                LinearProgressIndicator(progress = { ms.progress }, modifier = Modifier.fillMaxWidth(), color = Ax.Signal, trackColor = Ax.Muted.copy(alpha = 0.3f))
                Text("Loading… ${(ms.progress * 100).toInt()}%", color = Ax.Muted)
            }
            is ModelState.Ready -> MetalButton("Unload model", { vm.unloadModel() }, Modifier.fillMaxWidth())
            else -> MetalButton("Load model", { vm.loadModel() }, Modifier.fillMaxWidth(), enabled = hasFile && !adv.tooLarge)
        }
        val big = vm.bigWarn.collectAsStateWithLifecycle().value
        if (big) Confirm("This model will probably crash the app",
            "It is larger than about 4B. Phones usually cannot keep a model this big in memory, so Android closes ArshX while it runs. A 1B to 2.5B model is much safer. Load it anyway?",
            "Load anyway", { vm.bigWarn.value = false }) { vm.loadModel(force = true) }
        run {
        }
        if (ms is ModelState.Error) Text(ms.message, color = Ax.Accent)
        Text("Bigger models are smarter but slower and use much more memory. A longer context also uses more memory and slows replies.", color = Ax.Muted, fontSize = 12.sp)
    }
}

@Composable
private fun CheckRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, Modifier.weight(0.45f))
        Text(value, Modifier.weight(0.55f), color = Ax.Muted, fontSize = 13.sp)
    }
}
