package com.va1kyrie.myploomlite.ble

/**
 * 写入加热模式的完整实现。
 *
 * 移植自开源实现 ploom-rs（crates/ploom-protocol/src/heating.rs, calibration.rs）。
 * 关键点（我们之前全错在这里）：
 *   1. 每段帧： [0x01 仅第 0 段] 电阻 u16 | 时长 u8 | 温度 i16 | 梯度×1000 i32 | 0xFF
 *      —— 0xFF 是段结束标记；0x01 只加在第一段，不是每段都加。
 *   2. 20 段之后还要发 0xBB..0xD8（真实常量，不是 0）、0xFB，再发
 *      0xCB / 0xCC / 0xCD / 0xCE 这 4 帧 AUTO_START 参数块，最后 A4 01 提交。
 *   3. 电阻码用 getRes(温度, 主配方) 换算；0xCB 里的 leaflet 常量由主配方[7] 决定。
 *
 * 总计 38 帧。
 */
object PloomModeWriter {

    data class Step(val durationSec: Int, val tempC: Int, val gradient: Double)

    data class Preset(
        val id: String,
        val title: String,
        val number: Int,
        val steps: Int,
        val d: Int,
        val volts: List<Int>,
        val thresholds: List<Int>,
        val d4: Int,
        val d5: Int,
        val curve: List<Step>
    )

    private const val NO_SLOPE = 1000.0

    val DELICATE = Preset(
        "delicate", "Delicate 柔和", 1, 8, 19,
        listOf(3390, 3435, 3520, 4775, 4730, 4593),
        listOf(3340, 3315, 3300), 24, 20000,
        listOf(
            Step(60, 300, NO_SLOPE),
            Step(19, 300, NO_SLOPE),
            Step(15, 300, -0.013),
            Step(15, -220, NO_SLOPE),
            Step(9, 221, NO_SLOPE),
            Step(231, 240, 0.009),
            Step(75, 250, 0.009),
            Step(15, 0, 0.025)
        )
    )

    val INTENSE = Preset(
        "intense", "Intense 浓烈", 2, 6, 23,
        listOf(3425, 3470, 3555, 4810, 4765, 4628),
        listOf(3375, 3350, 3335), 29, 23100,
        listOf(
            Step(60, 320, NO_SLOPE),
            Step(23, 320, NO_SLOPE),
            Step(20, 320, -0.01),
            Step(11, -255, NO_SLOPE),
            Step(6, 256, NO_SLOPE),
            Step(143, 275, 0.009)
        )
    )

    val BATTERY_SAVER = Preset(
        "battery", "Battery Saver 省电", 3, 8, 18,
        listOf(3390, 3435, 3520, 4775, 4730, 4593),
        listOf(3340, 3315, 3300), 24, 22100,
        listOf(
            Step(60, 320, NO_SLOPE),
            Step(18, 320, NO_SLOPE),
            Step(20, 320, -0.012),
            Step(14, -245, NO_SLOPE),
            Step(7, 245, NO_SLOPE),
            Step(4, 245, 0.01),
            Step(110, 240, 0.009),
            Step(25, 255, 0.009)
        )
    )

    val PRESETS = listOf(DELICATE, INTENSE, BATTERY_SAVER)

    const val ILUMA_HOLD_TEMP_C = 245
    const val ILUMA_HOLD_SECONDS = 231
    val ILUMA_REFERENCE = custom(DELICATE, ILUMA_HOLD_TEMP_C, ILUMA_HOLD_SECONDS).copy(
        id = "iluma_reference_custom",
        title = "IQOS flavor comparison"
    )

    fun byId(id: String): Preset? = PRESETS.firstOrNull { it.id == id }

    /**
     * 以某档预设为基底生成自定义曲线：只替换「保持段」。
     * 保持段 = 温度为正、时长 ≥30s 的最长一段（实测设备合法的改写范围就是 240–320°C / 30–255s）。
     */
    fun custom(base: Preset, holdTempC: Int, holdSecs: Int): Preset {
        val cur = base.curve.toMutableList()
        val idx = cur.indices
            .filter { cur[it].tempC > 0 && cur[it].durationSec >= 30 }
            .maxByOrNull { cur[it].durationSec }
            ?: (cur.size - 1)
        val t = holdTempC.coerceIn(240, 320)
        val d = holdSecs.coerceIn(30, 255)
        cur[idx] = Step(d, t, cur[idx].gradient)
        return Preset(
            id = base.id + "_custom",
            title = base.title.substringBefore(' ') + " 自定义",
            number = base.number,
            steps = base.steps,
            d = base.d,
            volts = base.volts,
            thresholds = base.thresholds,
            d4 = base.d4,
            d5 = base.d5,
            curve = cur
        )
    }

