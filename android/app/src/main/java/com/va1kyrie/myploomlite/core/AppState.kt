package com.va1kyrie.myploomlite.core

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.va1kyrie.myploomlite.ble.AuraProtocol
import com.va1kyrie.myploomlite.ble.PloomModeWriter
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** 四种加热模式（演示命名，按原 App「4 种加热模式 + Eco」的功能面还原） */
enum class HeatProfile(val zh: String, val en: String, val sticksPerFull: Int) {
    STANDARD("标准", "Standard", 20),
    SOFT("柔和", "Soft", 22),
    STRONG("强劲", "Strong", 16),
    ECO("省电", "Eco", 26);

    val display: String get() = "$zh · $en"
}

enum class FwState { IDLE, CHECKING, AVAILABLE, UP_TO_DATE, BLOCKED, RUNNING, DONE, FAILED }

enum class FindVibration { READY, STARTING, ACTIVE, STOPPING, UNCONFIRMED }

enum class DeviceColorRange(val zh: String, val en: String) {
    STANDARD("常规机身", "Standard finishes"),
    JAPAN_LIMITED("日本限定", "Japan editions"),
    INTERNATIONAL_LIMITED("海外限定", "International editions"),
    LEGACY("旧版预览", "Previous preview colors")
}

enum class DeviceBodyColor(
    val id: String,
    val zh: String,
    val en: String,
    val swatch: Long,
    val range: DeviceColorRange = DeviceColorRange.STANDARD,
    val endSwatch: Long = swatch
) {
    JET_BLACK("jet_black", "曜石黑", "Jet Black", 0xFF4A4D54),
    ROSE_GOLD("rose_gold", "玫瑰金", "Rose Gold", 0xFFD7AEA5),
    NAVY_BLUE("navy_blue", "海军蓝", "Navy Blue", 0xFF5376A5),
    SILVER("silver", "月光银", "Luna Silver", 0xFFBFC6D0),
    GLACIER_WHITE("glacier_white", "冰川白", "Glacier White", 0xFFF6F6F1),
    AMBER_HAZE("amber_haze", "琥珀黄", "Amber Haze", 0xFFF5C54C, DeviceColorRange.JAPAN_LIMITED),
    BRONZE_ROYAL("bronze_royal", "皇家铜", "Bronze Royal", 0xFFC08D68, DeviceColorRange.JAPAN_LIMITED),
    AQUA_GREEN("aqua_green", "水漾绿", "Aqua Green", 0xFF519680, DeviceColorRange.JAPAN_LIMITED),
    PURPLE_DUSK("purple_dusk", "暮光紫", "Purple Dusk", 0xFF8057A6, DeviceColorRange.JAPAN_LIMITED),
    FUCHSIA_FLARE("fuchsia_flare", "艳粉色", "Fuchsia Flare", 0xFFDF5397, DeviceColorRange.JAPAN_LIMITED),
    CRIMSON_RED("crimson_red", "绯红", "Crimson Red", 0xFFCC304A, DeviceColorRange.INTERNATIONAL_LIMITED),
    TEAL_ELECTRIC_POP(
        "teal_electric_pop", "电光青", "Teal Electric Pop", 0xFF28C2BC, DeviceColorRange.INTERNATIONAL_LIMITED
    ),
    URBAN_BOREALIS(
        "urban_borealis", "都市极光", "Urban Borealis", 0xFF8558AB, DeviceColorRange.INTERNATIONAL_LIMITED,
        endSwatch = 0xFF368C7B
    ),
    OCEAN("ocean", "深海蓝", "Ocean Blue", 0xFF5F8FBA, DeviceColorRange.LEGACY),
    IRIS("iris", "暮紫", "Evening Violet", 0xFFA68EC6, DeviceColorRange.LEGACY);

    companion object {
        fun fromId(id: String?): DeviceBodyColor = entries.firstOrNull { it.id == id } ?: SILVER
    }
}

