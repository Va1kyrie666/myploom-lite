package com.va1kyrie.myploomlite.ble

/**
 * AURA 的真实帧格式（由 2026-12-11 的真机抓包反推，25/25 条全部吻合）：
 *
 *     [LEN][CMD][DATA …]
 *
 * LEN = 后面紧跟的字节数（CMD + DATA），不含 LEN 自己。
 * 例：`03 3C 40 00` → LEN=3、CMD=0x3C(STM_BAT_LEVEL)、DATA=`40 00`（小端 16 位 = 64%）
 *
 * 已在真机观察到（设备 → App）：
 *   0x30 STM_DEVICE_STATUS_INFO  15 字节状态块
 *   0x31 STM_DEVICE_STATUS_CHG   状态变化：DATA[0]=当前状态位，DATA[1]=前一状态位
 *   0x33 STM_BAT_CONDITION       电池状态（100 = 正常）
 *   0x34 STM_CHARGE_CONDITION    DATA[1] 的 0…6 = 接入充电线，7 = 未接入
 *   0x35 STM_LOG_COUNT           吸烟日志数(LE16) + 充电日志数(LE16)
 *   0x3C STM_BAT_LEVEL           电量百分比（LE16，实测 64 / 61）
 *   0x9F STM_LOCK_PATTERN        锁图案（11 字节，全 0 = 未设置）
 *   0xF0 STM_HEAT_STEP_CHANGE    加热步进 0…6（一支烟弹的完整过程）
 *
 * 状态位取最高有效位，0x00 和 0x40 表示待机。
 */
object AuraProtocol {

    const val DEVICE_IDLE = 0x00
    const val DEVICE_PREHEATING = 0x02
    const val DEVICE_IN_USE = 0x04
    const val DEVICE_CHARGING = 0x08

    class Frame(val cmd: Int, val data: ByteArray) {
        val name: String get() = nameOf(cmd)
        fun hex(): String = data.joinToString(" ") { "%02X".format(it) }
    }

    object Apl {
        const val BAT_LEVEL = 0x7B            // 123
        const val BAT_CONDITION = 0x7C        // 124
        const val LOCK = 0xA0                 // 160
        const val LOCK_CHANGE = 0x9E          // 158
        const val RSSI_REQ = 0xFD             // 253
        const val VIBRATION_REQ = 0x79        // 121
        const val INIT_COMM_SEQ = 0xE3        // 227
        const val SET_PROF_REQ = 0xA4         // 164
        const val SET_PROF_NUM_REQ = 0xA2     // 162
        const val DL_PROF_NUM_REQ = 0xA3      // 163
        const val MASTER_PROF_REQ = 0xA5      // 165
        const val SET_PROF_NUM_INIT = 0xA6    // 166
        const val SET_HEAT_PROF_S00 = 0xA7    // 167  第 0 段，一直到 S19 = 0xBA
        const val SET_HEAT_PROF_S19 = 0xBA    // 186
        const val SMOKING_LOG_REQ = 0xC1      // 193
        const val CHARGE_LOG_REQ = 0xC2       // 194

        // ── 1.4.0 新挖出来的（官方 JS 命令表 WRITE_ID，与上面同源，之前只挖到 0xBA 就停了）──
        const val OTHER_DAT01 = 0xBB          // 187  燥弹收尾/预热/保护参数
        const val OTHER_DAT02 = 0xBC          // 188  filter1..3
        const val OTHER_DAT03 = 0xBD          // 189  filter4..5
        const val OTHER_DAT04 = 0xBE          // 190  lastThreshold1..6
        const val OTHER_DAT05 = 0xC7          // 199  lastThreshold7..12
        const val OTHER_DAT06 = 0xC8          // 200  lastThreshold13..18
        const val OTHER_DAT07 = 0xC9          // 201  lastThreshold19..27
        const val OTHER_DAT08 = 0xD4          // 212  initialResistanceTime0..9
        const val OTHER_DAT09 = 0xD5          // 213  initialResistanceReturn0..4
        const val OTHER_DAT10 = 0xD6          // 214  initialResistanceReturn5..9
        const val LEAFLET_ID1 = 0xD7          // 215  leaflet0..9
        const val LEAFLET_ID2 = 0xD8          // 216  leaflet10..19
        const val GET_HEAT_PROF = 0xD9        // 217  ★ 读「整条完整配方」——以前完全没发过
        const val P2P = 0xFB                  // 251  写完后的点对点收尾
        const val SET_PROF_COMPLETE = 0x3F    // 63   ★ 提交/完成（以前把它当成「设备的 ACK」）
        const val PRODUCT_REGIST = 0xBF       // 191
        const val REQ_FINISH = 0xC0           // 192
        const val DEVICE_VARIATION = 0xE0     // 224
        const val PRODUCT_ID = 0xE1           // 225
    }

