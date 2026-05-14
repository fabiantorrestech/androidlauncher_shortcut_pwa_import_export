package com.example.shortcutpwahelper.driver

import android.content.ContentResolver
import android.net.Uri
import android.util.Base64
import com.example.shortcutpwahelper.model.ShortcutEntry
import com.example.shortcutpwahelper.shizuku.ShizukuHelper

/**
 * Driver for Samsung One UI launcher.
 * Samsung modifies Launcher3 to use a `workspace_items` table and adds
 * portrait/landscape coordinate columns. We read the portrait coordinates
 * (cellX, cellY) since those are the primary layout.
 */
object SamsungDriver : LauncherDriver {

    override val driverName = "Samsung"

    override val supportedPackages = listOf(
        "com.sec.android.app.launcher"
    )

    // Samsung uses workspace_items instead of favorites
    private val PROJECTION = arrayOf("_id", "title", "intent", "icon", "itemType", "screen", "cellX", "cellY")
    private const val SELECTION = "intent LIKE '%http%'"

    override fun extractShortcuts(resolver: ContentResolver, launcherPackage: String): List<ShortcutEntry> {
        // Try workspace_items first, fall back to favorites
        val tableUri = tryUri(resolver, launcherPackage, "workspace_items")
            ?: tryUri(resolver, launcherPackage, "favorites")
            ?: return emptyList()

        val cursor = ShizukuHelper.query(resolver, tableUri, PROJECTION, SELECTION) ?: return emptyList()
        return cursor.use { c ->
            buildList {
                while (c.moveToNext()) {
                    val intentString = c.getString(c.getColumnIndexOrThrow("intent")) ?: continue
                    val parsed = try {
                        android.content.Intent.parseUri(intentString, android.content.Intent.URI_INTENT_SCHEME)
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

    private fun tryUri(resolver: ContentResolver, pkg: String, table: String): Uri? {
        val uri = Uri.parse("content://$pkg.settings/$table")
        return try {
            // A zero-row query just to check if the URI is valid
            ShizukuHelper.query(resolver, uri, arrayOf("_id"), null)?.close()
            uri
        } catch (_: Exception) {
            null
        }
    }

    private fun readIconBlob(cursor: android.database.Cursor): String? = try {
        val col = cursor.getColumnIndex("icon")
        if (col < 0) null else cursor.getBlob(col)?.let { Base64.encodeToString(it, Base64.NO_WRAP) }
    } catch (_: Exception) {
        null
    }
}
