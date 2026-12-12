package com.va1kyrie.myploomlite.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.va1kyrie.myploomlite.core.AppState
import com.va1kyrie.myploomlite.core.DeviceMode
import com.va1kyrie.myploomlite.ui.theme.PloomBg
import com.va1kyrie.myploomlite.ui.theme.PloomGold
import com.va1kyrie.myploomlite.ui.theme.PloomGoldSoft
import com.va1kyrie.myploomlite.ui.theme.PloomGreen
import com.va1kyrie.myploomlite.ui.theme.PloomMuted
import com.va1kyrie.myploomlite.ui.theme.PloomRed
import com.va1kyrie.myploomlite.ui.theme.PloomSurfaceHigh
import com.va1kyrie.myploomlite.ui.theme.PloomText

/** 主页的「加热模式」卡：读设备回读值，点一下写一档（38 帧事务）。 */
@Composable
fun ModeSection(s: AppState) {
    val cur = s.currentMode
    SectionCard(s("加热模式", "Heat profiles")) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        when {
                            s.demoMode -> s("演示设备 · 不可写入", "Demo device · read-only")
                            s.connected -> s("设备当前", "Current profile")
                            else -> s("设备离线 · 显示上次写入", "Offline · last written")
                        },
                        color = PloomMuted, fontSize = 10.sp
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(s("${cur.zh} · ${cur.en}", cur.en), color = PloomGold, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(s("回读 0x3E", "Readback 0x3E"), color = PloomMuted, fontSize = 9.sp)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        if (s.profNumRaw >= 0) "#${s.profNumRaw}" else "—",
                        color = if (s.profNumRaw >= 0) PloomText else PloomMuted,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DeviceMode.entries.filter { it.writable }.forEach { m ->
                    ModeTile(
                        mode = m,
                        selected = cur == m,
                        busy = s.modeWriting && s.modeWriteTarget == m.presetId,
                        enabled = s.connected && !s.modeWriting,
                        modifier = Modifier.weight(1f)
                    ) { writeMode(m) }
                }
            }

            Spacer(Modifier.height(8.dp))

            // 出厂均衡
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(PloomSurfaceHigh, RoundedCornerShape(12.dp))
                    .border(1.dp, if (cur == DeviceMode.BALANCED) PloomGold else Color(0x10FFFFFF), RoundedCornerShape(12.dp))
                    .clickable(enabled = s.connected && !s.modeWriting) {
                        AppCore.activateFactoryMode()
                        s.lastWrittenPresetId = ""
                        s.lastWrittenAt = System.currentTimeMillis()
                        AppCore.persist()
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(6.dp)
                        .background(if (cur == DeviceMode.BALANCED) PloomGold else PloomMuted, CircleShape)
                )
                Spacer(Modifier.width(8.dp))
                Text(s("出厂均衡 · Balanced", "Factory · Balanced"), color = PloomText, fontSize = 12.sp)
                Spacer(Modifier.weight(1f))
                Text(s("A4 00 切回", "A4 00"), color = PloomMuted, fontSize = 9.sp)
            }

            if (s.modeWriting) {
                Spacer(Modifier.height(12.dp))
                val frac = if (s.modeWriteTotal > 0)
                    (s.modeWriteProgress.toFloat() / s.modeWriteTotal).coerceIn(0f, 1f) else 0f
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(s("写入中", "Writing"), color = PloomGold, fontSize = 10.sp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        s("${s.modeWriteProgress}/${s.modeWriteTotal} 帧", "${s.modeWriteProgress}/${s.modeWriteTotal} frames"),
                        color = PloomMuted, fontSize = 10.sp, fontFamily = FontFamily.Monospace
                    )
                }
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(Color(0x1AFFFFFF), RoundedCornerShape(2.dp))
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(frac)
                            .fillMaxHeight()
                            .background(PloomGold, RoundedCornerShape(2.dp))
                    )
                }
            } else {
                Spacer(Modifier.height(10.dp))
                Text(
                    when {
                        !s.connected -> s("连上设备后才能写入；写入全程约 5 秒。", "Connect the device to write. A write takes about 5 s.")
                        s.lastProfAck.startsWith("成功") -> s("上次提交：受理（0x3F 00）· ${stampOf(s.lastWrittenAt)}", "Last commit accepted (0x3F 00) · ${stampOf(s.lastWrittenAt)}")
                        s.lastProfAck.startsWith("拒绝") -> "上次提交被拒（${s.lastProfAck}），可重试一次"
                        s.lastWrittenAt > 0 -> "上次写入：${stampOf(s.lastWrittenAt)}"
                        else -> s("点任意一档写入；写入后设备会自动切到该配方。", "Tap a profile to write; the device switches to it after the write.")
                    },
                    color = PloomMuted, fontSize = 10.sp, lineHeight = 15.sp
                )
            }
        }
    }
}

private fun stampOf(ms: Long): String =
    if (ms <= 0) "—"
    else java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.US).format(java.util.Date(ms))

private fun writeMode(mode: DeviceMode) {
    val preset = when (mode) {
        DeviceMode.DELICATE -> PloomModeWriter.DELICATE
        DeviceMode.INTENSE -> PloomModeWriter.INTENSE
        DeviceMode.BATTERY_SAVER -> PloomModeWriter.BATTERY_SAVER
        else -> null
    } ?: return
    AppCore.writeMode(preset)
}

@Composable
private fun ModeTile(
    mode: DeviceMode,
    selected: Boolean,
    busy: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val accent = when {
        busy -> PloomGoldSoft
        selected -> PloomGold
        else -> PloomMuted
    }
    Column(
        modifier
            .height(106.dp)
            .background(
                if (selected) PloomGold.copy(alpha = 0.13f) else PloomSurfaceHigh,
                RoundedCornerShape(14.dp)
            )
            .border(
                1.dp,
                if (selected) PloomGold.copy(alpha = 0.8f) else Color(0x10FFFFFF),
                RoundedCornerShape(14.dp)
            )
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 10.dp, vertical = 9.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(s(mode.zh, mode.en), color = if (selected) PloomText else PloomText.copy(alpha = 0.9f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            if (busy) {
                Box(Modifier.size(6.dp).background(PloomGoldSoft, CircleShape))
            } else if (selected) {
                Box(Modifier.size(6.dp).background(PloomGreen, CircleShape))
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(mode.en, color = accent, fontSize = 8.sp, letterSpacing = 0.4.sp)
        Spacer(Modifier.weight(1f))
        Text(mode.tempHint, color = PloomMuted, fontSize = 9.sp)
        Text(s(mode.holdHint, mode.holdHint.replace("段", " steps")), color = PloomMuted.copy(alpha = 0.75f), fontSize = 9.sp)
    }
}
