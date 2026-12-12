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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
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
import com.va1kyrie.myploomlite.core.s
import com.va1kyrie.myploomlite.ui.theme.PloomBg
import com.va1kyrie.myploomlite.ui.theme.PloomGold
import com.va1kyrie.myploomlite.ui.theme.PloomMuted
import com.va1kyrie.myploomlite.ui.theme.PloomRed
import com.va1kyrie.myploomlite.ui.theme.PloomSurface
import com.va1kyrie.myploomlite.ui.theme.PloomText

private data class GuideStep(
    val title: String,
    val lead: String,
    val bullets: List<String>,
    val warn: String? = null
)

private fun auraSteps(): List<GuideStep> = listOf(
    GuideStep(
        title = s("For Ploom AURA", "For Ploom AURA"),
        lead = s(
            "这个 App 只服务 Ploom AURA。开始之前，先确认三件事。",
            "This app only works with Ploom AURA. Confirm three things first."
        ),
        bullets = listOf(
            s("AURA 是满电或至少 50% —— 电量太低时它不接受配对",
                "AURA is fully charged or at least 50% — it refuses pairing on low battery"),
            s("手机蓝牙打开，系统版本 Android 8.0 以上",
                "Phone Bluetooth is on, Android 8.0 or newer"),
            s("本 App 只连一台设备，不涉及账号登录",
                "This app links one device only and has no account login")
        )
    ),
    GuideStep(
        title = s("第 1 步 · 让 AURA 进入配对模式", "Step 1 · Put AURA into pairing mode"),
        lead = s(
            "AURA 平时不广播蓝牙，只有进配对模式才找得到。",
            "AURA does not advertise Bluetooth normally; only pairing mode is discoverable."
        ),
        bullets = listOf(
            s("滑盖合上再打开，重复一次", "Close and reopen the slider once"),
            s("长按 LED 下方那一块按钮区，按满 5 秒", "Hold the button area under the LED for a full 5 seconds"),
            s("指示灯开始慢速闪蓝，就是配对模式了", "A slow blue blink means pairing mode"),
            s("配对模式只维持约 2 分钟，超时要重来", "Pairing mode lasts about 2 minutes; retry after that")
        ),
        warn = s("充电中、锁定中、正在加热时都进不了配对模式。",
            "Pairing mode is unavailable while charging, locked, or heating.")
    ),
    GuideStep(
        title = s("第 2 步 · 关掉官方 My Ploom", "Step 2 · Close the official My Ploom"),
        lead = s("同一个 AURA 只能同时连一台手机上的一个 App。",
            "One AURA can only be linked to one app on one phone at a time."),
        bullets = listOf(
            s("把官方 My Ploom 从后台任务里划掉（不是只按返回键）",
                "Swipe the official My Ploom out of recents (not just the back key)"),
            s("如果官方 App 显示「已连接」，先在它里面断开设备",
                "If it shows \"Connected\", disconnect the device inside it first"),
            s("否则本 App 会连上就掉线，或者干脆搜不到",
                "Otherwise this app connects then drops, or cannot find the device at all")
        )
    ),
    GuideStep(
        title = s("第 3 步 · 授权", "Step 3 · Permissions"),
        lead = s("扫描蓝牙设备必须给「附近设备」权限，否则系统直接拒绝扫描。",
            "Scanning requires the Nearby devices permission, otherwise the system blocks it."),
        bullets = listOf(
            s("Android 12 及以上：「附近的设备」", "Android 12+: Nearby devices"),
            s("Android 11 及以下：「位置信息」", "Android 11 and below: Location"),
            s("通知权限用于电量与固件提醒，可以拒绝", "Notification permission is for battery and firmware alerts; optional")
        )
    ),
    GuideStep(
        title = s("第 4 步 · 搜索并连接", "Step 4 · Scan and connect"),
        lead = s("列表里只会出现 Ploom AURA（名称含 AURA 的设备）。",
            "The list only shows devices whose name contains AURA."),
        bullets = listOf(
            s("点「开始搜索设备」，通常 1~3 秒就会出现", "Tap Start scanning — the device usually appears in 1–3 s"),
            s("点它 → 填一个设备名就能连", "Tap it → give it a name and it connects"),
            s("连上后仪表盘会显示「已连接」和电量", "After connecting, the device page shows link state and battery")
        ),
        warn = s("搜不到先确认：AURA 蓝灯还在闪、官方 App 已关、手机蓝牙已开。",
            "If it is not found: check the blue blink, that the official app is closed, and that Bluetooth is on.")
    ),
    GuideStep(
        title = s("第 5 步 · 连上之后", "Step 5 · After connecting"),
        lead = s("这个 App 能做什么、不能做什么，说清楚。",
            "What this app can and cannot do."),
        bullets = listOf(
            s("✅ 实时电量、可抽支数、设备状态、开合盖、加热步进",
                "✅ Live battery, puffs left, device state, lid state, heat step"),
            s("✅ 吸烟日志 / 充电日志计数、链路信号找烟杆",
                "✅ Smoke / charge log counters, RSSI-based find-my-device"),
            s("✅ 加热模式写入（柔和 / 浓烈 / 省电，38 帧事务）",
                "✅ Heat profile writes (Delicate / Intense / Battery Saver, 38-frame transaction)"),
            s("⚠️ 上锁、固件升级未实现，别拿它刷机",
                "⚠️ Lock and firmware update are not implemented — never use it to flash")
        )
    )
)

