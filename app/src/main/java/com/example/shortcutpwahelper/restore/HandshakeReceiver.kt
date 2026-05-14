package com.example.shortcutpwahelper.restore

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.shortcutpwahelper.ShortcutPorterApp

/** Receives ACTION_RESTORE_NEXT from MacroDroid/Tasker to advance the restore queue. */
class HandshakeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_RESTORE_NEXT) {
            (context.applicationContext as ShortcutPorterApp).restoreManager.advanceQueue()
        }
    }

    companion object {
        const val ACTION_RESTORE_NEXT = "com.example.shortcutpwahelper.ACTION_RESTORE_NEXT"
    }
}
