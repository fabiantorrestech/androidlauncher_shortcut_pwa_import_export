package com.example.shortcutpwahelper.driver

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.util.Base64
import com.example.shortcutpwahelper.model.ShortcutEntry
import com.example.shortcutpwahelper.shizuku.ShizukuHelper

/**
 * Driver for AOSP Launcher3-based launchers: Pixel, Nothing, Niagara.
 * ContentProvider authority: [pkg].settings, path: favorites
 * itemType=1 for shortcuts; we additionally filter by http in the intent string.
 */
object AospDriver : LauncherDriver {

    override val driverName = "AOSP"

    override val supportedPackages = listOf(
        "com.google.android.apps.nexuslauncher",
        "com.nothing.launcher",
        "bitpit.launcher"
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
                    val parsed = parseIntentSafe(intentString) ?: continue
                    val url = extractUrl(parsed, intentString) ?: continue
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

    private fun parseIntentSafe(intentString: String): Intent? = try {
        Intent.parseUri(intentString, Intent.URI_INTENT_SCHEME)
    } catch (_: Exception) {
        null
    }

    internal fun extractUrl(intent: Intent, rawString: String): String? {
        // PWA shortcuts store the URL in intent data or in the browser_fallback_url extra
        val dataUrl = intent.dataString
        if (!dataUrl.isNullOrBlank() && (dataUrl.startsWith("http://") || dataUrl.startsWith("https://"))) {
            return dataUrl
        }
        val fallback = intent.getStringExtra("S.browser_fallback_url")
            ?: intent.getStringExtra("android.intent.extra.TEXT")
        if (!fallback.isNullOrBlank()) return fallback

        // Last resort: regex extract from raw intent string
        return Regex("""https?://[^\s;]+""").find(rawString)?.value
    }

    private fun readIconBlob(cursor: android.database.Cursor): String? {
        return try {
            val col = cursor.getColumnIndex("icon")
            if (col < 0) return null
            val blob = cursor.getBlob(col) ?: return null
            Base64.encodeToString(blob, Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }
}
