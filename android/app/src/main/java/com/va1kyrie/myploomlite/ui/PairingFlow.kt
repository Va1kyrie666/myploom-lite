package com.va1kyrie.myploomlite.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.va1kyrie.myploomlite.ble.FoundDevice
import com.va1kyrie.myploomlite.core.AppCore
import com.va1kyrie.myploomlite.core.s
import com.va1kyrie.myploomlite.ui.theme.PloomGold
import com.va1kyrie.myploomlite.ui.theme.PloomMuted
import com.va1kyrie.myploomlite.ui.theme.PloomSurface
import com.va1kyrie.myploomlite.ui.theme.PloomText
import com.va1kyrie.myploomlite.widget.PloomWidget
import kotlinx.coroutines.delay

private const val SCAN_TIMEOUT_MS = 15_000L

private enum class PairStep { WELCOME, MODEL, PERMISSION, NAME, GUIDE, SCAN, CONNECTING, DONE }

private fun prevOf(step: PairStep): PairStep = when (step) {
    PairStep.MODEL -> PairStep.WELCOME
    PairStep.PERMISSION -> PairStep.MODEL
    PairStep.NAME -> PairStep.MODEL
    PairStep.GUIDE -> PairStep.NAME
    PairStep.SCAN -> PairStep.GUIDE
    PairStep.CONNECTING -> PairStep.SCAN
    else -> PairStep.WELCOME
}

