package com.va1kyrie.myploomlite.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.va1kyrie.myploomlite.ble.PloomModeWriter
import com.va1kyrie.myploomlite.core.AppCore
import com.va1kyrie.myploomlite.core.AppState
import com.va1kyrie.myploomlite.core.DeviceMode
import com.va1kyrie.myploomlite.core.ModeWriteResult
import com.va1kyrie.myploomlite.core.s
import com.va1kyrie.myploomlite.ui.theme.PloomGold
import com.va1kyrie.myploomlite.ui.theme.PloomGreen
import com.va1kyrie.myploomlite.ui.theme.PloomMuted
import com.va1kyrie.myploomlite.ui.theme.PloomRed
import com.va1kyrie.myploomlite.ui.theme.PloomSurface
import com.va1kyrie.myploomlite.ui.theme.PloomSurfaceHigh
import com.va1kyrie.myploomlite.ui.theme.PloomText

@Composable
fun ModeSection(state: AppState) {
    val current = state.currentMode
    val ilumaReferenceConfirmed = state.activeCustomPreset?.id == PloomModeWriter.ILUMA_REFERENCE.id
    val currentName = when {
        state.modeRefreshing -> s("读取中…", "Reading…")
        ilumaReferenceConfirmed -> s("IQOS 风味对照", "IQOS flavor comparison")
        state.activeCustomPreset != null -> s("自定义曲线", "Custom curve")
        state.ilumaReferenceUnverified -> s("配方内容未确认", "Downloaded profile unverified")
        current != null -> s(current.zh, current.en)
        state.downloadedModeActive == true -> s("已下载配方", "Downloaded profile")
        state.demoMode -> s("演示设备", "Demo device")
        !state.connected -> s("未连接", "Offline")
        else -> s("未确认", "Unconfirmed")
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionCard {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(40.dp).background(PloomGold.copy(alpha = 0.1f), RoundedCornerShape(13.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    AppIcon(UiGlyph.HEAT, tint = PloomGold)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(s("当前模式", "Current profile"), color = PloomMuted, fontSize = 12.sp)
                    Text(currentName, style = MaterialTheme.typography.titleLarge, color = PloomText)
                }
                if (state.connected) {
                    TextButton(onClick = AppCore::refreshMode, enabled = state.canChangeMode) {
                        AppIcon(UiGlyph.REFRESH, tint = if (state.canChangeMode) PloomGold else PloomMuted, size = 16.dp)
                        Text(s("重新读取", "Read again"), Modifier.padding(start = 5.dp))
                    }
                }
            }
        }

        val rows = DeviceMode.entries.chunked(2)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(s("切换模式", "Heat profiles"), color = PloomText, style = MaterialTheme.typography.titleMedium)
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { mode ->
                        ModeTile(
                            mode = mode,
                            active = current == mode && state.activeCustomPreset == null && !state.ilumaReferenceUnverified,
                            pending = state.modeWriting && state.modeWriteTarget == mode.presetId.orEmpty(),
                            enabled = state.canChangeMode,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (mode == DeviceMode.BALANCED) AppCore.activateFactoryMode()
                            else writeMode(mode)
                        }
                    }
                }
            }
        }

        IlumaReferenceCard(state, confirmed = ilumaReferenceConfirmed)

        if (state.modeWriting) {
            SectionCard {
                val fraction = if (state.modeWriteTotal > 0)
                    (state.modeWriteProgress.toFloat() / state.modeWriteTotal).coerceIn(0f, 1f) else 0f
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text(
                        when {
                            state.modeWriteTotal == 0 -> s("读取设备标定数据…", "Reading device calibration…")
                            state.modeWriteProgress == state.modeWriteTotal -> s("等待设备确认…", "Waiting for device confirmation…")
                            else -> s("正在发送…", "Sending…")
                        },
                        color = PloomGold, fontSize = 13.sp
                    )
                    val track = RoundedCornerShape(100.dp)
                    Box(Modifier.fillMaxWidth().height(4.dp).clip(track).background(PloomSurfaceHigh)) {
                        Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(PloomGold))
                    }
                }
            }
        } else {
            val result = state.modeWriteResult
            if (result != null || !state.connected) {
                val success = result == ModeWriteResult.CONFIRMED
                val color = if (success) PloomGreen else if (result != null) PloomRed else PloomMuted
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(color.copy(alpha = 0.07f)).padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppIcon(if (success) UiGlyph.CHECK else if (result != null) UiGlyph.ALERT else UiGlyph.BLUETOOTH, tint = color, size = 17.dp)
                    Text(result?.let { s(it.zh, it.en) } ?: s("连接后可切换模式。", "Connect to change profiles."),
                        color = color, fontSize = 12.sp, lineHeight = 17.sp)
                }
            }
        }
    }
}