    object Stm {
        const val MAIN_DEVICE_STATE = 0x18    // 24
        const val DEVICE_STATUS_INFO = 0x30   // 48
        const val DEVICE_STATUS_CHG = 0x31    // 49
        const val BAT_CONDITION = 0x33        // 51
        const val CHARGE_CONDITION = 0x34     // 52
        const val LOG_COUNT = 0x35            // 53
        const val BAT_LEVEL = 0x3C            // 60
        const val PROF_NUM = 0x3D             // 61  生效来源：00 出厂 / 01 已下载配方
        const val DL_PROF = 0x3E              // 62  已下载配方槽，DATA[1] 为槽号
        const val SET_PROF_ACK = 0x3F         // 63  A4 的结果：00 成功 / FF 拒绝
        const val PROF_CHUNK1 = 0x44          // 68  主配方数据 1/3
        const val PROF_CHUNK2 = 0x45          // 69  2/3
        const val PROF_CHUNK3 = 0x46          // 70  3/3
        const val VIBRATION_STATUS = 0x7A
        const val LOCK_PATTERN = 0x9F         // 159
        const val HEAT_STEP_CHANGE = 0xF0     // 240
        const val RSSI_SEND = 0xFC            // 252

        // ── 1.4.0 新增：写入链路的应答帧 ──
        const val SET_PROF_COMPLETE = 0x43    // 67   LEAFLET_ID2 之后设备回这个
        const val HEAT_PROF_SAVE = 0x87       // 135  ★ 设备确认「配方已落盘」——唯一可信的成功信号
        const val STEP_ACK_S00 = 0x88         // 136  写 S00 的应答，一直到 S19 = 0x9B
        const val STEP_ACK_S19 = 0x9B         // 155
        const val LEAFLET_ACK1 = 0xDA         // 218
        const val LEAFLET_ACK2 = 0xDB         // 219
        const val P2P_COMPLETE = 0xFA         // 250
        const val DEVICE_VARIATION = 0x47     // 71
        const val PRODUCT_ID1 = 0xE1          // 225
        const val PRODUCT_ID2 = 0xE2          // 226
    }

