package com.example.shortcutpwahelper.model

data class ShortcutBackup(
    val version: Int = 1,
    val exportedAt: String,
    val sourceLauncher: String,
    val driverUsed: String,
    val shortcuts: List<ShortcutEntry>
)
