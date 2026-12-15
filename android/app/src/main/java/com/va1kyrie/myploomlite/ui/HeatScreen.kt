package com.va1kyrie.myploomlite.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.va1kyrie.myploomlite.ble.PloomModeWriter
import com.va1kyrie.myploomlite.core.AppCore
import com.va1kyrie.myploomlite.core.AppState
import com.va1kyrie.myploomlite.core.DeviceMode
import com.va1kyrie.myploomlite.core.HeatRecord
import com.va1kyrie.myploomlite.core.s
import com.va1kyrie.myploomlite.ui.theme.PloomBg
import com.va1kyrie.myploomlite.ui.theme.PloomGold
import com.va1kyrie.myploomlite.ui.theme.PloomMuted
import com.va1kyrie.myploomlite.ui.theme.PloomRed
import com.va1kyrie.myploomlite.ui.theme.PloomSurfaceHigh
import com.va1kyrie.myploomlite.ui.theme.PloomText
import java.text.DateFormat
import java.util.Date

/**
 * 加热页：模式写入、自定义曲线、当前曲线和加热记录。
 */
@Composable
fun HeatScreen() {
    val state = AppCore.state
    Column(
        Modifier.fillMaxSize()
            .background(PloomBg)
            .verticalScroll(rememberScrollState())
    ) {
        ScreenHeader(s("加热", "Heat"))
        Column(
            Modifier.fillMaxWidth().padding(start = 20.dp, top = 4.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ModeSection(state)
            CustomCurveCard(state)
            CurveCard(state)
            HeatHistoryCard(state)
        }
    }
}

@Composable
private fun HeatHistoryCard(state: AppState) {
    val active = state.activeHeatRecord
    val records = listOfNotNull(active) + state.heatRecords
    var selectedRecord by rememberSaveable { mutableStateOf<Long?>(0L) }
    val expandedRecord = if (selectedRecord == 0L) records.firstOrNull()?.startedAt else selectedRecord
    SectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIcon(UiGlyph.CLOCK, tint = PloomGold, size = 19.dp)
                Text(s("加热记录", "Heat sessions"), Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium, color = PloomText)
            }
            if (records.isEmpty()) {
                Text(
                    if (state.connected) s("暂无加热记录", "No sessions recorded")
                    else s("连接设备后可记录加热", "Connect to record heat sessions"),
                    color = PloomMuted, fontSize = 13.sp, lineHeight = 18.sp
                )
            } else {
                records.forEach { record ->
                    val live = record === active
                    val expanded = live || record.startedAt == expandedRecord
                    HeatRecordRow(record, live, expanded) {
                        selectedRecord = if (expanded) null else record.startedAt
                    }
                }
            }
        }
    }
}

