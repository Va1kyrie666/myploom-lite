package com.va1kyrie.myploomlite.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.va1kyrie.myploomlite.ble.FoundDevice
import com.va1kyrie.myploomlite.core.AppCore
import com.va1kyrie.myploomlite.core.s
import com.va1kyrie.myploomlite.notify.PloomNotifier
import com.va1kyrie.myploomlite.ui.theme.PloomBg
import com.va1kyrie.myploomlite.ui.theme.PloomGold
import com.va1kyrie.myploomlite.ui.theme.PloomGoldSoft
import com.va1kyrie.myploomlite.ui.theme.PloomGreen
import com.va1kyrie.myploomlite.ui.theme.PloomMuted
import com.va1kyrie.myploomlite.ui.theme.PloomRed
import com.va1kyrie.myploomlite.ui.theme.PloomSurface
import com.va1kyrie.myploomlite.ui.theme.PloomText
import com.va1kyrie.myploomlite.widget.PloomWidget
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class PairStep { WELCOME, MODEL, GUIDE, PERMISSION, NAME, SCAN, CONNECTING, DONE }

private fun prevOf(step: PairStep): PairStep = when (step) {
    PairStep.MODEL -> PairStep.WELCOME
    PairStep.GUIDE -> PairStep.MODEL
    PairStep.PERMISSION -> PairStep.GUIDE
    PairStep.NAME -> PairStep.PERMISSION
    PairStep.SCAN -> PairStep.NAME
    PairStep.CONNECTING -> PairStep.SCAN
    else -> PairStep.WELCOME
}

