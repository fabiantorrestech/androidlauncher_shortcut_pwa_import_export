package com.example.shortcutpwahelper.export

import android.content.Context
import android.net.Uri
import com.example.shortcutpwahelper.driver.DriverRegistry
import com.example.shortcutpwahelper.model.ShortcutBackup
import com.example.shortcutpwahelper.model.ShortcutEntry
import com.example.shortcutpwahelper.shizuku.ShizukuHelper
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant

class ExportManager(private val context: Context) {

    private val gson = Gson()

    /**
     * Scans the current launcher DB via the appropriate driver.
     * Returns an empty list if Shizuku is unavailable or no driver matches.
     */
    suspend fun scan(): List<ShortcutEntry> = withContext(Dispatchers.IO) {
        if (!ShizukuHelper.isPermissionGranted()) return@withContext emptyList()
        val (driver, pkg) = DriverRegistry.detect(context)
        val launcherPkg = pkg ?: DriverRegistry.getDefaultLauncherPackage(context) ?: return@withContext emptyList()
        driver.extractShortcuts(context.contentResolver, launcherPkg)
    }

    /**
     * Serializes the given shortcuts into a ShortcutBackup JSON and writes
     * it to the SAF URI chosen by the user.
     */
    suspend fun export(shortcuts: List<ShortcutEntry>, outputUri: Uri) = withContext(Dispatchers.IO) {
        val (driver, pkg) = DriverRegistry.detect(context)
        val launcherPkg = pkg ?: DriverRegistry.getDefaultLauncherPackage(context) ?: "unknown"
        val backup = ShortcutBackup(
            exportedAt = Instant.now().toString(),
            sourceLauncher = launcherPkg,
            driverUsed = driver.driverName,
            shortcuts = shortcuts
        )
        val json = gson.toJson(backup)
        context.contentResolver.openOutputStream(outputUri)?.use { stream ->
            stream.write(json.toByteArray(Charsets.UTF_8))
        }
    }

    /**
     * Reads and parses a backup JSON from the given SAF URI.
     */
    suspend fun load(inputUri: Uri): ShortcutBackup? = withContext(Dispatchers.IO) {
        try {
            val json = context.contentResolver.openInputStream(inputUri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            json?.let { gson.fromJson(it, ShortcutBackup::class.java) }
        } catch (_: Exception) {
            null
        }
    }
}