@Composable
fun AuraSetupScreen(onDone: () -> Unit, onSkip: () -> Unit, onBack: () -> Unit = {}) {
    val steps = auraSteps()
    var index by remember { mutableStateOf(0) }
    val step = steps[index.coerceIn(0, steps.lastIndex)]
    val last = index >= steps.lastIndex

    Column(
        Modifier
            .fillMaxSize()
            .background(PloomBg)
            .systemBarsPadding()
            .padding(horizontal = 24.dp)
    ) {
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "‹ " + s("返回", "Back"),
                color = PloomGold,
                fontSize = 13.sp,
                modifier = Modifier
                    .clickable { onBack() }
                    .padding(end = 12.dp, top = 4.dp, bottom = 4.dp)
            )
            Text(
                "MY PLOOM LITE",
                color = PloomGold,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )
            Spacer(Modifier.weight(1f))
            Text(
                s("跳过教程", "Skip"),
                color = PloomMuted,
                fontSize = 12.sp,
                modifier = Modifier
                    .background(PloomSurface, RoundedCornerShape(8.dp))
                    .clickable { onSkip() }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }

        Spacer(Modifier.height(20.dp))

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                step.title,
                style = MaterialTheme.typography.titleLarge,
                color = PloomText,
                fontSize = 24.sp,
                lineHeight = 32.sp
            )
            Spacer(Modifier.height(8.dp))
            Text(step.lead, color = PloomMuted, fontSize = 13.sp, lineHeight = 20.sp)
            Spacer(Modifier.height(18.dp))

            Column(
                Modifier
                    .fillMaxWidth()
                    .background(PloomSurface, RoundedCornerShape(18.dp))
                    .padding(18.dp)
            ) {
                step.bullets.forEach { line ->
                    Row(Modifier.padding(vertical = 5.dp)) {
                        Text("•", color = PloomGold, fontSize = 13.sp)
                        Spacer(Modifier.padding(horizontal = 4.dp))
                        Text(line, color = PloomText.copy(alpha = 0.9f), fontSize = 13.sp, lineHeight = 21.sp)
                    }
                }
            }

            step.warn?.let { warn ->
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(PloomRed.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                        .padding(14.dp)
                ) {
                    Text(warn, color = PloomRed, fontSize = 12.sp, lineHeight = 19.sp)
                }
            }

            Spacer(Modifier.height(20.dp))
        }

        // 进度点
        Row(
            Modifier.fillMaxWidth().padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            steps.indices.forEach { i ->
                Box(
                    Modifier
                        .padding(horizontal = 4.dp)
                        .height(6.dp)
                        .width(if (i == index) 20.dp else 6.dp)
                        .background(
                            if (i == index) PloomGold else PloomMuted.copy(alpha = 0.3f),
                            RoundedCornerShape(50)
                        )
                )
            }
        }

        Row(Modifier.fillMaxWidth().padding(bottom = 18.dp)) {
            if (index > 0) {
                Box(Modifier.weight(1f)) {
                    GhostButton(s("上一步", "Back")) { index-- }
                }
                Spacer(Modifier.width(8.dp))
            }
            Box(Modifier.weight(if (index > 0) 1.4f else 1f)) {
                PrimaryButton(
                    if (last) s("开始配对 AURA", "Start pairing") else s("下一步", "Next"),
                    onClick = {
                        if (last) onDone() else index++
                    }
                )
            }
        }
    }
}

/** 教程入口里的小提示，给设置页复用 */
@Composable
fun TutorialHintRow(text: String) {
    Text(text, color = PloomMuted, fontSize = 11.sp, lineHeight = 16.sp)
}