    private val names: Map<Int, String> = mapOf(
        Stm.MAIN_DEVICE_STATE to "STM_MAIN_DEVICE_STATE",
        Stm.DEVICE_STATUS_INFO to "STM_DEVICE_STATUS_INFO",
        Stm.DEVICE_STATUS_CHG to "STM_DEVICE_STATUS_CHG",
        Stm.BAT_CONDITION to "STM_BAT_CONDITION",
        Stm.CHARGE_CONDITION to "STM_CHARGE_CONDITION",
        Stm.LOG_COUNT to "STM_LOG_COUNT",
        Stm.BAT_LEVEL to "STM_BAT_LEVEL",
        Stm.VIBRATION_STATUS to "STM_VIBRATION_STATUS",
        Stm.LOCK_PATTERN to "STM_LOCK_PATTERN",
        Stm.HEAT_STEP_CHANGE to "STM_HEAT_STEP_CHANGE",
        Stm.RSSI_SEND to "STM_RSSI_SEND",
        Apl.BAT_LEVEL to "APL_BAT_LEVEL",
        Apl.BAT_CONDITION to "APL_BAT_CONDITION",
        Apl.LOCK to "APL_LOCK",
        Apl.LOCK_CHANGE to "APL_LOCK_CHANGE",
        Apl.RSSI_REQ to "APL_RSSI_REQ",
        Apl.VIBRATION_REQ to "APL_VIBRATION_REQ",
        Apl.INIT_COMM_SEQ to "APL_REQ_INIT_COMM_SEQ",
        Apl.SET_PROF_REQ to "APL_SET_PROF_REQ",
        Apl.SET_PROF_NUM_REQ to "APL_SET_PROF_NUM_REQ",
        Apl.SMOKING_LOG_REQ to "APL_SMOKING_LOG_REQ",
        Apl.CHARGE_LOG_REQ to "APL_CHARGE_LOG_REQ",
        // 1.4.0
        Stm.SET_PROF_COMPLETE to "STM_SET_PROF_COMPLETE",
        Stm.HEAT_PROF_SAVE to "STM_HEAT_PROF_SAVE",
        Stm.LEAFLET_ACK1 to "STM_LEAFLETID1_ACK",
        Stm.LEAFLET_ACK2 to "STM_LEAFLETID2_ACK",
        Stm.P2P_COMPLETE to "STM_P2P_COMPLETE",
        Stm.DEVICE_VARIATION to "STM_DEVICE_VARIATION",
        Stm.PRODUCT_ID1 to "STM_PRODUCT_ID1",
        Stm.PRODUCT_ID2 to "STM_PRODUCT_ID2",
        Apl.OTHER_DAT01 to "APL_SET_HEAT_PROF_OTHER_DAT01",
        Apl.OTHER_DAT02 to "APL_SET_HEAT_PROF_OTHER_DAT02",
        Apl.OTHER_DAT03 to "APL_SET_HEAT_PROF_OTHER_DAT03",
        Apl.OTHER_DAT04 to "APL_SET_HEAT_PROF_OTHER_DAT04",
        Apl.OTHER_DAT05 to "APL_SET_HEAT_PROF_OTHER_DAT05",
        Apl.OTHER_DAT06 to "APL_SET_HEAT_PROF_OTHER_DAT06",
        Apl.OTHER_DAT07 to "APL_SET_HEAT_PROF_OTHER_DAT07",
        Apl.OTHER_DAT08 to "APL_SET_HEAT_PROF_OTHER_DAT08",
        Apl.OTHER_DAT09 to "APL_SET_HEAT_PROF_OTHER_DAT09",
        Apl.OTHER_DAT10 to "APL_SET_HEAT_PROF_OTHER_DAT10",
        Apl.LEAFLET_ID1 to "APL_SET_HEAT_PROF_LEAFLETID1",
        Apl.LEAFLET_ID2 to "APL_SET_HEAT_PROF_LEAFLETID2",
        Apl.GET_HEAT_PROF to "APL_GET_HEAT_PROF_REQ",
        Apl.P2P to "APL_P2P",
        Apl.SET_PROF_COMPLETE to "APL_SET_PROF_COMPLETE",
        Apl.PRODUCT_ID to "APL_PRODUCT_ID",
        Apl.DEVICE_VARIATION to "APL_DEVICE_VARIATION",
        Apl.PRODUCT_REGIST to "APL_PRODUCT_REGIST"
    )

    fun nameOf(cmd: Int): String = names[cmd] ?: "CMD_0x%02X".format(cmd)

    /** 组帧：[LEN][CMD][DATA] */
    fun encode(cmd: Int, data: ByteArray = ByteArray(0)): ByteArray {
        val len = 1 + data.size
        return byteArrayOf(len.toByte(), cmd.toByte()) + data
    }

    /**
     * 解析一段通知里的所有帧。
     * 真机一次 Indication 可能塞多帧，所以要循环切；长度不合法就丢弃剩余字节。
     */
    fun parse(bytes: ByteArray): List<Frame> {
        val out = ArrayList<Frame>(2)
        var i = 0
        while (i + 1 < bytes.size) {
            val len = bytes[i].toInt() and 0xFF
            if (len == 0) break
            val end = i + 1 + len
            if (end > bytes.size) break
            val cmd = bytes[i + 1].toInt() and 0xFF
            val data = bytes.copyOfRange(i + 2, end)
            out.add(Frame(cmd, data))
            i = end
        }
        return out
    }

    fun le16(data: ByteArray, offset: Int = 0): Int? =
        if (data.size >= offset + 2)
            (data[offset].toInt() and 0xFF) or ((data[offset + 1].toInt() and 0xFF) shl 8)
        else null

    fun deviceStatus(value: Byte?): Int? {
        val flags = value?.toInt()?.and(0xFF) ?: return null
        return when (val status = Integer.highestOneBit(flags)) {
            DEVICE_IDLE, 0x40 -> DEVICE_IDLE
            0x01, DEVICE_PREHEATING, DEVICE_IN_USE, DEVICE_CHARGING, 0x10, 0x20 -> status
            else -> null
        }
    }