@Composable
fun PairingFlow(
    onFinished: () -> Unit,
    onShowTutorial: () -> Unit = {}
) {
    val s = AppCore.state
    var step by remember { mutableStateOf(PairStep.WELCOME) }
    var name by remember { mutableStateOf("我的 Ploom") }
    val found = remember { mutableStateListOf<FoundDevice>() }
    var scanning by remember { mutableStateOf(false) }
    var scanAttempt by remember { mutableStateOf(0) }
    var scanError by remember { mutableStateOf<String?>(null) }
    var connectError by remember { mutableStateOf<String?>(null) }
    var permissionDenied by remember { mutableStateOf(false) }
    var showPairingHelp by remember { mutableStateOf(false) }
    var showAllDevices by remember { mutableStateOf(false) }
    val scroll = rememberScrollState()
    val ctx = LocalContext.current
    val permissions = if (Build.VERSION.SDK_INT >= 31) {
        listOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
    } else {
        listOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }
    val permissionName = if (Build.VERSION.SDK_INT >= 31) s("附近设备", "Nearby devices")
        else s("位置信息", "Location")

    fun missingPermissions() = permissions.filter {
        ContextCompat.checkSelfPermission(ctx, it) != PackageManager.PERMISSION_GRANTED
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        permissionDenied = missingPermissions().isNotEmpty()
        if (!permissionDenied) step = PairStep.NAME
    }

    fun discardUnfinishedPairing() {
        if (!s.paired && (s.connecting || s.connected || s.demoMode || s.deviceAddress.isNotEmpty())) {
            if (s.connecting || s.connected) {
                AppCore.transport.disconnect()
            }
            s.resetDevice()
            AppCore.persist()
        }
    }

    DisposableEffect(Unit) {
        onDispose(::discardUnfinishedPairing)
    }

    fun goBack() {
        when (step) {
            PairStep.WELCOME -> Unit
            PairStep.DONE -> {
                // Back from a launcher activity may move it to the background rather than dispose it.
                discardUnfinishedPairing()
                step = PairStep.WELCOME
            }
            PairStep.CONNECTING -> {
                AppCore.transport.disconnect()
                step = PairStep.SCAN
            }
            else -> step = prevOf(step)
        }
    }

    fun showDemo() {
        scanning = false
        AppCore.transport.stopScan()
        s.demoMode = true
        s.connected = false
        s.deviceName = name.ifBlank { s("Ploom AURA（演示）", "Ploom AURA (demo)") }
        s.model = "Ploom AURA"
        s.deviceAddress = ""
        s.fwVersion = "M1.0008_G4"
        s.log("已添加演示设备（无真实蓝牙通道）")
        step = PairStep.DONE
    }

    LaunchedEffect(step, scanAttempt) {
        if (step != PairStep.SCAN) return@LaunchedEffect
        found.clear()
        scanError = null
        if (missingPermissions().isNotEmpty()) {
            scanError = s("请在系统设置里允许「$permissionName」。", "Allow $permissionName in system settings.")
            return@LaunchedEffect
        }
        scanning = true
        try {
            AppCore.transport.startScan(
                onFound = { d ->
                    if (scanning && found.none { it.address == d.address }) found.add(d)
                },
                onError = { msg ->
                    scanError = msg
                    scanning = false
                }
            )
            delay(SCAN_TIMEOUT_MS)
        } finally {
            scanning = false
            AppCore.transport.stopScan()
        }
    }

    LaunchedEffect(step) { scroll.scrollTo(0) }
    LaunchedEffect(step, s.connectionError) {
        val reason = s.connectionError
        if (step == PairStep.DONE && !s.demoMode && !s.connected && reason != null) {
            connectError = reason
            s.resetDevice()
            AppCore.persist()
            scanAttempt++
            step = PairStep.SCAN
        }
    }
    BackHandler(enabled = step != PairStep.WELCOME, onBack = ::goBack)

    val devices = if (showAllDevices) found else found.filter {
        it.name.contains("aura", ignoreCase = true) || it.model.contains("aura", ignoreCase = true)
    }
    val phase = when (step) {
        PairStep.WELCOME -> null
        PairStep.MODEL -> 1
        PairStep.PERMISSION, PairStep.NAME -> 2
        PairStep.GUIDE -> 3
        PairStep.SCAN, PairStep.CONNECTING -> 4
        PairStep.DONE -> 5
    }
    val backAction: (() -> Unit)? = if (step == PairStep.WELCOME || step == PairStep.DONE) null else ::goBack

    fun connect(device: FoundDevice) {
        scanning = false
        AppCore.transport.stopScan()
        connectError = null
        step = PairStep.CONNECTING
        AppCore.transport.connect(device.address) { ok, msg ->
            if (ok) {
                s.deviceName = name
                s.model = "Ploom AURA"
                s.deviceAddress = device.address
                s.demoMode = false
                s.log("配对成功：${device.name}")
                step = PairStep.DONE
            } else {
                connectError = msg
                scanAttempt++
                step = PairStep.SCAN
            }
        }
    }

    SetupScaffold(
        header = s("连接 AURA", "Connect AURA"),
        onBack = backAction,
        scrollState = scroll,
        footer = {
            when (step) {
                PairStep.WELCOME -> {
                    PrimaryButton(s("开始配对", "Start pairing")) { step = PairStep.MODEL }
                    CenteredPairingAction(s("查看连接教程", "View pairing guide"), UiGlyph.BOOK, onShowTutorial)
                }
                PairStep.MODEL -> PrimaryButton(s("下一步", "Next")) {
                    step = if (missingPermissions().isEmpty()) PairStep.NAME else PairStep.PERMISSION
                }
                PairStep.PERMISSION -> {
                    PrimaryButton(s("去授权", "Grant permission")) {
                        val missing = missingPermissions()
                        if (missing.isEmpty()) step = PairStep.NAME
                        else permLauncher.launch(missing.toTypedArray())
                    }
                    CenteredPairingAction(s("查看演示设备", "Preview demo device"), UiGlyph.PLAY, ::showDemo)
                }
                PairStep.NAME -> PrimaryButton(s("下一步", "Next"), enabled = name.isNotBlank()) {
                    step = PairStep.GUIDE
                }
                PairStep.GUIDE -> PrimaryButton(s("蓝灯已慢闪，开始搜索", "Blue light is blinking — scan")) {
                    step = PairStep.SCAN
                }
                PairStep.SCAN -> {
                    if (scanning) {
                        GhostButton(s("取消搜索", "Cancel scan"), onClick = ::goBack)
                    } else {
                        if (missingPermissions().isNotEmpty()) {
                            PrimaryButton(s("返回授权", "Grant permission")) { step = PairStep.PERMISSION }
                        } else {
                            PrimaryButton(s("重新搜索", "Scan again")) { scanAttempt++ }
                        }
                        CenteredPairingAction(
                            s("返回配对步骤", "Back to pairing steps"), UiGlyph.CHEVRON_LEFT, ::goBack
                        )
                    }
                }
                PairStep.CONNECTING -> GhostButton(s("取消连接", "Cancel connection"), onClick = ::goBack)
                PairStep.DONE -> PrimaryButton(s("进入设备页", "Enter the device page")) {
                    s.paired = true
                    AppCore.persist()
                    PloomWidget.refreshAll(ctx)
                    AppCore.transport.stopScan()
                    onFinished()
                }
            }
        }
    ) {
        phase?.let { SetupProgress(it, 5) }

        when (step) {
            PairStep.WELCOME -> {
                SetupHeading(
                    s("配对你的 Ploom", "Pair your Ploom"),
                    s("连接后可以在这里查看电量、设备状态与加热模式。",
                        "Connect to see the battery, device status and heat profile.")
                )
                SetupProductPanel(s("低功耗蓝牙连接", "Bluetooth Low Energy"))
                SetupPanel {
                    SetupInfoRow(UiGlyph.BATTERY, s("准备设备", "Prepare AURA"),
                        s("确保电量充足，把设备放在手机旁边。", "Charge AURA and keep it near your phone."))
                    SetupInfoRow(UiGlyph.BLUETOOTH, s("打开手机蓝牙", "Turn on Bluetooth"),
                        s("如果 AURA 已连接其他手机或应用，先断开连接。", "Disconnect AURA from any other phone or app."))
                }
            }
            PairStep.MODEL -> {
                SetupHeading(s("确认设备机型", "Confirm your model"),
                    s("请确认你手上的设备是下图所示机型。", "Check that your device matches the model shown below."))
                SetupProductPanel(s("当前支持机型", "Supported model"))
            }
            PairStep.PERMISSION -> {
                SetupHeading(s("允许搜索设备", "Allow device scanning"))
                SetupPanel {
                    SetupInfoRow(
                        UiGlyph.BLUETOOTH,
                        permissionName,
                        s("此 Android 版本使用「$permissionName」权限来搜索附近的 AURA。授权后再让设备进入配对模式。",
                            "This Android version uses $permissionName permission to find nearby AURA devices. Grant it before putting AURA in pairing mode.")
                    )
                }
                if (permissionDenied) {
                    SetupPanel {
                        SetupInfoRow(
                            UiGlyph.ALERT,
                            s("权限尚未开启", "Permission is off"),
                            s("若系统没有弹出授权提示，请在应用的系统设置中允许「$permissionName」。",
                                "If the system prompt doesn’t appear, allow $permissionName in the app’s system settings."),
                            warning = true
                        )
                    }
                }
            }
            PairStep.NAME -> {
                SetupHeading(
                    s("为设备命名", "Name your device"),
                    s("可填写最多 40 个字符，之后可在设备信息中修改。",
                        "Use up to 40 characters. You can edit it in Device info.")
                )
                SetupPanel {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 40) name = it },
                        label = { Text(s("设备名称", "Device name")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PloomGold,
                            unfocusedBorderColor = PloomMuted.copy(alpha = 0.52f),
                            focusedTextColor = PloomText,
                            unfocusedTextColor = PloomText,
                            focusedLabelColor = PloomGold,
                            unfocusedLabelColor = PloomMuted
                        )
                    )
                }
            }
            PairStep.GUIDE -> {
                SetupHeading(
                    s("让 AURA 进入配对模式", "Put AURA in pairing mode"),
                    s("先在官方 My Ploom 里断开设备并退出。若 AURA 还连着旧手机，先关掉旧手机的蓝牙。",
                        "Disconnect AURA in the official My Ploom app and close it. Turn off Bluetooth on any previously connected phone.")
                )
                PairingGuideAnimation()
                SetupInstructionList(auraPairingInstructions())
                if (showPairingHelp) {
                    SetupPanel {
                        SetupInfoRow(UiGlyph.INFO, s("蓝灯没有闪烁", "Blue light isn’t blinking"), auraPairingHelp())
                    }
                } else {
                    SetupTextAction(s("蓝灯不闪怎么办？", "No blue blink?"), glyph = UiGlyph.INFO,
                        onClick = { showPairingHelp = true })
                }
            }
            PairStep.SCAN -> {
                SetupHeading(if (devices.isEmpty()) s("搜索附近设备", "Find nearby devices")
                    else s("选择你的 AURA", "Select your AURA"))
                connectError?.let { error ->
                    SetupPanel {
                        SetupInfoRow(UiGlyph.ALERT,
                            s("设备连接失败", "Couldn’t connect"), error, warning = true)
                    }
                }
                scanError?.let { error ->
                    SetupPanel {
                        SetupInfoRow(UiGlyph.ALERT, s("蓝牙搜索失败", "Bluetooth scan failed"),
                            error, warning = true)
                    }
                }
                if (scanning) {
                    PairingActivity(
                        s("正在搜索", "Scanning"),
                        s("找到的设备会出现在下方。", "Devices will appear below as they’re found.")
                    )
                } else if (devices.isEmpty() && scanError == null) {
                    SetupPanel {
                        SetupInfoRow(
                            UiGlyph.BLUETOOTH,
                            s("未找到 AURA", "No AURA found"),
                            s("确认蓝灯还在慢闪，把设备靠近手机，并断开之前的手机或应用，再搜索一次。",
                                "If the blue light is still blinking, move AURA closer, disconnect any previous app or phone and scan again.")
                        )
                    }
                }
                devices.forEach { device -> PairingResultRow(device) { connect(device) } }
                if (found.size > devices.size && !showAllDevices) {
                    SetupTextAction(s("显示其他 Ploom 设备", "Show other Ploom devices"),
                        onClick = { showAllDevices = true })
                }
                if (devices.isEmpty()) {
                    SetupTextAction(s("查看演示设备", "Preview demo device"), glyph = UiGlyph.PLAY, onClick = ::showDemo)
                }
            }
            PairStep.CONNECTING -> {
                SetupHeading(s("连接 AURA", "Connecting to AURA"))
                PairingActivity(s("建立蓝牙连接", "Opening Bluetooth link"),
                    s("请保持手机和设备靠近。", "Keep AURA close to your phone."))
            }
            PairStep.DONE -> {
                SetupHeading(
                    if (s.demoMode) s("演示设备已就绪", "Demo device ready") else s("设备已添加", "Device added"),
                    s.deviceName
                )
                SetupPanel {
                    SetupInfoRow(
                        if (s.demoMode) UiGlyph.PLAY else UiGlyph.CHECK,
                        if (s.demoMode) s("演示模式", "Demo mode") else s("蓝牙已连接", "Bluetooth connected"),
                        if (s.demoMode) s("可预览界面，设备读取和模式切换需要连接真机。",
                            "Preview the interface here. Device readings and profile changes require a real connection.")
                        else s("进入设备页查看电量和模式。", "Open the device page to see its battery and profile.")
                    )
                }
                SetupPanel {
                    PairingResultLine(s("机型", "Model"), s.model)
                    PairingResultLine(s("序列号", "Serial"),
                        if (s.demoMode) "—" else s.serial.ifBlank { "—" })
                    PairingResultLine(s("固件版本", "Firmware"),
                        if (s.demoMode) "—" else s.fwVersion)
                    PairingResultLine(s("电量", "Battery"),
                        s.batteryPercent?.takeIf { !s.demoMode }?.let { "$it%" } ?: "—")
                }
            }
        }
    }
}

