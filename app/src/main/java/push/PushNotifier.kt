package com.example.stismartlib.push

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.stismartlib.MainActivity
import com.example.stismartlib.R

object PushNotifier {
    // One id per channel: a second push replaces the first instead of stacking (D-18).
    private fun notificationId(channel: PushChannel) = when (channel) {
        PushChannel.Reminders -> 1001
        PushChannel.Announcements -> 1002
    }

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        PushChannel.values().forEach { channel ->
            val created = NotificationChannel(channel.id, channel.displayName, NotificationManager.IMPORTANCE_DEFAULT)
            created.lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            manager.createNotificationChannel(created)
        }
    }

    fun show(context: Context, message: PushMessage) {
        if (!canPost(context)) return
        val channel = message.channel()
        val publicVersion = NotificationCompat.Builder(context, channel.id)
            .setSmallIcon(R.drawable.ic_stat_library)
            .setContentTitle(PUBLIC_PUSH_TITLE)
            .build()
        val open = PendingIntent.getActivity(
            context,
            notificationId(channel),
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(PushNavigation.EXTRA_OPEN_NOTIFICATIONS, true),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, channel.id)
            .setSmallIcon(R.drawable.ic_stat_library)
            .setContentTitle(message.title())
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .setContentIntent(open)
            .build()
        // canPost() already checked the permission; lint cannot see through the helper.
        @Suppress("MissingPermission")
        NotificationManagerCompat.from(context).notify(notificationId(channel), notification)
    }

    private fun canPost(context: Context): Boolean {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }
}
