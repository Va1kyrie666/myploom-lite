package com.va1kyrie.myploomlite.core

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/** 四种加热模式（演示命名，按原 App「4 种加热模式 + Eco」的功能面还原） */
enum class HeatProfile(val zh: String, val en: String, val sticksPerFull: Int) {
    STANDARD("标准", "Standard", 20),
    SOFT("柔和", "Soft", 22),
    STRONG("强劲", "Strong", 16),
    ECO("省电", "Eco", 26);

    val display: String get() = "$zh · $en"
}

enum class FwState { IDLE, CHECKING, AVAILABLE, UP_TO_DATE, BLOCKED, RUNNING, DONE, FAILED }

/** 全局状态：Compose 直接读，改动自动重组；同时落盘给桌面小组件用 */
class AppState {

    // 首次启动 / 合规
    var ageConfirmed by mutableStateOf(false)
    var eulaAccepted by mutableStateOf(false)

    // 开发者选项（看完免责声明 5 秒后解锁）
    var devUnlocked by mutableStateOf(false)

    // 2.0.0：连接前的设备校验（只校验位数，不做真伪比对，结果只存本机）
    var serialVerified by mutableStateOf(false)
    var gateSerial by mutableStateOf("")
    var gateVerifiedAt by mutableStateOf(0L)

    // 配对信息
    var paired by mutableStateOf(false)
    var demoMode by mutableStateOf(false)   // 演示设备：进了界面但没有真实蓝牙通道
    var deviceName by mutableStateOf("")
    var model by mutableStateOf("Ploom X ADVANCED")
    var serial by mutableStateOf("")
    var purchaseDate by mutableStateOf("")

    // 连接与设备状态
    var connected by mutableStateOf(false)
    var battery by mutableStateOf(0)
    var batteryHealth by mutableStateOf("良好")
    var profile by mutableStateOf(HeatProfile.STANDARD)
    var locked by mutableStateOf(false)
    var fwVersion by mutableStateOf("1.1.11")
    var sticksLeft by mutableStateOf(0)
    var lastSeen by mutableStateOf(0L)
    var lastSeenPlace by mutableStateOf("")

    // 查找设备
    var rssi by mutableStateOf(0)
    var finding by mutableStateOf(false)

    // 真机上报的实时状态（由 AuraProtocol 解析）
    var deviceState by mutableStateOf(-1)      // 0 待机 / 1 开盖 / 2 已插烟弹 / 4 加热中
    var heatStep by mutableStateOf(-1)         // 0…6
    var smokeLogs by mutableStateOf(0)
    var chargeLogs by mutableStateOf(0)
    var lastFrame by mutableStateOf("")

    // 充电与信号
    var chargeState by mutableStateOf(-1)      // 设备上报的 0x34 原始值，-1 = 还没收到
    var charging by mutableStateOf(false)      // chargeState != 0
    var linkRssi by mutableStateOf(0)          // GATT 链路 RSSI（找烟杆用）

    // 配方 / 模式探测
    var profileValues by mutableStateOf<List<Int>>(emptyList())
    var profileHex by mutableStateOf("")
    var profNumRaw by mutableStateOf(-1)
    var dlProfSlots by mutableStateOf<List<Int>>(emptyList())
    var lastProfAck by mutableStateOf("")
    var stepAckCount by mutableStateOf(0)   // 1.4.0：本连接内收到多少个 Sxx 写入受理应答

    // 2.0.0：真实加热模式写入状态
    var modeWriting by mutableStateOf(false)
    var modeWriteTarget by mutableStateOf("")
    var modeWriteProgress by mutableStateOf(0)
    var modeWriteTotal by mutableStateOf(38)
    var lastWrittenPresetId by mutableStateOf("")
    var lastWrittenAt by mutableStateOf(0L)

    /** 设备回读优先，其次上次写入记录，最后出厂 */
    val currentMode: DeviceMode
        get() = when {
            profNumRaw >= 0 -> DeviceMode.of(profNumRaw)
            lastWrittenPresetId.isNotBlank() -> DeviceMode.ofPreset(lastWrittenPresetId)
            else -> DeviceMode.BALANCED
        }

    // 1.6.0：自动观测
    var autoWatching by mutableStateOf(false)
    var autoStage by mutableStateOf("")
    var heatStartedAt by mutableStateOf(0L)
    var heatEndedAt by mutableStateOf(0L)
    var heatPeakStep by mutableStateOf(-1)
    var autoCopied by mutableStateOf(false)

    // 1.7.0：设备信息 + 加热记录
    var manufacturer by mutableStateOf("")
    var swRevision by mutableStateOf("")
    var heatRunning by mutableStateOf(false)
    var heatTrace by mutableStateOf<List<String>>(emptyList())
    var lastHeatSummary by mutableStateOf("")

    // 固件
    var latestFw by mutableStateOf("")
    var fwState by mutableStateOf(FwState.IDLE)
    var fwProgress by mutableStateOf(0f)
    var fwMessage by mutableStateOf("")

    // 设置
    var notificationsEnabled by mutableStateOf(true)
    var tutorialSeen by mutableStateOf(false)   // 是否看过 AURA 连接教程

    // 协议收发流水（试错页用）
    val frameLog = mutableStateListOf<String>()

