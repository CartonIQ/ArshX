package com.arshx.assistant

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.arshx.assistant.core.Actions
import com.arshx.assistant.ui.App
import com.arshx.assistant.ui.ArshXTheme
import com.arshx.assistant.ui.Launchers
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
    private val vm: AppViewModel by viewModels()

    private val modelPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            vm.importModel(uri)
        }
    }
    private val filePicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.importDocument(uri) }
    private val exportMd = registerForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri -> if (uri != null) vm.exportMarkdown(uri) }
    private val exportChatMd = registerForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri -> if (uri != null) vm.exportChat(uri, false) }
    private val exportChatPdf = registerForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri -> if (uri != null) vm.exportChat(uri, true) }
    private val backupSave = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> if (uri != null) vm.backup(uri) }
    private val restorePick = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.restore(uri) }

    private var micCallback: ((Boolean) -> Unit)? = null
    private val micPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        micCallback?.invoke(ok); micCallback = null
    }
    private var calCallback: ((Boolean) -> Unit)? = null
    private val calPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        calCallback?.invoke(ok); calCallback = null
    }

    private val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL

    private fun canLock() = BiometricManager.from(this).canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS

    private fun authenticate() {
        if (!canLock()) {
            vm.notice.value = "No screen lock is set, so the vault was turned off."
            vm.setVaultLock(false)
            vm.locked.value = false
            return
        }
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { vm.locked.value = false }
        })
        prompt.authenticate(BiometricPrompt.PromptInfo.Builder().setTitle("Unlock ArshX").setAllowedAuthenticators(authenticators).build())
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    /** Text selected in another app, text from a share sheet, or the widget / quick tile asking for voice. */
    private fun handleIntent(i: Intent?) {
        val text = when (i?.action) {
            Intent.ACTION_PROCESS_TEXT -> i.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
            Intent.ACTION_SEND -> if (i.type?.startsWith("text/") == true) i.getStringExtra(Intent.EXTRA_TEXT) else null
            Actions.ACTION_VOICE -> { vm.launchVoice.value = true; null }
            else -> null
        }
        if (!text.isNullOrBlank()) vm.sharedText.value = text.trim().take(4000)
    }

    override fun onStop() {
        super.onStop()
        vm.lastLeft = SystemClock.elapsedRealtime()
    }

    /** Android asks apps to give memory back. In the background, an idle model is unloaded so ArshX is not killed. */
    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        vm.onTrim(level)
    }

    override fun onStart() {
        super.onStart()
        vm.resumeAfterTrim()
        if (vm.lastLeft != 0L && SystemClock.elapsedRealtime() - vm.lastLeft > 30_000) {
            lifecycleScope.launch { if (vm.settings.value.vaultLock) vm.locked.value = true }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleIntent(intent)
        lifecycleScope.launch {
            vm.settings.collect { s ->
                val hide = s.vaultLock || s.blockCapture
                if (hide) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                if (android.os.Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(!hide)
            }
        }
        val launchers = Launchers(
            pickModel = { modelPicker.launch(arrayOf("*/*")) },
            exportMarkdown = { exportMd.launch("arshx-chats.md") },
            exportChat = { pdf -> if (pdf) exportChatPdf.launch("arshx-chat.pdf") else exportChatMd.launch("arshx-chat.md") },
            backup = { backupSave.launch("arshx-backup.json") },
            restore = { restorePick.launch(arrayOf("application/json", "*/*")) },
            micGranted = { ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED },
            requestMic = { cb -> micCallback = cb; micPermission.launch(Manifest.permission.RECORD_AUDIO) },
            pickFile = { filePicker.launch(arrayOf("text/*", "application/pdf", "application/json", "*/*")) },
            authenticate = { authenticate() },
            canLock = { canLock() },
            requestCalendar = { cb -> calCallback = cb; calPermission.launch(Manifest.permission.READ_CALENDAR) },
        )
        setContent {
            val s by vm.settings.collectAsState()
            ArshXTheme(s.theme, s.reduceEffects, s.haptics, s.palette, s.textScale) { App(vm, launchers) }
        }
    }
}
