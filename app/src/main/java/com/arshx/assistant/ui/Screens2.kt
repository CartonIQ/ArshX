package com.arshx.assistant.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextOverflow
import com.arshx.assistant.TuneState
import com.arshx.assistant.engine.MemoryAdvisor
import com.arshx.assistant.engine.ModelState
import com.arshx.assistant.engine.ChatTemplate
import com.arshx.assistant.engine.Profile
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshx.assistant.AppViewModel
import com.arshx.assistant.Stats
import com.arshx.assistant.core.Actions
import com.arshx.assistant.engine.Personas
import com.arshx.assistant.engine.buildSystem
import kotlin.math.abs

// ---------------------------------------------------------------- helpers

fun Context.sendMail(to: String, subject: String, body: String): Boolean {
    if (to.isBlank()) return false
    val i = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
        .putExtra(Intent.EXTRA_EMAIL, arrayOf(to)).putExtra(Intent.EXTRA_SUBJECT, subject).putExtra(Intent.EXTRA_TEXT, body)
    return try { startActivity(i); true } catch (_: ActivityNotFoundException) { false }
}

private fun Context.openUrl(url: String): Boolean {
    if (url.isBlank()) return false
    return try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))); true } catch (_: ActivityNotFoundException) { false }
}

/** Opens this app's Google Play page (the Play Store app if installed, otherwise the web page). */
private fun Context.openPlayStore(): Boolean {
    val viaApp = try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + packageName))); true } catch (_: ActivityNotFoundException) { false }
    return viaApp || openUrl(Actions.PLAY_URL)
}

private fun Context.shareText(text: String) {
    try { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null)) }
    catch (_: ActivityNotFoundException) {}
}

@Composable
internal fun Page(title: String, onBack: () -> Unit, showTitle: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).glass(CircleShape).clickable(role = Role.Button, onClick = onBack).semantics { contentDescription = "Back" }, contentAlignment = Alignment.Center) {
                LineIcon("back", Ax.Text)
            }
        }
        if (showTitle) Text(title, style = HeadStyle, fontSize = 32.sp, lineHeight = 36.sp)
        content()
    }
}

@Composable
internal fun SwitchRow(title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().glass().padding(start = 18.dp, top = 6.dp, bottom = 6.dp, end = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(sub, color = Ax.Muted, fontSize = 13.sp)
        }
        SquareSwitch(checked, onChange)
    }
}

@Composable
internal fun Field(value: String, onChange: (String) -> Unit, hint: String, minHeight: Int = 0) {
    Box(Modifier.fillMaxWidth().glass(RoundedCornerShape(18.dp)).padding(16.dp)) {
        if (value.isEmpty()) Text(hint, color = Ax.Muted)
        BasicTextField(value, onChange, textStyle = TextStyle(color = Ax.Text, fontSize = 16.sp), cursorBrush = SolidColor(Ax.Text),
            modifier = Modifier.fillMaxWidth().heightIn(min = minHeight.dp))
    }
}

