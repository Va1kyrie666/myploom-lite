package com.va1kyrie.myploomlite.core

/**
 * AURA 真实可用的加热模式。
 *
 * `num` 对应设备 0x3E（DL_PROF）/0xA2 回读的 profile 号：
 * 0 = 出厂均衡（不可写），1/2/3 = 三档可写入配方（与 PloomModeWriter 的 preset.number 一致）。
 */
enum class DeviceMode(
    val num: Int,
    val zh: String,
    val en: String,
    val presetId: String?,
    val tempHint: String,
    val holdHint: String
) {
    BALANCED(0, "均衡", "Balanced", null, "出厂曲线", "不可改写"),
    DELICATE(1, "柔和", "Delicate", "delicate", "240–300 °C", "8 段"),
    INTENSE(2, "浓烈", "Intense", "intense", "275–320 °C", "6 段"),
    BATTERY_SAVER(3, "省电", "Battery Saver", "battery", "240–320 °C", "8 段");

    val display: String get() = "$zh · $en"
    val writable: Boolean get() = presetId != null

    companion object {
        fun of(num: Int): DeviceMode = entries.firstOrNull { it.num == num } ?: BALANCED
        fun ofPreset(id: String): DeviceMode =
            entries.firstOrNull { it.presetId == id } ?: BALANCED
    }
}