enum class ModeWriteResult(val zh: String, val en: String) {
    CONFIRMED("上次切换已由设备确认", "Last change confirmed by the device"),
    REJECTED("设备拒绝了这次切换", "Device rejected the change"),
    SEND_FAILED("蓝牙发送失败", "Bluetooth send failed"),
    CALIBRATION_UNAVAILABLE("读不到可用的设备标定数据", "Device calibration unavailable"),
    HEATING_STARTED("设备开始加热，已停止发送对照配方", "The device started heating. Profile transfer stopped"),
    MISMATCH("设备回读的模式与所选模式不一致", "Device reports a different profile"),
    UNCONFIRMED("未能确认设备是否已切换", "Could not confirm the change"),
    DISCONNECTED("连接中断，未能确认设备是否已切换", "Disconnected before the change could be confirmed")
}

enum class HeatEventKind { PREHEAT, IN_USE, STEP, ENDED, INTERRUPTED }

data class HeatEvent(val elapsedMillis: Long, val kind: HeatEventKind, val step: Int? = null) {
    val label: String
        get() = when (kind) {
            HeatEventKind.PREHEAT -> s("开始预热", "Preheating started")
            HeatEventKind.IN_USE -> s("进入使用状态", "Device in use")
            HeatEventKind.STEP -> s("步进 $step", "Step $step")
            HeatEventKind.ENDED -> s("设备回到待机", "Device returned to standby")
            HeatEventKind.INTERRUPTED -> s("记录中断", "Recording interrupted")
        }
    val timeLabel: String get() = "%.1f s".format(java.util.Locale.US, elapsedMillis / 1000.0)
}

