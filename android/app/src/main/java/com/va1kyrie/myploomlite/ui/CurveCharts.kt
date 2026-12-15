package com.va1kyrie.myploomlite.ui

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.va1kyrie.myploomlite.ble.PloomModeWriter
import com.va1kyrie.myploomlite.core.s
import com.va1kyrie.myploomlite.ui.theme.PloomGold
import com.va1kyrie.myploomlite.ui.theme.PloomMuted

/** 按配方时长绘制设定温度，冷却和换段保留在时间轴上。 */
@Composable
fun TempCurve(steps: List<PloomModeWriter.Step>, modifier: Modifier = Modifier) {
    val accent = PloomGold
    val muted = PloomMuted
    val cooling = muted.copy(alpha = 0.16f)
    val totalSeconds = steps.sumOf { it.durationSec }
    if (totalSeconds <= 0) return
    val peak = steps.maxOfOrNull { it.tempC }?.coerceAtLeast(0) ?: 0
    val timeUnit = s("秒", "s")

    Canvas(modifier.fillMaxWidth().height(158.dp)) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted.toArgb()
            textSize = 10.sp.toPx()
        }
        val left = paint.measureText("320 °C") + 6.dp.toPx()
        val top = 10.dp.toPx()
        val right = size.width - 2.dp.toPx()
        val bottom = size.height - 24.dp.toPx()
        val plotWidth = right - left
        if (plotWidth <= 0) return@Canvas
        val plotHeight = bottom - top
        fun yOf(temp: Int) = bottom - ((temp - 200) / 140f) * plotHeight
        fun xOf(seconds: Int) = left + (seconds.toFloat() / totalSeconds) * plotWidth

        for (level in listOf(200, 240, 280, 320)) {
            val y = yOf(level)
            drawLine(muted.copy(alpha = 0.16f), Offset(left, y), Offset(right, y), 1.dp.toPx())
            drawContext.canvas.nativeCanvas.drawText("$level °C", 0f, y + 3.dp.toPx(), paint)
        }

        var elapsed = 0
        var previousTemperature = 0
        for (step in steps) {
            val start = xOf(elapsed)
            elapsed += step.durationSec
            val end = xOf(elapsed)
            if (step.tempC > 0) {
                val y = yOf(step.tempC)
                if (previousTemperature > 0 && previousTemperature != step.tempC) {
                    drawLine(accent, Offset(start, yOf(previousTemperature)), Offset(start, y), 2.dp.toPx())
                }
                drawLine(accent, Offset(start, y), Offset(end, y), 2.dp.toPx())
            } else {
                drawRect(cooling, topLeft = Offset(start, top), size = Size(end - start, plotHeight))
            }
            previousTemperature = step.tempC
        }

        val labelY = size.height - 4.dp.toPx()
        drawContext.canvas.nativeCanvas.drawText("0 $timeUnit", left, labelY, paint)
        paint.textAlign = Paint.Align.CENTER
        drawContext.canvas.nativeCanvas.drawText("${totalSeconds / 2} $timeUnit", xOf(totalSeconds / 2), labelY, paint)
        paint.textAlign = Paint.Align.RIGHT
        drawContext.canvas.nativeCanvas.drawText("$totalSeconds $timeUnit", right, labelY, paint)
    }
    if (steps.any { it.tempC <= 0 }) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(width = 12.dp, height = 10.dp).background(muted.copy(alpha = 0.34f)))
            Text(s("冷却／换段", "Cooling / transition"), color = muted, fontSize = 12.sp)
        }
    }
    Text(
        s("最高设定 $peak °C · 配方时长 $totalSeconds 秒", "Peak setpoint $peak °C · Recipe duration $totalSeconds s"),
        color = muted, fontSize = 12.sp, lineHeight = 17.sp
    )
}
