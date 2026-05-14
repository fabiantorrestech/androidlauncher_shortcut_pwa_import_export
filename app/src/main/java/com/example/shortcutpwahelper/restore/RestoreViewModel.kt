package com.example.shortcutpwahelper.restore

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.shortcutpwahelper.ShortcutPorterApp
import com.example.shortcutpwahelper.driver.CcLauncherDriver
import com.example.shortcutpwahelper.driver.DriverRegistry
import com.example.shortcutpwahelper.export.ExportManager
import com.example.shortcutpwahelper.model.RestoreState
import com.example.shortcutpwahelper.model.ShortcutBackup
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class RestoreViewModel(app: Application) : AndroidViewModel(app) {

    private val exportManager = ExportManager(app)
    private val restoreManager = (app as ShortcutPorterApp).restoreManager

    val restoreState: StateFlow<RestoreState> = restoreManager.state

    private val _loadedBackup = MutableStateFlow<ShortcutBackup?>(null)
    val loadedBackup: StateFlow<ShortcutBackup?> = _loadedBackup.asStateFlow()

    /** Whether the current launcher is CCLauncher (direct inject available). */
    val isDirectInjectAvailable: Boolean
        get() {
            val (driver, _) = DriverRegistry.detect(getApplication())
            return driver is CcLauncherDriver
        }

    fun loadBackup(uri: Uri) {
        viewModelScope.launch {
            _loadedBackup.value = exportManager.load(uri)
        }
    }

    fun startGenericRestore() {
        val shortcuts = _loadedBackup.value?.shortcuts ?: return
        restoreManager.startGenericRestore(shortcuts)
    }

    fun startDirectRestore() {
        val shortcuts = _loadedBackup.value?.shortcuts ?: return
        restoreManager.startDirectRestore(shortcuts)
    }

    fun cancel() = restoreManager.cancel()

    fun resetState() = restoreManager.resetState()
}