    fun chargingFromStatus(data: ByteArray): Boolean? = when (data.getOrNull(1)?.toInt()) {
        0, 1, 2, 3, 4, 5, 6 -> true
        7 -> false
        else -> null
    }

    fun vibratingFromStatus(data: ByteArray): Boolean? =
        data.firstOrNull()?.let { it == 0.toByte() }

    /** 给人看的解释，日志与仪表盘共用 */
    fun describe(f: Frame): String = when (f.cmd) {
        Stm.BAT_LEVEL -> le16(f.data)?.let { "电量 $it%" } ?: "电量（数据不足）"
        Stm.BAT_CONDITION -> f.data.firstOrNull()?.let { "电池状态 $it${if (it >= 90) "（良好）" else ""}" } ?: "电池状态"
        Stm.CHARGE_CONDITION -> when (chargingFromStatus(f.data)) {
            true -> "已接入充电线"
            false -> "未接入充电线"
            null -> "充电状态未知"
        }
        Stm.PROF_NUM -> when (f.data.firstOrNull()?.toInt()) {
            0 -> "出厂曲线生效"
            1 -> "已下载配方生效"
            else -> "生效来源未知（${f.hex()}）"
        }
        Stm.DL_PROF -> "已下载配方槽 ${f.data.getOrNull(1)?.toInt()?.and(0xFF) ?: "未上报"}"
        Stm.VIBRATION_STATUS -> when (vibratingFromStatus(f.data)) {
            true -> "烟杆正在震动"
            false -> "烟杆已停止震动"
            null -> "震动状态未知"
        }
        Stm.SET_PROF_ACK -> when (f.data.firstOrNull()?.toInt()) {
            0 -> "配方提交受理"
            null -> "提交回应缺少结果"
            else -> "配方提交被拒绝（${f.hex()}）"
        }
        Stm.PROF_CHUNK1, Stm.PROF_CHUNK2, Stm.PROF_CHUNK3 ->
            "配方数据片段 ${f.data.size} 字节"
        Stm.RSSI_SEND -> f.data.firstOrNull()?.let {
            val dbm = it.toInt()      // 有符号
            "信号 ${if (dbm > 0) dbm - 256 else dbm} dBm（原始 ${"%02X".format(it)}）"
        } ?: "信号"
        Stm.DEVICE_STATUS_CHG -> {
            val now = deviceStatus(f.data.getOrNull(0))
            val prev = deviceStatus(f.data.getOrNull(1))
            "状态 ${stateName(now)}（前一状态 ${stateName(prev)}）"
        }
        Stm.LOG_COUNT -> {
            val smoke = le16(f.data, 0)
            val charge = le16(f.data, 2)
            "吸烟日志 $smoke 条 / 充电日志 $charge 条"
        }
        Stm.HEAT_STEP_CHANGE -> "加热步进 ${f.data.firstOrNull()?.toInt() ?: -1} / 6"
        Stm.LOCK_PATTERN -> if (f.data.all { it == 0.toByte() }) "锁图案：未设置" else "锁图案：已设置（${f.data.size} 字节）"
        Stm.DEVICE_STATUS_INFO -> "状态块 ${f.data.size} 字节"
        Apl.PRODUCT_ID, Stm.PRODUCT_ID1, Stm.PRODUCT_ID2 -> {
            val ascii = f.data.map { if (it in 32..126) it.toInt().toChar() else '.' }.joinToString("")
            "产品标识 \"$ascii\""
        }
        Stm.DEVICE_VARIATION -> "设备变体 ${f.data.joinToString(" ") { "%02X".format(it) }}" +
            (AuraProtocol.le16(f.data)?.let { "（$it）" } ?: "")
        Stm.HEAT_PROF_SAVE -> {
            val v = f.data.firstOrNull()?.toInt()?.and(0xFF)
            when (v) {
                0 -> "★ 配方已保存（0x87 00）"
                0xFF -> "配方状态：未保存 / 该槽为空（0x87 FF）"
                null -> "配方状态（0x87，无数据）"
                else -> "配方状态 0x87 ${"%02X".format(v)}"
            }
        }
        Stm.SET_PROF_COMPLETE -> "提交应答 ${f.data.joinToString(" ") { "%02X".format(it) }}"
        Stm.LEAFLET_ACK1, Stm.LEAFLET_ACK2,
        Stm.P2P_COMPLETE -> "写入链路应答 ${f.data.joinToString(" ") { "%02X".format(it) }}"
        in Stm.STEP_ACK_S00..Stm.STEP_ACK_S19 -> {
            val idx = f.cmd - Stm.STEP_ACK_S00
            "★ S%02d 段写入被受理（%s）".format(idx, f.data.joinToString(" ") { "%02X".format(it) }.ifBlank { "无数据" })
        }
        else -> ""
    }

