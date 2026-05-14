package com.example.shortcutpwahelper.model

sealed class RestoreState {
    object Idle : RestoreState()
    data class Running(val current: Int, val total: Int, val label: String) : RestoreState()
    object Done : RestoreState()
    data class Error(val message: String) : RestoreState()
}
