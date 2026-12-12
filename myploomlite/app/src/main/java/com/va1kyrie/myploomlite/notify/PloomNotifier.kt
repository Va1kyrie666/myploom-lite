package com.va1kyrie.myploomlite.notify

import com.va1kyrie.myploomlite.core.s

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.va1kyrie.myploomlite.MainActivity
import com.va1kyrie.myploomlite.R

/**
 * 三类通知：设备状态（电量）、固件更新、使用建议。
 * 电量只在跨过 50% / 20% 阈值时提醒一次，避免刷屏。
 */
object PloomNotifier {

    private const val CH_STATUS = "ploom_status"
    private const val CH_FW = "ploom_fw"
    private const val CH_TIP = "ploom_tip"

    private const val ID_BATTERY_50 = 1001
    private const val ID_BATTERY_20 = 1002
    private const val ID_FW = 1003
    private const val ID_TIP = 1004

    fun ensureChannels(ctx: Context) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CH_STATUS, s("设备状态", "Device state"), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = s("电量、充电与连接状态", "Battery, charging and link state")
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_FW, s("固件更新", "Firmware update"), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = s("新固件可用提示", "New firmware alerts")
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_TIP, s("使用建议", "Tips"), NotificationManager.IMPORTANCE_LOW).apply {
                description = s("加热模式建议等", "Heat profile tips")
            }
        )
    }

    fun canNotify(ctx: Context): Boolean =
        NotificationManagerCompat.from(ctx).areNotificationsEnabled()

    private fun base(ctx: Context, channel: String, title: String, text: String): NotificationCompat.Builder {
        val intent = Intent(ctx, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pi = PendingIntent.getActivity(
            ctx, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(ctx, channel)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setColor(0xFFC9A227.toInt())
    }

    private fun send(ctx: Context, id: Int, n: NotificationCompat.Builder) {
        if (!canNotify(ctx)) return
        runCatching { NotificationManagerCompat.from(ctx).notify(id, n.build()) }
    }

    /** 电量通知：50% 提醒可切 Eco，20% 提醒充电 */
    fun maybeNotifyBattery(ctx: Context, battery: Int, prefsName: String) {
        val p = ctx.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        val notified50 = p.getBoolean("notified50", false)
        val notified20 = p.getBoolean("notified20", false)

        if (battery in 1..50 && !notified50) {
            send(
                ctx, ID_BATTERY_50,
                base(
                    ctx, CH_STATUS, s("烟杆电量已低于 50%", "Device battery below 50%"),
                    s("切到 Eco 模式能多抽几支。当前电量 $battery%。", "Battery Saver mode gives a few more sticks. Currently $battery%.")
                )
            )
            p.edit().putBoolean("notified50", true).apply()
        }
        if (battery in 1..20 && !notified20) {
            send(
                ctx, ID_BATTERY_20,
                base(
                    ctx, CH_STATUS, s("烟杆电量不足 20%", "Device battery below 20%"),
                    s("只剩几支的量了，建议现在充电。当前电量 $battery%。", "Only a few sticks left — charge now. Currently $battery%.")
                )
            )
            p.edit().putBoolean("notified20", true).apply()
        }
        if (battery > 50) {
            p.edit().putBoolean("notified50", false).putBoolean("notified20", false).apply()
        }
    }

    fun notifyFirmware(ctx: Context, from: String, to: String) {
        send(
            ctx, ID_FW,
            base(ctx, CH_FW, s("有新固件可用", "New firmware available"), s("设备当前 $from，可升级到 $to。升级时请保持 App 在前台、烟杆电量 50% 以上。", "Device is on $from; $to is available. Keep the app in the foreground and the device above 50% during the update."))
        )
    }

    fun notifyProfileTip(ctx: Context, profile: String) {
        send(
            ctx, ID_TIP,
            base(ctx, CH_TIP, s("新的加热模式感觉如何？", "How does the new profile feel?"), s("已切换到 $profile。若口感偏弱可试强劲，偏刺激可试柔和。", "Switched to $profile. If it feels weak try Intense; if too strong try Delicate."))
        )
    }
}