    /**
     * 官方 1.1.11 的 SET_HEAT_PROF_Sxx 帧（JS 里叫 sendStep）。
     *
     * DATA 结构（10 字节本体）：
     *   [0..1] 电阻码 LE16（不是温度！由 getRegistance(温度, 主配方) 算出来的）
     *   [2]    该段时长（秒）
     *   [3..4] 温度 LE16（°C）
     *   [5..8] 抽吸阈值 ×1000 LE32
     *   [9]    震动开始
     *
     * S00 直接发这 10 字节；S01–S19 前面还要多一个 0x01。
     * → 这就是 1.3.0 那 8 种写法全部被静默丢弃的根本原因：长度不对，设备直接不认。
     */
    fun stepFrame(
        index: Int,
        resistance: Int,
        timeSec: Int,
        tempC: Int,
        puffThreshold: Int,
        vibeStart: Int
    ): ByteArray {
        val puff = puffThreshold * 1000
        val body = byteArrayOf(
            (resistance and 0xFF).toByte(),
            ((resistance shr 8) and 0xFF).toByte(),
            (timeSec and 0xFF).toByte(),
            (tempC and 0xFF).toByte(),
            ((tempC shr 8) and 0xFF).toByte(),
            (puff and 0xFF).toByte(),
            ((puff shr 8) and 0xFF).toByte(),
            ((puff shr 16) and 0xFF).toByte(),
            ((puff shr 24) and 0xFF).toByte(),
            (vibeStart and 0xFF).toByte()
        )
        val data = if (index == 0) body else byteArrayOf(0x01) + body
        return encode(Apl.SET_HEAT_PROF_S00 + index, data)
    }

    /**
     * 官方 1.1.11 的**完整写配方事务**（JS 里 writeProfile 那 30 多帧）。
     *
     * 顺序：S00–S19 → OTHER_DAT01–10 → LEAFLETID1/2 → P2P → A4 01（提交）
     * 之前所有实验都只发了半套，设备当然不认。
     */
    fun fullProfileTransaction(
        resistances: List<Int>,
        temperatures: List<Int>,
        stepTimeSec: Int = 3,
        puffThreshold: Int = 1,
        vibeStart: Int = 0,
        profileNum: Int = 0,
        leaflet: Int = 1
    ): List<ByteArray> {
        val out = ArrayList<ByteArray>(40)
        fun le16(v: Int) = byteArrayOf((v and 0xFF).toByte(), ((v shr 8) and 0xFF).toByte())
        fun le32(v: Int) = byteArrayOf(
            (v and 0xFF).toByte(), ((v shr 8) and 0xFF).toByte(),
            ((v shr 16) and 0xFF).toByte(), ((v shr 24) and 0xFF).toByte()
        )

        // 1) 20 段
        for (i in 0..19) {
            out.add(
                stepFrame(
                    i,
                    resistances.getOrElse(i) { 0 },
                    stepTimeSec,
                    temperatures.getOrElse(i) { 0 },
                    puffThreshold,
                    vibeStart
                )
            )
        }

        // 2) OTHER_DAT01：profileNum / 抽吸计数 / 预热 / 保护参数
        out.add(
            encode(
                Apl.OTHER_DAT01,
                byteArrayOf(
                    profileNum.toByte(),
                    0x01,                       // puffFinishCountEnabled
                    0x00,                       // puffFinishCount
                    0x01,                       // enableStep
                    0x0F,                       // preheatReadyTime
                    0x00,
                    0x00, 0x00,                 // protectionDetection
                    0x00, 0x00                  // protectionReturn
                )
            )
        )

        // 3) OTHER_DAT02：filter1..3（各 LE32）
        out.add(encode(Apl.OTHER_DAT02, ByteArray(12)))

        // 4) OTHER_DAT03：filter4..5
        out.add(encode(Apl.OTHER_DAT03, ByteArray(8)))

        // 5) OTHER_DAT04..07：lastThreshold1..27（各 LE16）
        out.add(encode(Apl.OTHER_DAT04, ByteArray(12)))
        out.add(encode(Apl.OTHER_DAT05, ByteArray(12)))
        out.add(encode(Apl.OTHER_DAT06, ByteArray(12)))
        out.add(encode(Apl.OTHER_DAT07, ByteArray(18)))

        // 6) OTHER_DAT08：initialResistanceTime0..9（各 1 字节）
        out.add(encode(Apl.OTHER_DAT08, ByteArray(10)))

        // 7) OTHER_DAT09/10：initialResistanceReturn0..9（各 LE16）
        out.add(encode(Apl.OTHER_DAT09, ByteArray(10)))
        out.add(encode(Apl.OTHER_DAT10, ByteArray(10)))

        // 8) LEAFLETID1/2：leaflet0..19（各 1 字节）
        out.add(encode(Apl.LEAFLET_ID1, ByteArray(10) { leaflet.toByte() }))
        out.add(encode(Apl.LEAFLET_ID2, ByteArray(10) { leaflet.toByte() }))

        // 9) P2P：官方在 profileNum == 8 时传 1，否则 0
        out.add(encode(Apl.P2P, byteArrayOf(if (profileNum == 8) 1 else 0)))

        // 10) 提交
        out.add(encode(Apl.SET_PROF_REQ, byteArrayOf(0x01)))
        return out
    }

