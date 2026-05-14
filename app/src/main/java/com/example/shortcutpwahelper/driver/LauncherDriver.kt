package com.example.shortcutpwahelper.driver

import android.content.ContentResolver
import com.example.shortcutpwahelper.model.ShortcutEntry

interface LauncherDriver {
    val driverName: String
    val supportedPackages: List<String>

    fun extractShortcuts(resolver: ContentResolver, launcherPackage: String): List<ShortcutEntry>

    /**
     * Direct DB injection. Only implemented by CcLauncherDriver.
     * All other drivers throw UnsupportedOperationException.
     */
    fun injectShortcuts(resolver: ContentResolver, launcherPackage: String, shortcuts: List<ShortcutEntry>) {
        throw UnsupportedOperationException("Direct injection not supported by $driverName")
    }
}
