package com.va1kyrie.myploomlite.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.va1kyrie.myploomlite.ble.GattConfig
import com.va1kyrie.myploomlite.core.AppCore
import com.va1kyrie.myploomlite.core.Lang
import com.va1kyrie.myploomlite.core.s
import com.va1kyrie.myploomlite.notify.PloomNotifier
import com.va1kyrie.myploomlite.ui.theme.PloomBg
import com.va1kyrie.myploomlite.ui.theme.PloomGold
import com.va1kyrie.myploomlite.ui.theme.PloomMuted
import com.va1kyrie.myploomlite.ui.theme.PloomRed
import com.va1kyrie.myploomlite.ui.theme.PloomSurface
import com.va1kyrie.myploomlite.ui.theme.PloomSurfaceHigh
import com.va1kyrie.myploomlite.ui.theme.PloomText
import com.va1kyrie.myploomlite.widget.PloomWidget
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DeviceInfoScreen(onBack: () -> Unit) {
    val s = AppCore.state
    val ctx = LocalContext.current
    val deviceTitle = s.deviceName.ifBlank { s.model }
    var renaming by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf(s.deviceName) }

    Column(
        Modifier.fillMaxSize().background(PloomBg).verticalScroll(rememberScrollState())
    ) {
        ScreenHeader(s("设备信息", "Device info"), onBack = onBack)

        Column(
            Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionCard {
                SettingsLine(
                    icon = UiGlyph.DEVICE,
                    title = deviceTitle,
                    detail = s.model.takeIf { it.isNotBlank() && it != deviceTitle }
                )
                Divider()
                s.manufacturer.takeIf(String::isNotBlank)?.let {
                    KeyValueRow(s("厂商", "Manufacturer"), it)
                }
                KeyValueRow(s("机身序列号", "Device serial"), s.serial.ifBlank { "—" })
                SettingsAction(UiGlyph.DEVICE, s("重命名设备", "Rename device")) {
                    draft = s.deviceName
                    renaming = true
                }
            }

            SectionCard(s("设备状态", "Device state")) {
                KeyValueRow(s("固件版本", "Firmware"), s.fwVersion)
                s.swRevision.takeIf(String::isNotBlank)?.let {
                    KeyValueRow(s("软件版本", "Software"), it)
                }
                KeyValueRow(
                    if (s.batteryLive) s("电量", "Battery") else s("上次同步电量", "Last synced battery"),
                    s.batteryPercent?.let { "$it%" } ?: "—"
                )
                s.batteryHealth.takeIf(String::isNotBlank)?.let {
                    KeyValueRow(s("电池健康", "Battery health"), it)
                }
                KeyValueRow(s("设备锁", "Device lock"), s("状态未确认", "Unverified"))
                if (s.lastSeen > 0L) {
                    KeyValueRow(
                        s("上次连接", "Last seen"),
                        SimpleDateFormat("MM-dd HH:mm", Locale.US).format(Date(s.lastSeen))
                    )
                }
                if (s.lastSeenPlace.isNotBlank()) {
                    KeyValueRow(s("位置备注", "Location note"), s.lastSeenPlace)
                }
            }

            SectionCard(s("本机登记", "Local registration")) {
                KeyValueRow(
                    s("登记序列号", "Registered serial"),
                    s.gateSerial.ifBlank { "—" }
                )
                if (s.gateVerifiedAt > 0L) {
                    KeyValueRow(
                        s("登记时间", "Registered at"),
                        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(s.gateVerifiedAt))
                    )
                }
                SettingsAction(UiGlyph.SHIELD, s("重新登记序列号", "Re-register serial")) {
                    s.revokeSerial()
                    AppCore.persist()
                    s.log("已撤销设备校验，等待重新登记")
                }
            }
            Spacer(Modifier.height(12.dp))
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
    onOpenInfo: () -> Unit,
    onOpenFirmware: () -> Unit,
    onOpenLab: () -> Unit,
    onOpenModeTest: () -> Unit,
    onReplayTutorial: () -> Unit,
    onUnpair: () -> Unit,
    onOpenEula: () -> Unit
) {
    val s = AppCore.state
    val ctx = LocalContext.current
    var showDevConsent by remember { mutableStateOf(false) }
    var showLanguages by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().background(PloomBg).verticalScroll(rememberScrollState())
    ) {
        ScreenHeader(s("设置", "Settings"))

        Column(
            Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionCard(s("设备", "Device")) {
                SettingsAction(
                    UiGlyph.DEVICE,
                    s("设备信息", "Device info"),
                    s.deviceName.ifBlank { s.model },
                    onClick = onOpenInfo
                )
                Divider()
                SettingsAction(
                    UiGlyph.FIRMWARE,
                    s("固件", "Firmware"),
                    s.fwVersion,
                    onClick = onOpenFirmware
                )
                if (!s.demoMode) {
                    Divider()
                    SettingsAction(
                        UiGlyph.BLUETOOTH,
                        s("重新连接", "Reconnect"),
                        when {
                            s.connected -> s("已连接", "Connected")
                            s.connecting -> s("连接中", "Connecting")
                            else -> s("未连接", "Not connected")
                        },
                        enabled = !s.connecting
                    ) { AppCore.reconnectDevice() }
                }
                Divider()
                SettingsAction(UiGlyph.BOOK, s("AURA 配对指南", "AURA pairing guide"), onClick = onReplayTutorial)
            }

            SectionCard(s("偏好设置", "Preferences")) {
                SettingsLine(
                    icon = UiGlyph.BELL,
                    title = s("电量与固件提醒", "Battery & firmware alerts"),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .toggleable(s.notificationsEnabled, role = Role.Switch, onValueChange = {
                            s.notificationsEnabled = it
                            AppCore.persist()
                        })
                ) {
                    Switch(
                        checked = s.notificationsEnabled,
                        onCheckedChange = null,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = PloomBg,
                            checkedTrackColor = PloomGold,
                            uncheckedThumbColor = PloomMuted,
                            uncheckedTrackColor = PloomSurfaceHigh
                        )
                    )
                }
                Divider()
                SettingsAction(
                    UiGlyph.GLOBE, s("语言", "Language"), if (Lang.en) "English" else "中文"
                ) { showLanguages = true }
                Divider()
                SettingsAction(UiGlyph.SHIELD, s("用户协议与免责声明", "Terms & disclaimer"), onClick = onOpenEula)
            }

            SectionCard(s("高级", "Advanced")) {
                if (s.devUnlocked) {
                    KeyValueRow(
                        s("蓝牙通道", "Bluetooth channel"),
                        if (GattConfig.hasCustom(ctx)) s("自定义 UUID", "Custom UUID")
                        else s("默认 UUID", "Default UUID")
                    )
                    SettingsAction(UiGlyph.TOOLS, s("协议工具", "Protocol tools"), onClick = onOpenModeTest)
                    Divider()
                    SettingsAction(UiGlyph.BLUETOOTH, s("蓝牙实验台", "Bluetooth lab"), onClick = onOpenLab)
                    Divider()
                    SettingsAction(UiGlyph.SHIELD, s("关闭开发者选项", "Disable developer options")) {
                        s.devUnlocked = false
                        AppCore.persist()
                        s.log("开发者选项已锁上")
                    }
                } else {
                    SettingsAction(UiGlyph.TOOLS, s("开发者选项", "Developer options"), s("已锁定", "Locked")) {
                        showDevConsent = true
                    }
                }
                Divider()
                SettingsAction(UiGlyph.BELL, s("发送测试通知", "Send a test notification")) {
                    val mode = s.currentMode?.display ?: s("模式未确认", "Profile unavailable")
                    PloomNotifier.notifyProfileTip(ctx, mode)
                    s.log("已发送测试通知")
                }
                Divider()
                SettingsAction(
                    UiGlyph.LINK,
                    s("解除配对", "Unpair device"),
                    destructive = true,
                    onClick = onUnpair
                )
            }

            Text(
                "My Ploom Lite ${com.va1kyrie.myploomlite.BuildConfig.VERSION_NAME}",
                color = PloomMuted,
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
            )
        }
    }

    if (showLanguages) {
        AlertDialog(
            onDismissRequest = { showLanguages = false },
            containerColor = PloomSurface,
            title = { Text(s("语言", "Language"), color = PloomText) },
            text = {
                Column(Modifier.selectableGroup()) {
                    listOf(false to "中文", true to "English").forEach { (english, label) ->
                        val selected = Lang.en == english
                        Row(
                            Modifier.fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .selectable(selected, role = Role.RadioButton) {
                                    Lang.set(english)
                                    AppCore.persist()
                                    showLanguages = false
                                },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(label, color = PloomText)
                            RadioButton(selected, onClick = null)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguages = false }) {
                    Text(s("取消", "Cancel"), color = PloomMuted)
                }
            }
        )
    }

    if (showDevConsent) {
        DevConsentDialog(
            onUnlocked = { showDevConsent = false },
            onDismiss = { showDevConsent = false }
        )
    }
}

