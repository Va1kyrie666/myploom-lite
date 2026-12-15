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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.va1kyrie.myploomlite.ble.AuraProtocol
import com.va1kyrie.myploomlite.ble.BleDev
import com.va1kyrie.myploomlite.ble.BleExplorer
import com.va1kyrie.myploomlite.ble.BlePrefs
import com.va1kyrie.myploomlite.ble.CharInfo
import com.va1kyrie.myploomlite.ble.GattConfig
import com.va1kyrie.myploomlite.ble.ServiceInfo
import com.va1kyrie.myploomlite.core.AppCore
import com.va1kyrie.myploomlite.core.s
import com.va1kyrie.myploomlite.ui.theme.PloomBg
import com.va1kyrie.myploomlite.ui.theme.PloomGold
import com.va1kyrie.myploomlite.ui.theme.PloomGreen
import com.va1kyrie.myploomlite.ui.theme.PloomMuted
import com.va1kyrie.myploomlite.ui.theme.PloomRed
import com.va1kyrie.myploomlite.ui.theme.PloomSurface
import com.va1kyrie.myploomlite.ui.theme.PloomSurfaceHigh
import com.va1kyrie.myploomlite.ui.theme.PloomText

/**
 * 蓝牙实验台：
 * 1) 扫描并列出广播名 / RSSI / 广播服务 / 厂商数据
 * 2) 连上后枚举所有 service + characteristic（含 R/W/N 属性）
 * 3) 任意特征可以 读 / 订阅 / 写十六进制
 * 4) 收发原始字节全部带时间戳进日志，可复制导出
 * 5) 把选中的 UUID 一键存成「当前设备配置」，主流程的真实蓝牙就用它
 */
