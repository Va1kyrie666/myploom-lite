package com.va1kyrie.myploomlite.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.va1kyrie.myploomlite.core.s
import com.va1kyrie.myploomlite.ui.theme.PloomBg
import com.va1kyrie.myploomlite.ui.theme.PloomGold
import com.va1kyrie.myploomlite.ui.theme.PloomMuted
import com.va1kyrie.myploomlite.ui.theme.PloomSurface
import com.va1kyrie.myploomlite.ui.theme.PloomText

/** 用户协议与免责声明（免责声明 + 使用限制 + 隐私 + MIT 开源协议） */
@Composable
fun EulaScreen(onBack: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(PloomBg)
            .systemBarsPadding()
    ) {
        ScreenHeader(
            s("用户协议与免责声明", "Terms & Disclaimer"),
            s("最后更新 2026-12-12", "Last updated 2026-12-12"),
            onBack
        )

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            DocSection(
                s("1. 免责声明", "1. Disclaimer"),
                s(
                    "本应用是一款非官方、个人自用的第三方客户端，与日本烟草产业株式会社（JT）、Ploom 品牌及其关联公司没有任何隶属、授权、合作或背书关系。\n\n" +
                        "本应用不提供任何烟草制品、烟弹或加热材料的销售与分发，也不提供任何内容订阅服务。\n\n" +
                        "本应用不包含固件镜像，不提供固件刷写能力。请勿使用本应用做任何可能使设备变砖或造成加热失控的操作。\n\n" +
                        "使用本应用即表示你确认：你已年满 20 岁，是所连接设备的合法所有人，并自行承担使用过程中的全部风险与后果。",
                    "This is an unofficial, personal-use third-party client. It is not affiliated with, authorized by, sponsored by, or endorsed by Japan Tobacco Inc. (JT), the Ploom brand, or any of their affiliates.\n\n" +
                        "This app does not sell or distribute any tobacco product, pod, or heating material, and provides no content subscription service.\n\n" +
                        "This app contains no firmware image and cannot flash firmware. Never use it for anything that could brick the device or cause uncontrolled heating.\n\n" +
                        "By using this app you confirm that you are at least 20 years old, that you legally own the device you connect, and that you accept all risks and consequences of use."
                )
            )

            DocSection(
                s("2. 使用限制", "2. Acceptable Use"),
                s(
                    "• 仅限设备所有人用于自有设备的本地调试与日常使用。\n" +
                        "• 不得用于任何商业分发、二次售卖或规避厂商的安全与保修机制。\n" +
                        "• 不得用于批量控制、自动化刷写或任何非个人场景。\n" +
                        "• 连接前需要登记的序列号只在本机核对位数，不会上传，也不代表厂商授权。",
                    "• For device owners only, for local debugging and personal daily use of your own device.\n" +
                        "• No commercial redistribution, resale, or circumvention of vendor safety or warranty mechanisms.\n" +
                        "• No bulk control, automated flashing, or any non-personal scenario.\n" +
                        "• The serial number you register is only length-checked on this device. It is never uploaded and does not imply vendor authorization."
                )
            )

            DocSection(
                s("3. 数据与隐私", "3. Data & Privacy"),
                s(
                    "本应用没有账号系统，不连接任何服务器。蓝牙通信只在你手机与设备之间进行。\n\n" +
                        "所有设置、登记信息与加热记录都保存在本机应用私有目录中，卸载应用即随之删除。",
                    "This app has no account system and contacts no server. Bluetooth traffic only happens between your phone and the device.\n\n" +
                        "All settings, registration data and heat logs stay in the app's private storage and are removed when you uninstall."
                )
            )

            DocSection(
                s("4. 开源许可", "4. Open Source License"),
                s(
                    "本应用以 MIT 许可证发布。协议实现参考了开源项目 buttovvskiii/ploom-rs（MIT）。",
                    "Released under the MIT License. The protocol implementation references the open-source project buttovvskiii/ploom-rs (MIT)."
                )
            )

            // MIT 全文
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(PloomSurface, RoundedCornerShape(14.dp))
                    .padding(14.dp)
            ) {
                Text(
                    "MIT License",
                    color = PloomGold, fontSize = 12.sp, fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Copyright (c) 2026 My Ploom Lite contributors\n\n" +
                        "Permission is hereby granted, free of charge, to any person obtaining a copy " +
                        "of this software and associated documentation files (the \"Software\"), to deal " +
                        "in the Software without restriction, including without limitation the rights " +
                        "to use, copy, modify, merge, publish, distribute, sublicense, and/or sell " +
                        "copies of the Software, and to permit persons to whom the Software is " +
                        "furnished to do so, subject to the following conditions:\n\n" +
                        "The above copyright notice and this permission notice shall be included in all " +
                        "copies or substantial portions of the Software.\n\n" +
                        "THE SOFTWARE IS PROVIDED \"AS IS\", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR " +
                        "IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, " +
                        "FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE " +
                        "AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER " +
                        "LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, " +
                        "OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE " +
                        "SOFTWARE.",
                    color = PloomText.copy(alpha = 0.82f),
                    fontSize = 11.sp,
                    lineHeight = 17.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            Spacer(Modifier.height(16.dp))
            Text(
                s(
                    "本页内容仅用于说明软件的性质与边界，不构成任何形式的授权或担保。",
                    "This page only describes the nature and limits of the software. It grants no authorization and provides no warranty."
                ),
                color = PloomMuted, fontSize = 10.sp, lineHeight = 16.sp
            )
            Spacer(Modifier.height(90.dp))
        }

        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
            PrimaryButton(s("返回", "Back")) { onBack() }
        }
    }
}

@Composable
private fun DocSection(title: String, body: String) {
    Column(Modifier.fillMaxWidth().padding(top = 18.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = PloomText, fontSize = 15.sp)
        Spacer(Modifier.height(8.dp))
        Text(body, color = PloomText.copy(alpha = 0.86f), fontSize = 13.sp, lineHeight = 21.sp)
    }
}
