package com.example.shortcutpwahelper.shizuku

import android.content.ContentResolver
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuProvider

object ShizukuHelper {

    fun isAvailable(): Boolean = try {
        Shizuku.pingBinder()
    } catch (_: Exception) {
        false
    }

    fun isPermissionGranted(): Boolean {
        if (!isAvailable()) return false
        return if (Shizuku.isPreV11()) {
            false
        } else {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }
    }

    fun requestPermission() {
        if (!Shizuku.isPreV11()) {
            Shizuku.requestPermission(REQUEST_CODE)
        }
    }

    /**
     * Queries a ContentProvider directly via ContentResolver.
     * Returns null if access is denied (SecurityException) or the provider is unavailable.
     * Icons (BLOB columns) are included when direct access succeeds.
     */
    fun query(
        resolver: ContentResolver,
        uri: Uri,
        projection: Array<String>? = null,
        selection: String? = null,
        selectionArgs: Array<String>? = null
    ): Cursor? {
        return try {
            resolver.query(uri, projection, selection, selectionArgs, null)
        } catch (_: SecurityException) {
            null
        } catch (_: Exception) {
            null
        }
    }

    const val REQUEST_CODE = 1001
    val PERMISSION: String = ShizukuProvider.PERMISSION
}
