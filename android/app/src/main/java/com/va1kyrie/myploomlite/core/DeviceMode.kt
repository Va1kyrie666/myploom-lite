package com.va1kyrie.myploomlite.core

/**
 * AURA 真实可用的加热模式。
 *
 * 已下载配方生效时，`num` 与 0x3E 的槽号相同（1/2/3）。
 * 出厂均衡由 0x3D 的生效来源确认。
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
        fun ofPreset(id: String): DeviceMode =
            entries.firstOrNull { it.presetId == id } ?: BALANCED
    }
}
