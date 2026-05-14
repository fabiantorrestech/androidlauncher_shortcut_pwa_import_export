package com.example.shortcutpwahelper

import android.app.Application
import com.example.shortcutpwahelper.restore.RestoreManager

class ShortcutPorterApp : Application() {
    lateinit var restoreManager: RestoreManager

    override fun onCreate() {
        super.onCreate()
        restoreManager = RestoreManager(this)
    }
}
