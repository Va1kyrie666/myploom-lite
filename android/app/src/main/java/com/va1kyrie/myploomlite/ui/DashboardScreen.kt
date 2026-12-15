package com.va1kyrie.myploomlite.ui

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.va1kyrie.myploomlite.core.AppCore
import com.va1kyrie.myploomlite.core.DeviceBodyColor
import com.va1kyrie.myploomlite.core.FindVibration
import com.va1kyrie.myploomlite.core.s
import com.va1kyrie.myploomlite.ui.theme.PloomBg
import com.va1kyrie.myploomlite.ui.theme.PloomGold
import com.va1kyrie.myploomlite.ui.theme.PloomGreen
import com.va1kyrie.myploomlite.ui.theme.PloomMuted
import com.va1kyrie.myploomlite.ui.theme.PloomRed
import com.va1kyrie.myploomlite.ui.theme.PloomSurface
import com.va1kyrie.myploomlite.ui.theme.PloomSurfaceHigh
import com.va1kyrie.myploomlite.ui.theme.PloomText

@Composable
fun DashboardScreen(
    onOpenDeviceInfo: () -> Unit,
    onOpenFirmware: () -> Unit,
    onOpenModeTest: () -> Unit
) {
    val state = AppCore.state
    val context = LocalContext.current
    val battery = state.batteryPercent
    val liveBattery = state.connected && state.batteryLive
    val liveCharging = state.connected && state.charging == true
    val batteryDetail = when {
        state.readingBattery -> s("正在读取电量", "Reading battery")
        state.batteryReadFailed -> s("设备未返回电量", "Battery reading unavailable")
        battery != null && !liveBattery -> {
            val time = DateUtils.formatDateTime(
                context, state.batteryAt, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME
            )
            s("上次同步 $time", "Last synced $time")
        }
        else -> null
    }
    val connectionLabel = when {
        state.demoMode -> s("演示", "Demo")
        state.connected -> s("已连接", "Connected")
        state.connecting -> s("连接中", "Connecting")
        else -> s("未连接", "Offline")
    }
    val connectionTint = when {
        state.connected -> PloomGreen
        state.demoMode || state.connecting -> PloomGold
        else -> PloomMuted
    }
    val model = state.model.ifBlank { "Ploom AURA" }
    val name = state.deviceName.ifBlank { model }
    var showFind by remember { mutableStateOf(false) }
    var showBodyColors by remember { mutableStateOf(false) }
    var showEvents by remember { mutableStateOf(false) }
    var previewPose by remember { mutableStateOf<DevicePose?>(null) }

    Column(
        Modifier.fillMaxSize()
            .background(PloomBg)
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, top = 22.dp, end = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    name, style = MaterialTheme.typography.headlineMedium, color = PloomText,
                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                if (name != model) {
                    Spacer(Modifier.height(2.dp))
                    Text(model, style = MaterialTheme.typography.bodySmall, color = PloomMuted)
                }
            }
            Row(
                Modifier.background(connectionTint.copy(alpha = 0.09f), RoundedCornerShape(100.dp))
                    .border(1.dp, connectionTint.copy(alpha = 0.24f), RoundedCornerShape(100.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIcon(UiGlyph.BLUETOOTH, tint = connectionTint, size = 14.dp)
                Text(connectionLabel, color = connectionTint, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            }
        }

        DeviceHero(
            pose = previewPose ?: poseOf(liveCharging, state.deviceState),
            bodyColor = state.deviceBodyColor,
            connected = state.connected,
            stateKnown = liveCharging || state.deviceState >= 0,
            heating = state.heatRunning || state.deviceState == 4,
            battery = battery,
            confirmedBattery = battery.takeIf { liveBattery },
            batteryDetail = batteryDetail,
            sticksLeft = state.sticksLeft.takeIf { battery != null && liveBattery },
            preview = previewPose != null,
            demo = state.demoMode,
            onTap = {
                previewPose = when (previewPose) {
                    null -> DevicePose.CLOSED
                    DevicePose.CLOSED -> DevicePose.OPEN
                    DevicePose.OPEN -> DevicePose.CHARGING
                    DevicePose.CHARGING -> null
                }
            }
        )

        if (!state.demoMode && !state.connected && !state.connecting) {
            val pairedAddressKnown = state.deviceAddress.isNotEmpty()
            DeviceAction(
                glyph = UiGlyph.LINK,
                title = if (pairedAddressKnown) s("重新连接设备", "Reconnect device")
                    else s("查看重新配对选项", "Pair the device again"),
                detail = state.connectionError,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (pairedAddressKnown) AppCore.reconnectDevice() else onOpenDeviceInfo()
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DeviceAction(UiGlyph.VIBRATION, s("震动找机", "Find device"), Modifier.weight(1f), enabled = state.connected) {
                    showFind = true
                }
                DeviceAction(
                    UiGlyph.REFRESH,
                    s("刷新电量", "Refresh battery"),
                    Modifier.weight(1f),
                    enabled = state.connected && !state.readingBattery,
                    onClick = AppCore::refreshBattery
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DeviceAction(
                    UiGlyph.PALETTE,
                    s("机身颜色", "Device color"),
                    Modifier.weight(1f),
                    detail = s(state.deviceBodyColor.zh, state.deviceBodyColor.en),
                    swatch = state.deviceBodyColor
                ) { showBodyColors = true }
                DeviceAction(UiGlyph.INFO, s("设备信息", "Device info"), Modifier.weight(1f), onClick = onOpenDeviceInfo)
            }
        }

        if (state.latestFw.isNotEmpty() && state.fwVersion != state.latestFw) {
            DeviceAction(
                UiGlyph.FIRMWARE, s("新固件 ${state.latestFw}", "Firmware ${state.latestFw}"),
                Modifier.fillMaxWidth(), detail = s("查看更新", "View update"), onClick = onOpenFirmware
            )
        }

        if (state.logs.isNotEmpty() || state.devUnlocked) {
            Column(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(PloomSurface)
                    .border(1.dp, PloomMuted.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
            ) {
                Row(
                    Modifier.fillMaxWidth().clickable(role = Role.Button) { showEvents = !showEvents }
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppIcon(UiGlyph.CLOCK, tint = PloomMuted, size = 18.dp)
                    Text(s("最近事件", "Recent events"), Modifier.weight(1f), color = PloomText, fontSize = 14.sp)
                    AppIcon(
                        UiGlyph.CHEVRON_RIGHT, Modifier.rotate(if (showEvents) 90f else 0f),
                        tint = PloomMuted, size = 17.dp,
                        contentDescription = if (showEvents) s("收起", "Collapse") else s("展开", "Expand")
                    )
                }
                if (showEvents) {
                    Column(Modifier.padding(start = 15.dp, end = 15.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        state.logs.take(6).forEach { line ->
                            Text(line, color = PloomMuted, fontSize = 12.sp, lineHeight = 18.sp)
                        }
                        if (state.devUnlocked) {
                            TextButton(onClick = onOpenModeTest) {
                                AppIcon(UiGlyph.TOOLS, tint = PloomGold, size = 17.dp)
                                Spacer(Modifier.width(8.dp))
                                Text(s("协议工具", "Protocol tools"))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBodyColors) {
        AlertDialog(
            onDismissRequest = { showBodyColors = false },
            containerColor = PloomSurface,
            icon = { AppIcon(UiGlyph.PALETTE, tint = PloomGold) },
            title = { Text(s("机身颜色", "Device color"), color = PloomText) },
            text = {
                DeviceColorPicker(state.deviceBodyColor) { color ->
                    state.deviceBodyColor = color
                    AppCore.persist()
                    showBodyColors = false
                }
            },
            confirmButton = {
                TextButton(onClick = { showBodyColors = false }) { Text(s("关闭", "Close")) }
            }
        )
    }

    if (showFind) {
        DisposableEffect(Unit) {
            val stopSignalPolling = AppCore.startFind()
            onDispose {
                stopSignalPolling()
                state.finding = false
                AppCore.stopFindVibration()
            }
        }
        val vibration = state.findVibration
        val canStop = vibration == FindVibration.STARTING || vibration == FindVibration.ACTIVE
        AlertDialog(
            onDismissRequest = { showFind = false },
            containerColor = PloomSurface,
            icon = { AppIcon(UiGlyph.VIBRATION, tint = PloomGold) },
            title = { Text(s("震动找机", "Find device"), color = PloomText) },
            text = {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    RadarView(state.linkRssi.takeIf { state.connected } ?: 0, state.finding, 150.dp)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        if (!state.connected) s("烟杆已断开连接", "Device disconnected") else when (vibration) {
                            FindVibration.STARTING -> s("正在请求烟杆震动…", "Requesting vibration…")
                            FindVibration.ACTIVE -> s("烟杆正在震动并闪灯", "Device is vibrating and blinking")
                            FindVibration.STOPPING -> s("正在停止震动…", "Stopping vibration…")
                            FindVibration.READY -> s("震动已停止", "Vibration stopped")
                            FindVibration.UNCONFIRMED -> s("设备未确认，可以重试", "No confirmation from the device. Try again.")
                        },
                        color = if (vibration == FindVibration.ACTIVE) PloomGold else PloomText,
                        fontSize = 14.sp
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = state.connected && vibration != FindVibration.STOPPING,
                    onClick = {
                        if (canStop) AppCore.stopFindVibration() else AppCore.startFindVibration()
                    }
                ) {
                    Text(if (canStop) s("停止震动", "Stop vibration") else s("再次震动", "Vibrate again"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showFind = false }) { Text(s("关闭", "Close"), color = PloomMuted) }
            }
        )
    }
}

@Composable
private fun DeviceColorPicker(selectedColor: DeviceBodyColor, onSelect: (DeviceBodyColor) -> Unit) {
    val groups = remember { DeviceBodyColor.entries.groupBy { it.range }.toSortedMap() }
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier.fillMaxWidth()
            .heightIn(max = 360.dp)
            .verticalScroll(rememberScrollState())
            .selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        groups.forEach { (range, colors) ->
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    s(range.zh, range.en),
                    Modifier.padding(start = 3.dp, bottom = 2.dp).semantics { heading() },
                    color = PloomMuted,
                    style = MaterialTheme.typography.labelMedium
                )
                colors.forEach { color ->
                    val selected = selectedColor == color
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(shape)
                            .background(if (selected) PloomGold.copy(alpha = 0.09f) else PloomSurfaceHigh)
                            .border(1.dp, if (selected) PloomGold.copy(alpha = 0.58f) else PloomMuted.copy(alpha = 0.14f), shape)
                            .selectable(selected = selected, role = Role.RadioButton) { onSelect(color) }
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 11.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DeviceColorSwatch(color, 24.dp)
                        Text(
                            s(color.zh, color.en), Modifier.weight(1f),
                            color = PloomText, fontSize = 14.sp, lineHeight = 18.sp
                        )
                        if (selected) AppIcon(UiGlyph.CHECK, tint = PloomGold, size = 18.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceColorSwatch(color: DeviceBodyColor, size: Dp) {
    val finish = remember(color) { Brush.verticalGradient(listOf(Color(color.swatch), Color(color.endSwatch))) }
    Box(
        Modifier.size(size)
            .background(finish, CircleShape)
            .border(0.75.dp, PloomText.copy(alpha = 0.28f), CircleShape)
    )
}

@Composable
private fun DeviceAction(
    glyph: UiGlyph,
    title: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    enabled: Boolean = true,
    swatch: DeviceBodyColor? = null,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(17.dp)
    val tint = if (enabled) PloomGold else PloomMuted
    Row(
        modifier.clip(shape)
            .background(PloomSurface)
            .border(1.dp, tint.copy(alpha = 0.14f), shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 66.dp)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(34.dp).background(tint.copy(alpha = 0.09f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            AppIcon(glyph, tint = tint, size = 19.dp)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title, color = if (enabled) PloomText else PloomMuted,
                fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium
            )
            if (detail != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (swatch != null) DeviceColorSwatch(swatch, 8.dp)
                    Text(detail, color = PloomMuted, fontSize = 11.sp, lineHeight = 15.sp)
                }
            }
        }
    }
}
