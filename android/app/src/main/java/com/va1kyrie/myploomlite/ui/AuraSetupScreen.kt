package com.va1kyrie.myploomlite.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import com.va1kyrie.myploomlite.core.AppCore
import com.va1kyrie.myploomlite.core.s
import com.va1kyrie.myploomlite.ui.theme.PloomMuted

private data class GuideStep(
    val title: String,
    val lead: String,
    val bullets: List<String>,
    val warn: String? = null,
    val showAnimation: Boolean = false
)

internal fun auraPairingInstructions(): List<String> = listOf(
    s("拔掉充电线，装好前盖。把滑盖打开再合上一次。",
        "Unplug the charging cable and fit the front panel. Open and close the slider once."),
    s("趁白色灯条还亮着，按住灯条正下方的实体按键约 5–10 秒。",
        "While the white LED strip is still lit, hold the physical button just below it for about 5–10 seconds."),
    s("等蓝灯慢闪，再马上搜索设备。", "When the blue light starts blinking slowly, scan for the device.")
)

internal fun auraPairingHelp(): String = s(
    "蓝灯没闪时，确认前盖已装好、充电线已拔掉、设备有电且未锁定或加热。再打开并合上滑盖一次，在白灯熄灭前按住灯条下方。",
    "If there is no blue blink, check that the front panel is fitted, the cable is unplugged, and the device is charged, unlocked, and idle. Open and close the slider once more, then hold the button below the strip before the white light goes out."
)

private fun auraSteps(): List<GuideStep> = listOf(
    GuideStep(
        title = s("配对前先准备好手机", "Prepare your phone first"),
        lead = s("进入配对模式之前，先开启蓝牙并完成授权和设备命名。",
            "Turn on Bluetooth, grant permissions, and name your device before making AURA discoverable."),
        bullets = listOf(
            s("Android 12 及以上允许「附近设备」，Android 11 及以下允许「位置信息」。",
                "Allow Nearby devices on Android 12 and later or Location on Android 11 and earlier."),
            s("在官方 My Ploom 里断开设备并退出。如果旧手机还连着 AURA，先关掉旧手机的蓝牙。",
                "Disconnect AURA in the official My Ploom app and close it. If a previous phone is still connected, turn off Bluetooth on that phone.")
        )
    ),
    GuideStep(
        title = s("让 AURA 蓝灯慢闪", "Wait for AURA’s slow blue blink"),
        lead = s(
            "正式配对时，做到这一步就可以马上搜索设备。",
            "When you reach this step in pairing, scan as soon as you see the blue blink."
        ),
        bullets = auraPairingInstructions(),
        warn = auraPairingHelp(),
        showAnimation = true
    ),
    GuideStep(
        title = s("搜索并连接", "Scan and connect"),
        lead = s("在搜索结果里点选你的 Ploom AURA。", "Select your Ploom AURA from the results."),
        bullets = listOf(
            s("蓝灯还在闪却搜不到时，把 AURA 靠近手机，确认之前连接的 App 或手机已断开，再搜索一次。",
                "If the blue light is still blinking and no device appears, move AURA closer, disconnect any previous app or phone, and scan again."),
            s("蓝灯已经熄灭时，回到配对步骤重新让它慢闪。",
                "If the blue light has stopped, put AURA back into pairing mode."),
            s("选中设备后连接失败时，页面会保留错误信息，方便重新搜索。",
                "If connecting fails after you select a device, the error stays visible while you scan again.")
        )
    )
)

@Composable
fun AuraSetupScreen(onDone: () -> Unit, onSkip: () -> Unit, onBack: () -> Unit = {}) {
    val steps = auraSteps()
    var index by rememberSaveable { mutableIntStateOf(0) }
    val step = steps[index]
    val last = index == steps.lastIndex
    val isReplay = AppCore.state.paired
    val scroll = rememberScrollState()
    val nextLabel = when {
        !last -> s("下一步", "Next")
        isReplay -> s("完成", "Done")
        else -> s("开始配对 AURA", "Start pairing")
    }
    LaunchedEffect(index) { scroll.scrollTo(0) }

    SetupScaffold(
        header = s("配对教程", "Pairing guide"),
        onBack = onBack,
        trailing = {
            SetupTextAction(if (isReplay) s("关闭教程", "Close guide") else s("跳过教程", "Skip guide"),
                onClick = onSkip)
        },
        scrollState = scroll,
        footer = {
            PrimaryButton(nextLabel) {
                if (last) onDone() else index++
            }
            if (index > 0) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    SetupTextAction(s("上一步", "Previous"), onClick = { index-- }, glyph = UiGlyph.CHEVRON_LEFT)
                }
            }
        }
    ) {
        SetupProgress(index + 1, steps.size)
        SetupHeading(
            step.title,
            if (isReplay && last) s(
                "下次添加设备时，在搜索结果中点选对应的 AURA。",
                "When you add a device, select its AURA in the search results."
            ) else step.lead
        )
        when {
            step.showAnimation -> PairingGuideAnimation()
            index == 0 -> SetupProductPanel(s("先完成准备，再点亮蓝灯。", "Get ready before the blue light starts blinking."))
        }
        SetupInstructionList(step.bullets)
        step.warn?.let { warn ->
            SetupPanel { SetupInfoRow(UiGlyph.INFO, s("蓝灯没有闪烁", "Blue light isn’t blinking"), warn) }
        }
    }
}

/** 教程入口里的小提示，给设置页复用 */
@Composable
fun TutorialHintRow(text: String) {
    Text(text, color = PloomMuted, fontSize = 11.sp, lineHeight = 16.sp)
}
