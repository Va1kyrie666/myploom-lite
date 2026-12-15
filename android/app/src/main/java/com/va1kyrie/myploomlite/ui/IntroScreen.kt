package com.va1kyrie.myploomlite.ui

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.va1kyrie.myploomlite.core.AppCore
import com.va1kyrie.myploomlite.core.Lang
import com.va1kyrie.myploomlite.core.s
import com.va1kyrie.myploomlite.ui.theme.PloomBg
import com.va1kyrie.myploomlite.ui.theme.PloomGold
import com.va1kyrie.myploomlite.ui.theme.PloomMuted
import com.va1kyrie.myploomlite.ui.theme.PloomText

@Composable
fun IntroScreen(
    onEnter: () -> Unit,
    onOpenEula: () -> Unit = {},
    onLanguageChanged: () -> Unit = {}
) {
    val state = AppCore.state
    val context = LocalContext.current
    var ageChecked by rememberSaveable { mutableStateOf(false) }
    var eulaChecked by rememberSaveable { mutableStateOf(false) }

    SetupScaffold(
        header = "My Ploom Lite",
        trailing = {
            SetupTextAction(if (Lang.en) "中文" else "EN", glyph = UiGlyph.GLOBE, onClick = {
                Lang.set(!Lang.en)
                AppCore.persist()
                onLanguageChanged()
            })
            IconButton(onClick = { (context as? Activity)?.finish() }) {
                AppIcon(UiGlyph.CLOSE, tint = PloomMuted, size = 18.dp,
                    contentDescription = s("退出", "Exit"))
            }
        },
        footer = {
            PrimaryButton(s("同意并继续", "Agree and continue"), enabled = ageChecked && eulaChecked) {
                state.ageConfirmed = true
                state.eulaAccepted = true
                AppCore.persist()
                onEnter()
            }
        }
    ) {
        SetupHeading(
            s("连接设备", "Connect your device"),
            s("通过本地蓝牙查看设备状态与使用记录。", "See device status and usage through local Bluetooth.")
        )

        SetupProductPanel(s("本地连接，无需账号", "Local connection. No account required."))

        SetupPanel {
            SetupInfoRow(
                UiGlyph.SHIELD,
                s("健康提示", "Health notice"),
                s(
                    "加热烟草含尼古丁及其他有害物质，具有成瘾性。未满 20 岁禁止购买或使用。孕期或有心血管疾病的人请勿使用。请勿在禁烟场所或他人附近使用。",
                    "Heated tobacco contains addictive nicotine and other harmful substances. Purchase and use are prohibited under 20. Do not use during pregnancy, with cardiovascular disease, in smoke-free areas or near others."
                )
            )
        }

        SetupPanel {
            ConsentRow(ageChecked, { ageChecked = it },
                s("我已满 20 岁，且是吸烟者", "I am at least 20 and a smoker"))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ConsentRow(eulaChecked, { eulaChecked = it },
                    s("我已阅读并同意用户协议与免责声明", "I have read and accept the Terms & Disclaimer"))
                SetupTextAction(
                    s("阅读用户协议与免责声明", "Read Terms & Disclaimer"),
                    glyph = UiGlyph.BOOK,
                    onClick = onOpenEula
                )
            }
        }

        Text(
            s("My Ploom Lite 是独立的第三方客户端。", "My Ploom Lite is an independent third-party client."),
            color = PloomMuted,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
private fun ConsentRow(checked: Boolean, onChecked: (Boolean) -> Unit, label: String) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onChecked),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(Modifier.heightIn(min = 32.dp), contentAlignment = Alignment.Center) {
            Checkbox(
                checked = checked,
                onCheckedChange = null,
                colors = CheckboxDefaults.colors(
                    checkedColor = PloomGold,
                    checkmarkColor = PloomBg,
                    uncheckedColor = PloomMuted
                )
            )
        }
        Text(label, color = PloomText, style = MaterialTheme.typography.bodyMedium)
    }
}
