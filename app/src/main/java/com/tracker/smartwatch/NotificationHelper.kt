package com.tracker.smartwatch

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat

object NotificationHelper {
    const val CHANNEL_ID = "tracker_smartwatch_replies"
    const val KEY_TEXT_REPLY = "key_smartwatch_reply"
    const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    const val EXTRA_STYLE_TYPE = "extra_style_type"

    private const val NOTIFICATION_ID_MESSAGING = 1001
    private const val NOTIFICATION_ID_STANDARD = 1002

    fun createNotificationChannel(context: Context) {
        val name = context.getString(R.string.channel_name)
        val descriptionText = context.getString(R.string.channel_description)
        val importance = NotificationManager.IMPORTANCE_HIGH
        val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
            description = descriptionText
        }
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun sendMessagingReplyNotification(context: Context, senderName: String, messageText: String): Boolean {
        if (!hasNotificationPermission(context)) return false
        createNotificationChannel(context)

        val replyAction = buildReplyAction(context, NOTIFICATION_ID_MESSAGING, "Chat/MessagingStyle")

        val sender = Person.Builder()
            .setName(senderName.ifBlank { "Tracker" })
            .build()

        val me = Person.Builder()
            .setName("Yo")
            .build()

        val style = NotificationCompat.MessagingStyle(me)
            .addMessage(messageText.ifBlank { "¿Confirmas esta acción desde el reloj?" }, System.currentTimeMillis(), sender)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setStyle(style)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .addAction(replyAction)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_MESSAGING, notification)
        return true
    }

    fun sendStandardReplyNotification(context: Context, title: String, messageText: String): Boolean {
        if (!hasNotificationPermission(context)) return false
        createNotificationChannel(context)

        val replyAction = buildReplyAction(context, NOTIFICATION_ID_STANDARD, "Estándar")

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title.ifBlank { "Tracker" })
            .setContentText(messageText.ifBlank { "¿Confirmas esta acción desde el reloj?" })
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .addAction(replyAction)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_STANDARD, notification)
        return true
    }

    fun markNotificationReplied(context: Context, notificationId: Int, replyText: String) {
        if (!hasNotificationPermission(context)) return

        val confirmation = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Respuesta recibida")
            .setContentText("Elegiste: $replyText")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setTimeoutAfter(4000)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, confirmation)
    }

    private fun buildReplyAction(
        context: Context,
        notificationId: Int,
        styleType: String
    ): NotificationCompat.Action {
        val remoteInput = RemoteInput.Builder(KEY_TEXT_REPLY)
            .setLabel("Responder...")
            .setChoices(arrayOf("Sí", "No", "Más tarde"))
            .build()

        val replyIntent = Intent(context, ReplyReceiver::class.java).apply {
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(EXTRA_STYLE_TYPE, styleType)
        }

        val pendingIntentFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val replyPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId,
            replyIntent,
            pendingIntentFlags
        )

        return NotificationCompat.Action.Builder(
            R.drawable.ic_notification,
            "Responder",
            replyPendingIntent
        )
            .addRemoteInput(remoteInput)
            .setAllowGeneratedReplies(true)
            .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY)
            .setShowsUserInterface(false)
            .build()
    }
}