    private fun m(list: List<Int>, i: Int): Int = list.getOrElse(i) { 0 }

    private fun dartRound(x: Double): Int {
        val a = kotlin.math.abs(x) + 0.5
        val r = kotlin.math.floor(a)
        return (if (x < 0) -r else r).toInt()
    }

    /** BTUtils.getRes：温度 → 加热电阻码（用主配方当标定表） */
    fun getRes(temp: Int, masters: List<Int>): Int {
        if (temp == 0 || temp == 1000) return temp
        val negative = temp < 0
        val r = kotlin.math.abs(temp)
        val fixed = when (r) {
            245 -> 3
            250 -> 2
            275 -> 1
            320 -> 14
            else -> null
        }
        val magnitude = if (fixed != null) {
            m(masters, fixed)
        } else {
            val p = ((m(masters, 11) * (320 - r)).toDouble() / 75.0 +
                (m(masters, 15) * (r - 245)).toDouble() / 75.0) / 1000.0
            val base = if (r == 300) 306.0 else r.toDouble()
            val div = m(masters, 8)
            val ratio = if (div == 0) 0.0 else m(masters, 7).toDouble() / div.toDouble()
            dartRound(m(masters, 3) + p * ratio * (base - m(masters, 4) / 10.0))
        }
        return if (negative) -magnitude else magnitude
    }

    /** 0xCB 里的 leaflet 常量，由主配方[7] 决定（官方 App 同款映射） */
    fun leafletConst(masters: List<Int>): Int? {
        val key = m(masters, 7)
        return when (key) {
            in 1294..1330 -> 60
            in 1269..1293 -> 62
            in 1245..1268 -> 64
            in 1195..1244 -> 65
            in 1171..1194 -> 66
            in 1146..1170 -> 68
            in 1122..1145 -> 70
            else -> null
        }
    }

    private fun bytes(vararg v: Int): ByteArray = ByteArray(v.size) { v[it].toByte() }

    private fun le16(v: Int): ByteArray = byteArrayOf(
        (v and 0xFF).toByte(),
        ((v shr 8) and 0xFF).toByte()
    )

    private fun le32(v: Int): ByteArray = byteArrayOf(
        (v and 0xFF).toByte(),
        ((v shr 8) and 0xFF).toByte(),
        ((v shr 16) and 0xFF).toByte(),
        ((v shr 24) and 0xFF).toByte()
    )

    private fun words(values: List<Int>): ByteArray {
        val out = ByteArray(values.size * 2)
        values.forEachIndexed { i, v ->
            out[i * 2] = (v and 0xFF).toByte()
            out[i * 2 + 1] = ((v shr 8) and 0xFF).toByte()
        }
        return out
    }

    private fun dwords(values: List<Int>): ByteArray {
        val out = ByteArray(values.size * 4)
        values.forEachIndexed { i, v ->
            out[i * 4] = (v and 0xFF).toByte()
            out[i * 4 + 1] = ((v shr 8) and 0xFF).toByte()
            out[i * 4 + 2] = ((v shr 16) and 0xFF).toByte()
            out[i * 4 + 3] = ((v shr 24) and 0xFF).toByte()
        }
        return out
    }

