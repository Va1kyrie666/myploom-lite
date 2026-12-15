package com.va1kyrie.myploomlite.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.va1kyrie.myploomlite.core.s
import com.va1kyrie.myploomlite.ui.theme.PloomBg
import com.va1kyrie.myploomlite.ui.theme.PloomGold
import com.va1kyrie.myploomlite.ui.theme.PloomMuted
import com.va1kyrie.myploomlite.ui.theme.PloomOutline
import com.va1kyrie.myploomlite.ui.theme.PloomRed
import com.va1kyrie.myploomlite.ui.theme.PloomSurface
import com.va1kyrie.myploomlite.ui.theme.PloomSurfaceHigh
import com.va1kyrie.myploomlite.ui.theme.PloomText

@Composable
fun ScreenHeader(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            val shape = RoundedCornerShape(15.dp)
            Box(
                Modifier.size(48.dp)
                    .clip(shape)
                    .background(PloomSurface)
                    .border(1.dp, PloomOutline, shape)
                    .clickable(role = Role.Button, onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                AppIcon(UiGlyph.CHEVRON_LEFT, contentDescription = s("返回", "Back"))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                color = PloomText,
                modifier = Modifier.semantics { heading() }
            )
            if (subtitle != null) {
                Text(subtitle, color = PloomMuted, style = MaterialTheme.typography.bodyMedium)
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun SectionCard(
    title: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(
        modifier
            .fillMaxWidth()
            .background(PloomSurface, RoundedCornerShape(20.dp))
            .border(1.dp, PloomOutline, RoundedCornerShape(20.dp))
            .padding(16.dp)
    ) {
        if (title != null) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = PloomText)
            Spacer(Modifier.height(10.dp))
        }
        content()
    }
}

@Composable
fun KeyValueRow(key: String, value: String, valueColor: Color = PloomText) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(key, color = PloomMuted, fontSize = 13.sp)
        Text(value, color = valueColor, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun Pill(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier
            .heightIn(min = 44.dp)
            .clip(shape)
            .background(
                if (selected) PloomGold.copy(alpha = 0.16f) else PloomSurfaceHigh
            )
            .border(1.dp, if (selected) PloomGold else PloomOutline, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            fontSize = 12.sp,
            color = if (!enabled) PloomMuted.copy(alpha = 0.55f) else if (selected) PloomGold else PloomMuted,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

@Composable
fun PrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = PloomGold,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = PloomSurfaceHigh,
            disabledContentColor = PloomMuted
        )
    ) {
        Text(text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    }
}

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .border(1.dp, PloomOutline, shape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = PloomText, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun BatteryRing(percent: Int?, diameter: Dp = 132.dp) {
    val accent = PloomGold
    val track = PloomSurfaceHigh
    Box(Modifier.size(diameter), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 11.dp.toPx()
            val inset = stroke / 2
            drawArc(
                color = track,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(size.width - stroke, size.height - stroke),
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            if (percent != null && percent > 0) {
                drawArc(
                    color = if (percent <= 20) PloomRed else accent,
                    startAngle = 135f,
                    sweepAngle = 270f * percent / 100f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - stroke, size.height - stroke),
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                percent?.let { "$it%" } ?: "—",
                color = PloomText,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold
            )
            Text(s("电量", "Battery"), color = PloomMuted, fontSize = 11.sp)
        }
    }
}

@Composable
fun RadarView(rssi: Int, active: Boolean, diameter: Dp = 150.dp) {
    val accent = PloomGold
    val track = PloomSurfaceHigh
    val strength = when {
        rssi >= -50 -> 1f
        rssi <= -90 -> 0f
        else -> (rssi + 90) / 40f
    }
    Box(Modifier.size(diameter), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val cx = size.width / 2
            val cy = size.height / 2
            listOf(0.98f, 0.72f, 0.46f).forEachIndexed { i, scale ->
                drawCircle(
                    color = if (active) accent.copy(alpha = 0.10f + 0.05f * (2 - i)) else track,
                    radius = size.minDimension / 2 * scale,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
            if (active) {
                drawCircle(
                    color = accent.copy(alpha = 0.22f),
                    radius = size.minDimension / 2 * (0.30f + 0.55f * strength),
                    center = Offset(cx, cy)
                )
                drawCircle(color = accent, radius = 6.dp.toPx(), center = Offset(cx, cy))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (rssi == 0) "--" else "$rssi", color = PloomText, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("dBm", color = PloomMuted, fontSize = 10.sp)
        }
    }
}

@Composable
fun Dot(color: Color, size: Dp = 8.dp) {
    Box(Modifier.size(size).background(color, RoundedCornerShape(50)))
}

@Composable
fun Tag(text: String, color: Color = PloomGold) {
    Box(
        Modifier
            .background(color.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(text, color = color, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun ScreenBackground(content: @Composable () -> Unit) {
    Surface(color = PloomBg, modifier = Modifier.fillMaxSize()) { content() }
}

@Composable
fun Divider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0x10FFFFFF)))
}

@Composable
fun SmallSpacer() = Spacer(Modifier.height(8.dp))

@Composable
fun RowSpacer() = Spacer(Modifier.width(8.dp))

/**
 * 加热配方折线：20 个 16 位值画成一条曲线。
 * 纯展示，不做任何单位换算（值本身是电阻码，不是 °C）。
 */
@Composable
fun ProfileChart(values: List<Int>, modifier: Modifier = Modifier) {
    // 第 0 个值通常是个位数（配方号/版本），画进曲线会把量程压扁，所以丢掉它
    val plot = if (values.size >= 3 && values[0] < 100) values.drop(1) else values
    if (plot.size < 2) {
        Text("—", color = PloomMuted, fontSize = 11.sp, modifier = modifier)
        return
    }
    val accent = PloomGold
    val endpoint = PloomText
    Canvas(modifier.fillMaxWidth().height(120.dp)) {
        val w = size.width
        val h = size.height
        val minV = plot.min().toFloat()
        val maxV = plot.max().toFloat()
        val span = (maxV - minV).coerceAtLeast(1f)

        // 横向参考线
        for (i in 0..3) {
            val y = h * i / 3f
            drawLine(
                color = Color(0x14FFFFFF),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1f
            )
        }

        val stepX = w / (plot.size - 1).toFloat()
        val pts = plot.mapIndexed { i, v ->
            val norm = (v - minV) / span
            Offset(i * stepX, h - norm * (h * 0.86f) - h * 0.07f)
        }
        for (i in 0 until pts.size - 1) {
            drawLine(accent, pts[i], pts[i + 1], strokeWidth = 3f, cap = StrokeCap.Round)
        }
        pts.forEach { p ->
            drawCircle(accent, radius = 3f, center = p)
        }
        drawCircle(endpoint, radius = 4.5f, center = pts.last())
    }
}