    // 日志（界面上可见，便于自检）
    val logs = mutableStateListOf<String>()

    fun log(msg: String) {
        val stamp = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(java.util.Date())
        logs.add(0, "$stamp  $msg")
        while (logs.size > 60) logs.removeAt(logs.size - 1)
    }

    fun resetDevice() {
        paired = false
        demoMode = false
        connected = false
        deviceName = ""
        serial = ""
        purchaseDate = ""
        battery = 0
        locked = false
        fwVersion = "1.1.11"
        latestFw = ""
        fwState = FwState.IDLE
        fwProgress = 0f
        profile = HeatProfile.STANDARD
        lastSeen = 0L
        lastSeenPlace = ""
        deviceState = -1
        heatStep = -1
        smokeLogs = 0
        chargeLogs = 0
        lastFrame = ""
    }

    // ---------- 持久化（给小组件与冷启动用） ----------

    fun save(ctx: Context) {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        p.putBoolean("ageConfirmed", ageConfirmed)
        p.putBoolean("eulaAccepted", eulaAccepted)
        p.putBoolean("devUnlocked", devUnlocked)
        p.putBoolean("langEn", Lang.en)
        p.putBoolean("serialVerified", serialVerified)
        p.putString("gateSerial", gateSerial)
        p.putLong("gateVerifiedAt", gateVerifiedAt)
        p.putBoolean("paired", paired)
        p.putBoolean("demoMode", demoMode)
        p.putString("deviceName", deviceName)
        p.putString("model", model)
        p.putString("serial", serial)
        p.putString("purchaseDate", purchaseDate)
        p.putBoolean("connected", connected)
        p.putInt("battery", battery)
        p.putString("batteryHealth", batteryHealth)
        p.putString("profile", profile.name)
        p.putBoolean("locked", locked)
        p.putString("fwVersion", fwVersion)
        p.putString("lastWrittenPresetId", lastWrittenPresetId)
        p.putLong("lastWrittenAt", lastWrittenAt)
        p.putLong("lastSeen", lastSeen)
        p.putBoolean("notificationsEnabled", notificationsEnabled)
        p.putBoolean("tutorialSeen", tutorialSeen)
        p.apply()
    }

    fun load(ctx: Context) {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        ageConfirmed = p.getBoolean("ageConfirmed", false)
        eulaAccepted = p.getBoolean("eulaAccepted", false)
        devUnlocked = p.getBoolean("devUnlocked", false)
        Lang.en = p.getBoolean("langEn", false)
        serialVerified = p.getBoolean("serialVerified", false)
        gateSerial = p.getString("gateSerial", "") ?: ""
        gateVerifiedAt = p.getLong("gateVerifiedAt", 0L)
        paired = p.getBoolean("paired", false)
        demoMode = p.getBoolean("demoMode", false)
        deviceName = p.getString("deviceName", "") ?: ""
        model = p.getString("model", "Ploom X ADVANCED") ?: "Ploom X ADVANCED"
        serial = p.getString("serial", "") ?: ""
        purchaseDate = p.getString("purchaseDate", "") ?: ""
        battery = p.getInt("battery", 0)
        batteryHealth = p.getString("batteryHealth", "良好") ?: "良好"
        profile = runCatching { HeatProfile.valueOf(p.getString("profile", "STANDARD")!!) }
            .getOrDefault(HeatProfile.STANDARD)
        locked = p.getBoolean("locked", false)
        fwVersion = p.getString("fwVersion", "1.1.11") ?: "1.1.11"
        lastWrittenPresetId = p.getString("lastWrittenPresetId", "") ?: ""
        lastWrittenAt = p.getLong("lastWrittenAt", 0L)
        lastSeen = p.getLong("lastSeen", 0L)
        notificationsEnabled = p.getBoolean("notificationsEnabled", true)
        tutorialSeen = p.getBoolean("tutorialSeen", false)
        sticksLeft = sticksEstimate(battery)
    }

    fun sticksEstimate(batteryPct: Int): Int =
        (batteryPct / 100f * profile.sticksPerFull).toInt()

    /** 撤销设备校验，下次进 App 会重新要求输入序列号 */
    fun revokeSerial() {
        serialVerified = false
        gateSerial = ""
        gateVerifiedAt = 0L
    }

    companion object {
        const val PREFS = "ploom_state"

        /** 设备序列号位数（AURA 为 19 位，如 UB00xxxxxxxxxxxxxxx） */
        const val SERIAL_LEN = 19
    }
}

/** 小组件读取用（不走 Compose） */
object WidgetData {
    fun read(ctx: Context): Triple<Boolean, Int, String> {
        val p = ctx.getSharedPreferences(AppState.PREFS, Context.MODE_PRIVATE)
        val paired = p.getBoolean("paired", false)
        var battery = p.getInt("battery", 0)
        if (!paired) battery = 0
        val profileName = p.getString("profile", "STANDARD") ?: "STANDARD"
        val label = runCatching { HeatProfile.valueOf(profileName).display }
            .getOrDefault(HeatProfile.STANDARD.display)
        return Triple(paired, battery, label)
    }

    fun deviceName(ctx: Context): String =
        ctx.getSharedPreferences(AppState.PREFS, Context.MODE_PRIVATE)
            .getString("deviceName", "") ?: ""
}
