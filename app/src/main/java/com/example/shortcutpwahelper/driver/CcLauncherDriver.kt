package com.example.shortcutpwahelper.driver

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.util.Base64
import com.example.shortcutpwahelper.model.ShortcutEntry
import com.example.shortcutpwahelper.shizuku.ShizukuHelper

/**
 * Driver for CCLauncher.
 * Supports both extraction (read from favorites via ContentProvider) and
 * direct injection (insert via ContentProvider).
 * After injection, broadcasts com.cclauncher.action.RELOAD.
 */
object CcLauncherDriver : LauncherDriver {

    override val driverName = "CCLauncher"

    override val supportedPackages = listOf(
        "com.cclauncher.android"
    )

    private val PROJECTION = arrayOf("_id", "title", "intent", "icon", "itemType", "screen", "cellX", "cellY")
    private const val SELECTION = "intent LIKE '%http%'"

    override fun extractShortcuts(resolver: ContentResolver, launcherPackage: String): List<ShortcutEntry> {
        val uri = Uri.parse("content://$launcherPackage.settings/favorites")
        val cursor = ShizukuHelper.query(resolver, uri, PROJECTION, SELECTION) ?: return emptyList()
        return cursor.use { c ->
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
                            iconBase64 = readIconBlob(c),
                            screen = c.getInt(c.getColumnIndexOrThrow("screen")),
                            cellX = c.getInt(c.getColumnIndexOrThrow("cellX")),
                            cellY = c.getInt(c.getColumnIndexOrThrow("cellY"))
                        )
                    )
                }
            }
        }
    }

    /**
     * Inserts shortcuts directly via CCLauncher's ContentProvider.
     * Throws SecurityException if the ContentProvider does not allow inserts
     * (root or launcher cooperation required in that case).
     */
    override fun injectShortcuts(
        resolver: ContentResolver,
        launcherPackage: String,
        shortcuts: List<ShortcutEntry>
    ) {
        val uri = Uri.parse("content://$launcherPackage.settings/favorites")
        for (shortcut in shortcuts) {
            val iconBlob = shortcut.iconBase64?.let { Base64.decode(it, Base64.NO_WRAP) }
            val values = ContentValues().apply {
                put("title", shortcut.label)
                put("intent", shortcut.intentString)
                put("itemType", 1)
                put("screen", shortcut.screen)
                put("cellX", shortcut.cellX)
                put("cellY", shortcut.cellY)
                if (iconBlob != null) put("icon", iconBlob)
            }
            resolver.insert(uri, values)
                ?: throw IllegalStateException("ContentProvider insert returned null for ${shortcut.label}")
        }
        // Signal CCLauncher to reload its database
        // context is not available here; caller (RestoreManager) sends the broadcast
    }

    private fun readIconBlob(cursor: android.database.Cursor): String? = try {
        val col = cursor.getColumnIndex("icon")
        if (col < 0) null else cursor.getBlob(col)?.let { Base64.encodeToString(it, Base64.NO_WRAP) }
    } catch (_: Exception) {
        null
    }
}
