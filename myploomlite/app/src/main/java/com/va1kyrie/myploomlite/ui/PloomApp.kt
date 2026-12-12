package com.va1kyrie.myploomlite.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.va1kyrie.myploomlite.core.AppCore
import com.va1kyrie.myploomlite.core.s
import com.va1kyrie.myploomlite.ui.theme.PloomBg
import com.va1kyrie.myploomlite.ui.theme.PloomGold
import com.va1kyrie.myploomlite.ui.theme.PloomMuted
import com.va1kyrie.myploomlite.ui.theme.PloomText

enum class Tab(val zh: String, val en: String) {
    DEVICE("设备", "Device"),
    HEAT("加热", "Heat"),
    FIRMWARE("固件", "Firmware"),
    SETTINGS("设置", "Settings")
}

private enum class Route { INFO, LAB, MODE, EULA }

@Composable
fun PloomApp() {
    val s = AppCore.state
    var tab by remember { mutableStateOf(Tab.DEVICE) }
    var route by remember { mutableStateOf<Route?>(null) }
    var showTutorial by remember { mutableStateOf(!s.tutorialSeen) }

    fun finishTutorial() {
        s.tutorialSeen = true
        AppCore.persist()
        showTutorial = false
    }

    Box(Modifier.fillMaxSize().background(PloomBg)) {
        when {
            route == Route.EULA -> EulaScreen(onBack = { route = null })

            !s.ageConfirmed || !s.eulaAccepted -> IntroScreen(
                onEnter = { },
                onOpenEula = { route = Route.EULA },
                onLanguageChanged = { }
            )

            // 2.0.0：连蓝牙之前的设备校验门（只校验位数，本地留存）
            !s.serialVerified -> SerialGateScreen(
                onPassed = { input ->
                    s.gateSerial = input
                    s.gateVerifiedAt = System.currentTimeMillis()
                    s.serialVerified = true
                    s.log("设备校验通过：序列号 ${input.take(4)}…${input.takeLast(3)}")
                    AppCore.persist()
                },
                onBack = {
                    // 回到年龄确认
                    s.ageConfirmed = false
                    AppCore.persist()
                }
            )

            showTutorial -> AuraSetupScreen(
                onDone = { finishTutorial() },
                onSkip = { finishTutorial() },
                onBack = {
                    // 回到设备校验
                    s.serialVerified = false
                    AppCore.persist()
                }
            )

            !s.paired -> PairingFlow(
                onFinished = { tab = Tab.DEVICE },
                onShowTutorial = { showTutorial = true },
                onExit = { showTutorial = true }
            )

            else -> {
                BackHandler(enabled = route != null || tab != Tab.DEVICE) {
                    when {
                        route != null -> route = null
                        else -> tab = Tab.DEVICE
                    }
                }

                Column(Modifier.fillMaxSize().statusBarsPadding()) {
                    Box(Modifier.weight(1f)) {
                        when (route) {
                            Route.INFO -> DeviceInfoScreen(onBack = { route = null })
                            Route.LAB -> BleLabScreen(onBack = { route = null })
                            Route.MODE -> ModeTestScreen(onBack = { route = null })
                            Route.EULA -> EulaScreen(onBack = { route = null })
                            null -> when (tab) {
                                Tab.DEVICE -> DashboardScreen(
                                    onOpenDeviceInfo = { route = Route.INFO },
                                    onOpenFirmware = { tab = Tab.FIRMWARE },
                                    onOpenModeTest = { route = Route.MODE }
                                )

                                Tab.HEAT -> HeatScreen()

                                Tab.FIRMWARE -> FirmwareScreen(onBack = { tab = Tab.DEVICE })
                                Tab.SETTINGS -> SettingsScreen(
                                    onBack = { tab = Tab.DEVICE },
                                    onOpenInfo = { route = Route.INFO },
                                    onOpenLab = { route = Route.LAB },
                                    onOpenModeTest = { route = Route.MODE },
                                    onReplayTutorial = { showTutorial = true },
                                    onUnpair = {
                                        runCatching { AppCore.transport.disconnect() }
                                        s.resetDevice()
                                        AppCore.persist()
                                        tab = Tab.DEVICE
                                    }
                                )
                            }
                        }
                    }
                    BottomBar(tab) {
                        route = null
                        tab = it
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomBar(current: Tab, onSelect: (Tab) -> Unit) {
    Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(androidx.compose.ui.graphics.Color(0x12FFFFFF))
        )
        Row(
            Modifier
                .fillMaxWidth()
                .background(PloomBg)
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Tab.values().forEach { t ->
                val selected = current == t
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onSelect(t) }
                        .padding(vertical = 8.dp)
                ) {
                    Dot(if (selected) PloomGold else PloomMuted, 6.dp)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        s(t.zh, t.en),
                        color = if (selected) PloomText else PloomMuted,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }
    }
}
