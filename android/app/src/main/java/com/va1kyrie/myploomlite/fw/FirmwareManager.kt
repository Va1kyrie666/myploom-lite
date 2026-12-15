package com.va1kyrie.myploomlite.fw

import android.content.Context
import com.va1kyrie.myploomlite.core.s
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.StatFs

/** 固件升级的前置条件（与原 App 一致：设备电量 ≥ 50%、手机电量 ≥ 20%、存储 ≥ 1MB、联网、已连接） */
object FirmwareManager {

    /** 演示用的「服务端最新版本」 */
    const val LATEST_VERSION = "1.2.0"

    data class Check(val label: String, val ok: Boolean, val detail: String)

    fun latestFor(current: String): String? =
        if (current != LATEST_VERSION) LATEST_VERSION else null

    fun phoneBattery(ctx: Context): Int {
        val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager ?: return 100
        val v = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        return if (v <= 0) 100 else v
    }

    fun storageFreeBytes(ctx: Context): Long =
        runCatching { StatFs(ctx.filesDir.absolutePath).availableBytes }.getOrDefault(0L)

    fun online(ctx: Context): Boolean {
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun checks(ctx: Context, deviceBattery: Int?, connected: Boolean): List<Check> = listOf(
        Check(
            s("设备已连接", "Device connected"), connected,
            if (connected) s("已连接", "Connected") else s("请先在设备页连接", "Connect it on the Device page first")
        ),
        Check(
            s("烟杆电量 ≥ 50%", "Device battery ≥ 50%"), deviceBattery != null && deviceBattery >= 50,
            if (deviceBattery == null) s("等待设备上报电量", "Waiting for battery reading")
            else s("当前 $deviceBattery%", "currently $deviceBattery%")
        ),
        Check(
            s("手机电量 ≥ 20%", "Phone battery ≥ 20%"), phoneBattery(ctx) >= 20,
            s("当前 ${phoneBattery(ctx)}%", "currently ${phoneBattery(ctx)}%")
        ),
        Check(
            s("存储空间 ≥ 1 MB", "Free storage ≥ 1 MB"), storageFreeBytes(ctx) > 1024 * 1024,
            "%.1f MB".format(storageFreeBytes(ctx) / 1048576f)
        ),
        Check(
            s("网络已连接", "Network connected"), online(ctx),
            if (online(ctx)) s("在线", "online") else s("离线，无法获取固件", "offline — cannot fetch firmware")
        )
    )
}
