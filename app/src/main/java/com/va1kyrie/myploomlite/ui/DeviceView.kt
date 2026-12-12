package com.va1kyrie.myploomlite.ui

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.va1kyrie.myploomlite.R
import com.va1kyrie.myploomlite.core.s
import com.va1kyrie.myploomlite.ui.theme.PloomGold
import com.va1kyrie.myploomlite.ui.theme.PloomGoldSoft
import com.va1kyrie.myploomlite.ui.theme.PloomGreen
import com.va1kyrie.myploomlite.ui.theme.PloomMuted
import com.va1kyrie.myploomlite.ui.theme.PloomText

/** 设备外观三态（开盖 / 合盖 / 充电），对应 ploom视图 里的三张渲染图 */
enum class DevicePose(
    val label: String,
    val enLabel: String,
    val sub: String,
    val enSub: String
) {
    CLOSED("合盖", "Closed", "盖子合上 · 待机", "Lid closed · idle"),
    OPEN("开盖", "Open", "盖子打开 · 可放入烟弹", "Lid open · insert a stick"),
    CHARGING("充电", "Charging", "已接入充电线", "Charging cable connected");
}

/** 由真机上报推导该显示哪张图：充电优先，其次开盖（deviceState == 1） */
fun poseOf(charging: Boolean, deviceState: Int): DevicePose = when {
    charging -> DevicePose.CHARGING
    deviceState == 1 -> DevicePose.OPEN
    else -> DevicePose.CLOSED
}

/**
 * 主页顶部的设备视图。
 *
 * - 真机连着时按实时状态自动切换三张图；
 * - 未连接 / 想先看效果时，点卡片循环预览「自动 → 合盖 → 开盖 → 充电」。
 */
@Composable
fun DeviceHero(
    pose: DevicePose,
    connected: Boolean,
    heating: Boolean,
    battery: Int,
    preview: Boolean = false,
    demo: Boolean = false,
    deviceModel: String = "Ploom AURA",
    onTap: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val accent = when {
        demo -> PloomGold
        !connected -> PloomMuted
        heating -> PloomGold
        pose == DevicePose.CHARGING -> PloomGold
        pose == DevicePose.OPEN -> PloomGoldSoft
        else -> PloomGreen
    }
    val title = when {
        demo || !connected -> deviceModel
        heating -> s("加热中", "Heating")
        else -> s(pose.label, pose.enLabel)
    }
    val sub = when {
        demo -> s("演示设备 · 没有真实蓝牙通道", "Demo device · no Bluetooth link")
        !connected -> s("蓝牙未连接", "Bluetooth not connected")
        heating -> s("正在加热 · 保持盖子关闭", "Heating · keep the lid closed")
        pose == DevicePose.CHARGING ->
            if (battery > 0) s("已接入充电线 · 电量 $battery%", "Charging · $battery%")
            else s("已接入充电线", "Charging cable connected")
        else -> s(pose.sub, pose.enSub)
    }

    Box(
        modifier
            .fillMaxWidth()
            .height(246.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xFF0D0D0E))
            .border(1.dp, Color(0x1AFFFFFF), RoundedCornerShape(22.dp))
            .then(if (onTap != null) Modifier.clickable { onTap() } else Modifier)
    ) {
        // 设备渲染图：透明 WebP，直接浮在卡片上
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(122.dp)
                .padding(top = 14.dp, bottom = 14.dp, end = 14.dp)
        ) {
            Crossfade(targetState = pose, label = "devicepose") { p ->
                Image(
                    painter = painterResource(
                        when (p) {
                            DevicePose.CLOSED -> R.drawable.ploom_closed
                            DevicePose.OPEN -> R.drawable.ploom_open
                            DevicePose.CHARGING -> R.drawable.ploom_charging
                        }
                    ),
                    contentDescription = p.label,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(if (connected || demo) 1f else 0.7f)
                )
            }
        }

        // 左侧压暗，保证文字可读
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0f to Color(0xFF0D0D0E),
                        0.42f to Color(0xFF0D0D0E),
                        0.72f to Color(0xCC0D0D0E),
                        1f to Color(0x000D0D0E)
                    )
                )
        )

        // 左上状态胶囊
        Row(
            Modifier
                .align(Alignment.TopStart)
                .padding(start = 16.dp, top = 16.dp)
                .background(accent.copy(alpha = 0.16f), RoundedCornerShape(9.dp))
                .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(9.dp))
                .padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(6.dp).background(accent, CircleShape))
            Spacer(Modifier.width(6.dp))
            Text(
                when {
                    heating -> "HEATING"
                    demo -> "DEMO"
                    !connected -> if (preview) pose.name else "OFFLINE"
                    pose == DevicePose.CHARGING -> "CHARGING"
                    pose == DevicePose.OPEN -> "OPEN"
                    else -> "CLOSED"
                },
                color = accent,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
        }

        // 预览角标
        if (preview) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 14.dp, top = 14.dp)
                    .background(Color(0x33FFFFFF), RoundedCornerShape(8.dp))
                    .padding(horizontal = 7.dp, vertical = 4.dp)
            ) {
                Text(s("预览", "Preview"), color = PloomText, fontSize = 9.sp)
            }
        }

        // 左下文字
        Column(
            Modifier
                .align(Alignment.CenterStart)
                .padding(start = 18.dp, end = 130.dp)
        ) {
            Text("DEVICE", fontSize = 9.sp, color = PloomMuted, letterSpacing = 1.6.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(title, color = PloomText, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(sub, color = PloomMuted, fontSize = 11.sp, lineHeight = 16.sp)
            Spacer(Modifier.height(10.dp))
            if (connected || preview) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (connected) (if (battery > 0) "$battery%" else s("电量未知", "Battery unknown")) else s("预览", "Preview"),
                        color = if (connected) PloomGold else PloomMuted,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium
                    )
                    if (onTap != null) {
                        Spacer(Modifier.width(10.dp))
                        Text(
                            if (preview) s("点按下一态", "Tap for next pose") else s("点按预览三态", "Tap to preview poses"),
                            color = PloomMuted.copy(alpha = 0.55f),
                            fontSize = 9.sp
                        )
                    }
                }
            } else if (onTap != null) {
                Text(
                    s("点按预览三态", "Tap to preview poses"),
                    color = PloomMuted.copy(alpha = 0.55f),
                    fontSize = 9.sp
                )
            }
        }
    }
}
