package com.useletterbox

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.useletterbox.ui.LetterboxActivity

/** Alerts for the team's replies, on their own channel so people can turn them off on their own. */
internal object Push {
    /** The same id the server sends with Firebase alerts. */
    const val CHANNEL_ID: String = "letterbox_support"

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.letterbox_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        )
        channel.description = context.getString(R.string.letterbox_channel_description)
        // Creating it again only updates its name, in the phone's language.
        manager.createNotificationChannel(channel)
    }

    /** Shows an alert that opens the chat (over the app, so Back returns to it). */
    fun show(context: Context, conversationId: String, title: String, body: String) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        val chat = Intent(context, LetterboxActivity::class.java)
            .putExtra(LetterboxActivity.EXTRA_CONVERSATION, conversationId)
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val intents = listOfNotNull(launch, chat).toTypedArray()
        intents.first().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        val tap = PendingIntent.getActivities(
            context,
            conversationId.hashCode(),
            intents,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val brand = Letterbox.store?.state?.value?.let { Palette.brand(it.config, it.theme, dark = false) }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.letterbox_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(tap)
            .apply { brand?.let(::setColor) }
            .build()
        try {
            // The same tag as alerts from Firebase, so one chat's alerts replace each other.
            manager.notify("letterbox-$conversationId", 1, notification)
        } catch (error: SecurityException) {
            // Notifications were turned off in between.
        }
    }
}
