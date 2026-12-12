package com.va1kyrie.myploomlite.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.va1kyrie.myploomlite.ble.AuraProtocol
import com.va1kyrie.myploomlite.core.AppCore
import com.va1kyrie.myploomlite.core.s
import com.va1kyrie.myploomlite.core.HeatProfile
import com.va1kyrie.myploomlite.notify.PloomNotifier
import com.va1kyrie.myploomlite.ui.theme.PloomBg
import com.va1kyrie.myploomlite.ui.theme.PloomGold
import com.va1kyrie.myploomlite.ui.theme.PloomGreen
import com.va1kyrie.myploomlite.ui.theme.PloomMuted
import com.va1kyrie.myploomlite.ui.theme.PloomRed
import com.va1kyrie.myploomlite.ui.theme.PloomSurface
import com.va1kyrie.myploomlite.ui.theme.PloomText
import com.va1kyrie.myploomlite.widget.PloomWidget

@Composable
fun DashboardScreen(
    onOpenDeviceInfo: () -> Unit,
    onOpenFirmware: () -> Unit,
    onOpenModeTest: () -> Unit
) {
    val s = AppCore.state
    val ctx = LocalContext.current
    var showFind by remember { mutableStateOf(false) }
    var stopFind by remember { mutableStateOf<(() -> Unit)?>(null) }
    // 设备视图：-1 = 跟随真机状态，0..2 = 手动预览三态
    var previewIdx by remember { mutableStateOf(-1) }

    Column(
        Modifier
            .fillMaxSize()
            .background(PloomBg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    s.deviceName.ifBlank { "我的 Ploom" },
                    style = MaterialTheme.typography.titleLarge,
                    color = PloomText
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Dot(if (s.connected) PloomGreen else PloomRed, 7.dp)
                    Spacer(Modifier.width(6.dp))
                    Text(s.model.ifBlank { "Ploom AURA" }, color = PloomMuted, fontSize = 11.sp)
                }
            }
            Tag(
                when {
                    s.demoMode -> s("演示", "Demo")
                    s.connected -> s("已连接", "Connected")
                    else -> s("未连接", "Offline")
                },
                when {
                    s.demoMode -> PloomGold
                    s.connected -> PloomGreen
                    else -> PloomMuted
                }
            )
        }

        Spacer(Modifier.height(18.dp))

        // ── 设备视图：合盖 / 开盖 / 充电 ──
        val poses = DevicePose.values()
        val autoPose = poseOf(s.charging, s.deviceState)
        DeviceHero(
            pose = if (previewIdx in poses.indices) poses[previewIdx] else autoPose,
            connected = s.connected,
            heating = s.heatRunning || s.deviceState == 4,
            battery = s.battery,
            preview = previewIdx >= 0,
            demo = s.demoMode,
            deviceModel = s.model.ifBlank { "Ploom AURA" },
            onTap = { previewIdx = if (previewIdx >= poses.size - 1) -1 else previewIdx + 1 }
        )

        Spacer(Modifier.height(14.dp))

        SectionCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BatteryRing(s.battery)
                Spacer(Modifier.width(18.dp))
                Column(Modifier.weight(1f)) {
                    Text(s("预计可抽", "Estimated puffs"), color = PloomMuted, fontSize = 11.sp)
                    Text(s("${s.sticksLeft} 支", "${s.sticksLeft} sticks"), color = PloomText, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Text(s("电池健康：${s.batteryHealth}", "Battery health: ${s.batteryHealth.replace("良好", "Good").replace("一般", "Fair")}"), color = PloomMuted, fontSize = 11.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        when {
                            s.charging -> s("充电中（${s.chargeState}）", "Charging (${s.chargeState})")
                            s.chargeState == 0 -> s("未充电", "Not charging")
                            else -> s("充电状态未上报", "Charging state not reported")
                        },
                        color = if (s.charging) PloomGold else PloomMuted,
                        fontSize = 11.sp
                    )
                }
            }
        }


        SectionCard(s("设备控制", "Device control")) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(s("设备锁", "Device lock"), color = PloomText, fontSize = 14.sp)
                        Text(
                            if (s.locked) s("已锁定，解锁前无法加热", "Locked — cannot heat until unlocked") else s("解锁后 15 分钟自动重新上锁", "Re-locks 15 min after unlocking"),
                            color = PloomMuted, fontSize = 11.sp
                        )
                    }
                    Switch(
                        checked = s.locked,
                        onCheckedChange = { target ->
                            AppCore.transport.setLock(target) { ok, msg ->
                                if (ok) {
                                    s.locked = target
                                    s.log(msg)
                                    AppCore.persist()
                                    PloomWidget.refreshAll(ctx)
                                } else {
                                    s.log("锁定失败：$msg")
                                }
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = PloomBg,
                            checkedTrackColor = PloomGold,
                            uncheckedThumbColor = PloomMuted,
                            uncheckedTrackColor = PloomSurface
                        )
                    )
                }
                Divider()
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill(s("找烟杆", "Find device"), false, Modifier.weight(1f)) {
                        showFind = true
                        stopFind = AppCore.startFind()
                    }
                    Pill(s("刷新电量", "Refresh battery"), false, Modifier.weight(1f)) {
                        AppCore.transport.readBattery { b ->
                            if (b > 0) {
                                s.battery = b
                                s.sticksLeft = s.sticksEstimate(b)
                                s.lastSeen = System.currentTimeMillis()
                                s.log("电量刷新：$b%")
                                AppCore.persist()
                                PloomWidget.refreshAll(ctx)
                            } else {
                                s.log("设备没有回电量帧（可看实验台里有没有 0x3C）")
                            }
                            if (s.notificationsEnabled) {
                                PloomNotifier.maybeNotifyBattery(ctx, b, "ploom_state")
                            }
                        }
                    }
                    Pill(s("设备信息", "Device info"), false, Modifier.weight(1f)) { onOpenDeviceInfo() }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    if (s.charging) s("⚡ 设备上报：充电中（${s.chargeState}）", "⚡ Device reports: charging (${s.chargeState})")
                    else if (s.chargeState >= 0) s("未充电（设备上报 ${s.chargeState}）", "Not charging (device reports ${s.chargeState})")
                    else s("充电状态：设备还没上报 0x34；插上充电器后点「刷新电量」再看", "Charging state: device has not reported 0x34 yet — plug in and tap Refresh battery."),
                    color = if (s.charging) PloomGold else PloomMuted,
                    fontSize = 10.sp, lineHeight = 15.sp
                )
            }
        }

        if (s.latestFw.isNotEmpty() && s.fwVersion != s.latestFw) {
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(PloomGold.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(s("新固件 ${s.latestFw}", "New firmware ${s.latestFw}"), color = PloomGold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(s("当前 ${s.fwVersion}，可升级", "Current ${s.fwVersion}, update available"), color = PloomMuted, fontSize = 11.sp)
                }
                Pill(s("去升级", "Update"), true) { onOpenFirmware() }
            }
        }

        Spacer(Modifier.height(14.dp))

        if (s.connected) {
            SectionCard(s("真机状态", "Device state")) {
                Column {
                    KeyValueRow(
                        s("设备状态", "State"),
                        AuraProtocol.stateName(if (s.deviceState >= 0) s.deviceState else null)
                    )
                    KeyValueRow(s("加热步进", "Heat step"), if (s.heatStep >= 0) "${s.heatStep} / 6" else "—")
                    KeyValueRow(
                        s("充电", "Charging"),
                        when {
                            s.charging -> s("充电中（${s.chargeState}）", "Charging (${s.chargeState})")
                            s.chargeState == 0 -> s("未充电", "Not charging")
                            else -> s("设备未上报", "Not reported")
                        },
                        if (s.charging) PloomGold else PloomText
                    )
                    KeyValueRow(s("链路信号", "Link RSSI"), if (s.linkRssi != 0) "${s.linkRssi} dBm" else "—")
                    KeyValueRow(s("型号", "Model"), s.model.ifBlank { "—" })
                    KeyValueRow(s("厂商", "Vendor"), s.manufacturer.ifBlank { "—" })
                    KeyValueRow(s("软件版本", "Software"), s.swRevision.ifBlank { "—" })
                    KeyValueRow(s("序列号", "Serial"), s.serial.ifBlank { "—" })
                    KeyValueRow(s("吸烟日志", "Smoke log"), if (s.smokeLogs > 0) "${s.smokeLogs} 条" else "—")
                    KeyValueRow(s("充电日志", "Charge log"), if (s.chargeLogs > 0) "${s.chargeLogs} 条" else "—")
                    KeyValueRow(s("最近一帧", "Last frame"), s.lastFrame.ifBlank { "—" })
                }
            }
            Spacer(Modifier.height(14.dp))
        }

        SectionCard(s("最近事件", "Recent events")) {
            Column {
                if (s.logs.isEmpty()) {
                    Text(s("暂无记录", "No records"), color = PloomMuted, fontSize = 12.sp)
                } else {
                    s.logs.take(6).forEach { line ->
                        Text(line, color = PloomMuted, fontSize = 11.sp, lineHeight = 18.sp)
                    }
                }
            }
        }

        Spacer(Modifier.height(90.dp))
    }

    if (showFind) {
        AlertDialog(
            onDismissRequest = {
                showFind = false
                s.finding = false
                stopFind?.invoke()
                stopFind = null
            },
            containerColor = PloomSurface,
            title = { Text(s("寻找烟杆", "Find device"), color = PloomText) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    RadarView(if (s.linkRssi != 0) s.linkRssi else s.rssi, s.finding, 170.dp)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "链路信号 ${if (s.linkRssi != 0) "${s.linkRssi} dBm" else "—"}",
                        color = PloomGold, fontSize = 11.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        when {
                            (if (s.linkRssi != 0) s.linkRssi else s.rssi) >= -50 -> s("就在附近，看看口袋或桌面", "Very close — check your pocket or desk")
                            (if (s.linkRssi != 0) s.linkRssi else s.rssi) >= -70 -> s("越来越近了", "Getting closer")
                            (if (s.linkRssi != 0) s.linkRssi else s.rssi) != 0 -> s("继续走动，信号会变强", "Keep moving, the signal will rise")
                            else -> s("等待信号…（已发出 RSSI 请求，设备可能不回）", "Waiting for signal… (RSSI requested; the device may not answer)")
                        },
                        color = PloomMuted, fontSize = 12.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        s("信号每 0.5 秒刷新一次，走近会变强；振铃命令还没验证，设备现在不会响。",
                            "RSSI refreshes every 0.5 s and rises as you approach. The ring command is unverified, so the device will not beep."),
                        color = PloomMuted.copy(alpha = 0.7f), fontSize = 10.sp, lineHeight = 15.sp
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showFind = false
                    s.finding = false
                    stopFind?.invoke()
                    stopFind = null
                }) {
                    Text(s("停止", "Stop"), color = PloomGold)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showFind = false
                    s.finding = false
                    stopFind?.invoke()
                    stopFind = null
                    s.lastSeen = System.currentTimeMillis()
                    s.lastSeenPlace = "最后一次连接位置"
                    s.log("已记录最后位置")
                    AppCore.persist()
                }) {
                    Text(s("记下位置", "Save location"), color = PloomMuted)
                }
            }
        )
    }
}
