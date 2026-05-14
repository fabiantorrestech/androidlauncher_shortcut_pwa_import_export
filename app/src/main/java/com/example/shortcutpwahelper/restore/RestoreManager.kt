package com.example.shortcutpwahelper.restore

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.preference.PreferenceManager
import com.example.shortcutpwahelper.driver.CcLauncherDriver
import com.example.shortcutpwahelper.driver.DriverRegistry
import com.example.shortcutpwahelper.model.RestoreState
import com.example.shortcutpwahelper.model.ShortcutEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class RestoreManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val _state = MutableStateFlow<RestoreState>(RestoreState.Idle)
    val state: StateFlow<RestoreState> = _state.asStateFlow()

    private var queue: ArrayDeque<ShortcutEntry> = ArrayDeque()
    private var total: Int = 0
    private var handshakeJob: Job? = null

    // -- Generic flow --

    fun startGenericRestore(shortcuts: List<ShortcutEntry>) {
        if (shortcuts.isEmpty()) {
            _state.value = RestoreState.Done
            return
        }
        queue = ArrayDeque(shortcuts)
        total = shortcuts.size
        _state.value = RestoreState.Running(0, total, "Starting…")
        fireNext()
    }

    private fun fireNext() {
        val shortcut = queue.firstOrNull() ?: run {
            _state.value = RestoreState.Done
            return
        }
        val current = total - queue.size + 1
        _state.value = RestoreState.Running(current, total, shortcut.label)

        val intent = buildViewIntent(shortcut)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)

        // Start fallback timeout — cancelled if handshake arrives first
        val timeoutMs = getTimeoutMs()
        handshakeJob = scope.launch {
            delay(timeoutMs)
            // Timeout reached without handshake — advance anyway
            advanceQueue()
        }
    }

    /** Called by HandshakeReceiver when MacroDroid/Tasker signals completion. */
    fun advanceQueue() {
        handshakeJob?.cancel()
        handshakeJob = null
        if (queue.isNotEmpty()) queue.removeFirst()
        if (queue.isEmpty()) {
            _state.value = RestoreState.Done
        } else {
            fireNext()
        }
    }

    fun cancel() {
        handshakeJob?.cancel()
        queue.clear()
        _state.value = RestoreState.Idle
    }

    private fun buildViewIntent(shortcut: ShortcutEntry): Intent {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(shortcut.url))
        intent.addCategory(Intent.CATEGORY_BROWSABLE)
        val browser = shortcut.browserComponent
            ?: PreferenceManager.getDefaultSharedPreferences(context)
                .getString("pref_browser_component", null)
        if (!browser.isNullOrBlank()) {
            // Target specific browser package only; don't set full component
            // to allow the browser to choose the right activity
            intent.setPackage(browser)
        }
        return intent
    }

    private fun getTimeoutMs(): Long {
        val seconds = PreferenceManager.getDefaultSharedPreferences(context)
            .getInt("pref_restore_delay", 5)
        return seconds * 1000L
    }

    // -- Direct (CCLauncher) flow --

    fun startDirectRestore(shortcuts: List<ShortcutEntry>) {
        _state.value = RestoreState.Running(0, shortcuts.size, "Injecting…")
        scope.launch(Dispatchers.IO) {
            try {
                val launcherPkg = CcLauncherDriver.supportedPackages.firstOrNull() ?: "com.cclauncher.android"
                CcLauncherDriver.injectShortcuts(context.contentResolver, launcherPkg, shortcuts)
                context.sendBroadcast(Intent("com.cclauncher.action.RELOAD"))
                _state.value = RestoreState.Done
            } catch (e: SecurityException) {
                _state.value = RestoreState.Error(
                    "ContentProvider rejected insert. CCLauncher may require root for direct injection."
                )
            } catch (e: Exception) {
                _state.value = RestoreState.Error(e.message ?: "Unknown error")
            }
        }
    }

    fun resetState() {
        _state.value = RestoreState.Idle
    }
}
