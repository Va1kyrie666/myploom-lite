package com.va1kyrie.myploomlite.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.va1kyrie.myploomlite.core.s
import com.va1kyrie.myploomlite.ui.theme.PloomBg
import com.va1kyrie.myploomlite.ui.theme.PloomGold
import com.va1kyrie.myploomlite.ui.theme.PloomMuted
import com.va1kyrie.myploomlite.ui.theme.PloomText

@Composable
internal fun PairingGuideAnimation() {
    val accent = PloomGold
    val timeline = remember { Animatable(0f) }
    var replay by remember { mutableIntStateOf(0) }
    val active by remember {
        derivedStateOf {
            when {
                timeline.value < 0.17f -> 0
                timeline.value < 0.68f -> 1
                timeline.value < 1f -> 2
                else -> null
            }
        }
    }
    LaunchedEffect(replay) {
        timeline.snapTo(0f)
        timeline.animateTo(1f, tween(durationMillis = 10_500, easing = LinearEasing))
    }

    val captions = listOf(
        s("开合滑盖", "Open, then close"),
        s("按住 5–10 秒", "Hold 5–10 sec"),
        s("蓝灯慢闪", "Slow blue blink")
    )
    SetupPanel {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(s("配对示意", "Pairing animation"), color = PloomText,
                style = MaterialTheme.typography.titleSmall)
            SetupTextAction(s("重播示意", "Replay"), glyph = UiGlyph.PLAY, onClick = { replay++ })
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            captions.forEachIndexed { index, caption ->
                val selected = index == active
                val shape = RoundedCornerShape(13.dp)
                Column(
                    Modifier.weight(1f).clip(shape)
                        .background(if (selected) accent.copy(alpha = 0.10f) else PloomBg.copy(alpha = 0.48f))
                        .border(1.dp, if (selected) accent.copy(alpha = 0.52f)
                            else PloomText.copy(alpha = 0.10f), shape)
                        .padding(horizontal = 3.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Canvas(Modifier.fillMaxWidth().height(74.dp)) {
                        val time = timeline.value
                        val bodyWidth = minOf(39.dp.toPx(), size.width * 0.65f)
                        val bodyHeight = size.height - 9.dp.toPx()
                        val left = center.x - bodyWidth / 2
                        val top = 4.dp.toPx()
                        val radius = CornerRadius(10.dp.toPx())
                        val stripY = top + 28.dp.toPx()
                        val stripWidth = 12.dp.toPx()
                        val button = Offset(center.x, stripY + 12.dp.toPx())
                        val blue = Color(0xFF9BD0FA)

                        drawRoundRect(
                            Brush.horizontalGradient(listOf(Color(0xFF34373D), Color(0xFF565B65),
                                Color(0xFF32353B)), startX = left, endX = left + bodyWidth),
                            Offset(left, top), Size(bodyWidth, bodyHeight), radius
                        )
                        drawOval(Color(0xFF101216), Offset(left + 4.dp.toPx(), top + 4.dp.toPx()),
                            Size(10.dp.toPx(), 4.dp.toPx()))
                        val slide = if (index == 0) {
                            minOf((time / 0.05f).coerceIn(0f, 1f),
                                ((0.16f - time) / 0.05f).coerceIn(0f, 1f))
                        } else 0f
                        drawRoundRect(
                            Color(0xFF858B95), Offset(left + slide * 11.dp.toPx(), top),
                            Size(bodyWidth, 10.dp.toPx()), radius
                        )
                        drawRoundRect(
                            if (index == 1) Color.White else Color(0xFF757C87),
                            Offset(center.x - stripWidth / 2, stripY),
                            Size(stripWidth, 3.dp.toPx()), CornerRadius(2.dp.toPx())
                        )
                        drawCircle(Color(0xFF858B95), radius = 4.dp.toPx(), center = button,
                            style = Stroke(1.dp.toPx()))

                        when (index) {
                            0 -> {
                                val arrowY = top + 17.dp.toPx()
                                val start = Offset(center.x - 8.dp.toPx(), arrowY)
                                val end = Offset(center.x + 8.dp.toPx(), arrowY)
                                val tip = 3.dp.toPx()
                                val stroke = 1.4.dp.toPx()
                                drawLine(accent, start, end, stroke)
                                drawLine(accent, start, start + Offset(tip, -tip), stroke)
                                drawLine(accent, start, start + Offset(tip, tip), stroke)
                                drawLine(accent, end, end + Offset(-tip, -tip), stroke)
                                drawLine(accent, end, end + Offset(-tip, tip), stroke)
                            }
                            1 -> {
                                val holding = time in 0.17f..0.67f
                                drawCircle(accent.copy(alpha = if (holding) 0.32f else 0.13f),
                                    radius = (if (holding) 11 else 9).dp.toPx(), center = button)
                                drawCircle(accent, radius = 7.dp.toPx(), center = button,
                                    style = Stroke(1.5.dp.toPx()))
                            }
                            2 -> {
                                val dimmed = time in 0.68f..0.99f && (time - 0.68f) % 0.10f >= 0.05f
                                drawCircle(blue.copy(alpha = if (dimmed) 0.28f else 1f), 3.dp.toPx(),
                                    Offset(center.x, stripY - 7.dp.toPx()))
                            }
                        }
                    }
                    Text(
                        caption,
                        modifier = Modifier.heightIn(min = 32.dp),
                        color = if (selected) PloomText else PloomMuted,
                        style = MaterialTheme.typography.labelMedium,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
