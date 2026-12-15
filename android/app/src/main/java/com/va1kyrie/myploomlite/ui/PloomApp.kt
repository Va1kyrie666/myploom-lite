package com.va1kyrie.myploomlite.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.va1kyrie.myploomlite.core.AppCore
import com.va1kyrie.myploomlite.core.s
import com.va1kyrie.myploomlite.ui.theme.PloomBg
import com.va1kyrie.myploomlite.ui.theme.PloomGold
import com.va1kyrie.myploomlite.ui.theme.PloomMuted
import com.va1kyrie.myploomlite.ui.theme.PloomOutline
import com.va1kyrie.myploomlite.ui.theme.PloomSurface
import com.va1kyrie.myploomlite.ui.theme.PloomText
import com.va1kyrie.myploomlite.widget.PloomWidget

private enum class Tab(val zh: String, val en: String, val icon: UiGlyph) {
    DEVICE("设备", "Device", UiGlyph.DEVICE),
    HEAT("加热", "Heat", UiGlyph.HEAT),
    USAGE("统计", "Usage", UiGlyph.CHART),
    SETTINGS("设置", "Settings", UiGlyph.SETTINGS)
}

private enum class Route { INFO, LAB, MODE, FIRMWARE, EULA }

@Composable
fun PloomApp() {
    val s = AppCore.state
    var tab by rememberSaveable { mutableStateOf(Tab.DEVICE) }
    var route by rememberSaveable { mutableStateOf<Route?>(null) }
    var showTutorial by rememberSaveable { mutableStateOf(!s.tutorialSeen) }

    fun finishTutorial() {
        s.tutorialSeen = true
        AppCore.persist()
        showTutorial = false
    }

    fun backFromTutorial() {
        if (s.tutorialSeen) {
            showTutorial = false
        } else {
            s.serialVerified = false
            AppCore.persist()
        }
    }

    BackHandler(enabled = route == Route.EULA || showTutorial && s.serialVerified) {
        if (route == Route.EULA) route = null else backFromTutorial()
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
                onBack = ::backFromTutorial
            )

            !s.paired -> PairingFlow(
                onFinished = { tab = Tab.DEVICE },
                onShowTutorial = { showTutorial = true }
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
                            Route.FIRMWARE -> FirmwareScreen(onBack = { route = null })
                            Route.EULA -> EulaScreen(onBack = { route = null })
                            null -> when (tab) {
                                Tab.DEVICE -> DashboardScreen(
                                    onOpenDeviceInfo = { route = Route.INFO },
                                    onOpenFirmware = { route = Route.FIRMWARE },
                                    onOpenModeTest = { route = Route.MODE }
                                )

                                Tab.HEAT -> HeatScreen()

                                Tab.USAGE -> WeeklyUsageScreen()

                                Tab.SETTINGS -> SettingsScreen(
                                    onOpenInfo = { route = Route.INFO },
                                    onOpenLab = { route = Route.LAB },
                                    onOpenModeTest = { route = Route.MODE },
                                    onOpenFirmware = { route = Route.FIRMWARE },
                                    onOpenEula = { route = Route.EULA },
                                    onReplayTutorial = { showTutorial = true },
                                    onUnpair = {
                                        runCatching { AppCore.transport.disconnect() }
                                        s.resetDevice()
                                        AppCore.persist()
                                        PloomWidget.refreshAll(AppCore.ctx)
                                        tab = Tab.DEVICE
                                    }
                                )
                            }
                        }
                    }
                    if (route == null) {
                        BottomBar(tab) { tab = it }
                    } else {
                        Spacer(Modifier.navigationBarsPadding())
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomBar(current: Tab, onSelect: (Tab) -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, top = 5.dp, end = 16.dp, bottom = 9.dp)
            .clip(shape)
            .background(PloomSurface)
            .border(1.dp, PloomOutline, shape)
            .selectableGroup()
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Tab.entries.forEach { tab ->
            val selected = current == tab
            val tint = if (selected) PloomGold else PloomMuted
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(tab) })
                    .padding(vertical = 5.dp)
            ) {
                Box(
                    Modifier
                        .width(52.dp)
                        .height(29.dp)
                        .background(
                            PloomGold.copy(alpha = if (selected) 0.16f else 0f),
                            RoundedCornerShape(16.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    AppIcon(tab.icon, tint = tint, size = 21.dp)
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    s(tab.zh, tab.en),
                    color = if (selected) PloomText else PloomMuted,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}
