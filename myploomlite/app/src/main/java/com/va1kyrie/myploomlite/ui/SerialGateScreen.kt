package com.va1kyrie.myploomlite.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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
import com.va1kyrie.myploomlite.ui.theme.PloomSurface
import com.va1kyrie.myploomlite.ui.theme.PloomText

/**
 * 连接蓝牙之前的设备登记页。
 * 只要求填满 19 位字母/数字，不做真伪比对、不联网、不上传。
 */
@Composable
fun SerialGateScreen(onPassed: (String) -> Unit, onBack: () -> Unit = {}) {
    var serial by remember { mutableStateOf("") }
    val len = serial.length
    val pass = len == AppState.SERIAL_LEN

    Column(
        Modifier
            .fillMaxSize()
            .background(PloomBg)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 14.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "‹ " + s("返回", "Back"),
                color = PloomGold,
                fontSize = 13.sp,
                modifier = Modifier
                    .clickable { onBack() }
                    .padding(vertical = 6.dp, horizontal = 4.dp)
            )
        }

        Spacer(Modifier.height(14.dp))
        Text(
            s("请登记你的设备", "Register your device"),
            style = MaterialTheme.typography.titleLarge,
            color = PloomText,
            fontSize = 24.sp
        )
        Spacer(Modifier.height(8.dp))
        Text(
            s(
                "填写机身序列号后即可连接设备。",
                "Enter the device serial number to continue."
            ),
            color = PloomMuted, fontSize = 13.sp, lineHeight = 21.sp
        )

        Spacer(Modifier.height(18.dp))

        // 序列号位置示意（实拍图，点击放大）
        var showZoom by remember { mutableStateOf(false) }
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1080f / 265f)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF0D0D0E))
                .border(1.dp, Color(0x14FFFFFF), RoundedCornerShape(16.dp))
                .clickable { showZoom = true }
        ) {
            Image(
                painter = painterResource(R.drawable.serial_location),
                contentDescription = s("序列号位置", "Serial number location"),
                contentScale = ContentScale.FillWidth,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (showZoom) {
            ZoomImageDialog(
                resId = R.drawable.serial_location,
                caption = s(
                    "序列号印在设备前盖内部（掀开前盖看内侧标签）",
                    "The serial number is printed inside the front cover"
                ),
                onClose = { showZoom = false }
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .background(PloomGold.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    s("序列号位置", "WHERE"),
                    color = PloomGold, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                s(
                    "序列号印在设备前盖内部，掀开前盖即可看到。",
                    "The serial number is printed inside the front cover — open it to see it."
                ),
                color = PloomMuted, fontSize = 11.sp, lineHeight = 17.sp
            )
        }

        Spacer(Modifier.height(20.dp))

        Column(
            Modifier
                .fillMaxWidth()
                .background(PloomSurface, RoundedCornerShape(18.dp))
                .padding(16.dp)
        ) {
            Text("DEVICE SERIAL", style = MaterialTheme.typography.labelSmall, color = PloomMuted)
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = serial,
                onValueChange = { input ->
                    serial = input.filter { it.isLetterOrDigit() }
                        .uppercase()
                        .take(AppState.SERIAL_LEN)
                },
                label = { Text(s("设备序列号", "Device serial"), fontSize = 12.sp) },
                placeholder = {
                    Text(
                        s("${AppState.SERIAL_LEN} 位字母与数字", "${AppState.SERIAL_LEN} letters or digits"),
                        fontSize = 13.sp,
                        color = PloomMuted.copy(alpha = 0.55f)
                    )
                },
                singleLine = true,
                textStyle = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 15.sp,
                    letterSpacing = 1.6.sp,
                    color = PloomText
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PloomGold,
                    unfocusedBorderColor = PloomMuted.copy(alpha = 0.4f),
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
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    when {
                        pass -> s("可以继续", "Ready to continue")
                        len == 0 -> s(
                            "序列号印在前盖内侧的标签上",
                            "Printed on the label inside the front cover"
                        )
                        else -> s("还差 ${AppState.SERIAL_LEN - len} 位", "${AppState.SERIAL_LEN - len} more to go")
                    },
                    color = if (pass) PloomGreen else PloomMuted,
                    fontSize = 11.sp, lineHeight = 16.sp,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "$len / ${AppState.SERIAL_LEN}",
                    color = if (pass) PloomGold else PloomMuted,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        Spacer(Modifier.height(18.dp))
        PrimaryButton(
            s("验证并继续", "Continue"),
            enabled = pass
        ) { onPassed(serial) }
        Spacer(Modifier.height(30.dp))
    }
}