@Composable
private fun IlumaReferenceCard(state: AppState, confirmed: Boolean) {
    var showDevConsent by remember { mutableStateOf(false) }
    val preset = PloomModeWriter.ILUMA_REFERENCE
    val pending = state.modeWriting && state.modeWriteTarget == preset.id
    val active = confirmed && !state.modeRefreshing && !pending
    val enabled = if (state.devUnlocked) state.canWriteIlumaReference
        else state.canChangeMode && !state.isHeatCycleActive

    if (showDevConsent && !state.devUnlocked) {
        DevConsentDialog(
            onUnlocked = { showDevConsent = false },
            onDismiss = { showDevConsent = false }
        )
    }

    SectionCard(modifier = Modifier.semantics { selected = active }) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIcon(UiGlyph.HEAT, tint = PloomGold, size = 19.dp)
                Text(
                    s("IQOS 风味对照", "IQOS flavor comparison"),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    color = PloomText
                )
                if (pending) Tag(s("写入中", "Writing"))
                else if (active) Tag(s("当前", "Active"))
            }
            val holdTemp = PloomModeWriter.ILUMA_HOLD_TEMP_C
            val holdSeconds = PloomModeWriter.ILUMA_HOLD_SECONDS
            Text(
                s(
                    "保持段 $holdTemp °C · $holdSeconds 秒 · 比柔和档高 5 °C",
                    "Hold $holdTemp °C · $holdSeconds s · 5 °C above Delicate"
                ),
                style = MaterialTheme.typography.bodySmall,
                color = PloomMuted
            )
            Text(
                s("使用兼容 AURA 的 Ploom 烟弹。", "Use Ploom sticks compatible with AURA."),
                style = MaterialTheme.typography.bodySmall,
                color = PloomMuted
            )
            TextButton(
                onClick = {
                    if (state.devUnlocked) AppCore.writeMode(preset)
                    else showDevConsent = true
                },
                modifier = Modifier.align(Alignment.End),
                enabled = enabled
            ) {
                Text(
                    if (state.devUnlocked) s("写入对照配方", "Write comparison profile")
                    else s("解锁配方写入", "Unlock profile writing")
                )
            }
        }
    }
}

private fun writeMode(mode: DeviceMode) {
    val preset = when (mode) {
        DeviceMode.DELICATE -> PloomModeWriter.DELICATE
        DeviceMode.INTENSE -> PloomModeWriter.INTENSE
        DeviceMode.BATTERY_SAVER -> PloomModeWriter.BATTERY_SAVER
        DeviceMode.BALANCED -> return
    }
    AppCore.writeMode(preset)
}

@Composable
private fun ModeTile(
    mode: DeviceMode,
    active: Boolean,
    pending: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    val tint = if (active || pending) PloomGold else PloomMuted
    Column(
        modifier.clip(shape)
            .background(if (active || pending) PloomGold.copy(alpha = 0.09f) else PloomSurface)
            .border(1.dp, tint.copy(alpha = if (active || pending) 0.53f else 0.14f), shape)
            .semantics { selected = active }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 80.dp)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                s(mode.zh, mode.en), Modifier.weight(1f),
                color = if (enabled || active) PloomText else PloomMuted,
                fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium
            )
            if (active) AppIcon(UiGlyph.CHECK, tint = tint, size = 16.dp)
            else if (pending) AppIcon(UiGlyph.CLOCK, tint = tint, size = 16.dp)
        }
        Text(
            if (mode == DeviceMode.BALANCED) s("出厂预设", "Factory preset") else mode.tempHint,
            color = PloomMuted, fontSize = 11.sp, lineHeight = 15.sp
        )
    }
}
