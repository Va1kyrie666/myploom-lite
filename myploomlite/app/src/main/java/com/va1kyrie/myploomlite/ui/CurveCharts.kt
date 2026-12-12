package com.va1kyrie.myploomlite.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.va1kyrie.myploomlite.ble.PloomModeWriter
import com.va1kyrie.myploomlite.core.s
import com.va1kyrie.myploomlite.ui.theme.PloomGold
import com.va1kyrie.myploomlite.ui.theme.PloomMuted

/**
 * 预设曲线的温度台阶图：横轴 = 累计秒数，纵轴 = °C（0–340）。
 * 负温度是冷却/标志段，贴着基线画成灰色，不参与温度量程。
 */
@Composable
fun TempCurve(steps: List<PloomModeWriter.Step>, modifier: Modifier = Modifier) {
    val total = steps.sumOf { it.durationSec }.coerceAtLeast(1).toFloat()
    val peak = steps.filter { it.tempC > 0 }.maxOfOrNull { it.tempC } ?: 320

    Canvas(modifier.fillMaxWidth().height(152.dp)) {
        val labelW = 30.dp.toPx()
        val top = 10.dp.toPx()
        val bottom = size.height - 20.dp.toPx()
        val h = bottom - top
        val plotW = size.width - labelW
        val maxT = 340f
        val gold = PloomGold
        val grey = Color(0xFF5A6068)

        val paint = android.graphics.Paint().apply {
            isAntiAlias = true
            color = 0xFF7C828C.toInt()
            textSize = 9.sp.toPx()
        }

        fun yOf(t: Int) = bottom - (t / maxT).coerceIn(0f, 1f) * h

        // 温度参考线 + Y 轴标签
        listOf(320, 240, 160, 80).forEach { t ->
            val y = yOf(t)
            drawLine(Color(0x10FFFFFF), Offset(labelW, y), Offset(size.width, y), 1f)
            drawContext.canvas.nativeCanvas.drawText("$t", 1.dp.toPx(), y + 3.dp.toPx(), paint)
        }

        // 台阶
        var acc = 0f
        var prevY: Float? = null
        steps.forEach { st ->
            val sw = (st.durationSec / total) * plotW
            val cooling = st.tempC <= 0
            val y = if (cooling) bottom - 1.5.dp.toPx() else yOf(st.tempC)
            val color = if (cooling) grey else gold
            val x0 = labelW + acc
            val x1 = x0 + sw

            prevY?.let { py ->
                drawLine(color.copy(alpha = 0.5f), Offset(x0, py), Offset(x0, y), 1.6f)
            }
            drawLine(color, Offset(x0, y), Offset(x1, y), 2.6f)
            drawCircle(color, 2.4f, Offset(x1, y))
            prevY = y
            acc += sw
        }

        drawLine(Color(0x22FFFFFF), Offset(labelW, bottom), Offset(size.width, bottom), 1f)

        // X 轴时间刻度
        paint.textAlign = android.graphics.Paint.Align.CENTER
        listOf(0f, total / 2f, total).forEach { t ->
            val x = labelW + (t / total) * plotW
            drawContext.canvas.nativeCanvas.drawText("${t.toInt()}s", x, size.height - 4.dp.toPx(), paint)
        }
    }
    Text(
        s(
            "峰值 $peak °C · 总 ${total.toInt()} s · ${steps.size} 段（贴底灰段为冷却/标志段）",
            "Peak $peak °C · total ${total.toInt()} s · ${steps.size} steps (flat grey = cooling/flag step)"
        ),
        color = PloomMuted, fontSize = 10.sp
    )
}