@Composable
private fun CenteredPairingAction(label: String, glyph: UiGlyph, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        SetupTextAction(label, glyph = glyph, onClick = onClick)
    }
}

@Composable
private fun PairingActivity(title: String, detail: String) {
    SetupPanel {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(Modifier.size(22.dp), color = PloomGold, strokeWidth = 2.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, color = PloomText, style = MaterialTheme.typography.titleSmall)
                Text(detail, color = PloomMuted, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun PairingResultRow(device: FoundDevice, onSelect: () -> Unit) {
    val shape = RoundedCornerShape(17.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(PloomSurface)
            .border(1.dp, PloomText.copy(alpha = 0.10f), shape)
            .clickable(role = Role.Button, onClick = onSelect)
            .heightIn(min = 64.dp).padding(horizontal = 13.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SetupIcon(UiGlyph.DEVICE)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(device.name, color = PloomText, style = MaterialTheme.typography.titleSmall)
            Text(device.address, color = PloomMuted, style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace)
        }
        Text("${device.rssi} dBm", color = PloomMuted, style = MaterialTheme.typography.labelMedium)
        AppIcon(UiGlyph.CHEVRON_RIGHT, tint = PloomGold, size = 16.dp)
    }
}

@Composable
private fun PairingResultLine(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(label, color = PloomMuted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, color = PloomText, style = MaterialTheme.typography.bodyMedium)
    }
}
