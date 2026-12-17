package com.pengxh.controller.app.utils

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.pengxh.controller.app.R

object Notifier {

    private const val CHANNEL_ID = "remote_event"
    private const val NOTIFY_ID_BASE = 1000

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "远程事件",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "受控端上报告警与任务通知"
        }
        manager.createNotificationChannel(channel)
    }

    fun post(context: Context, title: String, text: String, id: Int = NOTIFY_ID_BASE) {
        ensureChannel(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (e: SecurityException) {
            // Android 13+ 未授权 POST_NOTIFICATIONS 时会抛 SecurityException
        }
    }
}