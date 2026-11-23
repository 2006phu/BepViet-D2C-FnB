package com.tdtu.d2cfnb.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

class NotificationHelper(private val context: Context) {

    companion object {
        const val CHANNEL_MERCHANT_ORDER = "merchant_new_order_v1"
        const val CHANNEL_CUSTOMER_UPDATES = "customer_shipping_updates_v1"
    }

    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    init {
        createChannels()
    }

    private fun createChannels() {
        val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val merchantChannel = NotificationChannel(
            CHANNEL_MERCHANT_ORDER,
            "Đơn hàng mới (Chủ quán)",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Chuông báo khi có đơn hàng mới tại quán"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 400, 150, 400, 150, 500)
            setSound(alarmSound, audioAttrs)
        }

        val customerChannel = NotificationChannel(
            CHANNEL_CUSTOMER_UPDATES,
            "Tiến độ đơn & Giao hàng (Khách hàng)",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Thông báo báo rung khi quán xác nhận hoặc tài xế đổi trạng thái"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 350, 150, 350)
            setSound(alarmSound, audioAttrs)
        }

        notificationManager.createNotificationChannel(merchantChannel)
        notificationManager.createNotificationChannel(customerChannel)
    }

    fun playMerchantBellChime() {
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val ringtone = RingtoneManager.getRingtone(context, uri)
            ringtone?.play()
        } catch (_: Exception) {
            // Ignore audio hardware limitations on headless emulators
        }
        vibratePattern(longArrayOf(0, 350, 120, 350, 120, 450))
    }

    fun vibrateCustomerAlert() {
        vibratePattern(longArrayOf(0, 300, 150, 300))
    }

    private fun vibratePattern(pattern: LongArray) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
        } catch (_: Exception) {
            // Ignore if vibrator unavailable
        }
    }

    fun showMerchantNewOrder(orderCode: String, customerName: String, totalText: String) {
        playMerchantBellChime()
        postNotification(
            id = (System.currentTimeMillis() % 100000).toInt(),
            channelId = CHANNEL_MERCHANT_ORDER,
            title = "🔔 Đơn mới $orderCode!",
            body = "$customerName • Tổng $totalText — Nhấn kiểm tra & xác nhận ngay."
        )
    }

    fun showCustomerUpdate(title: String, body: String, notificationId: Int) {
        vibrateCustomerAlert()
        postNotification(
            id = notificationId,
            channelId = CHANNEL_CUSTOMER_UPDATES,
            title = title,
            body = body
        )
    }

    private fun postNotification(id: Int, channelId: String, title: String, body: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(id, notification)
    }
}
