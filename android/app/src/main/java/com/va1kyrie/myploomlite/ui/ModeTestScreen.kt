package com.va1kyrie.myploomlite.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.va1kyrie.myploomlite.ble.AuraProtocol
import com.va1kyrie.myploomlite.core.AppCore
import com.va1kyrie.myploomlite.core.s
import com.va1kyrie.myploomlite.ui.theme.PloomBg
import com.va1kyrie.myploomlite.ui.theme.PloomGold
import com.va1kyrie.myploomlite.ui.theme.PloomGreen
import com.va1kyrie.myploomlite.ui.theme.PloomMuted
import com.va1kyrie.myploomlite.ui.theme.PloomRed
import com.va1kyrie.myploomlite.ui.theme.PloomSurface
import com.va1kyrie.myploomlite.ui.theme.PloomText

/**
 * 协议工具页（2.0.1 精简）。
 *
 * 只保留真机上验证过、有实际用途的入口：
 *   ① 读主配方 A5（标定表，只读）
 *   ★ 写入加热模式（38 帧事务，已真机验证可写）
 *   ⑥ 加热记录（自动采集，只读）
 *   Ⓐ 自定义帧（手动发单帧，排障用）
 *   复制报告 + 收发流水
 *
 * 已删除的无效实验（判死原因见 Ploom-AURA-基础功能完成-2026-12-12.md）：
 *   完整事务变体 A/B/D/E、GATT 全量勘探、写通道扫描、补发握手 E3/E1/E0、参数全扫 A2/A6。
 */
