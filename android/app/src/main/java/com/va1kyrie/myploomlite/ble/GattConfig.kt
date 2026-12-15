package com.va1kyrie.myploomlite.ble

import android.content.Context
import java.util.UUID

/**
 * 真机 GATT 参数。
 *
 * 这些 UUID 来自原 App（My Ploom 1.1.11）反编译出的常量表
 * （`jp.soundonlive.jt.app.q`，即 AbstractC4434q）：
 *
 *  53654011-a391-4a65-83fa-bc58084aca28  → App 写入命令的特征（WRITE）
 *  53654012-a391-4a65-83fa-bc58084aca28  → 设备上报数据的特征（INDICATE，CCCD 0x2902）
 *  00002A25 / 00002A28                   → 序列号 / 软件版本（设备信息服务）
 *  8082CAA8-… / 724249F0-… / 9D84B9A3-…  → 固件升级用的私有特征组
 *  457871E8-… / 5F78DF94-… / B7DE1EEA-… / 42C3DFDD-…
 *
 * 官方实现是遍历所有 service 按特征 UUID 找，所以**服务 UUID 不需要知道**。
 */
object GattConfig {

    /** 命令写入特征 */
    val DEFAULT_WRITE: UUID = UUID.fromString("53654011-a391-4a65-83fa-bc58084aca28")

    /** 设备上报特征（官方用 INDICATE 而不是 NOTIFY） */
    val DEFAULT_NOTIFY: UUID = UUID.fromString("53654012-a391-4a65-83fa-bc58084aca28")

    /** 服务 UUID 未知，留空表示「遍历全部服务」 */
    val DEFAULT_SERVICE: UUID? = null

    /** 标准设备信息 / 电量特征 */
    val SERIAL_NUMBER: UUID = UUID.fromString("00002a25-0000-1000-8000-00805f9b34fb")
    val SOFTWARE_REVISION: UUID = UUID.fromString("00002a28-0000-1000-8000-00805f9b34fb")
    val BATTERY_SERVICE: UUID = UUID.fromString("0000180f-0000-1000-8000-00805f9b34fb")
    val BATTERY_LEVEL: UUID = UUID.fromString("00002a19-0000-1000-8000-00805f9b34fb")

    /** 固件升级相关（官方另外一组特征） */
    val FW_CHARS: List<UUID> = listOf(
        "8082caa8-41a6-4021-91c6-56f9b954cc34",
        "724249f0-5ec3-4b5f-8804-42345af08651",
        "9d84b9a3-000c-49d8-9183-855b673fda31",
        "457871e8-d516-4ca1-9116-57d0b17b9cb2",
        "5f78df94-798c-46f5-990a-b3eb6a065c88",
        "b7de1eea-823d-43bb-a3af-c4903dfce23c",
        "42c3dfdd-77be-4d9c-8454-8f875267fb3b"
    ).map { UUID.fromString(it) }

    /** 扫描名称过滤：AURA / X / X ADVANCED 广播名都以 Ploom 开头 */
    const val NAME_PREFIX = "Ploom"

    /** 单包写入上限（协商 MTU 247 后官方按 244 发） */
    const val CHUNK = 244

    fun service(ctx: Context): UUID? =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getString("service", null)
            ?.let { runCatching { UUID.fromString(it) }.getOrNull() }

    fun notify(ctx: Context): UUID = BlePrefs.uuid(ctx, "notify", DEFAULT_NOTIFY)
    fun write(ctx: Context): UUID = BlePrefs.uuid(ctx, "write", DEFAULT_WRITE)
    fun hasCustom(ctx: Context): Boolean = BlePrefs.hasCustom(ctx)

    private const val FILE = "ble_config"
}

/** 实验台里枚举出来的 UUID 落盘，供 RealBleTransport 使用 */
object BlePrefs {

    private const val FILE = "ble_config"

    fun save(ctx: Context, service: String, notify: String, write: String): Boolean {
        val ok = listOf(notify, write).all { runCatching { UUID.fromString(it.trim()) }.isSuccess }
        if (!ok) return false
        val editor = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
        if (service.isBlank()) editor.remove("service")
        else editor.putString("service", service.trim().lowercase())
        editor.putString("notify", notify.trim().lowercase())
            .putString("write", write.trim().lowercase())
            .apply()
        return true
    }

    fun uuid(ctx: Context, key: String, fallback: UUID): UUID {
        val v = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(key, null)
        return v?.let { runCatching { UUID.fromString(it) }.getOrNull() } ?: fallback
    }

    fun hasCustom(ctx: Context): Boolean =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).contains("notify")
}
