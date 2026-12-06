package com.example.expathousing

import android.Manifest
import android.annotation.SuppressLint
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

object NotificationHelper {
    private const val CHANNEL_ID = "new_apartments"

    /** يرسل إشعاراً محلياً إذا كانت الشقة متاحة وفي نفس جامعة/محافظة المستخدم. */
    @SuppressLint("MissingPermission")
    fun notifyIfNearUser(ctx: Context, apartment: Apartment, user: User) {
        if (!apartment.isAvailable || apartment.university != user.university) return
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return

        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                CHANNEL_ID, ctx.getString(R.string.notif_channel_name), NotificationManager.IMPORTANCE_DEFAULT
            )
            ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }

        val intent = Intent(ctx, ApartmentDetailsActivity::class.java)
            .putExtra(EXTRA_APARTMENT_ID, apartment.id)
        val pending = PendingIntent.getActivity(
            ctx, apartment.id.toInt(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val text = ctx.getString(R.string.notif_text, apartment.title, apartment.price)
        val notification = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(ctx.getString(R.string.notif_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(ctx).notify(apartment.id.toInt(), notification)
    }
}