    /**
     * 生成完整的 38 帧写入序列。masters 是 A5 读到的 20 个标定值。
     * 返回 null 表示标定表不完整（读没读到配方）。
     */
    fun frames(preset: Preset, masters: List<Int>): List<ByteArray>? {
        if (masters.size < 16) return null
        val leaflet = leafletConst(masters) ?: return null
        val out = ArrayList<ByteArray>(38)

        // 1) 20 段
        for (i in 0 until 20) {
            val step = preset.curve.getOrNull(i) ?: Step(0, 0, 0.0)
            val res = getRes(step.tempC, masters)
            val grad = (step.gradient * 1000.0).toInt()
            val body = ArrayList<Byte>(11)
            if (i == 0) body.add(0x01)
            le16(res).forEach { body.add(it) }
            body.add(step.durationSec.toByte())
            le16(step.tempC).forEach { body.add(it) }
            le32(grad).forEach { body.add(it) }
            body.add(0xFF.toByte())
            out.add(
                AuraProtocol.encode(
                    AuraProtocol.Apl.SET_HEAT_PROF_S00 + i,
                    body.toByteArray()
                )
            )
        }

        // 2) 0xBB：profile 号 + 步数 + 参数
        val bb = bytes(
            preset.number, 0x00, 0x0F, preset.steps,
            preset.d, 0x00
        ) + words(listOf(2215, 2176))
        out.add(AuraProtocol.encode(AuraProtocol.Apl.OTHER_DAT01, bb))

        out.add(AuraProtocol.encode(AuraProtocol.Apl.OTHER_DAT02, dwords(listOf(100, 10, 10))))
        out.add(AuraProtocol.encode(AuraProtocol.Apl.OTHER_DAT03, dwords(listOf(100, 10))))
        out.add(AuraProtocol.encode(AuraProtocol.Apl.OTHER_DAT04, words(listOf(0, 0, 0, 150, 140, 117))))
        out.add(AuraProtocol.encode(AuraProtocol.Apl.OTHER_DAT05, words(preset.volts)))
        out.add(AuraProtocol.encode(AuraProtocol.Apl.OTHER_DAT06, words(listOf(64, 65, 68, 64, 65, 68))))
        out.add(
            AuraProtocol.encode(
                AuraProtocol.Apl.OTHER_DAT07,
                words(
                    listOf(
                        preset.thresholds[0], preset.thresholds[1], preset.thresholds[2],
                        preset.thresholds[0], preset.thresholds[1], preset.thresholds[2],
                        70, 75, 85
                    )
                )
            )
        )
        out.add(AuraProtocol.encode(AuraProtocol.Apl.OTHER_DAT08, ByteArray(10) { preset.d4.toByte() }))
        out.add(AuraProtocol.encode(AuraProtocol.Apl.OTHER_DAT09, words(List(5) { preset.d5 })))
        out.add(AuraProtocol.encode(AuraProtocol.Apl.OTHER_DAT10, words(List(5) { preset.d5 })))
        out.add(AuraProtocol.encode(AuraProtocol.Apl.LEAFLET_ID1, ByteArray(10)))
        out.add(AuraProtocol.encode(AuraProtocol.Apl.LEAFLET_ID2, ByteArray(10)))

        // 3) P2P 标记
        out.add(
            AuraProtocol.encode(
                AuraProtocol.Apl.P2P,
                bytes(if (preset.number == 8) 1 else 0)
            )
        )

        // 4) AUTO_START 参数块（0xCB–0xCE）—— 以前完全没发，这是 A4 被拒的关键
        out.add(
            AuraProtocol.encode(
                0xCB,
                bytes(
                    1, 92, 3, 80, 55, 8, 8, 70, leaflet, 165, 13, 219, 26, 60, 100, 0, 10
                )
            )
        )
        out.add(
            AuraProtocol.encode(
                0xCC,
                bytes(
                    1, 20, 5, 100, 0, 0, 10, 238, 2, 144, 31,
                    238, 2, 144, 31, 0, 0
                )
            )
        )
        out.add(
            AuraProtocol.encode(
                0xCD,
                bytes(
                    1, 232, 3, 0, 0, 45, 7, 232, 3, 25, 1, 223, 0, 222, 3
                )
            )
        )
        out.add(
            AuraProtocol.encode(
                0xCE,
                bytes(1, 160, 15, 208, 7, 62, 168, 11)
            )
        )

        // 5) 提交：A4 01（激活"已下载"的配方）
        out.add(AuraProtocol.encode(AuraProtocol.Apl.SET_PROF_REQ, byteArrayOf(0x01)))
        return out
    }

    /** 回到出厂配方：A4 00 */
    fun factoryFrames(): List<ByteArray> =
        listOf(AuraProtocol.encode(AuraProtocol.Apl.SET_PROF_REQ, byteArrayOf(0x00)))
}