@Composable
fun ModeTestScreen(onBack: () -> Unit) {
    val s = AppCore.state
    val clipboard = LocalClipboardManager.current
    var busy by remember { mutableStateOf(false) }
    var custom by remember { mutableStateOf("") }

    fun frame(cmd: Int, data: Int): ByteArray =
        AuraProtocol.encode(cmd, byteArrayOf(data.toByte()))

    Column(Modifier.fillMaxSize().background(PloomBg)) {
        ScreenHeader(s("协议工具", "Protocol tools"), s("读写配方 · 手动发帧", "Profiles · raw frames"), onBack)

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            SectionCard(s("状态", "Status")) {
                Column {
                    KeyValueRow(s("连接", "Link"), if (s.connected) s("已连接", "Connected") else s("未连接", "Not connected"))
                    KeyValueRow(s("电量", "Battery"), s.batteryPercent?.let { "$it%" } ?: "—")
                    KeyValueRow(s("设备状态", "State"), AuraProtocol.stateName(if (s.deviceState >= 0) s.deviceState else null))
                    KeyValueRow(s("加热步进", "Heat step"), if (s.heatStep >= 0) "${s.heatStep} / 6" else "—")
                    KeyValueRow(s("最近一帧", "Last frame"), s.lastFrame.ifBlank { "—" })
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (!s.connected) s("先把设备连上。", "Connect the device first.") else s("读取随时可点；写入前确认空机、不插弹、不在加热。", "Reads are safe anytime; before writing confirm the device is empty, has no stick and is not heating."),
                        color = if (s.connected) PloomMuted else PloomRed,
                        fontSize = 11.sp, lineHeight = 16.sp
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            SectionCard(s("① 读主配方（A5）", "① Read master profile (A5)")) {
                Column {
                    Text(
                        s("设备返回 20 个 16 位标定值，写入配方时用于温度换算。",
                        "The device returns 20 calibration values used for temperature conversion when writing a profile."),
                        color = PloomMuted, fontSize = 11.sp, lineHeight = 17.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    PrimaryButton(
                        if (busy) s("读取中…", "Reading…") else s("读 A5 00", "Read A5 00"),
                        enabled = s.canChangeMode && !busy
                    ) {
                        busy = true
                        AppCore.probe(
                            listOf("A5 00" to frame(AuraProtocol.Apl.MASTER_PROF_REQ, 0x00)),
                            gapMs = 2000
                        ) { busy = false }
                    }
                    if (s.profileValues.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        ProfileChart(s.profileValues)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            s.profileValues.joinToString(", "),
                            color = PloomText, fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace, lineHeight = 16.sp
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            SectionCard(s("★ 写入加热模式（38 帧）", "★ Write heat profile (38 frames)")) {
                Column {
                    Text(
                        s("20 段曲线 → 0xBB–0xD8 常量 → 0xFB → 0xCB–0xCE AUTO_START → A4 01 提交，受理后用 A2 / A3 回读校验。",
                        "20 curve steps → 0xBB–0xD8 constants → 0xFB → 0xCB–0xCE AUTO_START → A4 01 commit; after acknowledgement, verify using A2 / A3."),
                        color = PloomMuted, fontSize = 11.sp, lineHeight = 17.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        s("⚠ 会真正改变机器的加热曲线。", "⚠ This really rewrites the device heat curve."),
                        color = PloomRed, fontSize = 10.sp, lineHeight = 15.sp
                    )
                    if (s.modeWriting) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            if (s.modeWriteTotal == 0 || s.modeWriteProgress == s.modeWriteTotal)
                                s("等设备回应…", "Waiting for the device…")
                            else s("已排队 ${s.modeWriteProgress}/${s.modeWriteTotal} 帧", "Queued ${s.modeWriteProgress}/${s.modeWriteTotal} frames"),
                            color = PloomGold, fontSize = 11.sp
                        )
                    } else {
                        s.modeWriteResult?.let { result ->
                            Spacer(Modifier.height(8.dp))
                            Text(s(result.zh, result.en), color = PloomMuted, fontSize = 11.sp)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    com.va1kyrie.myploomlite.ble.PloomModeWriter.PRESETS.forEach { preset ->
                        PrimaryButton(
                            s("切到 ${preset.title}", "Write ${preset.title}"),
                            enabled = s.canChangeMode && !busy
                        ) {
                            AppCore.writeMode(preset)
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    PrimaryButton(
                        s("回到出厂（Balanced，A4 00）", "Back to factory (Balanced, A4 00)"),
                        enabled = s.canChangeMode && !busy
                    ) {
                        AppCore.activateFactoryMode()
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            SectionCard(s("② 加热记录（自动）", "② Heat sessions (auto)")) {
                Column {
                    if (s.lastHeatSummary.isNotBlank()) {
                        Text(s.lastHeatSummary, color = PloomGold, fontSize = 12.sp)
                        Spacer(Modifier.height(6.dp))
                    }
                    if (s.heatTrace.isEmpty()) {
                        Text(s("插烟弹烧一支，这里会自动出步进时间线。", "Take a puff and the step timeline appears here."), color = PloomMuted, fontSize = 11.sp)
                    } else {
                        s.heatTrace.forEach { line ->
                            Text(
                                line,
                                color = if (s.heatRunning) PloomText else PloomMuted,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                lineHeight = 17.sp
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            SectionCard(s("③ 自定义帧", "③ Custom frame")) {
                Column {
                    OutlinedTextField(
                        value = custom,
                        onValueChange = { custom = it },
                        label = { Text(s("十六进制，如 02 A5 00", "Hex, e.g. 02 A5 00")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                        colors = fieldColors()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill(s("发送", "Send"), true) {
                            val bytes = custom.replace(" ", "").chunked(2)
                                .mapNotNull { it.toIntOrNull(16)?.toByte() }
                                .toByteArray()
                            if (bytes.isNotEmpty()) AppCore.sendFrame(bytes)
                        }
                        Pill(s("清空", "Clear"), false) { custom = "" }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        s("首字节是长度 = 1 + payload 长度（如 02 A5 00）。只用来发查询类命令，未知命令别批量发。",
                        "First byte is the length = 1 + payload (e.g. 02 A5 00). Use it for query commands only; never batch unknown commands."),
                        color = PloomMuted, fontSize = 10.sp, lineHeight = 15.sp
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            PrimaryButton(s("复制探测报告", "Copy diagnostics report")) {
                clipboard.setText(AnnotatedString(AppCore.buildReport()))
            }

            Spacer(Modifier.height(12.dp))
            Text(s("收发流水（新→旧，最多 1200 条）", "Frame log (newest first, up to 1200)"), color = PloomMuted, fontSize = 11.sp)
            Spacer(Modifier.height(6.dp))
        }

        Column(
            Modifier
                .fillMaxWidth()
                .height(180.dp)
                .background(PloomSurface)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            LazyColumn(Modifier.fillMaxSize()) {
                items(s.frameLog) { line ->
                    Text(
                        line,
                        color = when {
                            line.contains("  RX ") -> PloomGreen
                            line.contains("  TX ") -> PloomGold
                            else -> PloomMuted
                        },
                        fontSize = 9.5.sp,
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun fieldColors() = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
    focusedBorderColor = PloomGold,
    unfocusedBorderColor = PloomMuted.copy(alpha = 0.4f),
    focusedTextColor = PloomText,
    unfocusedTextColor = PloomText,
    focusedLabelColor = PloomGold,
    unfocusedLabelColor = PloomMuted
)