@Composable
internal fun Confirm(title: String, text: String, action: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = Ax.Surface, titleContentColor = Ax.Text, textContentColor = Ax.Muted,
        title = { Text(title, style = HeadStyle, fontSize = 24.sp) }, text = { Text(text) },
        confirmButton = { TextButton({ onConfirm(); onDismiss() }) { Text(action, color = Ax.Accent, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel", color = Ax.Text) } },
    )
}

// ---------------------------------------------------------------- settings list (your 11 items, in order)

@Composable
private fun SettingsHeading(text: String, right: String) {
    Row(Modifier.fillMaxWidth().padding(top = 22.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
        Text(text, style = HeadStyle, fontSize = 22.sp)
        Text(right, style = LabelStyle.copy(fontSize = 11.sp), modifier = Modifier.padding(bottom = 3.dp))
    }
}

/** One row of the settings lists: [tag] is a small number (the 11 About items) or empty. */
@Composable
private fun SettingsRow(tag: String, title: String, sub: String, boxed: Boolean, danger: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val m = if (danger) Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(shape).border(1.dp, Ax.Accent, shape).background(Ax.Accent.copy(alpha = 0.08f)) else Modifier.fillMaxWidth()
    Row(m.heightIn(min = 60.dp).clickable(role = Role.Button, onClick = onClick).padding(vertical = 8.dp, horizontal = if (danger) 12.dp else 0.dp), verticalAlignment = Alignment.CenterVertically) {
        if (tag.isNotEmpty() && !boxed) Box(Modifier.width(32.dp)) { Text(tag, color = Ax.Muted, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Text(sub, color = Ax.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        LineIcon("chevron", Ax.Muted, 18.dp)
    }
    if (!danger) Rule()
}

@Composable
private fun QuickTile(title: String, sub: String, modifier: Modifier, control: @Composable () -> Unit) {
    Column(modifier.heightIn(min = 112.dp).padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
        Column {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            if (sub.isNotEmpty()) Text(sub, color = Ax.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
        }
        Spacer(Modifier.height(8.dp))
        control()
    }
}

@Composable
fun SettingsScreen(vm: AppViewModel, onBack: () -> Unit, onOpen: (Screen) -> Unit, onInfo: (String) -> Unit) {
    val ctx = LocalContext.current
    val st = vm.settings.collectAsStateWithLifecycle().value
    val ms = vm.modelState.collectAsStateWithLifecycle().value
    val speed = vm.lastSpeed.collectAsStateWithLifecycle().value
    val tune = vm.tune.collectAsStateWithLifecycle().value
    val memories = vm.memories.collectAsStateWithLifecycle().value
    val docs = vm.documents.collectAsStateWithLifecycle().value
    var confirmDelete by remember { mutableStateOf(false) }
    val adv = vm.advice(st)
    val fast = remember { MemoryAdvisor.performanceCores() }
    val gb = 1024.0 * 1024 * 1024
    Page("Settings", onBack, showTitle = false) {
        Text("Settings", style = HeadStyle, fontSize = 34.sp, lineHeight = 38.sp)
        Text("Version ${Actions.VERSION_NAME} · No analytics · No tracking", color = Ax.Muted, fontSize = 13.sp)

        // model and performance
        Column(Modifier.padding(top = 8.dp, bottom = 6.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(LocalPal.current.slab).padding(20.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Model & performance", color = Ax.Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            Text(st.modelName ?: "No model chosen", style = HeadStyle.copy(color = Ax.Ink), fontSize = 34.sp, lineHeight = 36.sp, modifier = Modifier.padding(top = 10.dp), maxLines = 2, overflow = TextOverflow.Ellipsis)
            val ctxNow = (ms as? ModelState.Ready)?.ctx ?: (if (st.nCtx > 0) st.nCtx else adv.recommendedCtx)
            Text(
                (if (st.modelSize > 0) "%.1f GB · ".format(st.modelSize / gb) else "") + "Context $ctxNow · Memory ${adv.label.lowercase()}",
                color = Ax.Ink.copy(alpha = 0.75f), fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp),
            )
            Row(Modifier.padding(top = 18.dp), verticalAlignment = Alignment.Bottom) {
                Text(if (speed != null) "%.1f".format(speed) else "–", style = HeadStyle.copy(color = Ax.Ink), fontSize = 58.sp, lineHeight = 52.sp)
                Column(Modifier.weight(1f).padding(start = 12.dp, bottom = 4.dp)) {
                    Text("words per second · last reply", color = Ax.Ink.copy(alpha = 0.8f), fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    Box(Modifier.padding(top = 6.dp).fillMaxWidth().height(6.dp).clip(CircleShape).background(Ax.Ink.copy(alpha = 0.25f))) {
                        Box(Modifier.fillMaxWidth(((speed ?: 0f) / 12f).coerceIn(0.02f, 1f)).height(6.dp).clip(CircleShape).background(Ax.Ink))
                    }
                }
            }
            Row(Modifier.padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (p in Profile.values()) {
                    val sel = st.profile == p.ordinal
                    Box(
                        Modifier.weight(1f).heightIn(min = 44.dp).clip(CircleShape).then(if (sel) Modifier.background(Ax.Ink) else Modifier.border(1.5.dp, Ax.Ink, CircleShape))
                            .clickable(role = Role.Button) { vm.applyProfile(p) },
                        contentAlignment = Alignment.Center,
                    ) { Text(p.label, color = if (sel) Ax.Accent else Ax.Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                }
            }
            Text(Profile.entries.getOrElse(st.profile) { Profile.Balanced }.blurb + " Memory window changes on the next model load.", color = Ax.Ink.copy(alpha = 0.7f), fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
            Row(Modifier.padding(top = 8.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Quick answers", color = Ax.Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(if (ChatTemplate.thinkCapable(st.modelName)) "Skips the long thinking before a reply. Used by the Balanced profile." else "Only for thinking models such as Qwen3. Your current model does not need it.", color = Ax.Ink.copy(alpha = 0.75f), fontSize = 12.sp)
                }
                SquareSwitch(st.quickAnswers, { vm.setQuickAnswers(it) }, onSlab = true)
            }
            Rule(color = Ax.Ink.copy(alpha = 0.3f))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Fast cores only", color = Ax.Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("Uses $fast of ${vm.cores} cores. Slow cores hold the fast ones back.", color = Ax.Ink.copy(alpha = 0.75f), fontSize = 12.sp)
                }
                SquareSwitch(st.fastCores, { vm.setFastCores(it) }, onSlab = true)
            }
            val running = tune is TuneState.Running
            Box(
                Modifier.padding(top = 14.dp).fillMaxWidth().heightIn(min = 52.dp).clip(CircleShape).background(Ax.Ink).alpha(if (running) 0.6f else 1f)
                    .clickable(enabled = !running, role = Role.Button) { vm.runAutoTune() },
                contentAlignment = Alignment.Center,
            ) { Text("Auto-tune my phone", color = Ax.Accent, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
            val tuneLine = when (tune) {
                is TuneState.Running -> tune.label
                is TuneState.Done -> "Best setting found: ${tune.best} threads."
                is TuneState.Failed -> tune.message
                TuneState.Idle -> if (ms is ModelState.Ready) "Tests a few thread counts. Takes about a minute." else "Load the model first."
            }
            Text(tuneLine, color = Ax.Ink.copy(alpha = 0.75f), fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        }

        // quick tiles
        SettingsHeading("Quick switches", "")
        Column(Modifier.fillMaxWidth().glass()) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                QuickTile("Theme", "", Modifier.weight(1f)) {
                    Row(Modifier.fillMaxWidth().clip(CircleShape).border(1.dp, Ax.Line, CircleShape)) {
                        for ((i, n) in listOf("Auto", "Dark", "Light").withIndex()) {
                            val sel = st.theme == i
                            Box(
                                Modifier.weight(1f).heightIn(min = 44.dp).then(if (sel) Modifier.background(LocalPal.current.slab) else Modifier).clickable(role = Role.RadioButton) { vm.setTheme(i) },
                                contentAlignment = Alignment.Center,
                            ) { Text(n, color = if (sel) Ax.Ink else Ax.Text, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1) }
                        }
                    }
                }
                Box(Modifier.width(1.dp).fillMaxHeight().background(Ax.Line))
                QuickTile("Reduce effects", "Calmer, saves battery", Modifier.weight(1f)) { SquareSwitch(st.reduceEffects, { vm.setReduce(it) }) }
            }
            Rule()
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                QuickTile("Haptics", "Soft taps on switches", Modifier.weight(1f)) { SquareSwitch(st.haptics, { vm.setHaptics(it) }) }
                Box(Modifier.width(1.dp).fillMaxHeight().background(Ax.Line))
                QuickTile("Voice", "Mic button and spoken replies", Modifier.weight(1f)) { SquareSwitch(st.voiceOn, { vm.setVoiceOn(it) }) }
            }
            Rule()
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                QuickTile("Auto-load model", "Loads your last model when ArshX starts", Modifier.weight(1f)) { SquareSwitch(st.autoLoad, { vm.setAutoLoad(it) }) }
                Box(Modifier.width(1.dp).fillMaxHeight().background(Ax.Line))
                QuickTile("Learn from me", "Remembers facts you tell it", Modifier.weight(1f)) { SquareSwitch(st.learn, { vm.setLearn(it) }) }
            }
            Rule()
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                QuickTile("Read replies aloud", "Speaks sentence by sentence", Modifier.weight(1f)) { SquareSwitch(st.readAloud, { vm.setReadAloud(it) }) }
                Box(Modifier.width(1.dp).fillMaxHeight().background(Ax.Line))
                QuickTile("Auto-delete old chats", if (st.cleanDays > 0) "Older than ${st.cleanDays} days (pinned kept)" else "Off. Chats are kept", Modifier.weight(1f)) { SquareSwitch(st.cleanDays > 0, { vm.setCleanDays(if (it) 30 else 0) }) }
            }
        }

        // assistant pages, grouped by what they are for
        SettingsHeading("Assistant", "")
        Column(Modifier.fillMaxWidth()) {
            Text("AI", style = LabelStyle, modifier = Modifier.padding(top = 6.dp, bottom = 2.dp))
            Rule()
            SettingsRow("", "Model & performance", "Load, switch, download, memory, phone temperature", true) { onOpen(Screen.Model) }
            SettingsRow("", "Style & prompt", "Your own instructions, creativity", true) { onOpen(Screen.Prompt) }
            Text("Personalization", style = LabelStyle, modifier = Modifier.padding(top = 18.dp, bottom = 2.dp))
            Rule()
            SettingsRow("", "Personality", "Universal, Teacher, Friend, Brother, Coder and 5 more", true) { onOpen(Screen.Personality) }
            SettingsRow("", "Prompts & personalities", "Saved prompts and your own personalities", true) { onOpen(Screen.Library) }
            Text("Memory and files", style = LabelStyle, modifier = Modifier.padding(top = 18.dp, bottom = 2.dp))
            Rule()
            SettingsRow("", "Memory Bank", if (memories.isEmpty()) "Nothing learned yet. You can see and delete everything." else "${memories.size} remembered, you can delete any", true) { onOpen(Screen.Memory) }
            SettingsRow("", "My files", if (docs.isEmpty()) "Add files to chat with them" else "${docs.size} file${if (docs.size == 1) "" else "s"} you can chat with", true) { onOpen(Screen.Files) }
            Text("Look and sound", style = LabelStyle, modifier = Modifier.padding(top = 18.dp, bottom = 2.dp))
            Rule()
            SettingsRow("", "Appearance", "Colour palette, theme, effects", true) { onOpen(Screen.Appearance) }
            SettingsRow("", "Voice & actions", "Speech, auto-listen, alarms, calendar", true) { onOpen(Screen.VoiceSettings) }
            Text("Privacy and storage", style = LabelStyle, modifier = Modifier.padding(top = 18.dp, bottom = 2.dp))
            Rule()
            SettingsRow("", "Vault & privacy", "Fingerprint lock, block screenshots, hide previews", true) { onOpen(Screen.Vault) }
            SettingsRow("", "Storage & backup", "Export, encrypted backup, restore", true) { onOpen(Screen.Storage) }
        }

        // your 11 items, in order
        SettingsHeading("About & support", "")
        Column(Modifier.fillMaxWidth()) {
            Rule()
            SettingsRow("01", "About", "About, how to use, FAQ, security, AI disclaimer", false) { onInfo("about") }
            SettingsRow("02", "Privacy Policy", "What stays on your phone", false) { onInfo("privacy") }
            SettingsRow("03", "Terms", "Terms and Conditions in full", false) { onInfo("terms") }
            SettingsRow("04", "Licenses", "Open-source, model licences, acknowledgments", false) { onInfo("licenses") }
            SettingsRow("05", "Data collection info", "Short answer: none is collected", false) { onInfo("data") }
            SettingsRow("06", "Delete My Data", "Erase chats, memory, files and caches here", false, danger = true) { confirmDelete = true }
            SettingsRow("07", "Contact Support", "Write to us", false) {
                if (!ctx.sendMail(Actions.SUPPORT_EMAIL, "${Actions.APP_NAME} support", "")) vm.notice.value = "No support email is set. Add SUPPORT_EMAIL in core/Actions.kt."
            }
            SettingsRow("08", "Rate", "Tell others it helped", false) {
                if (!ctx.openPlayStore()) vm.notice.value = "Google Play is not available on this phone."
            }
            SettingsRow("09", "Share", "Send ${Actions.APP_NAME} to a friend", false) { ctx.shareText("${Actions.APP_NAME}, a private AI assistant that runs on your phone. ${Actions.STORE_URL}".trim()) }
            SettingsRow("10", "Check for Updates", "Opens the Google Play page", false) {
                if (!ctx.openPlayStore()) vm.notice.value = "Google Play is not available on this phone."
            }
            SettingsRow("11", "Report a Bug", "Email with phone details filled in", false) {
                val body = "What happened:\n\n\n---\nApp ${Actions.VERSION_NAME}, Android ${Build.VERSION.RELEASE}, ${Build.MANUFACTURER} ${Build.MODEL}\n" +
                    "Model: ${st.modelName ?: "none"}, context ${st.nCtx}, threads ${st.threads}, quick answers ${st.quickAnswers}, fast cores ${st.fastCores}\n(No chats are included.)"
                if (!ctx.sendMail(Actions.BUG_REPORT_EMAIL.ifBlank { Actions.SUPPORT_EMAIL }, "${Actions.APP_NAME} bug report", body)) vm.notice.value = "No bug report email is set. Add BUG_REPORT_EMAIL in core/Actions.kt."
            }
        }
        Column(Modifier.fillMaxWidth().padding(top = 34.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(Actions.FOUNDER_LINE, style = AccentStyle, fontSize = 18.sp)
            Text("${Actions.APP_NAME} ${Actions.VERSION_NAME} · Private · On-device", color = Ax.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        }
    }
    val upd = vm.updateResult.collectAsStateWithLifecycle().value
    if (upd != null) androidx.compose.material3.AlertDialog(
        onDismissRequest = { vm.clearUpdateResult() }, containerColor = Ax.Surface, titleContentColor = Ax.Text, textContentColor = Ax.Muted,
        title = { Text("Updates", style = HeadStyle, fontSize = 24.sp) },
        text = { Text(upd.message) },
        confirmButton = {
            if (upd.url != null) androidx.compose.material3.TextButton({ vm.clearUpdateResult(); if (!ctx.openUrl(upd.url)) vm.notice.value = "No browser found." }) { Text("Download", color = Ax.Accent, fontWeight = FontWeight.Bold) }
            else androidx.compose.material3.TextButton({ vm.clearUpdateResult() }) { Text("OK", color = Ax.Accent, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { if (upd.url != null) androidx.compose.material3.TextButton({ vm.clearUpdateResult() }) { Text("Later", color = Ax.Text) } },
    )
    if (confirmDelete) Confirm("Delete everything?",
        "Deleted: every chat, memory, file passage, setting, cached and resume file, and models downloaded inside ${Actions.APP_NAME}.\n\nNot deleted: a model file you picked yourself, and any export or backup you saved outside ${Actions.APP_NAME} (Downloads, cloud, email). Delete those yourself.\n\nThis cannot be undone.",
        "Delete all", { confirmDelete = false }) { vm.deleteAllData() }
}

// ---------------------------------------------------------------- AI settings pages

@Composable
fun PersonalityScreen(vm: AppViewModel, onBack: () -> Unit) {
    val st = vm.settings.collectAsStateWithLifecycle().value
    Page("Personality", onBack) {
        Text("How should ArshX talk?", style = HeadStyle, fontSize = 28.sp)
        for (p in Personas.all) {
            Row(Modifier.fillMaxWidth().glass().clickable(role = Role.RadioButton) { vm.setPersonality(p.id) }.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(p.name, fontWeight = FontWeight.Bold)
                    Text(p.blurb, color = Ax.Muted, fontSize = 13.sp)
                }
                Text(if (st.personality == p.id) "●" else "○", color = Ax.Accent, fontSize = 18.sp)
            }
        }
        for (c in vm.prompts.collectAsStateWithLifecycle().value.filter { it.kind == 1 }) {
            Row(Modifier.fillMaxWidth().glass().clickable(role = Role.RadioButton) { vm.setPersonality("custom:${c.id}") }.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(c.name, fontWeight = FontWeight.Bold)
                    Text(c.text, color = Ax.Muted, fontSize = 13.sp, maxLines = 2)
                }
                Text(if (st.personality == "custom:${c.id}") "●" else "○", color = Ax.Accent, fontSize = 18.sp)
            }
        }
        Text("A personality changes the instructions ArshX is given. It applies to your next message.", color = Ax.Muted, fontSize = 12.sp)
    }
}

@Composable
fun PromptScreen(vm: AppViewModel, onBack: () -> Unit) {
    val st = vm.settings.collectAsStateWithLifecycle().value
    val mem = vm.memories.collectAsStateWithLifecycle().value
    var draft by remember(st.custom) { mutableStateOf(st.custom) }
    var showFull by remember { mutableStateOf(false) }
    Page("Style & prompt", onBack) {
        Text("YOUR INSTRUCTIONS", style = LabelStyle)
        Field(draft, { if (it.length <= 600) draft = it }, "For example: answer in simple English, or explain things as if I am a beginner.", 100)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            MetalButton("Save", { vm.setCustom(draft); vm.notice.value = "Saved." }, enabled = draft != st.custom)
            GlassChip("Reset", { draft = ""; vm.setCustom("") })
            Text("${draft.length}/600", color = Ax.Muted, fontSize = 12.sp)
        }
        SwitchRow("Haiku mode", "Every answer arrives as a short haiku.", st.haiku, vm::setHaiku)
        SwitchRow("Use saved memories", "Adds the memories you approved to the instructions.", st.useMemory, vm::setUseMemory)
        Text("CREATIVITY", style = LabelStyle)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((n, v) in listOf("Precise" to 0.3f, "Balanced" to 0.7f, "Creative" to 1.0f)) GlassChip(n, { vm.setTemp(v) }, selected = abs(st.temp - v) < 0.05f)
        }
        GlassChip(if (showFull) "Hide full instructions" else "Show full instructions", { showFull = !showFull })
        if (showFull) Text(buildSystem(st, mem.map { it.text }), fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = Ax.Muted)
    }
}

@Composable
fun MemoryScreen(vm: AppViewModel, onBack: () -> Unit) {
    val st = vm.settings.collectAsStateWithLifecycle().value
    val mem = vm.memories.collectAsStateWithLifecycle().value
    var draft by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    Page("Memory Bank", onBack) {
        Text("What ArshX remembers", style = HeadStyle, fontSize = 28.sp)
        Text(if (st.learn) "ArshX notices simple facts you tell it about yourself (your name, your work, what you like) and asks before saving. Everything stays on this phone and you can delete any note." else "Learn from me is off. ArshX only remembers what you save yourself.", color = Ax.Muted, fontSize = 13.sp)
        SwitchRow("Learn from me", "Notices facts you state, like your name or business.", st.learn, vm::setLearn)
        SwitchRow("Ask before saving", "ArshX shows what it noticed and saves it only if you tap Save. Health, religion, politics, money and contact details are never picked up.", st.learnAsk, vm::setLearnAsk)
        SwitchRow("Use memories in replies", "Turn off to keep them saved but unused.", st.useMemory, vm::setUseMemory)
        Row(Modifier.fillMaxWidth().glass(RoundedCornerShape(22.dp)).padding(start = 18.dp, top = 6.dp, bottom = 6.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                if (draft.isEmpty()) Text("Add a note to remember", color = Ax.Muted)
                BasicTextField(draft, { if (it.length <= 300) draft = it }, textStyle = TextStyle(color = Ax.Text, fontSize = 16.sp), cursorBrush = SolidColor(Ax.Text), modifier = Modifier.fillMaxWidth())
            }
            GlassChip("Save", { vm.addMemory(draft, null); draft = "" }, enabled = draft.isNotBlank())
        }
        if (mem.isEmpty()) Text("Nothing saved yet. Tap Remember under a reply in a chat, or type /remember followed by a note.", color = Ax.Muted)
        for (m in mem) {
            Row(Modifier.fillMaxWidth().glass(RoundedCornerShape(18.dp)).padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(34.dp).background(Ax.Signal), contentAlignment = Alignment.Center) { Text("•", color = Ax.OnSignal, fontWeight = FontWeight.Bold) }
                Text(m.text, Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 8.dp))
                Box(Modifier.size(48.dp).clickable(role = Role.Button) { vm.deleteMemory(m.id) }.semantics { contentDescription = "Delete memory" }, contentAlignment = Alignment.Center) { Text("✕", color = Ax.Muted) }
            }
        }
        if (mem.isNotEmpty()) GlassChip("Forget everything", { confirm = true })
    }
    if (confirm) Confirm("Forget everything?", "All saved memories will be deleted from this phone.", "Forget", { confirm = false }) { vm.clearMemories() }
}

@Composable
fun AppearanceScreen(vm: AppViewModel, onBack: () -> Unit) {
    val st = vm.settings.collectAsStateWithLifecycle().value
    Page("Appearance", onBack) {
        Text("Theme", style = LabelStyle)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((n, v) in listOf("System" to 0, "Dark" to 1, "Light" to 2)) GlassChip(n, { vm.setTheme(v) }, selected = st.theme == v)
        }
        Text("Colour palette", style = LabelStyle, modifier = Modifier.padding(top = 8.dp))
        Text("Calm is the default: warm white with green by day, Midnight navy at night.", color = Ax.Muted, fontSize = 13.sp)
        for (i in PALETTE_NAMES.indices) {
            val sel = st.palette == i
            Row(
                Modifier.fillMaxWidth().glass().clickable(role = Role.RadioButton) { vm.setPalette(i) }.heightIn(min = 56.dp).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(24.dp).background(PALETTE_SWATCH[i], CircleShape))
                Text(PALETTE_NAMES[i], fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(start = 14.dp))
                if (sel) Text("Selected", color = Ax.Accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
        Text("Text size", style = LabelStyle, modifier = Modifier.padding(top = 8.dp))
        Text("Added on top of Android's own font size setting.", color = Ax.Muted, fontSize = 13.sp)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((n, v) in listOf("Small" to 0.9f, "Normal" to 1.0f, "Large" to 1.15f, "Extra large" to 1.3f)) GlassChip(n, { vm.setTextScale(v) }, selected = abs(st.textScale - v) < 0.02f)
        }
        SwitchRow("Reduce effects", "Stops the orb animation and uses a simpler background. Saves battery on older phones.", st.reduceEffects, vm::setReduce)
    }
}

@Composable
fun StorageScreen(vm: AppViewModel, l: Launchers, onBack: () -> Unit) {
    val notice = vm.notice.collectAsStateWithLifecycle().value
    val st = vm.settings.collectAsStateWithLifecycle().value
    var stats by remember { mutableStateOf<Stats?>(null) }
    var askPass by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    LaunchedEffect(notice) { stats = vm.stats() }
    Page("Storage & backup", onBack) {
        Column(Modifier.fillMaxWidth().glass().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("ON THIS PHONE", style = LabelStyle)
            Text(stats?.let { "${it.chats} chats · ${it.messages} messages · ${it.memories} memories · %.1f KB".format(it.dbBytes / 1024.0) } ?: "Counting…")
            Text(stats?.let { "Resume cache: %.1f MB".format(it.resumeBytes / 1048576.0) } ?: "", color = Ax.Muted, fontSize = 12.sp)
            Text("Your model file is never copied by ArshX. It stays where you chose it.", color = Ax.Muted, fontSize = 12.sp)
        }
        SwitchRow("Instant chat resume (not encrypted)", "Saves the model's working memory for your 2 newest chats so they reopen fast. These files are not encrypted and can contain parts of your chats. Off by default; turning it off deletes them.", st.instantResume, vm::setInstantResume)
        GlassChip("Clear resume cache", { vm.clearResumeCache() })
        MetalButton("Export chats as text", l.exportMarkdown, Modifier.fillMaxWidth())
        MetalButton("Back up everything", { askPass = true }, Modifier.fillMaxWidth())
        MetalButton("Restore a backup", l.restore, Modifier.fillMaxWidth())
        Text("A backup holds chats, memories and settings, not the model. You can protect it with a passphrase; without one it is not encrypted, so keep it somewhere private.", color = Ax.Muted, fontSize = 12.sp)
        GlassChip("Delete all chats", { confirm = true })
    }
    if (askPass) PassDialog("Protect the backup?", "Choose a passphrase to encrypt it, or leave this empty for no encryption. If you forget the passphrase, the backup cannot be opened.", "Choose file", { askPass = false }, allowEmpty = true) { p ->
        vm.backupPass = p.ifEmpty { null }; l.backup()
    }
    if (confirm) Confirm("Delete all chats?", "Every chat will be deleted from this phone. Memories and settings are kept.", "Delete", { confirm = false }) { vm.clearChats() }
}

// ---------------------------------------------------------------- info pages (offline, written for normal people)

/** One info page: title, the sections of text, and the pages it links to (only the About hub has links). */
private class Info(val title: String, val sections: List<Pair<String, String>>, val links: List<Pair<String, String>> = emptyList())

private fun infoPage(key: String): Info {
    val app = Actions.APP_NAME
    val mail = Actions.SUPPORT_EMAIL
    val web = Actions.WEBSITE_URL
    return when (key) {
        "guide" -> Info("How to use $app", listOf(
            "1. Get a model" to "$app is the app; the model is the brain. Open the menu (swipe from the left edge, or tap the menu button), choose Model Loader, then tap Download next to a model. Start with Qwen2.5 1.5B (1.1 GB). It is fast and works on most phones. Keep Wi-Fi only on, because the files are big. You can also pick a .gguf file that is already on your phone.",
            "2. Load it" to "On the Model screen tap Load model and wait until the top of the Home screen says Ready. Loading takes a little while the first time. With Auto-load on (Settings), the last model loads by itself when the app starts.",
            "3. Chat" to "Type in the bar at the bottom and tap the arrow. Your reply is written word by word. Tap Stop if you want to cut it short. Long-press or tap the Copy button on a code block to copy it. Tap the three dots in a chat to export it as text or PDF.",
            "4. Home shortcuts" to "Voice lets you talk instead of typing. Files lets you add documents to ask about. Prompts holds your saved commands. Briefing gives a short summary of your day.",
            "5. Personality and style" to "Settings, Personality has 9 voices such as Teacher, Coder and Friend. Settings, Style & prompt lets you write your own standing instructions, for example: always answer in short points.",
            "6. Memory Bank" to "If Learn from me is on, $app notices simple facts you tell it and asks before saving, like your name, city, work or tech stack, and uses them in every new chat. Open Settings, Memory Bank to read, edit or delete anything. Nothing there is hidden and none of it leaves your phone.",
            "7. My files" to "Settings, My files lets you add text or PDF files. Then you can ask questions about them and $app answers from those files.",
            "8. Voice" to "Tap the microphone to talk instead of typing. In Settings, Voice & actions you can turn on spoken replies, change the speech speed, and allow commands such as setting an alarm or timer. $app always asks you to confirm before it does something.",
            "9. Make it fast" to "Settings, Model & performance: choose Swift, Balanced or Deep, and tap Auto-tune my phone once. Smaller models are faster. Close heavy apps, keep the phone cool, and avoid models above 4B on a phone.",
            "10. Keep it private" to "Settings, Vault & privacy: turn on the fingerprint lock, and Block screenshots and hide in recent apps. Your chats are stored in an encrypted database.",
            "11. Back up" to "Settings, Storage & backup: make a backup file (you can protect it with a passphrase) and restore it on a new phone. Models are not part of the backup.",
        ), listOf("FAQ" to "faq", "Troubleshooting" to "fix"))

        "faq" -> Info("Questions and answers", listOf(
            "Does $app need the internet?" to "No. Chatting runs on your phone. The internet is used only if you tap Download in the Model screen. Voice input and spoken replies use your phone's speech service, which may use the internet unless offline voice packs are installed. Strict Offline Mode blocks downloads and allows only on-device speech recognition.",
            "Does anyone see my chats?" to "No. Chats stay on your phone in an encrypted database. $app has no account, no ads and no analytics.",
            "Why is it slower than ChatGPT?" to "A cloud service runs on big servers. $app runs on your phone's processor, so it is slower and the model is smaller. The trade is full privacy and no internet.",
            "Can I type maths or conversions?" to "Yes. Type 12*(3+4), 15% of 200 or 5 km in miles and ArshX answers instantly and exactly, even without a model.",
            "Which model should I use?" to "Qwen2.5 1.5B is the best start for most phones. Qwen3 1.7B can think before it answers. Qwen2.5 3B is smarter but slower and needs more free RAM. Models above 4B will crash Android because of RAM limits.",
            "Why does an answer sometimes look wrong?" to "Small models make mistakes and can invent facts. Check anything important. See the AI Disclaimer.",
            "What is the Memory Bank?" to "Facts you told $app, like your name. They are added to the start of each new chat so the AI knows you. You can delete them any time.",
            "Can I use my own model?" to "Yes. Any chat model in GGUF format that fits your phone. Tap the file button on the Model screen. The model's own licence applies to you.",
            "How do I delete everything?" to "Settings, Delete My Data. It erases chats, memories, files, settings, caches and models you downloaded inside $app. A model file you picked yourself is not touched.",
            "Why does the model unload when I leave the app?" to "When Android is short of memory and $app is in the background, an idle model is unloaded so the app is not killed. With Auto-load on, it loads again when you return.",
        ))

        "fix" -> Info("Troubleshooting", listOf(
            "The model will not load" to "Check that the file ends in .gguf and finished downloading. Free some RAM by closing other apps. Try a smaller model. If the Model screen shows a red memory warning, believe it.",
            "The app is slow or the phone gets hot" to "Use the Swift profile, tap Auto-tune my phone, pick a smaller model, and let the phone cool. Long chats get slower: start a new chat.",
            "The download stops or fails" to "Check your connection. If Wi-Fi only is on, connect to Wi-Fi. You need free space of about the file size plus 300 MB. Tap Download again to restart it.",
            "The reply stops in the middle" to "The context is full or the model ran out of memory. Start a new chat, or choose the Deep profile if your phone has plenty of RAM.",
            "I forgot to unlock / the fingerprint does not work" to "The lock uses your phone's own screen lock. If the phone has no screen lock set, the vault turns itself off.",
            "I lost my chats after restoring" to "A backup contains chats, memories and settings, not the model. If you set a passphrase you must use the same one.",
            "Nothing helps" to "Open Settings, Report a Bug. The email fills in your phone and model details and never includes your chats. Support: $mail.",
        ))

        "security" -> Info("Security explained", listOf(
            "Encrypted database" to "Chats, memories and file passages are stored with SQLCipher (AES-256). The key is a random secret locked inside the Android Keystore of this phone. Without the phone, the database file cannot be read.",
            "Fingerprint or screen lock" to "Optional. Vault & privacy asks for your fingerprint or screen lock when you open $app. Android does the check. $app never sees your fingerprint.",
            "Block screenshots and recents" to "Optional. Screenshots and screen recording show a black screen, and the recent-apps list shows no preview of $app.",
            "No backups to the cloud" to "Android cloud backup is turned off for $app. Your data only leaves the phone if you export or back up on purpose.",
            "What is not encrypted" to "Settings, the optional resume files (off by default; they can contain parts of your chats), and the exports or backups you create unless you give a backup a passphrase. Models you download or pick are not encrypted. The vault lock is an app lock and a screen-privacy feature; it does not protect a phone that is rooted or already infected.",
            "Network" to "The only network requests $app itself makes are the model download you start yourself (to huggingface.co). Check for Updates and Rate only open the Google Play page. No chat text is included. Strict Offline Mode (Settings, Vault & privacy) turns downloads off and allows only on-device speech recognition. $app cannot control Android or other apps.",
            "Model downloads" to "After a download, $app checks the file size and that it is a real GGUF file, then shows the start of its SHA-256 fingerprint so you can compare it with the Hugging Face page. A pinned fingerprint check is planned.",
        ))

        "perms" -> Info("Permissions explained", listOf(
            "Internet" to "Only for a model download that you start. Not used for chatting.",
            "Microphone" to "Only while you tap to talk. Android asks first. $app does not keep your audio. Speech recognition may use your phone's speech service; the voice screen tells you if it is offline.",
            "Calendar (read)" to "Optional. Only if you want today's events in your briefing.",
            "Alarms and timers" to "Used only after you confirm an alarm or timer command.",
            "Fingerprint / screen lock" to "Used for the optional app lock. Android does the check.",
            "Notifications from downloads" to "Android shows the progress of a model download. Nothing else sends notifications.",
        ))

        "new" -> Info("What's new", listOf(
            "2.5.2" to "Light is now the default look for new installs (you can still choose Dark or Auto). Fixed two small code errors found while building.",
            "2.5.1" to "Chat safety fix: the chat list re-reads saved messages after every reply, so an answer always appears without leaving the chat.",
            "2.5.0" to "Final audit. Summary and Key points open the chat when the answer is ready (with progress on the Files screen). Rate and Check for Updates open the Google Play page, so the app makes no update request of its own. Privacy text updated to match.",
            "2.4.0" to "Light and Dark themes (Settings or Appearance: System, Dark, Light). My files: Ask, Summary and Key points for each file, and the chat keeps answering from that file. Long files are read part by part. Safer model downloads and imports. Smaller, faster app code and Android 15/16 screen and memory-page fixes.",
            "2.2.0" to "Press and hold any message for a menu: Copy, Select text, Edit and resend, Regenerate, Remember, Report. The chat screen no longer shows buttons under messages. The official ARSHX logo is now the app icon and appears in the menu, on Home, in chat and on the lock screen. New default theme Ronin (black, crimson and white).",
            "2.1.0" to "New Home: clean top bar, a model card that always shows what is loaded, four shortcuts (Voice, Files, Prompts, Briefing) and your recent chats. No greeting and no suggestion cards. New default theme, Aqua. Translator removed. Menu icons fixed.",
            "2.0.0" to "Real update check (Settings, Check for Updates) for people who install the APK. If the app closes unexpectedly it leaves a short error note you can email to the developer. Code in answers is colour-highlighted, and you can select and copy any part of an answer. One-tap recommended model download on Home.",
            "1.5.0" to "Speaks Llama 3, Gemma, Mistral and Phi-3 prompt formats as well as Qwen. Two new downloads: Qwen2.5 Coder 1.5B and Llama 3.2 3B. Instant calculator, percentages and unit conversion with no AI needed. Edit and resend your last message. New logo.",
            "1.4.0" to "Privacy and safety update. Ask before remembering, Report an AI answer, Strict Offline Mode, safer restore, key-recovery fix, resume files off by default, text size, Jump to latest, clearer model status.",
            "1.3.1" to "Cleaner Home screen with chats visible sooner. New About & Legal pages: How to use, FAQ, Troubleshooting, Security, Permissions, AI Disclaimer, Acknowledgments and full Terms and Privacy. Old Signal palette removed.",
            "1.3.0" to "The Calm redesign: light with Parrot Green, dark Midnight, rounded cards, new Home, Chat, menu and Settings. Idle model unloads when Android needs memory.",
            "1.2.2" to "Encrypted database, screenshot block, in-app model downloader, 4 more colour palettes, swipe-from-left menu, pinned Stop button, Memory Bank learns your tech stack.",
            "1.2.1" to "Faster loading, memory advisor, 10 personalities, Swift/Balanced/Deep profiles, chat export, auto-delete old chats.",
            "1.2.0" to "Voice, files, backup and the first Memory Bank.",
        ))

        "ai" -> Info("AI Disclaimer", listOf(
            "It is a language model" to "$app writes answers by predicting words. It does not look things up and does not understand like a person. It can be confidently wrong, outdated, biased or make things up.",
            "Not professional advice" to "Do not rely on answers for medical, legal, financial, safety or emergency decisions. Ask a qualified person. In an emergency call your local emergency number.",
            "Check important facts" to "Always verify names, numbers, quotes and code before you use them.",
            "Small models on a phone" to "Models that fit on a phone are much smaller than cloud AI. Expect more mistakes, especially in maths, facts and long reasoning.",
            "Report a bad answer" to "Press and hold an answer, then tap Report, to tell the developer about harmful, unsafe, false or offensive output. It opens your email app so you can read everything before you send it.",
            "Your responsibility" to "You are responsible for how you use the answers. Nothing here removes rights you have under the law.",
        ))

        "thanks" -> Info("Acknowledgments", listOf(
            "llama.cpp and ggml" to "The engine that runs the model on your phone. By Georgi Gerganov and the ggml community. MIT License.",
            "Qwen models" to "The Qwen team at Alibaba Cloud made the Qwen2.5 and Qwen3 models offered in the downloader. Thank you for sharing them.",
            "Hugging Face" to "Hosts the model files you can download.",
            "SQLCipher" to "Zetetic LLC and the SQLCipher community. Encrypts your chat database.",
            "Android, Kotlin and Jetpack" to "Google and JetBrains. Jetpack Compose, Room, DataStore, Biometric and Material.",
            "Inter Tight font" to "The Inter Project Authors, SIL Open Font License 1.1.",
            "You" to "Thank you for choosing a private, offline AI. Made by ${Actions.FOUNDER}, CartoniQ.",
        ))

        "privacy" -> Info("Privacy Policy", listOf(
            "Summary" to "Your chats, memories and settings stay on your phone. $app has no account, no ads, no analytics and no tracking. Your typed chats are never sent anywhere by the app. Last updated for version ${Actions.VERSION_NAME}.",
            "Who we are" to "$app is made by ${Actions.FOUNDER} (CartoniQ). Website: $web. Contact: $mail.",
            "What is stored on your phone" to "Chats and memories in an encrypted database (key locked in the Android Keystore). Your settings. Text passages from files you add. Saved prompts. The list of models you added or downloaded. Access to the model files you chose. Optional resume files that speed up reopening a chat (off by default and not encrypted).",
            "What we collect" to "Nothing. The developer receives no data from the app. There are no servers that store your chats.",
            "Network use" to "The only network request $app makes is a model download that you start yourself. Check for Updates and Rate just open the Google Play page. It asks huggingface.co for a model file. Hugging Face may see your IP address and request details, as any website would. No chat text is sent. In Strict Offline Mode the app makes no download requests.",
            "Backups and exports" to "A backup or export is a file you create. A backup is plain readable text unless you protect it with a passphrase; a passphrase-protected backup cannot be recovered if you forget the passphrase. Delete My Data does not delete files you exported or backed up elsewhere.",
            "Reporting an AI answer" to "Report on an answer opens your email app with the reason and, only if you leave it ticked, that one reply. Nothing is sent until you press send there. $app has no reporting server.",
            "Memory" to "Learn from me asks before it saves a fact, and never picks up topics such as health, religion, politics, money or contact details by itself. You can edit or delete memories at any time.",
            "Permissions" to "Internet (model download), microphone (only when you talk), calendar read (optional briefing), alarms (after you confirm), biometric (optional lock). See Permissions explained.",
            "Speech" to "Voice input may use your phone's speech service. Depending on your phone, audio may be processed by that service's provider unless an offline language pack is installed. $app does not store audio.",
            "Sharing" to "Nothing is shared by $app. Exports, backups, the Share button and the email buttons only send what you choose. A bug report email contains the app version, Android version, device model and model settings, never your chats.",
            "Children" to "$app is a general-purpose AI tool and is not designed for young children. A parent should supervise use.",
            "Your control" to "You can read, edit and delete Memory Bank items, delete chats, and use Settings, Delete My Data to erase everything $app stores. Uninstalling the app removes its data.",
            "Changes" to "If this policy changes it will be updated in the app and on the website.",
            "Contact" to "Questions about privacy: $mail.",
        ))

        "terms" -> Info("Terms and Conditions", listOf(
            "1. Acceptance" to "By using $app you agree to these terms. If you do not agree, please do not use the app.",
            "2. What $app is" to "A free tool that runs an AI model on your phone. It is made by ${Actions.FOUNDER} (CartoniQ).",
            "3. Your model" to "You supply or download the model. The model has its own licence and terms. For example, at the time of writing Qwen2.5 1.5B and Qwen3 1.7B are published under Apache 2.0, while Qwen2.5 3B uses the Qwen Research License, which limits commercial use. Always read the licence on the model's Hugging Face page.",
            "4. AI answers" to "Answers may be wrong, incomplete, outdated or inappropriate. See the AI Disclaimer. You use the answers at your own risk.",
            "5. Acceptable use" to "Do not use $app to break the law, harm others, create malware, harass, or deceive people. You are responsible for what you ask for and what you do with the answers.",
            "6. Your content" to "Your chats, memories and files belong to you and stay on your device. We do not claim any rights over them.",
            "7. No warranty" to "$app is provided as is, without any warranty of any kind. We do not promise it is error-free, always available or fit for a particular purpose.",
            "8. Limit of liability" to "To the extent allowed by law (your legal rights as a consumer are not affected), the developer is not liable for any loss or damage from using $app, including loss of data. Make backups of anything important.",
            "9. Open source" to "Parts of $app use open-source software under their own licences. See Licenses and Acknowledgments.",
            "10. Changes" to "These terms may change in new versions of the app.",
            "11. Contact" to "Questions: $mail.",
        ))

        "licenses" -> Info("Licenses", listOf(
            "llama.cpp and ggml" to "MIT License. Copyright the ggml authors. The full text is in the project at app/src/main/cpp/llama.cpp/LICENSE.",
            "SQLCipher for Android" to "BSD-style licence. Copyright (c) Zetetic LLC. The licence text is published at zetetic.net/sqlcipher/license and ships with the library.",
            "Kotlin, AndroidX, Jetpack Compose, Room, DataStore, Biometric" to "Apache License 2.0. Copyright JetBrains and The Android Open Source Project.",
            "Inter Tight font" to "SIL Open Font License 1.1. Copyright The Inter Project Authors. Bundled inside $app.",
            "Models" to "Not part of $app. Each model has its own licence, shown on its Hugging Face page. Qwen2.5 1.5B and Qwen3 1.7B were published under Apache 2.0 and Qwen2.5 3B under the Qwen Research License when this version was written. Please check the current licence yourself.",
        ))

        "data" -> Info("Data collection info", listOf(
            "Collected by $app" to "Nothing. No analytics, crash reporting, advertising IDs or tracking.",
            "Stored on this phone" to "Chats, memories and file passages (encrypted database), settings (not encrypted), saved prompts, the list of models, access to the model files you chose, and optional resume files (off by default, not encrypted).",
            "Leaves the phone only if you choose" to "Exports, backups, Share, and the email buttons in Settings. Bug report emails include the app version, Android version, device model and model settings, never your chats, and you can read the email before sending.",
            "Network" to "A model download you start yourself asks huggingface.co for a file. Nothing else. Check for Updates and Rate only open the Google Play page. Strict Offline Mode switches downloads off.",
            "Speech" to "Speech recognition may use your phone's speech service, which can send audio to its provider unless an offline language pack is installed. $app itself never stores your audio.",
        ))

        else -> Info("About $app", listOf(
            app to "A private AI assistant that runs on your phone, with no account and no internet needed to chat. Version ${Actions.VERSION_NAME}.",
            "Made by" to "${Actions.FOUNDER}, CartoniQ. Website: $web",
            "Engine" to "llama.cpp. Your model file is read on your phone and is never uploaded.",
            "Honest limits" to "A model on a phone is slower and less capable than cloud AI. It can make mistakes. Models above 4B can crash Android because of RAM limits.",
            "Support" to "Email $mail or use Settings, Report a Bug.",
        ), listOf(
            "How to use $app" to "guide", "Questions and answers" to "faq", "Troubleshooting" to "fix", "Security explained" to "security",
            "Permissions explained" to "perms", "What's new" to "new", "AI Disclaimer" to "ai", "Acknowledgments" to "thanks",
        ))
    }
}

@Composable
fun InfoScreen(key: String, onBack: () -> Unit, onOpen: (String) -> Unit = {}) {
    val ctx = LocalContext.current
    val info = remember(key) { infoPage(key) }
    Page(info.title, onBack) {
        for ((h, b) in info.sections) {
            Column(Modifier.fillMaxWidth().glass().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(h, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(b, lineHeight = 22.sp, color = Ax.Text)
            }
        }
        if (info.links.isNotEmpty()) {
            Text("More", style = LabelStyle, modifier = Modifier.padding(top = 10.dp))
            for ((label, target) in info.links) {
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).glass().clickable(role = Role.Button) { onOpen(target) }.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(label, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    LineIcon("chevron", Ax.Muted, 18.dp)
                }
            }
        }
        if (key == "guide" || key == "faq" || key == "fix") {
            Text("Still stuck? Email ${Actions.SUPPORT_EMAIL}", color = Ax.Muted, fontSize = 13.sp)
        }
        val url = when (key) { "privacy" -> Actions.PRIVACY_URL; "terms" -> Actions.TERMS_URL.ifBlank { Actions.WEBSITE_URL }; else -> "" }
        if (url.isNotBlank()) MetalButton("Open online version", { ctx.openUrl(url) }, Modifier.fillMaxWidth())
    }
}

@Composable
fun VoiceSettingsScreen(vm: AppViewModel, onBack: () -> Unit) {
    val st = vm.settings.collectAsStateWithLifecycle().value
    val note = remember { vm.voiceNote() }
    Page("Voice & actions", onBack) {
        SwitchRow("Voice features", "Turns the microphone button and spoken replies on or off. Nothing listens unless you tap the mic.", st.voiceOn, vm::setVoiceOn)
        Text("SPEECH SPEED", style = LabelStyle)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((n, v) in listOf("Slow" to 0.8f, "Normal" to 1.0f, "Fast" to 1.25f)) GlassChip(n, { vm.setSpeechRate(v) }, selected = abs(st.speechRate - v) < 0.05f)
        }
        SwitchRow("Auto-listen after replies", "After ArshX finishes speaking it listens again, so you can keep talking. Tap the button to interrupt.", st.autoListen, vm::setAutoListen)
        Column(Modifier.fillMaxWidth().glass().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("PRIVACY OF VOICE", style = LabelStyle)
            Text(note, lineHeight = 22.sp)
            Text("Spoken replies use your phone's text-to-speech engine. ArshX picks an offline voice when one is installed, but some voices need the internet. You can check your engine in Android settings, Text-to-speech.", color = Ax.Muted, fontSize = 13.sp)
        }
        Column(Modifier.fillMaxWidth().glass().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("CONFIRMED ACTIONS", style = LabelStyle)
            Text("Say or type things like:")
            Text("“set an alarm for 6:30 am”\n“start a 10 minute timer”\n“add a meeting tomorrow at 3 pm to my calendar”", color = Ax.Muted, lineHeight = 22.sp)
            Text("ArshX shows what it will do and waits for you to confirm, by tapping Confirm or saying yes. Commands are understood in English only and work without the model. Calendar events open your calendar app so you can save them there.", color = Ax.Muted, fontSize = 13.sp)
        }
    }
}