@Composable
fun PairingFlow(
    onFinished: () -> Unit,
    onShowTutorial: () -> Unit = {},
    onExit: () -> Unit = {}
) {
    val s = AppCore.state
    var step by remember { mutableStateOf(PairStep.WELCOME) }
    var model by remember { mutableStateOf("Ploom AURA") }
    var name by remember { mutableStateOf("我的 Ploom") }
    var purchase by remember {
        mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()))
    }
    val found = remember { mutableStateListOf<FoundDevice>() }
    var scanning by remember { mutableStateOf(false) }
    var connecting by remember { mutableStateOf(false) }
    var connectMsg by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var scanFailed by remember { mutableStateOf(false) }
    var showAllDevices by remember { mutableStateOf(false) }
    val ctx = LocalContext.current

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        // 只要蓝牙相关没被拒就继续；模拟模式下也可跳过
        val denied = result.filterValues { !it }.keys
        if (denied.any { it.contains("BLUETOOTH") }) {
            error = s("没有蓝牙权限，无法扫描设备", "No Bluetooth permission — cannot scan")
        }
        step = PairStep.NAME
    }

    DisposableEffect(Unit) {
        onDispose { runCatching { AppCore.transport.stopScan() } }
    }

    BackHandler {
        when (step) {
            PairStep.WELCOME -> onExit()
            PairStep.DONE -> { /* 完成页不拦 */ }
            PairStep.CONNECTING -> {
                runCatching { AppCore.transport.disconnect() }
                AppCore.transport.stopScan()
                step = prevOf(step)
            }
            else -> step = prevOf(step)
        }
    }

    // 进入扫描页时自动开始扫描
    LaunchedEffect(step) {
        if (step == PairStep.SCAN) {
            found.clear()
            error = null
            scanFailed = false
            scanning = true
            AppCore.transport.startScan(
                onFound = { d ->
                    if (found.none { it.address == d.address }) found.add(d)
                },
                onError = { msg ->
                    error = msg
                    scanning = false
                    scanFailed = true
                }
            )
        }
    }

    Box(Modifier.fillMaxSize().background(PloomBg).systemBarsPadding()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp)) {

            // 统一返回：WELCOME 退出配对，其余回上一步（DONE 不需要）
            if (step != PairStep.DONE) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .clickable {
                                if (step == PairStep.WELCOME) {
                                    onExit()
                                } else {
                                    if (step == PairStep.CONNECTING) {
                                        runCatching { AppCore.transport.disconnect() }
                                        AppCore.transport.stopScan()
                                    }
                                    step = prevOf(step)
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text(
                            if (step == PairStep.WELCOME) "‹ " + s("返回教程", "Back to guide") else "‹ " + s("返回", "Back"),
                            color = PloomGold, fontSize = 13.sp
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
            }

            when (step) {
                PairStep.WELCOME -> {
                    Text(s("配对 Ploom", "Pair your Ploom"), style = MaterialTheme.typography.titleLarge, color = PloomText)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        s("把烟杆和这个 App 连起来，之后才能看电量、换加热模式、锁设备。",
                            "Link the device to this app to see battery, switch heat profiles and use the lock."),
                        color = PloomMuted, fontSize = 13.sp, lineHeight = 20.sp
                    )
                    Spacer(Modifier.height(22.dp))
                    SectionCard(s("准备清单", "Checklist")) {
                        KeyValueRow(s("烟杆", "Device"), s("已充电、可开机", "Charged and powered on"))
                        KeyValueRow(s("手机", "Phone"), s("蓝牙已开启", "Bluetooth on"))
                        KeyValueRow(s("位置", "Distance"), s("在手机 1 米内", "Within 1 m of the phone"))
                    }
                    Spacer(Modifier.height(24.dp))
                    PrimaryButton(s("开始配对", "Start pairing")) { step = PairStep.MODEL }
                    Spacer(Modifier.height(10.dp))
                    GhostButton(s("看 AURA 连接教程", "Watch the AURA guide")) { onShowTutorial() }
                }

                PairStep.MODEL -> {
                    Text(s("选择机型", "Choose your model"), style = MaterialTheme.typography.titleLarge, color = PloomText)
                    Spacer(Modifier.height(6.dp))
                    Text(s("不同机型的配对流程略有差别。", "Pairing steps differ slightly between models."), color = PloomMuted, fontSize = 12.sp)
                    Spacer(Modifier.height(18.dp))
                    listOf("Ploom AURA").forEach { m ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp)
                                .background(
                                    if (model == m) PloomGold.copy(alpha = 0.14f) else PloomSurface,
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable { model = m }
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Dot(if (model == m) PloomGold else PloomMuted, 10.dp)
                            Spacer(Modifier.size(12.dp))
                            Text(m, color = PloomText, fontSize = 14.sp)
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    PrimaryButton("下一步") { step = PairStep.GUIDE }
                }

                PairStep.GUIDE -> {
                    Text(s("让烟杆进入配对模式", "Put the device into pairing mode"), style = MaterialTheme.typography.titleLarge, color = PloomText)
                    Spacer(Modifier.height(18.dp))
                    SectionCard(s("操作顺序", "Steps")) {
                        Text(
                            s("1. 合上滑盖再打开，重复一次\n", "1. Close and reopen the slider once\n") +
                                s("2. 长按机身中央按钮 5 秒以上\n", "2. Hold the centre button for 5+ seconds\n") +
                                s("3. 指示灯闪蓝光 = 已进入配对模式", "3. A blue blink means pairing mode"),
                            color = PloomText.copy(alpha = 0.9f), fontSize = 13.sp, lineHeight = 24.sp
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    SectionCard(s("注意", "Note")) {
                        Text(
                            s("• 烟杆充电中无法进入配对模式\n", "• Cannot enter pairing mode while charging\n") +
                                s("• 已锁定或正在加热时也进不去\n", "• Nor while locked or heating\n") +
                                s("• 进入后 2 分钟内完成配对", "• Finish pairing within 2 minutes"),
                            color = PloomMuted, fontSize = 12.sp, lineHeight = 21.sp
                        )
                    }
                    Spacer(Modifier.height(22.dp))
                    PrimaryButton(s("已进入配对模式", "Entered pairing mode")) { step = PairStep.PERMISSION }
                    Spacer(Modifier.height(10.dp))
                    GhostButton(s("还没准备好，稍后再说", "Not ready yet")) { onFinished() }
                }

                PairStep.PERMISSION -> {
                    Text(s("授权", "Permissions"), style = MaterialTheme.typography.titleLarge, color = PloomText)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        s("Android 上扫描蓝牙设备需要附近设备权限；Android 11 及以下还需要定位权限。位置只用于蓝牙连接，不会上传。",
                        "Scanning needs the Nearby devices permission; Android 11 and below also need Location. Location is only used for BLE and never uploaded."),
                        color = PloomMuted, fontSize = 13.sp, lineHeight = 20.sp
                    )
                    Spacer(Modifier.height(20.dp))
                    SectionCard(s("将申请", "Permissions requested")) {
                        KeyValueRow(s("附近设备", "Nearby devices"), s("扫描 / 连接蓝牙", "Scan / connect BLE"))
                        KeyValueRow(s("通知", "Notifications"), s("电量与固件提醒", "Battery and firmware alerts"))
                    }
                    Spacer(Modifier.height(24.dp))
                    PrimaryButton(s("去授权", "Grant permissions")) {
                        val perms = mutableListOf<String>()
                        if (Build.VERSION.SDK_INT >= 31) {
                            perms += Manifest.permission.BLUETOOTH_SCAN
                            perms += Manifest.permission.BLUETOOTH_CONNECT
                        } else {
                            perms += Manifest.permission.ACCESS_FINE_LOCATION
                        }
                        if (Build.VERSION.SDK_INT >= 33) {
                            perms += Manifest.permission.POST_NOTIFICATIONS
                        }
                        val missing = perms.filter {
                            ContextCompat.checkSelfPermission(ctx, it) != PackageManager.PERMISSION_GRANTED
                        }
                        if (missing.isEmpty()) step = PairStep.NAME
                        else permLauncher.launch(missing.toTypedArray())
                    }
                }

                PairStep.NAME -> {
                    Text(s("给设备起个名字", "Name your device"), style = MaterialTheme.typography.titleLarge, color = PloomText)
                    Spacer(Modifier.height(8.dp))
                    Text(s("最多 40 个字符，之后可以在设备信息里修改。", "Up to 40 characters; you can change it later in Device info."), color = PloomMuted, fontSize = 12.sp)
                    Spacer(Modifier.height(18.dp))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 40) name = it },
                        label = { Text(s("设备名称", "Device name")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PloomGold,
                            unfocusedBorderColor = PloomMuted.copy(alpha = 0.4f),
                            focusedTextColor = PloomText,
                            unfocusedTextColor = PloomText,
                            focusedLabelColor = PloomGold,
                            unfocusedLabelColor = PloomMuted
                        )
                    )
                    Spacer(Modifier.height(24.dp))
                    PrimaryButton(s("下一步", "Next"), enabled = name.isNotBlank()) { step = PairStep.SCAN }
                }

                PairStep.SCAN -> {
                    val auraOnly = remember(found.size, showAllDevices) {
                        if (showAllDevices) found.toList()
                        else found.filter {
                            it.name.contains("aura", true) || it.model.contains("aura", true)
                        }
                    }
                    Text(s("正在搜索 Ploom AURA", "Scanning for Ploom AURA"), style = MaterialTheme.typography.titleLarge, color = PloomText)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (showAllDevices) s("已显示全部 Ploom 设备（用于排查）", "Showing all Ploom devices (troubleshooting)")
                        else s("只显示名称含 AURA 的设备", "Only devices with AURA in the name"),
                        color = PloomMuted, fontSize = 12.sp
                    )
                    Spacer(Modifier.height(18.dp))
                    if (auraOnly.isEmpty()) {
                        SectionCard {
                            if (scanFailed) {
                                Text(
                                    error ?: s("扫描失败", "Scan failed"),
                                    color = PloomRed, fontSize = 13.sp
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    s("常见原因：手机蓝牙没开、没给「附近设备」权限、或系统蓝牙服务异常。",
                                    "Common causes: Bluetooth off, Nearby devices permission denied, or a system BLE fault."),
                                    color = PloomMuted, fontSize = 11.sp, lineHeight = 17.sp
                                )
                                Spacer(Modifier.height(10.dp))
                                GhostButton(s("重试扫描", "Retry scan")) {
                                    scanning = true
                                    scanFailed = false
                                    error = null
                                    AppCore.transport.startScan(
                                        onFound = { d ->
                                            if (found.none { it.address == d.address }) found.add(d)
                                        },
                                        onError = { msg ->
                                            error = msg
                                            scanning = false
                                            scanFailed = true
                                        }
                                    )
                                }
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = PloomGold
                                    )
                                    Spacer(Modifier.size(12.dp))
                                    Text(s("搜索中…", "Scanning…"), color = PloomMuted, fontSize = 13.sp)
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    if (found.isNotEmpty())
                                        s("发现了 ${found.size} 台 Ploom 设备，但名称里没有 AURA。可以点下面按钮全部显示，确认是不是改名了。",
                                            "Found ${found.size} Ploom device(s) without AURA in the name. Show all below to check.")
                                    else
                                        s("没看到 AURA？确认：蓝灯慢闪（配对模式）、官方 My Ploom 已从后台划掉、手机蓝牙已开。",
                                        "No AURA? Check the slow blue blink, that the official app is closed, and that Bluetooth is on."),
                                    color = PloomMuted, fontSize = 11.sp, lineHeight = 17.sp
                                )
                                if (found.isNotEmpty() && !showAllDevices) {
                                    Spacer(Modifier.height(8.dp))
                                    GhostButton(s("显示全部 Ploom 设备", "Show all Ploom devices")) { showAllDevices = true }
                                }
                            }
                        }
                    }
                    // 演示设备：只在没搜到真设备时出现（模拟器 / 手上没带烟杆），不建立任何蓝牙通道
                    if (auraOnly.isEmpty()) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                            .background(PloomSurface, RoundedCornerShape(14.dp))
                            .clickable {
                                AppCore.transport.stopScan()
                                connecting = true
                                step = PairStep.CONNECTING
                                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                                    connecting = false
                                    s.demoMode = true
                                    s.connected = false
                                    s.deviceName = name.ifBlank { "PLOOM AURA（演示）" }
                                    s.model = "Ploom AURA"
                                    s.serial = "DEMO0000000000001"
                                    s.battery = 0
                                    s.sticksLeft = 0
                                    s.fwVersion = "M1.0008_G4"
                                    s.log("已添加演示设备（无真实蓝牙通道）")
                                    step = PairStep.DONE
                                }, 1200)
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Dot(PloomGoldSoft, 10.dp)
                        Spacer(Modifier.size(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(s("Ploom AURA（演示）", "Ploom AURA (demo)"), color = PloomText, fontSize = 14.sp)
                            Text(s("不连接真实设备 · 只用于查看界面", "No real device · UI preview only"), color = PloomMuted, fontSize = 11.sp)
                        }
                        Text("DEMO", color = PloomGold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                    }

                    auraOnly.forEach { d ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp)
                                .background(PloomSurface, RoundedCornerShape(14.dp))
                                .clickable {
                                    connecting = true
                                    step = PairStep.CONNECTING
                                    AppCore.transport.stopScan()
                                    AppCore.transport.connect(d.address) { ok, msg ->
                                        connecting = false
                                        connectMsg = msg
                                        if (ok) {
                                            // 先只填状态，等用户在完成页点「进入设备页」再落成已配对
                                            s.deviceName = name
                                            s.model = model.ifBlank { d.model }
                                            s.serial = d.address.replace(":", "")
                                            s.connected = true
                                            s.log("配对成功：${d.name} (${d.address})")
                                            AppCore.transport.readBattery { b ->
                                                s.battery = b
                                                s.sticksLeft = s.sticksEstimate(b)
                                                s.lastSeen = System.currentTimeMillis()
                                                s.lastSeenPlace = "配对位置"
                                                AppCore.persist()
                                                PloomWidget.refreshAll(ctx)
                                                PloomNotifier.maybeNotifyBattery(ctx, b, "ploom_state")
                                            }
                                            step = PairStep.DONE
                                        } else {
                                            error = msg
                                            step = PairStep.SCAN
                                        }
                                    }
                                }
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Dot(PloomGold, 10.dp)
                            Spacer(Modifier.size(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(d.name, color = PloomText, fontSize = 14.sp)
                                Text(d.address, color = PloomMuted, fontSize = 11.sp)
                            }
                            Text("${d.rssi} dBm", color = PloomMuted, fontSize = 11.sp)
                        }
                    }
                    error?.takeIf { !scanFailed }?.let {
                        Spacer(Modifier.height(4.dp))
                        Text(it, color = PloomRed, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(16.dp))
                    GhostButton(s("取消", "Cancel")) {
                        AppCore.transport.stopScan()
                        step = PairStep.NAME
                    }
                }

                PairStep.CONNECTING -> {
                    Text(s("正在连接", "Connecting"), style = MaterialTheme.typography.titleLarge, color = PloomText)
                    Spacer(Modifier.height(30.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = PloomGold
                        )
                        Spacer(Modifier.size(14.dp))
                        Text(s("建立蓝牙通道…", "Opening the Bluetooth link…"), color = PloomMuted, fontSize = 13.sp)
                    }
                }

                PairStep.DONE -> {
                    Text(
                        if (s.demoMode) s("演示设备", "Demo device") else s("设备已添加", "Device added"),
                        style = MaterialTheme.typography.titleLarge, color = PloomText
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(s.deviceName, color = PloomGold, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(18.dp))
                    SectionCard(s("配对结果", "Result")) {
                        KeyValueRow(s("机型", "Model"), s.model)
                        KeyValueRow(s("序列号", "Serial"), if (s.demoMode) s("演示设备（无序列号）", "Demo device (no serial)") else s.serial)
                        KeyValueRow(s("固件版本", "Firmware"), s.fwVersion)
                        KeyValueRow(s("电量", "Battery"), if (s.demoMode) "—" else "${s.battery}%", PloomGreen)
                    }
                    if (s.demoMode) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            s("演示模式：没有真实蓝牙通道，进入后电量、模式切换、读取等操作都不可用，只能用来看界面和交互。",
                            "Demo mode: there is no real Bluetooth link. Battery, profile writes and reads are unavailable — UI preview only."),
                            color = PloomMuted, fontSize = 11.sp, lineHeight = 17.sp
                        )
                    }
                    Spacer(Modifier.height(22.dp))
                    PrimaryButton(s("进入设备页", "Enter the device page")) {
                        s.paired = true
                        AppCore.persist()
                        PloomWidget.refreshAll(ctx)
                        AppCore.transport.stopScan()
                        onFinished()
                    }
                }
            }
        }
    }
}