@Composable
private fun SettingsAction(
    icon: UiGlyph,
    title: String,
    detail: String? = null,
    enabled: Boolean = true,
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    SettingsLine(
        icon = icon,
        title = title,
        detail = detail,
        modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(enabled, onClick = onClick),
        accent = when {
            !enabled -> PloomMuted
            destructive -> PloomRed
            else -> PloomGold
        },
        titleColor = when {
            destructive -> PloomRed
            !enabled -> PloomMuted
            else -> PloomText
        }
    ) {
        AppIcon(UiGlyph.CHEVRON_RIGHT, tint = if (destructive) PloomRed else PloomMuted, size = 17.dp)
    }
}

@Composable
private fun SettingsLine(
    icon: UiGlyph,
    title: String,
    detail: String? = null,
    modifier: Modifier = Modifier,
    accent: Color = PloomGold,
    titleColor: Color = PloomText,
    trailing: @Composable () -> Unit = {}
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 52.dp).padding(vertical = 8.dp, horizontal = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(34.dp).background(accent.copy(alpha = 0.11f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            AppIcon(icon, tint = accent, size = 18.dp)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(title, color = titleColor, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            if (detail != null) {
                Text(detail, color = PloomMuted, fontSize = 11.sp, lineHeight = 15.sp)
            }
        }
        trailing()
    }
}

/** 开发者选项免责声明：强制阅读 5 秒后才能同意 */
@Composable
internal fun DevConsentDialog(onUnlocked: () -> Unit, onDismiss: () -> Unit) {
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
            TextButton(
                onClick = {
                    AppCore.state.devUnlocked = true
                    AppCore.persist()
                    AppCore.state.log("开发者选项已解锁")
                    onUnlocked()
                },
                enabled = remain == 0
            ) {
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
