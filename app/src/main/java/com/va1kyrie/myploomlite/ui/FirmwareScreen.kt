package com.va1kyrie.myploomlite.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.va1kyrie.myploomlite.core.AppCore
import com.va1kyrie.myploomlite.core.s
import com.va1kyrie.myploomlite.core.FwState
import com.va1kyrie.myploomlite.fw.FirmwareManager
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
fun FirmwareScreen(onBack: () -> Unit) {
    val s = AppCore.state
    val ctx = LocalContext.current
    var checks by remember { mutableStateOf(FirmwareManager.checks(ctx, s.battery, s.connected)) }
    val allOk = checks.all { it.ok }

    LaunchedEffect(s.battery, s.connected) {
        checks = FirmwareManager.checks(ctx, s.battery, s.connected)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(PloomBg)
            .verticalScroll(rememberScrollState())
    ) {
        ScreenHeader(s("固件升级", "Firmware"), s("把烟杆升到最新版本", "Update the device to the latest build"), onBack)

        Column(Modifier.padding(horizontal = 20.dp)) {
            SectionCard(s("版本", "Version")) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(s("当前版本", "Current"), color = PloomMuted, fontSize = 11.sp)
                        Text(s.fwVersion, color = PloomText, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                    }
                    if (s.latestFw.isNotEmpty()) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(s("可用版本", "Available"), color = PloomMuted, fontSize = 11.sp)
                            Text(s.latestFw, color = PloomGold, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row {
                    if (s.fwState != FwState.RUNNING) {
                        Pill(s("检查更新", "Check"), true) {
                            s.fwState = FwState.CHECKING
                            val latest = FirmwareManager.latestFor(s.fwVersion)
                            s.latestFw = latest ?: s.fwVersion
                            if (latest == null) {
                                s.fwState = FwState.UP_TO_DATE
                                s.fwMessage = s("已是最新版本", "Already up to date")
                                s.log(s("固件检查：已是最新", "Firmware check: up to date"))
                            } else {
                                s.fwState = FwState.AVAILABLE
                                s.fwMessage = ""
                                s.log(s("固件检查：发现 $latest", "Firmware check: $latest available"))
                                if (s.notificationsEnabled) {
                                    PloomNotifier.notifyFirmware(ctx, s.fwVersion, latest)
                                }
                            }
                            AppCore.persist()
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            SectionCard(s("升级前检查", "Pre-flight checks")) {
                Column {
                    checks.forEach { c ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Dot(if (c.ok) PloomGreen else PloomRed, 7.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(c.label, color = PloomText, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            Text(c.detail, color = if (c.ok) PloomMuted else PloomRed, fontSize = 11.sp)
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            SectionCard(s("升级", "Update")) {
                Column {
                    if (s.fwState == FwState.RUNNING) {
                        Text(s("正在写入固件… ${(s.fwProgress * 100).toInt()}%", "Writing firmware… ${(s.fwProgress * 100).toInt()}%"), color = PloomGold, fontSize = 13.sp)
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { s.fwProgress },
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                            color = PloomGold,
                            trackColor = PloomSurface
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            s("升级过程中请勿关闭 App、不要操作烟杆，保持蓝牙在范围内。",
                        "Do not close the app or touch the device during the update, and keep it in Bluetooth range."),
                            color = PloomMuted, fontSize = 11.sp, lineHeight = 17.sp
                        )
                    } else {
                        Text(
                            s("固件会先下载到手机，再经蓝牙写入烟杆。", "Firmware downloads to the phone first, then is written over Bluetooth."),
                            color = PloomMuted, fontSize = 12.sp, lineHeight = 18.sp
                        )
                        Spacer(Modifier.height(14.dp))
                        PrimaryButton(
                            if (s.latestFw.isNotEmpty() && s.latestFw != s.fwVersion) s("升级到 ${s.latestFw}", "Update to ${s.latestFw}") else s("检查并升级", "Check and update"),
                            enabled = allOk && s.fwState != FwState.CHECKING
                        ) {
                            val target = FirmwareManager.latestFor(s.fwVersion)
                            if (target == null) {
                                s.fwState = FwState.UP_TO_DATE
                                s.fwMessage = s("已是最新版本", "Already up to date")
                                return@PrimaryButton
                            }
                            s.latestFw = target
                            s.fwState = FwState.RUNNING
                            s.fwProgress = 0f
                            s.fwMessage = ""
                            s.log(s("开始升级到 $target", "Starting update to $target"))
                            AppCore.transport.updateFirmware(
                                version = target,
                                onProgress = { p -> s.fwProgress = p },
                                onResult = { ok, msg ->
                                    if (ok) {
                                        s.fwVersion = target
                                        s.fwState = FwState.DONE
                                        s.fwMessage = msg
                                        s.log(s("升级完成：$target", "Update finished: $target"))
                                    } else {
                                        s.fwState = FwState.FAILED
                                        s.fwMessage = msg
                                        s.log(s("升级失败：$msg", "Update failed: $msg"))
                                    }
                                    AppCore.persist()
                                    PloomWidget.refreshAll(ctx)
                                }
                            )
                        }
                    }
                }
            }

            s.fwMessage.takeIf { it.isNotEmpty() }?.let { msg ->
                Spacer(Modifier.height(12.dp))
                Text(
                    msg,
                    color = if (s.fwState == FwState.DONE) PloomGreen else PloomRed,
                    fontSize = 12.sp
                )
            }

            Spacer(Modifier.height(14.dp))
            SectionCard(s("说明", "About")) {
                Text(
                    s("模拟设备会跑完整进度条并可“升级成功”；真实蓝牙模式下仅验证通道，真机固件协议需要按抓包结果补全。",
                        "A simulated device runs the full progress bar; on real BLE only the channel is verified — the real firmware protocol still needs packet captures."),
                    color = PloomMuted, fontSize = 11.sp, lineHeight = 17.sp
                )
            }
            Spacer(Modifier.height(90.dp))
        }
    }
}
