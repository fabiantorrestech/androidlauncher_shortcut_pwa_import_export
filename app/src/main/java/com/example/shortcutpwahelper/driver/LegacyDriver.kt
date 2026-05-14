package com.example.shortcutpwahelper.driver

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import com.example.shortcutpwahelper.model.ShortcutEntry
import com.example.shortcutpwahelper.shizuku.ShizukuHelper

/**
 * Fallback driver for unknown launchers.
 * Probes common ContentProvider path variants and extracts any row
 * whose intent column contains an http/https URL.
 */
object LegacyDriver : LauncherDriver {

    override val driverName = "Legacy"

    // Empty list — LegacyDriver is chosen when no other driver matches
    override val supportedPackages: List<String> = emptyList()

    private val CANDIDATE_PATHS = listOf("favorites", "workspace_items", "shortcuts", "items")
    private val PROJECTION = arrayOf("_id", "title", "intent", "screen", "cellX", "cellY")
    private const val SELECTION = "intent LIKE '%http%'"

    override fun extractShortcuts(resolver: ContentResolver, launcherPackage: String): List<ShortcutEntry> {
        if (launcherPackage.isBlank()) return emptyList()
        for (path in CANDIDATE_PATHS) {
            val uri = Uri.parse("content://$launcherPackage.settings/$path")
            val cursor = ShizukuHelper.query(resolver, uri, PROJECTION, SELECTION) ?: continue
            val results = cursor.use { c ->
                buildList {
                    while (c.moveToNext()) {
                        val intentString = c.getString(c.getColumnIndexOrThrow("intent")) ?: continue
                        val parsed = try {
                            Intent.parseUri(intentString, Intent.URI_INTENT_SCHEME)
                        } catch (_: Exception) { continue }
                        val url = AospDriver.extractUrl(parsed, intentString) ?: continue
                        add(
                            ShortcutEntry(
                                id = c.getLong(c.getColumnIndexOrThrow("_id")),
                                label = c.getString(c.getColumnIndexOrThrow("title")) ?: url,
                                url = url,
                                intentString = intentString,
                                browserComponent = parsed.component?.packageName,
                                iconBase64 = null, // BLOB not available in shell fallback
                                screen = c.getInt(c.getColumnIndexOrThrow("screen")),
                                cellX = c.getInt(c.getColumnIndexOrThrow("cellX")),
                                cellY = c.getInt(c.getColumnIndexOrThrow("cellY"))
                            )
                        )
                    }
                }
            }
            if (results.isNotEmpty()) return results
        }
        return emptyList()
    }
}
