package com.tracker.smartwatch

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput

class ReplyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val results = RemoteInput.getResultsFromIntent(intent)
        val replyText = results?.getCharSequence(NotificationHelper.KEY_TEXT_REPLY)?.toString()
        val notificationId = intent.getIntExtra(NotificationHelper.EXTRA_NOTIFICATION_ID, 1001)
        val styleType = intent.getStringExtra(NotificationHelper.EXTRA_STYLE_TYPE) ?: "Desconocido"

        if (!replyText.isNullOrBlank()) {
            ReplyStore.appendEntry(context, styleType, replyText)
            NotificationHelper.markNotificationReplied(context, notificationId, replyText)
        }
    }
}