@Composable
private fun HeatRecordRow(record: HeatRecord, live: Boolean, expanded: Boolean, onToggle: () -> Unit) {
    val date = remember(record.startedAt) {
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(record.startedAt))
    }
    Column(
        Modifier.fillMaxWidth().background(PloomSurfaceHigh, RoundedCornerShape(13.dp))
            .padding(horizontal = 11.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().clickable(enabled = !live, role = Role.Button, onClick = onToggle)
                .semantics { stateDescription = if (expanded) s("已展开", "Expanded") else s("已折叠", "Collapsed") },
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(date, Modifier.weight(1f), color = PloomText, fontSize = 13.sp)
            Tag(when {
                live -> s("进行中", "In progress")
                record.complete -> s("已完成", "Completed")
                else -> s("记录不完整", "Incomplete")
            }, if (live) PloomGold else PloomMuted)
            if (!live) AppIcon(UiGlyph.CHEVRON_RIGHT, Modifier.rotate(if (expanded) 90f else 0f), tint = PloomMuted, size = 15.dp)
        }
        val details = listOfNotNull(
            record.profileLabel,
            if (record.complete) record.durationLabel else if (!live) {
                s("记录 ${record.durationLabel}", "Observed ${record.durationLabel}")
            } else null
        )
        if (details.isNotEmpty()) Text(details.joinToString(" · "), color = PloomMuted, fontSize = 12.sp)
        if (expanded) {
            record.events.forEach { event ->
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Dot(if (live) PloomGold else PloomMuted, 5.dp)
                    Text(event.timeLabel, color = PloomMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    Text(event.label, color = PloomText, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun CurveCard(state: AppState) {
    val shown = state.activeCustomPreset ?: state.currentMode?.presetId?.let(PloomModeWriter::byId)
    SectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                AppIcon(UiGlyph.CHART, tint = PloomGold, size = 19.dp)
                Text(s("加热曲线", "Heat curve"), style = MaterialTheme.typography.titleMedium, color = PloomText)
            }
            when {
                state.ilumaReferenceUnverified -> Text(
                    s(
                        "设备只回报了配方槽位，当前曲线仍待确认。",
                        "The device reported the profile slot. The current curve is still unverified."
                    ),
                    color = PloomMuted, fontSize = 13.sp, lineHeight = 18.sp
                )
                shown != null -> {
                    Text(
                        when {
                            state.activeCustomPreset?.id == PloomModeWriter.ILUMA_REFERENCE.id ->
                                s("本次下发的风味对照曲线", "Comparison curve sent in this session")
                            state.activeCustomPreset != null -> s("本次下发的曲线", "Curve sent in this session")
                            else -> s("预设参考曲线", "Preset reference curve")
                        },
                        color = PloomMuted, fontSize = 12.sp
                    )
                    TempCurve(shown.curve)
                }
                state.profileValues.isNotEmpty() -> {
                    ProfileChart(state.profileValues)
                    Text(
                        s("主配方 · 标定电阻码", "Master profile · calibration codes"),
                        color = PloomMuted, fontSize = 12.sp, lineHeight = 17.sp
                    )
                }
                else -> Text(
                    s("当前模式没有可显示的曲线", "No curve available for the current profile"),
                    color = PloomMuted, fontSize = 13.sp, lineHeight = 18.sp
                )
            }
        }
    }
}

/** 开发者专用：以某档为基底改保持温度/时长 */
@Composable
private fun CustomCurveCard(s: AppState) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var showDevConsent by remember { mutableStateOf(false) }
    var baseIdx by rememberSaveable { mutableStateOf(1) }
    var temp by rememberSaveable { mutableStateOf(300f) }
    var secs by rememberSaveable { mutableStateOf(120f) }
    val editorVisible = s.devUnlocked && expanded
    val editorState = when {
        !s.devUnlocked -> s("未解锁", "Locked")
        editorVisible -> s("已展开", "Expanded")
        else -> s("已收起", "Collapsed")
    }

    if (showDevConsent && !s.devUnlocked) {
        DevConsentDialog(
            onUnlocked = {
                showDevConsent = false
                expanded = true
            },
            onDismiss = { showDevConsent = false }
        )
    }

    SectionCard {
        Row(
            Modifier.fillMaxWidth()
                .heightIn(min = 48.dp)
                .semantics { stateDescription = editorState }
                .clickable(
                    role = Role.Button,
                    onClickLabel = when {
                        !s.devUnlocked -> s("解锁自定义曲线", "Unlock custom curve")
                        editorVisible -> s("收起曲线编辑器", "Collapse curve editor")
                        else -> s("展开曲线编辑器", "Expand curve editor")
                    }
                ) {
                    if (s.devUnlocked) expanded = !expanded else showDevConsent = true
                },
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIcon(UiGlyph.TOOLS, tint = PloomGold, size = 19.dp)
            Column(Modifier.weight(1f)) {
                Text(s("自定义曲线", "Custom curve"), style = MaterialTheme.typography.titleMedium, color = PloomText)
                if (!editorVisible) {
                    Text(s("调节保持温度与时长", "Adjust hold temperature and duration"),
                        color = PloomMuted, fontSize = 12.sp)
                }
            }
            if (s.devUnlocked) {
                AppIcon(UiGlyph.CHEVRON_RIGHT, Modifier.rotate(if (editorVisible) 90f else 0f), tint = PloomMuted)
            } else {
                Text(s("解锁", "Unlock"), color = PloomGold, fontSize = 13.sp)
            }
        }
        if (editorVisible) {
            val base = PloomModeWriter.PRESETS[baseIdx]
            val custom = PloomModeWriter.custom(base, temp.toInt(), secs.toInt())
            Spacer(Modifier.height(12.dp))
            Text(
                s(
                    "以官方预设为基底，只改「保持段」的温度与时长。设备实测范围为 240–320 °C、30–255 秒。",
                    "Based on an official preset, only the hold step is changed. Device-verified range 240–320°C / 30–255s."
                ),
                color = PloomMuted, fontSize = 11.sp, lineHeight = 17.sp
            )
            Spacer(Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PloomModeWriter.PRESETS.forEachIndexed { i, p ->
                    val mode = DeviceMode.ofPreset(p.id)
                    Pill(
                        s(mode.zh, mode.en),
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
                Text(
                    s("${secs.toInt()} 秒", "${secs.toInt()} s"),
                    color = PloomGold, fontSize = 13.sp, fontFamily = FontFamily.Monospace
                )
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
                enabled = s.canChangeMode
            ) {
                AppCore.writeMode(custom)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                s(
                    "写入前请确认设备内无烟弹且未在加热。",
                    "Make sure the device is empty and idle before writing."
                ),
                color = PloomRed, fontSize = 10.sp, lineHeight = 15.sp
            )
        }
    }
}
