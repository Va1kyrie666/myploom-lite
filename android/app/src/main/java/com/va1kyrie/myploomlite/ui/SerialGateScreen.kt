package com.va1kyrie.myploomlite.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.va1kyrie.myploomlite.R
import com.va1kyrie.myploomlite.core.AppState
import com.va1kyrie.myploomlite.core.s
import com.va1kyrie.myploomlite.ui.theme.PloomBg
import com.va1kyrie.myploomlite.ui.theme.PloomGold
import com.va1kyrie.myploomlite.ui.theme.PloomGreen
import com.va1kyrie.myploomlite.ui.theme.PloomMuted
import com.va1kyrie.myploomlite.ui.theme.PloomText

/** Registers a serial on this phone. The gate checks length and works locally. */
@Composable
fun SerialGateScreen(onPassed: (String) -> Unit, onBack: () -> Unit = {}) {
    var serial by rememberSaveable { mutableStateOf("") }
    var showZoom by rememberSaveable { mutableStateOf(false) }
    val length = serial.length
    val required = AppState.SERIAL_LEN
    val ready = length == required
    val location = s("序列号在设备前盖内侧的标签上。", "The serial is printed inside the device’s front cover.")

    SetupScaffold(
        header = s("设备设置", "Device setup"),
        onBack = onBack,
        footer = { PrimaryButton(s("登记并继续", "Register and continue"), enabled = ready) { onPassed(serial) } }
    ) {
        SetupHeading(
            s("登记你的 AURA", "Register your AURA"),
            s("在连接蓝牙前，输入设备的 $required 位序列号。", "Enter the $required-character serial before pairing.")
        )

        SetupPanel {
            SetupInfoRow(UiGlyph.INFO, s("查找序列号", "Find the serial"), location)
            Image(
                painter = painterResource(R.drawable.serial_location),
                contentDescription = s("查看序列号位置大图", "Enlarge the serial location photo"),
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().aspectRatio(1080f / 265f)
                    .clip(RoundedCornerShape(11.dp)).background(PloomBg)
                    .clickable(role = Role.Button) { showZoom = true }
            )
        }

        SetupPanel {
            OutlinedTextField(
                value = serial,
                onValueChange = { input ->
                    serial = input.filter { it.isLetterOrDigit() }.uppercase().take(required)
                },
                label = { Text(s("设备序列号", "Device serial")) },
                placeholder = { Text(s("字母与数字", "Letters or digits"), color = PloomMuted) },
                singleLine = true,
                textStyle = TextStyle(
                    fontFamily = FontFamily.Monospace, fontSize = 15.sp,
                    letterSpacing = 1.2.sp, color = PloomText
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PloomGold,
                    unfocusedBorderColor = PloomMuted.copy(alpha = 0.52f),
                    focusedLabelColor = PloomGold,
                    unfocusedLabelColor = PloomMuted,
                    cursorColor = PloomGold
                ),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    keyboardType = KeyboardType.Ascii,
                    imeAction = ImeAction.Done
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Text(s("序列号只保存在这台手机上。", "The serial stays on this phone."),
                        color = PloomMuted, style = MaterialTheme.typography.bodySmall)
                }
                if (ready) AppIcon(UiGlyph.CHECK, tint = PloomGreen, size = 16.dp)
                Text("$length / $required", color = if (ready) PloomGreen else PloomMuted,
                    style = MaterialTheme.typography.labelMedium, fontFamily = FontFamily.Monospace)
            }
        }
    }

    if (showZoom) {
        ZoomImageDialog(resId = R.drawable.serial_location, caption = location, onClose = { showZoom = false })
    }
}
