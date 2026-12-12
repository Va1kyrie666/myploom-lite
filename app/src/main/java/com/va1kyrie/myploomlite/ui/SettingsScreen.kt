package com.va1kyrie.myploomlite.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.va1kyrie.myploomlite.core.AppCore
import com.va1kyrie.myploomlite.core.Lang
import com.va1kyrie.myploomlite.core.s
import com.va1kyrie.myploomlite.notify.PloomNotifier
import com.va1kyrie.myploomlite.ui.theme.PloomBg
import com.va1kyrie.myploomlite.ui.theme.PloomGold
import com.va1kyrie.myploomlite.ui.theme.PloomMuted
import com.va1kyrie.myploomlite.ui.theme.PloomSurface
import com.va1kyrie.myploomlite.ui.theme.PloomText
import com.va1kyrie.myploomlite.widget.PloomWidget
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DeviceInfoScreen(onBack: () -> Unit) {
    val s = AppCore.state
    val ctx = LocalContext.current
    var renaming by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf(s.deviceName) }

    Column(
        Modifier
            .fillMaxSize()
            .background(PloomBg)
            .verticalScroll(rememberScrollState())
    ) {
        ScreenHeader(s("设备信息", "Device info"), s.deviceName, onBack)

        Column(Modifier.padding(horizontal = 20.dp)) {
            SectionCard(s("基本信息", "Basics")) {
                Column {
                    KeyValueRow(s("设备名称", "Name"), s.deviceName)
                    KeyValueRow(s("机型", "Model"), s.model)
                    KeyValueRow(s("序列号", "Serial"), s.serial.ifBlank { "—" })
                }
            }
            Spacer(Modifier.height(14.dp))
            SectionCard(s("设备状态", "Device state")) {
                Column {
                    KeyValueRow(s("固件版本", "Firmware"), s.fwVersion)
                    KeyValueRow(s("电量", "Battery"), "${s.battery}%")
                    KeyValueRow(s("电池健康", "Battery health"), s.batteryHealth)
                    KeyValueRow(s("设备锁", "Device lock"), if (s.locked) s("已锁定", "Locked") else s("未锁定", "Unlocked"))
                    KeyValueRow(
                        s("上次连接", "Last seen"),
                        if (s.lastSeen == 0L) "—"
                        else SimpleDateFormat("MM-dd HH:mm", Locale.US).format(Date(s.lastSeen))
                    )
                    KeyValueRow(s("位置备注", "Location note"), s.lastSeenPlace.ifBlank { "—" })
                }
            }
            Spacer(Modifier.height(14.dp))
            SectionCard(s("操作", "Actions")) {
                Column {
                    GhostButton(s("重命名设备", "Rename device")) {
                        draft = s.deviceName
                        renaming = true
                    }
                    Spacer(Modifier.height(10.dp))
                    GhostButton(s("解除配对", "Unpair device")) {
                        runCatching { AppCore.transport.disconnect() }
                        s.resetDevice()
                        AppCore.persist()
                        PloomWidget.refreshAll(ctx)
                        onBack()
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                s("解除配对后设备记录仍在烟杆里，重新配对会提示「此设备曾经注册过」。",
                "The device keeps its own record after unpairing; pairing again may show \"already registered\"."),
                color = PloomMuted, fontSize = 11.sp, lineHeight = 17.sp
            )
            Spacer(Modifier.height(40.dp))
        }
    }

    if (renaming) {
        AlertDialog(
            onDismissRequest = { renaming = false },
            containerColor = PloomSurface,
            title = { Text(s("重命名设备", "Rename device"), color = PloomText) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= 40) draft = it },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PloomGold,
                        unfocusedBorderColor = PloomMuted.copy(alpha = 0.4f),
                        focusedTextColor = PloomText,
                        unfocusedTextColor = PloomText
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    s.deviceName = draft
                    s.log("设备已重命名为 $draft")
                    AppCore.persist()
                    PloomWidget.refreshAll(ctx)
                    renaming = false
                }) { Text(s("保存", "Save"), color = PloomGold) }
            },
            dismissButton = {
                TextButton(onClick = { renaming = false }) { Text(s("取消", "Cancel"), color = PloomMuted) }
            }
        )
    }
}

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenInfo: () -> Unit,
    onOpenLab: () -> Unit,
    onOpenModeTest: () -> Unit,
    onReplayTutorial: () -> Unit,
    onUnpair: () -> Unit,
    onOpenEula: () -> Unit = {}
) {
    val s = AppCore.state
    val ctx = LocalContext.current
    var showDevConsent by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(PloomBg)
            .verticalScroll(rememberScrollState())
    ) {
        ScreenHeader(
            s("设置", "Settings"),
            s("通知、设备、开发者", "Notifications, device, developer"),
            onBack
        )

        Column(Modifier.padding(horizontal = 20.dp)) {
            // ── 通知 ──
            SectionCard(s("通知", "Notifications")) {
                Column {
                    SwitchRow(
                        title = s("电量与固件提醒", "Battery & firmware alerts"),
                        subtitle = s(
                            "电量低于 50% / 20%、新固件可用时通知",
                            "Notify below 50% / 20% and when new firmware is available"
                        ),
                        checked = s.notificationsEnabled,
                        onChange = {
                            s.notificationsEnabled = it
                            AppCore.persist()
                        }
                    )
                    Divider()
                    Spacer(Modifier.height(10.dp))
                    GhostButton(s("发一条测试通知", "Send a test notification")) {
                        PloomNotifier.notifyProfileTip(ctx, s.currentMode.display)
                        s.log("已发送测试通知")
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // ── 连接与诊断 ──
            SectionCard(s("连接与诊断", "Connection & diagnostics")) {
                Column {
                    KeyValueRow(s("通道", "Transport"), s("真实蓝牙（BLE）", "Real BLE"))
                    KeyValueRow(
                        "UUID",
                        if (com.va1kyrie.myploomlite.ble.GattConfig.hasCustom(ctx)) s("已自定义", "Custom")
                        else s("官方默认", "Official default")
                    )
                    KeyValueRow(
                        s("连接状态", "Link"),
                        if (s.connected) s("已连接", "Connected") else s("未连接", "Not connected"),
                        if (s.connected) PloomGold else PloomMuted
                    )
                    Divider()
                    Spacer(Modifier.height(10.dp))
                    GhostButton(s("重新连接设备", "Reconnect device")) {
                        AppCore.state.connected = false
                        AppCore.reconnectIfNeeded { AppCore.persist() }
                        s.log("正在按已保存的地址重连")
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // ── 设备校验 ──
            SectionCard(s("设备校验", "Device registration")) {
                Column {
                    KeyValueRow(
                        s("状态", "Status"),
                        if (s.serialVerified) s("已登记", "Registered") else s("未登记", "Not registered"),
                        if (s.serialVerified) PloomGold else PloomMuted
                    )
                    KeyValueRow(s("序列号", "Serial"), s.gateSerial.ifBlank { "—" })
                    KeyValueRow(
                        s("登记时间", "Registered at"),
                        if (s.gateVerifiedAt > 0)
                            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(s.gateVerifiedAt))
                        else "—"
                    )
                    Spacer(Modifier.height(10.dp))
                    GhostButton(s("重新登记设备序列号", "Re-register serial")) {
                        s.revokeSerial()
                        AppCore.persist()
                        s.log("已撤销设备校验，等待重新登记")
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // ── 设备（日常操作，不属于开发者） ──
            SectionCard(s("设备", "Device")) {
                Column {
                    GhostButton(s("设备信息", "Device info")) { onOpenInfo() }
                    Spacer(Modifier.height(8.dp))
                    GhostButton(s("再看一次 AURA 连接教程", "Replay the AURA guide")) { onReplayTutorial() }
                    Spacer(Modifier.height(8.dp))
                    GhostButton(s("解除配对", "Unpair device")) { onUnpair() }
                }
            }

            Spacer(Modifier.height(14.dp))

            // ── 语言与协议 ──
            SectionCard(s("语言与协议", "Language & terms")) {
                Column {
                    Row {
                        Pill("中文", !Lang.en, Modifier.weight(1f)) {
                            Lang.set(false)
                            AppCore.persist()
                        }
                        Spacer(Modifier.height(1.dp))
                        Pill("English", Lang.en, Modifier.weight(1f)) {
                            Lang.set(true)
                            AppCore.persist()
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    GhostButton(s("用户协议与免责声明", "Terms & disclaimer")) { onOpenEula() }
                }
            }

            Spacer(Modifier.height(14.dp))

            // ── 开发者选项（只放调试入口） ──
            SectionCard(s("开发者选项", "Developer options")) {
                Column {
                    if (!s.devUnlocked) {
                        Text(
                            s(
                                "解锁后可看到协议工具、蓝牙实验台等底层调试入口，并在「加热」页启用自定义曲线写入。",
                                "Unlocking reveals protocol tools and the BLE lab, and enables custom curve writing on the Heat page."
                            ),
                            color = PloomMuted, fontSize = 11.sp, lineHeight = 17.sp
                        )
                        Spacer(Modifier.height(10.dp))
                        GhostButton(s("解锁开发者选项", "Unlock developer options")) {
                            showDevConsent = true
                        }
                    } else {
                        Text(
                            s("已解锁 · 风险自担", "Unlocked · use at your own risk"),
                            color = PloomGold, fontSize = 11.sp
                        )
                        Spacer(Modifier.height(10.dp))
                        GhostButton(s("协议工具（读写配方 / 发帧）", "Protocol tools (profiles / raw frames)")) {
                            onOpenModeTest()
                        }
                        Spacer(Modifier.height(8.dp))
                        GhostButton(s("蓝牙实验台（枚举 GATT / 抓原始字节）", "BLE lab (GATT / raw bytes)")) {
                            onOpenLab()
                        }
                        Spacer(Modifier.height(8.dp))
                        GhostButton(s("重新锁上开发者选项", "Lock developer options again")) {
                            s.devUnlocked = false
                            AppCore.persist()
                            s.log("开发者选项已锁上")
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            s(
                                "自定义曲线写入会真正改变设备的加热曲线。空机、不插弹、不在加热时再写。",
                                "Custom curve writes really change the device heat profile. Write only on an empty, idle device."
                            ),
                            color = PloomMuted.copy(alpha = 0.8f), fontSize = 10.sp, lineHeight = 15.sp
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // ── 关于 ──
            SectionCard(s("关于", "About")) {
                Column {
                    KeyValueRow("App", "My Ploom Lite ${com.va1kyrie.myploomlite.BuildConfig.VERSION_NAME}")
                    KeyValueRow(s("用途", "Purpose"), s("个人自用精简版", "Personal trimmed-down client"))
                    KeyValueRow(s("通道", "Transport"), s("真实 BLE（仅 AURA）", "Real BLE (AURA only)"))
                    Spacer(Modifier.height(8.dp))
                    Text(
                        s(
                            "与 JT / Ploom 官方无关。界面文案、流程与协议均为自研/逆向所得，仅用于自有设备的个人调试。",
                            "Not affiliated with JT / Ploom. UI, flows and protocol are self-built or reverse-engineered, for personal debugging of your own device."
                        ),
                        color = PloomMuted, fontSize = 11.sp, lineHeight = 17.sp
                    )
                }
            }

            Spacer(Modifier.height(100.dp))
        }
    }

    if (showDevConsent) {
        DevConsentDialog(
            onAgree = {
                s.devUnlocked = true
                showDevConsent = false
                AppCore.persist()
                s.log("开发者选项已解锁")
            },
            onDismiss = { showDevConsent = false }
        )
    }
}

/** 开发者选项免责声明：强制阅读 5 秒后才能同意 */
@Composable
private fun DevConsentDialog(onAgree: () -> Unit, onDismiss: () -> Unit) {
    var remain by remember { mutableStateOf(5) }
    LaunchedEffect(Unit) {
        while (remain > 0) {
            kotlinx.coroutines.delay(1000)
            remain -= 1
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PloomSurface,
        title = {
            Text(s("开发者选项免责声明", "Developer options disclaimer"), color = PloomText, fontSize = 16.sp)
        },
        text = {
            Column {
                Text(
                    s(
                        "开发者选项包含原始帧发送、配方探测与自定义曲线写入。\n\n" +
                            "• 自定义曲线会真正改写设备的加热曲线，可能导致过热、口感异常或设备损坏。\n" +
                            "• 仅限你本人合法持有的设备，风险自担。\n" +
                            "• 本应用与 JT / Ploom 官方无关，不提供任何担保。\n" +
                            "• 请勿在设备加热、插弹或固件写入过程中使用调试功能。",
                        "Developer options include raw frame sending, profile probing and custom curve writes.\n\n" +
                            "• Custom curves really rewrite the device heat profile and may cause overheating, off taste or damage.\n" +
                            "• For your own legally owned device only. All risk is yours.\n" +
                            "• This app is not affiliated with JT / Ploom and comes with no warranty.\n" +
                            "• Never use debug features while the device is heating, has a stick in, or is writing firmware."
                    ),
                    color = PloomMuted, fontSize = 12.sp, lineHeight = 19.sp
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    if (remain > 0)
                        s("请阅读 ${remain} 秒后可继续", "Read for ${remain}s more")
                    else
                        s("可以继续", "Ready to continue"),
                    color = if (remain > 0) PloomMuted else PloomGold,
                    fontSize = 11.sp
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onAgree, enabled = remain == 0) {
                Text(
                    s("同意并解锁", "Agree & unlock"),
                    color = if (remain == 0) PloomGold else PloomMuted
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(s("取消", "Cancel"), color = PloomMuted)
            }
        }
    )
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = PloomText, fontSize = 14.sp)
            Text(subtitle, color = PloomMuted, fontSize = 11.sp, lineHeight = 16.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = PloomBg,
                checkedTrackColor = PloomGold,
                uncheckedThumbColor = PloomMuted,
                uncheckedTrackColor = PloomSurface
            )
        )
    }
}
