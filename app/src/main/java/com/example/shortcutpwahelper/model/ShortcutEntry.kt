package com.example.shortcutpwahelper.model

data class ShortcutEntry(
    val id: Long,
    val label: String,
    val url: String,
    val intentString: String,
    val browserComponent: String?,
    val iconBase64: String?,
    val screen: Int,
    val cellX: Int,
    val cellY: Int
)