data class HeatRecord(
    val startedAt: Long,
    val mode: DeviceMode?,
    val writtenProfile: String?,
    val events: List<HeatEvent>,
    val complete: Boolean = false
) {
    val durationLabel: String get() = events.last().timeLabel

    val profileLabel: String?
        get() = when {
            writtenProfile == PloomModeWriter.ILUMA_REFERENCE.id -> s("风味对照曲线", "Comparison curve")
            writtenProfile?.endsWith("_custom") == true -> s("自定义曲线", "Custom curve")
            mode == DeviceMode.BALANCED -> s("出厂均衡", "Factory Balanced")
            mode != null -> s("${mode.zh}槽位", "${mode.en} slot")
            else -> null
        }

    fun withEvent(event: HeatEvent): HeatRecord = copy(
        events = events.take(1) + events.drop(1).takeLast(30) + event
    )
}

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
    var deviceAddress by mutableStateOf("")
    var serial by mutableStateOf("")
    var purchaseDate by mutableStateOf("")

    // 连接与设备状态
    var connected by mutableStateOf(false)
    var connecting by mutableStateOf(false)
    var connectionError by mutableStateOf<String?>(null)
    var battery by mutableStateOf(0)
    var batteryAt by mutableStateOf(0L)
    var batteryLive by mutableStateOf(false)
    var readingBattery by mutableStateOf(false)
    var batteryReadFailed by mutableStateOf(false)
    val batteryPercent: Int? get() = battery.takeIf { batteryAt > 0 }
    var batteryHealth by mutableStateOf("")
    var profile by mutableStateOf(HeatProfile.STANDARD)
    var fwVersion by mutableStateOf("1.1.11")
    var sticksLeft by mutableStateOf(0)
    var lastSeen by mutableStateOf(0L)
    var lastSeenPlace by mutableStateOf("")

    // 查找设备
    var rssi by mutableStateOf(0)
    var finding by mutableStateOf(false)
    var findVibration by mutableStateOf(FindVibration.READY)

    // 真机上报的实时状态（由 AuraProtocol 解析）
    var deviceState by mutableStateOf(-1)      // 0 待机 / 1 开盖 / 2 已插烟弹 / 4 加热中
    var heatStep by mutableStateOf(-1)         // 0…6
    var smokeLogs by mutableStateOf(0)
    var chargeLogs by mutableStateOf(0)
    var lastFrame by mutableStateOf("")

    // 充电与信号
    var charging by mutableStateOf<Boolean?>(null)  // 当前 BLE 会话中尚未上报时为 null
    var linkRssi by mutableStateOf(0)          // GATT 链路 RSSI（找烟杆用）

    // 配方 / 模式探测
    var profileValues by mutableStateOf<List<Int>>(emptyList())
    var profileHex by mutableStateOf("")
    var downloadedModeActive by mutableStateOf<Boolean?>(null)
    var downloadedSlot by mutableStateOf<Int?>(null)
    var activeCustomPreset by mutableStateOf<PloomModeWriter.Preset?>(null)
    var lastProfAck by mutableStateOf("")
    var stepAckCount by mutableStateOf(0)   // 1.4.0：本连接内收到多少个 Sxx 写入受理应答

    // 2.0.0：真实加热模式写入状态
    var modeAvailable by mutableStateOf(false)
    var modeWriting by mutableStateOf(false)
    var modeRefreshing by mutableStateOf(false)
    var modeWriteTarget by mutableStateOf("")
    var modeWriteProgress by mutableStateOf(0)
    var modeWriteTotal by mutableStateOf(38)
    var modeWriteResult by mutableStateOf<ModeWriteResult?>(null)
    var lastWrittenPresetId by mutableStateOf("")
    var lastWrittenAt by mutableStateOf(0L)

    val canChangeMode: Boolean
        get() = connected && modeAvailable && !modeWriting && !modeRefreshing

    val isHeatCycleActive: Boolean
        get() = heatRunning || deviceState == AuraProtocol.DEVICE_PREHEATING ||
            deviceState == AuraProtocol.DEVICE_IN_USE

    val canWriteIlumaReference: Boolean
        get() = canChangeMode && devUnlocked && !isHeatCycleActive

    // The device returns a slot number, so a previous write alone cannot identify its current curve.
    val ilumaReferenceUnverified: Boolean
        get() = activeCustomPreset == null && downloadedModeActive == true &&
            downloadedSlot == PloomModeWriter.ILUMA_REFERENCE.number &&
            lastWrittenPresetId == PloomModeWriter.ILUMA_REFERENCE.id

    val currentMode: DeviceMode?
        get() = when (downloadedModeActive) {
            false -> DeviceMode.BALANCED
            true -> DeviceMode.entries.firstOrNull { it.writable && it.num == downloadedSlot }
            null -> null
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
    var activeHeatRecord by mutableStateOf<HeatRecord?>(null)
        internal set
    var heatRecords by mutableStateOf<List<HeatRecord>>(emptyList())
        internal set
    val heatTrace: List<String>
        get() = (activeHeatRecord ?: heatRecords.firstOrNull())?.events.orEmpty()
            .map { "${it.timeLabel} · ${it.label}" }
    val lastHeatSummary: String
        get() = heatRecords.firstOrNull()?.let {
            s("记录 ${it.durationLabel}", "Observed ${it.durationLabel}") +
                if (it.complete) "" else s(" · 记录不完整", " · Incomplete")
        }.orEmpty()
    var weeklyUsage by mutableStateOf<List<UsageDay>>(emptyList())
        internal set

    // 固件
    var latestFw by mutableStateOf("")
    var fwState by mutableStateOf(FwState.IDLE)
    var fwProgress by mutableStateOf(0f)
    var fwMessage by mutableStateOf("")

    // 设置
    var deviceBodyColor by mutableStateOf(DeviceBodyColor.SILVER)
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
        connecting = false
        connectionError = null
        deviceName = ""
        deviceAddress = ""
        serial = ""
        purchaseDate = ""
        battery = 0
        batteryAt = 0L
        batteryLive = false
        readingBattery = false
        batteryReadFailed = false
        batteryHealth = ""
        sticksLeft = 0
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
        charging = null
        lastFrame = ""
        lastWrittenPresetId = ""
        lastWrittenAt = 0L
        modeWriteResult = null
        heatRunning = false
        activeHeatRecord = null
        heatRecords = emptyList()
    }

    // ---------- 持久化（给小组件与冷启动用） ----------

    fun save(ctx: Context) {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        p.putBoolean("ageConfirmed", ageConfirmed)
        p.putBoolean("eulaAccepted", eulaAccepted)
        p.putBoolean("devUnlocked", devUnlocked)
        p.putBoolean("langEn", Lang.en)
        p.putString("deviceBodyColor", deviceBodyColor.id)
        p.putBoolean("serialVerified", serialVerified)
        p.putString("gateSerial", gateSerial)
        p.putLong("gateVerifiedAt", gateVerifiedAt)
        p.putBoolean("paired", paired)
        p.putBoolean("demoMode", demoMode)
        p.putString("deviceName", deviceName)
        p.putString("model", model)
        p.putString("deviceAddress", deviceAddress)
        p.putString("serial", serial)
        p.putString("purchaseDate", purchaseDate)
        p.putBoolean("connected", connected)
        p.putInt("battery", battery)
        p.putLong("batteryAt", batteryAt)
        p.putString("batteryHealth", batteryHealth)
        p.putString("profile", profile.name)
        p.putString("fwVersion", fwVersion)
        p.putString("lastVerifiedPresetId", lastWrittenPresetId)
        p.putLong("lastVerifiedModeAt", lastWrittenAt)
        p.putLong("lastSeen", lastSeen)
        p.putBoolean("notificationsEnabled", notificationsEnabled)
        p.putBoolean("tutorialSeen", tutorialSeen)
        val records = if (paired && !demoMode) (listOfNotNull(activeHeatRecord) + heatRecords) else emptyList()
        p.putString("heatRecordsV1", encodeHeatRecords(records.take(HEAT_HISTORY_LIMIT)))
        p.apply()
    }

    fun load(ctx: Context) {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        ageConfirmed = p.getBoolean("ageConfirmed", false)
        eulaAccepted = p.getBoolean("eulaAccepted", false)
        devUnlocked = p.getBoolean("devUnlocked", false)
        Lang.en = p.getBoolean("langEn", false)
        deviceBodyColor = DeviceBodyColor.fromId(p.getString("deviceBodyColor", null))
        serialVerified = p.getBoolean("serialVerified", false)
        gateSerial = p.getString("gateSerial", "") ?: ""
        gateVerifiedAt = p.getLong("gateVerifiedAt", 0L)
        paired = p.getBoolean("paired", false)
        demoMode = p.getBoolean("demoMode", false)
        deviceName = p.getString("deviceName", "") ?: ""
        model = p.getString("model", "Ploom X ADVANCED") ?: "Ploom X ADVANCED"
        val storedAddress = p.getString("deviceAddress", null)
        val storedSerial = p.getString("serial", "").orEmpty()
        val legacyAddress = storedSerial.takeIf {
            storedAddress == null && paired && !demoMode && it.matches(Regex("[0-9a-fA-F]{12}"))
        }?.uppercase()?.chunked(2)?.joinToString(":")
        deviceAddress = storedAddress ?: legacyAddress.orEmpty()
        serial = if (legacyAddress == null) storedSerial else ""
        purchaseDate = p.getString("purchaseDate", "") ?: ""
        battery = p.getInt("battery", 0)
        batteryAt = p.getLong("batteryAt", 0L)
        batteryHealth = p.getString("batteryHealth", "").orEmpty().takeUnless { it == "良好" }.orEmpty()
        profile = runCatching { HeatProfile.valueOf(p.getString("profile", "STANDARD")!!) }
            .getOrDefault(HeatProfile.STANDARD)
        fwVersion = p.getString("fwVersion", "1.1.11") ?: "1.1.11"
        lastWrittenPresetId = p.getString("lastVerifiedPresetId", "") ?: ""
        lastWrittenAt = p.getLong("lastVerifiedModeAt", 0L)
        lastSeen = p.getLong("lastSeen", 0L)
        // 旧版将读取失败与 0% 一起存成 0；只迁移能明确识别的正数电量。
        if (!p.contains("batteryAt") && battery in 1..100) batteryAt = lastSeen
        notificationsEnabled = p.getBoolean("notificationsEnabled", true)
        tutorialSeen = p.getBoolean("tutorialSeen", false)
        if (paired && !demoMode) heatRecords = decodeHeatRecords(p.getString("heatRecordsV1", null))
        sticksLeft = sticksEstimate(battery)
    }

    private fun encodeHeatRecords(records: List<HeatRecord>): String = JSONArray().apply {
        records.forEach { record ->
            val events = JSONArray()
            record.events.forEach { event ->
                events.put(JSONObject().apply {
                    put("elapsed", event.elapsedMillis)
                    put("kind", event.kind.name)
                    event.step?.let { put("step", it) }
                })
            }
            put(JSONObject().apply {
                put("startedAt", record.startedAt)
                put("complete", record.complete)
                record.mode?.let { put("mode", it.name) }
                record.writtenProfile?.let { put("profile", it) }
                put("events", events)
            })
        }
    }.toString()

    private fun decodeHeatRecords(raw: String?): List<HeatRecord> {
        if (raw == null) return emptyList()
        val records = try {
            JSONArray(raw)
        } catch (_: JSONException) {
            return emptyList()
        }
        return (0 until minOf(records.length(), HEAT_HISTORY_LIMIT)).mapNotNull { index ->
            val record = records.optJSONObject(index) ?: return@mapNotNull null
            val start = record.optLong("startedAt", 0L).takeIf { it > 0 } ?: return@mapNotNull null
            val savedEvents = record.optJSONArray("events") ?: return@mapNotNull null
            val events = (0 until minOf(savedEvents.length(), 32)).mapNotNull event@{ eventIndex ->
                val entry = savedEvents.optJSONObject(eventIndex) ?: return@event null
                val time = entry.optLong("elapsed", -1L).takeIf { it >= 0 } ?: return@event null
                val kind = HeatEventKind.entries.firstOrNull { it.name == entry.optString("kind") }
                    ?: return@event null
                val step = if (kind == HeatEventKind.STEP) {
                    entry.optInt("step", -1).takeIf { it in 0..6 } ?: return@event null
                } else null
                HeatEvent(time, kind, step)
            }
            if (events.isEmpty()) return@mapNotNull null
            val mode = DeviceMode.entries.firstOrNull { it.name == record.optString("mode") }
            val profile = record.optString("profile").takeIf { it.isNotBlank() }
            HeatRecord(start, mode, profile, events, record.optBoolean("complete") && events.last().kind == HeatEventKind.ENDED)
        }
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
        const val HEAT_HISTORY_LIMIT = 8

        /** 设备序列号位数（AURA 为 19 位，如 UB00xxxxxxxxxxxxxxx） */
        const val SERIAL_LEN = 19
    }
}