@Composable
fun BleLabScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val explorer = remember { BleExplorer(ctx) }

    val devices = remember { mutableStateListOf<BleDev>() }
    val services = remember { mutableStateListOf<ServiceInfo>() }
    val logs = remember { mutableStateListOf<String>() }

    var scanning by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("未连接") }
    var selected by remember { mutableStateOf<CharInfo?>(null) }
    var hexInput by remember { mutableStateOf("") }
    var svcUuid by remember { mutableStateOf(GattConfig.service(ctx)?.toString() ?: "") }
    var ntfUuid by remember { mutableStateOf(GattConfig.notify(ctx).toString()) }
    var wrtUuid by remember { mutableStateOf(GattConfig.write(ctx).toString()) }

    fun push(line: String) {
        logs.add(line)
        while (logs.size > 400) logs.removeAt(0)
    }

    DisposableEffect(Unit) {
        explorer.onLog = { push(it) }
        explorer.onDevices = { list ->
            devices.clear()
            devices.addAll(list)
        }
        explorer.onServices = { list ->
            services.clear()
            services.addAll(list)
        }
        explorer.onConnected = { ok, msg -> status = msg; if (!ok) selected = null }
        onDispose {
            explorer.onLog = null
            explorer.onDevices = null
            explorer.onServices = null
            explorer.onConnected = null
            runCatching { explorer.stopScan() }
            runCatching { explorer.disconnect() }
        }
    }

    Column(Modifier.fillMaxSize().background(PloomBg)) {
        ScreenHeader(s("蓝牙实验台", "BLE lab"), s("枚举 GATT、抓原始字节", "GATT enumeration and raw bytes"), onBack)

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Dot(if (scanning) PloomGold else PloomMuted, 7.dp)
                Spacer(Modifier.width(8.dp))
                Text(status, color = PloomMuted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Pill(if (scanning) s("停止扫描", "Stop scan") else s("开始扫描", "Start scan"), scanning) {
                    if (scanning) {
                        explorer.stopScan()
                        scanning = false
                    } else {
                        explorer.startScan()
                        scanning = true
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            if (AppCore.state.connected) {
                SectionCard(s("主流程正连着设备", "The main flow holds the device")) {
                    Column {
                        Text(
                            s("AURA 同一时间只接受一个 GATT 连接，而且只在「配对模式」（蓝灯慢闪）时才广播。所以主流程连着它的时候，这里怎么扫都扫不到。",
                            "AURA accepts one GATT connection at a time and only advertises in pairing mode (slow blue blink). While the main flow holds it, nothing here can find it."),
                            color = PloomMuted, fontSize = 11.sp, lineHeight = 17.sp
                        )
                        Spacer(Modifier.height(10.dp))
                        GhostButton(s("断开主流程连接，然后扫描", "Drop the main link, then scan")) {
                            runCatching { AppCore.transport.disconnect() }
                            AppCore.state.connected = false
                            AppCore.persist()
                            push(s("已断开主流程；记得让烟杆重新进配对模式（滑盖开合 + 长按）", "Main link dropped; put the device back into pairing mode"))
                            status = s("已断开", "Disconnected")
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            if (devices.isEmpty()) {
                SectionCard(s("附近设备", "Nearby devices")) {
                    Text(
                        if (scanning) s("扫描中…（AURA 请先让它进入配对模式：滑盖开合 + 长按按钮区）", "Scanning… (put AURA into pairing mode first)")
                        else s("点「开始扫描」。Android 12+ 需要「附近设备」权限；模拟器里扫不到真机。", "Tap Start scan. Android 12+ needs Nearby devices; an emulator cannot see a real device."),
                        color = PloomMuted, fontSize = 11.sp, lineHeight = 17.sp
                    )
                }
            } else {
                SectionCard(s("附近设备", "Nearby devices") + " (${devices.size})") {
                    Column {
                        devices.forEach { d ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                                    .background(PloomSurfaceHigh, RoundedCornerShape(10.dp))
                                    .clickable {
                                        status = s("连接中…", "Connecting…")
                                        explorer.connect(d.address)
                                    }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(d.name, color = PloomText, fontSize = 13.sp)
                                    Text(d.address, color = PloomMuted, fontSize = 10.sp)
                                    if (d.services.isNotEmpty()) {
                                        Text(
                                            s("广播服务 ", "Advertised services ") + d.services.joinToString(", ") { it.substring(4, 8) },
                                            color = PloomGold.copy(alpha = 0.8f), fontSize = 10.sp
                                        )
                                    }
                                    if (d.manufacturer.isNotEmpty()) {
                                        Text(
                                            s("厂商数据 ${d.manufacturer}", "Manufacturer data ${d.manufacturer}"),
                                            color = PloomMuted, fontSize = 9.sp,
                                            fontFamily = FontFamily.Monospace
                                        )
                                    }
                                }
                                Text("${d.rssi} dBm", color = PloomMuted, fontSize = 10.sp)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            if (services.isNotEmpty()) {
                SectionCard(s("GATT（${services.size} 个服务）", "GATT (${services.size} services)")) {
                    Column {
                        services.forEach { s ->
                            Text(
                                s.uuid.toString(),
                                color = PloomGold, fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)
                            )
                            s.chars.forEach { c ->
                                val isSel = selected?.uuid == c.uuid && selected?.service == c.service
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp)
                                        .background(
                                            if (isSel) PloomGold.copy(alpha = 0.14f) else Color.Transparent,
                                            RoundedCornerShape(6.dp)
                                        )
                                        .clickable { selected = c }
                                        .padding(horizontal = 6.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        c.uuid.toString().substring(4, 8),
                                        color = PloomText, fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        modifier = Modifier.width(58.dp)
                                    )
                                    Text(c.props, color = PloomMuted, fontSize = 10.sp, modifier = Modifier.width(70.dp))
                                    Text(
                                        c.uuid.toString().take(8) + "…",
                                        color = PloomMuted.copy(alpha = 0.6f), fontSize = 9.sp
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                SectionCard(s("选中特征", "Selected characteristic")) {
                    val c = selected
                    if (c == null) {
                        Text(s("点上面任意一行特征", "Tap any characteristic above"), color = PloomMuted, fontSize = 11.sp)
                    } else {
                        Column {
                            Text(
                                c.uuid.toString(),
                                color = PloomText, fontSize = 10.sp, fontFamily = FontFamily.Monospace
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (c.readable) Pill(s("读", "Read"), false) { explorer.read(c) }
                                if (c.notifiable || c.indicate) Pill(s("订阅", "Subscribe"), false) { explorer.subscribe(c) }
                                Pill(s("设为通知", "Use as notify"), false) { ntfUuid = c.uuid.toString(); push("通知特征 = ${c.uuid}") }
                                Pill(s("设为写入", "Use as write"), false) { wrtUuid = c.uuid.toString(); push("写入特征 = ${c.uuid}") }
                                Pill(s("设为服务", "Use as service"), false) { svcUuid = c.service.toString(); push("服务 = ${c.service}") }
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = hexInput,
                                onValueChange = { hexInput = it },
                                label = { Text(s("发送十六进制，如 01 0A FF", "Send hex, e.g. 01 0A FF")) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                                colors = fieldColors()
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Pill(s("发送", "Send"), true) {
                                    if (explorer.writeHex(c, hexInput)) hexInput = ""
                                }
                                Pill(s("清空输入", "Clear"), false) { hexInput = "" }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                SectionCard(s("协议试错（发命令看回应）", "Protocol probing (send, watch replies)")) {
                    Column {
                        Text(
                            s("AURA 帧格式已确认：[LEN][CMD][DATA]。命令码来自官方 App 的反编译常量表，但请求帧带不带参数还没验证，所以把候选都列出来——点一下，看日志里有没有 STM 回应。",
                            "Frame format confirmed: [LEN][CMD][DATA]. Opcodes come from the official app constants; whether requests carry a payload is unverified, so all variants are listed — tap one and look for an STM reply in the log."),
                            color = PloomMuted, fontSize = 11.sp, lineHeight = 17.sp
                        )
                        Spacer(Modifier.height(10.dp))
                        val writeUuid = GattConfig.write(ctx)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Pill(s("电量A", "Battery A"), false) {
                                explorer.writeTo(
                                    writeUuid,
                                    AuraProtocol.encode(AuraProtocol.Apl.BAT_LEVEL, byteArrayOf(0x00))
                                )
                            }
                            Pill(s("电量B", "Battery B"), false) {
                                explorer.writeTo(writeUuid, AuraProtocol.encode(AuraProtocol.Apl.BAT_LEVEL))
                            }
                            Pill(s("电量C", "Battery C"), false) {
                                explorer.writeTo(
                                    writeUuid,
                                    AuraProtocol.encode(AuraProtocol.Apl.BAT_LEVEL, byteArrayOf(0x01))
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Pill(s("电池状态", "Battery state"), false) {
                                explorer.writeTo(
                                    writeUuid,
                                    AuraProtocol.encode(AuraProtocol.Apl.BAT_CONDITION, byteArrayOf(0x00))
                                )
                            }
                            Pill(s("找设备", "Find device"), false) {
                                explorer.writeTo(
                                    writeUuid,
                                    AuraProtocol.encode(AuraProtocol.Apl.RSSI_REQ, byteArrayOf(0x00))
                                )
                            }
                            Pill(s("振动", "Vibrate"), false) {
                                explorer.writeTo(
                                    writeUuid,
                                    AuraProtocol.encode(AuraProtocol.Apl.VIBRATION_REQ, byteArrayOf(0x01))
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            s("⚠️ 上锁 / 切模式 / 固件这三类先别发，发错可能让烟杆进异常状态。", "⚠️ Do not send lock / profile / firmware commands yet — a wrong frame can leave the device in a bad state."),
                            color = PloomRed.copy(alpha = 0.85f), fontSize = 10.sp
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                SectionCard(s("存为设备配置（主流程会用）", "Save as device config (used by the main flow)")) {
                    Column {
                        listOf(
                            Triple("Service", svcUuid, { v: String -> svcUuid = v }),
                            Triple("Notify", ntfUuid, { v: String -> ntfUuid = v }),
                            Triple("Write", wrtUuid, { v: String -> wrtUuid = v })
                        ).forEach { (label, value, setter) ->
                            OutlinedTextField(
                                value = value,
                                onValueChange = setter,
                                label = { Text(label) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = FontFamily.Monospace, fontSize = 11.sp
                                ),
                                colors = fieldColors()
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Pill(s("保存配置", "Save config"), true) {
                                if (BlePrefs.save(ctx, svcUuid, ntfUuid, wrtUuid)) {
                                    push("已保存配置：$svcUuid")
                                    status = s("配置已保存，可在设置里开真实蓝牙", "Config saved; the main flow will use it")
                                } else {
                                    push(s("保存失败：UUID 格式不对", "Save failed: invalid UUID"))
                                }
                            }
                            Pill(s("恢复默认 UUID", "Restore default UUID"), false) {
                                svcUuid = ""
                                ntfUuid = GattConfig.DEFAULT_NOTIFY.toString()
                                wrtUuid = GattConfig.DEFAULT_WRITE.toString()
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            SectionCard(s("抓包要点", "Capture tips")) {
                Text(
                    "1. 订阅 NOTIFY 后，让 App 处于前台，再操作烟杆（开合滑盖 / 按键 / 加热），观察 RX 字节变化。\n" +
                        "2. 想对比官方 App：开发者选项里打开「蓝牙 HCI 信息收集日志」，用官方 App 完整跑一遍配对与切模式，再到电脑上用 Wireshark 打开 btsnoop。\n" +
                        "3. 把 RX/TX 里重复出现的固定字节记成表头（帧头/命令/长度/校验），变化的那几位多半就是电量、模式、计数。",
                    color = PloomMuted, fontSize = 11.sp, lineHeight = 18.sp
                )
            }

            Spacer(Modifier.height(16.dp))
        }

        // 日志面板
        Column(
            Modifier
                .fillMaxWidth()
                .height(210.dp)
                .background(PloomSurface)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(s("日志", "Log") + " ${logs.size}", color = PloomMuted, fontSize = 10.sp, modifier = Modifier.weight(1f))
                Pill(s("复制", "Copy"), false) { clipboard.setText(AnnotatedString(logs.joinToString("\n"))) }
                Spacer(Modifier.width(6.dp))
                Pill(s("清空", "Clear"), false) { logs.clear() }
                Spacer(Modifier.width(6.dp))
                Pill(s("断开", "Disconnect"), false) { explorer.disconnect(); status = "未连接" }
            }
            Spacer(Modifier.height(6.dp))
            LazyColumn(Modifier.fillMaxSize()) {
                items(logs) { line ->
                    Text(
                        line,
                        color = when {
                            line.contains("  RX ") -> PloomGreen
                            line.contains("  TX ") -> PloomGold
                            line.contains("失败") || line.contains("断开") -> PloomRed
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
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = PloomGold,
    unfocusedBorderColor = PloomMuted.copy(alpha = 0.4f),
    focusedTextColor = PloomText,
    unfocusedTextColor = PloomText,
    focusedLabelColor = PloomGold,
    unfocusedLabelColor = PloomMuted
)
