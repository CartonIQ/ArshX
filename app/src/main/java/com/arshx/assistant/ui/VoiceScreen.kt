package com.arshx.assistant.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshx.assistant.AppViewModel
import com.arshx.assistant.engine.ModelState
import com.arshx.assistant.engine.Personas
import com.arshx.assistant.voice.VoiceState
import kotlin.math.sin

@Composable
fun VoiceScreen(vm: AppViewModel, l: Launchers, onBack: () -> Unit, onSettings: () -> Unit, onModel: () -> Unit) {
    val ctx = LocalContext.current
    val vs = vm.voiceState.collectAsStateWithLifecycle().value
    val level = vm.voiceLevel.collectAsStateWithLifecycle().value
    val heard = vm.voiceHeard.collectAsStateWithLifecycle().value
    val reply = vm.voiceReply.collectAsStateWithLifecycle().value
    val st = vm.settings.collectAsStateWithLifecycle().value
    val ms = vm.modelState.collectAsStateWithLifecycle().value
    val pending = vm.pending.collectAsStateWithLifecycle().value
    val note = remember { vm.voiceNote() }
    var denied by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { vm.voiceOpened(); onDispose { vm.voiceClosed() } }

    val tap: () -> Unit = {
        if (l.micGranted()) { denied = false; vm.voiceTap() }
        else l.requestMic { ok -> if (ok) { denied = false; vm.voiceTap() } else { denied = true } }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).glass(CircleShape).clickable(role = Role.Button, onClick = onBack).semantics { contentDescription = "Back" }, contentAlignment = Alignment.Center) {
                Text("‹", fontSize = 26.sp)
            }
            Text("VOICE · ${Personas.byId(st.personality).name}".uppercase(), style = LabelStyle)
            Spacer(Modifier.width(44.dp))
        }
        Text(
            when (vs) {
                is VoiceState.Listening -> "Listening…"
                is VoiceState.Thinking -> "Thinking…"
                is VoiceState.Speaking -> "Speaking…"
                is VoiceState.Problem -> "Voice problem"
                else -> "Tap to talk"
            },
            style = HeadStyle, fontSize = 38.sp,
        )
        VoiceOrb(level, vs)
        Waveform(level, vs is VoiceState.Listening || vs is VoiceState.Speaking)

        val partial = (vs as? VoiceState.Listening)?.partial.orEmpty()
        val you = if (partial.isNotBlank()) partial else heard
        if (you.isNotBlank() || reply.isNotBlank()) {
            Column(Modifier.fillMaxWidth().glass(RoundedCornerShape(20.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (you.isNotBlank()) Text("“$you”", color = Ax.Muted)
                if (reply.isNotBlank()) Text(reply)
            }
        }
        if (vs is VoiceState.Problem) Text(vs.message, color = Ax.Accent, textAlign = TextAlign.Center)
        if (denied) {
            Text("Microphone permission is off. You can still type. To talk, allow the microphone for ArshX in Android settings.", color = Ax.Accent, textAlign = TextAlign.Center)
            GlassChip("Open app settings", {
                try { ctx.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName))) } catch (_: ActivityNotFoundException) {}
            })
        }
        if (pending != null) {
            Column(Modifier.fillMaxWidth().glass(RoundedCornerShape(20.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(pending.summary + "?", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassChip("Confirm", { vm.confirmAction() }, selected = true)
                    GlassChip("Cancel", { vm.cancelAction() })
                }
            }
        }
        if (ms !is ModelState.Ready) {
            Text("Model not loaded. Alarms and timers still work. Load your model to hear spoken answers.", color = Ax.Muted, fontSize = 13.sp, textAlign = TextAlign.Center)
            GlassChip("Open Model", onModel)
        }
        MetalButton(
            when (vs) {
                is VoiceState.Listening, is VoiceState.Thinking -> "Stop"
                is VoiceState.Speaking -> "Interrupt"
                else -> "Tap to talk"
            },
            tap, Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassChip("Type instead", onBack)
            GlassChip(if (st.autoListen) "Auto-listen: on" else "Auto-listen: off", { vm.setAutoListen(!st.autoListen) }, selected = st.autoListen)
        }
        Text("Voice settings", style = LabelStyle, modifier = Modifier.clickable(role = Role.Button, onClick = onSettings).padding(8.dp))
        Text(note, color = Ax.Muted, fontSize = 12.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun VoiceOrb(level: Float, state: VoiceState) {
    val reduce = LocalReduce.current
    val pulse = if (reduce) 0f else rememberInfiniteTransition(label = "vo").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Reverse), label = "pulse",
    ).value
    val boost = when (state) {
        is VoiceState.Listening -> level * 0.14f
        is VoiceState.Speaking -> 0.04f + pulse * 0.05f
        is VoiceState.Thinking -> pulse * 0.06f
        else -> pulse * 0.015f
    }
    Box(Modifier.size(280.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(280.dp).glass(CircleShape))
        Box(Modifier.size(220.dp).glass(CircleShape))
        Orb(150.dp * (1f + boost), active = state is VoiceState.Thinking)
    }
}

@Composable
private fun Waveform(level: Float, active: Boolean) {
    val reduce = LocalReduce.current
    val phase = if (reduce) 0f else rememberInfiniteTransition(label = "wf").animateFloat(
        0f, 6.2832f, infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "phase",
    ).value
    Row(Modifier.height(96.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        for (i in 0 until 13) {
            val wave = 0.5f + 0.5f * sin(phase + i * 0.7f)
            val h = 10f + if (active) (20f + level * 70f) * wave else 6f * wave
            Box(Modifier.width(5.dp).height(h.dp).metal(RoundedCornerShape(3.dp)))
        }
    }
}