/** 小组件读取用（不走 Compose） */
object WidgetData {
    fun read(ctx: Context): Triple<Boolean, Int?, String?> {
        val p = ctx.getSharedPreferences(AppState.PREFS, Context.MODE_PRIVATE)
        val paired = p.getBoolean("paired", false) && !p.getBoolean("demoMode", false)
        val battery = p.getInt("battery", 0).takeIf { value ->
            paired && (p.getLong("batteryAt", 0L) > 0L ||
                (!p.contains("batteryAt") && value in 1..100 && p.getLong("lastSeen", 0L) > 0L))
        }
        val label = if (paired && p.getLong("lastVerifiedModeAt", 0L) > 0L) {
            val id = p.getString("lastVerifiedPresetId", "").orEmpty()
            val mode = DeviceMode.ofPreset(id.removeSuffix("_custom"))
            val en = p.getBoolean("langEn", false)
            if (id == PloomModeWriter.ILUMA_REFERENCE.id) {
                if (en) "IQOS comparison" else "IQOS 风味对照"
            } else if (id.endsWith("_custom")) {
                if (en) "Custom" else "自定义"
            } else if (en) mode.en else mode.zh
        } else null
        return Triple(paired, battery, label)
    }

    fun deviceName(ctx: Context): String =
        ctx.getSharedPreferences(AppState.PREFS, Context.MODE_PRIVATE)
            .getString("deviceName", "") ?: ""
}