    /** 把 0x44/0x45/0x46 攒起来的小端 16 位数组转成数值列表 */
    fun decodeProfileValues(bytes: ByteArray): List<Int> {
        val out = ArrayList<Int>(bytes.size / 2)
        var i = 0
        while (i + 1 < bytes.size) {
            out.add((bytes[i].toInt() and 0xFF) or ((bytes[i + 1].toInt() and 0xFF) shl 8))
            i += 2
        }
        return out
    }

    fun stateName(code: Int?): String = when (code) {
        DEVICE_IDLE -> "0 待机"
        1 -> "1 自动加热触发"
        DEVICE_PREHEATING -> "2 预热中"
        DEVICE_IN_USE -> "4 使用中"
        DEVICE_CHARGING -> "8 充电中"
        0x10 -> "16 温度异常"
        0x20 -> "32 设备告警"
        null -> "?"
        else -> code.toString()
    }

    /**
     * 官方 JS 的 getRegistance(温度, 主配方)：把目标温度换算成设备认识的「电阻码」。
     *
     * 主配方（A5 读到的 20 个值）在这里当标定表用，只用到 1/2/3/4/7/8/11/14/15 这九个点。
     * 反向（电阻码 → 温度）用暴力搜索，够 UI 显示用。
     */
    object ProfileMath {

        private fun m(master: List<Int>, i: Int): Int = master.getOrElse(i) { 0 }

        /** 温度（°C）→ 电阻码；master 为空时退回原值 */
        fun resistance(tempC: Int, master: List<Int>): Int {
            if (master.size < 16) return tempC
            if (tempC == 0 || tempC == 1000) return tempC
            val a = kotlin.math.abs(tempC)
            val sign = if (tempC < 0) -1 else 1
            when (a) {
                245 -> return sign * m(master, 3)
                250 -> return sign * m(master, 2)
                275 -> return sign * m(master, 1)
                320 -> return sign * m(master, 14)
            }
            val c7 = m(master, 7).toDouble()
            val c8 = m(master, 8).toDouble()
            val k = if (c8 != 0.0) c7 / c8 else 0.0
            val w = m(master, 11) * (320 - a) / 75.0 + m(master, 15) * (a - 245) / 75.0
            val v = if (a == 300) (w / 1000.0) * k * (306 - m(master, 4) / 10.0)
            else (w / 1000.0) * k * (a - m(master, 4) / 10.0)
            val raw = m(master, 3) + v
            return sign * Math.round(raw).toInt()
        }

        /** 电阻码 → 温度（反解，200…350 里找最接近的） */
        fun temperatureOf(code: Int, master: List<Int>): Int? {
            if (master.size < 16) return null
            var best: Int? = null
            var bestDiff = Int.MAX_VALUE
            for (t in 200..350) {
                val d = kotlin.math.abs(resistance(t, master) - code)
                if (d < bestDiff) {
                    bestDiff = d
                    best = t
                }
            }
            return if (bestDiff <= 60) best else null
        }
    }
}
