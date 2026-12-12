package com.va1kyrie.myploomlite.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.va1kyrie.myploomlite.core.Lang
import com.va1kyrie.myploomlite.core.s
import com.va1kyrie.myploomlite.ui.theme.PloomBg
import com.va1kyrie.myploomlite.ui.theme.PloomGold
import com.va1kyrie.myploomlite.ui.theme.PloomMuted
import com.va1kyrie.myploomlite.ui.theme.PloomSurface
import com.va1kyrie.myploomlite.ui.theme.PloomText

@Composable
fun IntroScreen(
    onEnter: () -> Unit,
    onOpenEula: () -> Unit = {},
    onLanguageChanged: () -> Unit = {}
) {
    val s = AppCore.state
    val ctx = LocalContext.current
    var ageChecked by remember { mutableStateOf(false) }
    var eulaChecked by remember { mutableStateOf(false) }
    val canContinue = ageChecked && eulaChecked

    Column(
        Modifier
            .fillMaxSize()
            .background(PloomBg)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(
                Modifier
                    .background(PloomGold.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    "MY PLOOM LITE",
                    color = PloomGold,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
            }
            Spacer(Modifier.weight(1f))
            // 语言切换
            LanguageToggle(onChanged = onLanguageChanged)
            Spacer(Modifier.width(8.dp))
            Text(
                s("退出", "Exit"),
                color = PloomMuted,
                fontSize = 12.sp,
                modifier = Modifier
                    .background(PloomSurface, RoundedCornerShape(8.dp))
                    .clickable { (ctx as? android.app.Activity)?.finish() }
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            )
        }

        Spacer(Modifier.height(26.dp))
        Text(
            s("把你的 Ploom AURA 连接上你的手机", "Connect your Ploom AURA to your phone"),
            style = MaterialTheme.typography.titleLarge,
            color = PloomText,
            fontSize = 25.sp,
            lineHeight = 33.sp
        )
        Spacer(Modifier.height(10.dp))
        Text(
            s(
                "本地蓝牙直连，不登录、不联网、不上传。",
                "Direct local Bluetooth. No login, no network, no upload."
            ),
            color = PloomMuted, fontSize = 13.sp, lineHeight = 20.sp
        )

        Spacer(Modifier.height(22.dp))

        Column(
            Modifier
                .fillMaxWidth()
                .background(PloomSurface, RoundedCornerShape(18.dp))
                .padding(18.dp)
        ) {
            Text(
                s("可以稳定使用的功能", "What works reliably"),
                color = PloomGold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(10.dp))
            listOf(
                s("实时电量、预计可抽支数、充电状态", "Live battery, estimated puffs left, charging state"),
                s("开盖 / 合盖 / 充电三态设备外观", "Device view for open / closed / charging"),
                s("三档加热模式写入（柔和 / 浓烈 / 省电）", "Write three heat profiles (Delicate / Intense / Battery Saver)"),
                s("加热曲线与加热记录时间线", "Heat curve and heat session timeline"),
                s("设备锁、找烟杆、链路信号强度", "Device lock, find-my-device, link RSSI"),
                s("吸烟 / 充电日志计数、固件版本", "Smoke / charge log counters, firmware version")
            ).forEach { line ->
                Row(Modifier.padding(vertical = 3.dp)) {
                    Text("·", color = PloomGold, fontSize = 13.sp)
                    Spacer(Modifier.padding(horizontal = 3.dp))
                    Text(line, color = PloomText.copy(alpha = 0.88f), fontSize = 12.5.sp, lineHeight = 19.sp)
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        Column(
            Modifier
                .fillMaxWidth()
                .background(PloomSurface, RoundedCornerShape(18.dp))
                .padding(18.dp)
        ) {
            Text(
                s("健康提示", "Health notice"),
                color = PloomGold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(10.dp))
            Text(
                s(
                    "• 加热烟草制品仍含有尼古丁与其他有害物质，具有成瘾性。\n" +
                        "• 未满 20 岁禁止吸烟，也禁止购买与使用。\n" +
                        "• 孕期、心血管疾病人群请勿使用。\n" +
                        "• 请勿在禁烟场所或他人附近使用，注意二手烟雾。",
                    "• Heated tobacco products still contain nicotine and other harmful substances, and are addictive.\n" +
                        "• Smoking is prohibited under 20, including purchase and use.\n" +
                        "• Do not use during pregnancy or with cardiovascular disease.\n" +
                        "• Do not use in smoke-free places or near others; mind second-hand smoke."
                ),
                color = PloomText.copy(alpha = 0.86f), fontSize = 13.sp, lineHeight = 22.sp
            )
        }

        Spacer(Modifier.height(20.dp))

        CheckRow(
            checked = ageChecked,
            onChecked = { ageChecked = it },
            text = s("我已满 20 岁，且是吸烟者", "I am at least 20 and a smoker")
        )
        CheckRow(
            checked = eulaChecked,
            onChecked = { eulaChecked = it },
            text = s("我已阅读并同意", "I have read and agree to the"),
            link = s("《用户协议与免责声明》", "Terms & Disclaimer"),
            onLink = onOpenEula
        )

        Spacer(Modifier.height(6.dp))
        PrimaryButton(s("同意并继续", "Agree and continue"), enabled = canContinue) {
            s.ageConfirmed = true
            s.eulaAccepted = true
            AppCore.persist()
            onEnter()
        }
        Spacer(Modifier.height(12.dp))
        Text(
            s(
                "本 App 为个人自用的精简复刻版，与 JT / Ploom 官方无关。",
                "A personal, trimmed-down client. Not affiliated with JT / Ploom."
            ),
            color = PloomMuted.copy(alpha = 0.7f), fontSize = 11.sp
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun LanguageToggle(onChanged: () -> Unit) {
    val en = Lang.en
    Row(
        Modifier
            .background(PloomSurface, RoundedCornerShape(8.dp))
            .clickable {
                Lang.set(!en)
                AppCore.persist()
                onChanged()
            }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            if (en) "EN" else "中",
            color = PloomGold,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            " / ",
            color = PloomMuted,
            fontSize = 10.sp
        )
        Text(
            if (en) "中" else "EN",
            color = PloomMuted,
            fontSize = 10.sp
        )
    }
}

@Composable
private fun CheckRow(
    checked: Boolean,
    onChecked: (Boolean) -> Unit,
    text: String,
    link: String? = null,
    onLink: () -> Unit = {}
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(
            checked = checked,
            onCheckedChange = onChecked,
            colors = CheckboxDefaults.colors(
                checkedColor = PloomGold,
                uncheckedColor = PloomMuted
            )
        )
        if (link == null) {
            Text(text, color = PloomText, fontSize = 13.sp)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text, color = PloomText, fontSize = 13.sp)
                Text(
                    link,
                    color = PloomGold,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clickable { onLink() }
                        .padding(vertical = 4.dp, horizontal = 2.dp)
                )
            }
        }
    }
}
