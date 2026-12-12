package com.va1kyrie.myploomlite.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.va1kyrie.myploomlite.ble.PloomModeWriter
import com.va1kyrie.myploomlite.core.AppCore
import com.va1kyrie.myploomlite.core.s
import com.va1kyrie.myploomlite.ui.theme.PloomBg
import com.va1kyrie.myploomlite.ui.theme.PloomGold
import com.va1kyrie.myploomlite.ui.theme.PloomMuted
import com.va1kyrie.myploomlite.ui.theme.PloomSurfaceHigh
import com.va1kyrie.myploomlite.ui.theme.PloomText

/**
 * 加热页：模式写入、曲线、加热记录。
 * 自定义曲线只在「设置 › 开发者选项」解锁后出现。
 */
@Composable
fun HeatScreen() {
    val s = AppCore.state
    var lastCustom by remember { mutableStateOf<PloomModeWriter.Preset?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .background(PloomBg)
            .statusBarsPadding()
    ) {
        ScreenHeader(
            s("加热", "Heat"),
            s("模式写入 · 曲线 · 记录", "Profiles · curve · sessions")
        )
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(4.dp))
            ModeSection(s)

            Spacer(Modifier.height(14.dp))
            CurveCard(s, lastCustom)

            Spacer(Modifier.height(14.dp))
            SectionCard(s("加热记录", "Heat sessions")) {
                Column {
                    if (s.lastHeatSummary.isNotBlank()) {
                        Text(s.lastHeatSummary, color = PloomGold, fontSize = 12.sp)
                        Spacer(Modifier.height(6.dp))
                    }
                    if (s.heatTrace.isEmpty()) {
                        Text(
                            if (s.connected)
                                s("还没记录到加热 —— 插烟弹烧一支，这里会自动出时间线。", "No session yet — insert a stick and take a puff.")
                            else
                                s("连上设备后，插烟弹烧一支就会自动记录。", "Connect the device and take a puff to record a session."),
                            color = PloomMuted, fontSize = 11.sp, lineHeight = 17.sp
                        )
                    } else {
                        s.heatTrace.takeLast(12).forEach { line ->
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

            if (s.devUnlocked) {
                Spacer(Modifier.height(14.dp))
                CustomCurveCard(s) { preset -> lastCustom = preset }
            }

            Spacer(Modifier.height(90.dp))
        }
    }
}

@Composable
private fun CurveCard(s: com.va1kyrie.myploomlite.core.AppState, custom: PloomModeWriter.Preset?) {
    val shown = custom ?: when {
        s.modeWriting && s.modeWriteTarget.isNotBlank() -> PloomModeWriter.byId(s.modeWriteTarget)
        s.lastWrittenPresetId.isNotBlank() -> PloomModeWriter.byId(s.lastWrittenPresetId)
        else -> null
    }
    SectionCard(s("加热曲线", "Heat curve")) {
        Column {
            if (shown != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(shown.title, color = PloomGold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.padding(horizontal = 4.dp))
                    Text(
                        if (shown.id.endsWith("_custom")) s("自定义", "custom") else s("官方预设", "official preset"),
                        color = PloomMuted, fontSize = 9.sp
                    )
                }
                Spacer(Modifier.height(8.dp))
                TempCurve(shown.curve)
                if (s.modeWriting) {
                    Spacer(Modifier.height(6.dp))
                    Text(s("正在下发这条曲线…", "Uploading this curve…"), color = PloomGold, fontSize = 10.sp)
                }
            } else if (s.profileValues.isNotEmpty()) {
                ProfileChart(s.profileValues)
                Spacer(Modifier.height(8.dp))
                Text(
                    s(
                        "设备主配方 ${s.profileValues.size} 段（标定电阻码，不是温度）",
                        "Device master profile, ${s.profileValues.size} steps (calibration codes, not °C)"
                    ),
                    color = PloomMuted, fontSize = 10.sp, lineHeight = 15.sp
                )
            } else {
                Text(
                    s("还没有曲线数据：在上面点一档模式写入。", "No curve yet — write one of the profiles above."),
                    color = PloomMuted, fontSize = 11.sp, lineHeight = 17.sp
                )
            }
        }
    }
}

/** 开发者专用：以某档为基底改保持温度/时长 */
@Composable
private fun CustomCurveCard(
    s: com.va1kyrie.myploomlite.core.AppState,
    onWritten: (PloomModeWriter.Preset) -> Unit
) {
    var baseIdx by remember { mutableStateOf(1) }
    var temp by remember { mutableStateOf(300f) }
    var secs by remember { mutableStateOf(120f) }
    val base = PloomModeWriter.PRESETS[baseIdx]
    val custom = PloomModeWriter.custom(base, temp.toInt(), secs.toInt())

    SectionCard(s("自定义曲线（开发者）", "Custom curve (developer)")) {
        Column {
            Text(
                s(
                    "以官方预设为基底，只改「保持段」的温度与时长；设备实测合法范围 240–320°C / 30–255s。",
                    "Based on an official preset, only the hold step is changed. Device-verified range 240–320°C / 30–255s."
                ),
                color = PloomMuted, fontSize = 11.sp, lineHeight = 17.sp
            )
            Spacer(Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PloomModeWriter.PRESETS.forEachIndexed { i, p ->
                    Pill(
                        p.title.substringBefore(' '),
                        baseIdx == i,
                        Modifier.weight(1f)
                    ) { baseIdx = i }
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(s("保持温度", "Hold temp"), color = PloomMuted, fontSize = 11.sp)
                Spacer(Modifier.weight(1f))
                Text("${temp.toInt()} °C", color = PloomGold, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
            }
            Slider(
                value = temp,
                onValueChange = { temp = it },
                valueRange = 240f..320f,
                steps = 15,
                colors = SliderDefaults.colors(
                    thumbColor = PloomGold,
                    activeTrackColor = PloomGold,
                    inactiveTrackColor = PloomSurfaceHigh
                )
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(s("保持时长", "Hold time"), color = PloomMuted, fontSize = 11.sp)
                Spacer(Modifier.weight(1f))
                Text("${secs.toInt()} s", color = PloomGold, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
            }
            Slider(
                value = secs,
                onValueChange = { secs = it },
                valueRange = 30f..255f,
                colors = SliderDefaults.colors(
                    thumbColor = PloomGold,
                    activeTrackColor = PloomGold,
                    inactiveTrackColor = PloomSurfaceHigh
                )
            )

            Spacer(Modifier.height(8.dp))
            TempCurve(custom.curve)

            Spacer(Modifier.height(12.dp))
            PrimaryButton(
                s("写入自定义曲线", "Write custom curve"),
                enabled = s.connected && !s.modeWriting
            ) {
                AppCore.writeMode(custom) { onWritten(custom) }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                s(
                    "写入前请确认：空机、不插弹、不在加热。写入后设备会切到该配方。",
                    "Before writing: empty device, no stick, not heating. The device switches to this profile after the write."
                ),
                color = Color(0xFFE05B5B), fontSize = 10.sp, lineHeight = 15.sp
            )
        }
    }
}
