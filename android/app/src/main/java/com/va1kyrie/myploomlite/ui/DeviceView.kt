package com.va1kyrie.myploomlite.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.withSaveLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.va1kyrie.myploomlite.R
import com.va1kyrie.myploomlite.core.DeviceBodyColor
import com.va1kyrie.myploomlite.core.s
import com.va1kyrie.myploomlite.ui.theme.PloomGold
import com.va1kyrie.myploomlite.ui.theme.PloomGreen
import com.va1kyrie.myploomlite.ui.theme.PloomMuted
import com.va1kyrie.myploomlite.ui.theme.PloomRed
import com.va1kyrie.myploomlite.ui.theme.PloomSurface
import com.va1kyrie.myploomlite.ui.theme.PloomSurfaceHigh
import com.va1kyrie.myploomlite.ui.theme.PloomText
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val ChargeYellow = Color(0xFFFFD367)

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
    stateKnown: Boolean,
    heating: Boolean,
    battery: Int?,
    bodyColor: DeviceBodyColor,
    confirmedBattery: Int? = null,
    batteryDetail: String? = null,
    sticksLeft: Int? = null,
    preview: Boolean = false,
    demo: Boolean = false,
    onTap: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val showHeating = !preview && connected && heating
    val showCharging = pose == DevicePose.CHARGING &&
        (preview || (connected && stateKnown && !demo && !showHeating))
    val liveLevel = confirmedBattery?.takeIf { connected && !demo }
    val glassLevel = if (preview) {
        if (showCharging) liveLevel ?: 64 else null
    } else liveLevel
    val liquidTint = when {
        glassLevel == 100 -> PloomGreen
        showCharging -> ChargeYellow
        glassLevel != null && glassLevel <= 20 -> PloomRed
        else -> null
    }
    val status = when {
        preview -> s("姿态预览", "Pose preview")
        demo -> s("演示设备", "Demo device")
        !connected -> s("未连接", "Offline")
        showHeating -> s("加热中", "Heating")
        showCharging && glassLevel == 100 -> s("已充满", "Fully charged")
        showCharging -> s("充电中", "Charging")
        !stateKnown -> s("状态未上报", "State unavailable")
        else -> s(pose.label, pose.enLabel)
    }
    val statusGlyph = when {
        preview -> UiGlyph.PLAY
        showCharging -> UiGlyph.USB
        showHeating -> UiGlyph.HEAT
        !connected && !demo -> UiGlyph.BLUETOOTH
        else -> UiGlyph.DEVICE
    }
    val accent = when {
        preview || showHeating -> PloomGold
        showCharging -> liquidTint ?: PloomMuted
        connected && stateKnown -> PloomGreen
        else -> PloomMuted
    }
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier.fillMaxWidth()
            .heightIn(min = 260.dp)
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(PloomSurface, PloomSurfaceHigh)))
            .border(1.dp, PloomMuted.copy(alpha = 0.2f), shape)
            .then(
                if (onTap == null) Modifier
                else Modifier.clickable(role = Role.Button, onClickLabel = s("切换姿态预览", "Change pose preview"), onClick = onTap)
            )
    ) {
        Box(Modifier.matchParentSize()) {
            Box(
                Modifier.align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(148.dp)
                    .padding(top = 11.dp, bottom = 11.dp, end = 10.dp)
                    .then(
                        if (showCharging || liquidTint != null) batteryGlass(
                            level = glassLevel ?: 0,
                            tint = liquidTint ?: PloomMuted,
                            moving = showCharging && liquidTint == ChargeYellow
                        ) else Modifier
                    )
            ) {
                Crossfade(targetState = pose, label = "devicepose") { current ->
                    val source = painterResource(
                        when (current) {
                            DevicePose.CLOSED -> R.drawable.ploom_closed
                            DevicePose.OPEN -> R.drawable.ploom_open
                            DevicePose.CHARGING -> R.drawable.ploom_charging
                        }
                    )
                    val bodyPainter = remember(source, current, bodyColor) {
                        if (bodyColor == DeviceBodyColor.SILVER) source
                        else DeviceShellPainter(source, current, bodyColor)
                    }
                    Image(
                        painter = bodyPainter,
                        contentDescription = s(current.label, current.enLabel),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().alpha(if (connected || demo || preview) 1f else 0.78f)
                    )
                }
            }
        }

        Column(
            Modifier.align(Alignment.CenterStart).padding(start = 18.dp, top = 21.dp, end = 141.dp, bottom = 21.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                Modifier.background(accent.copy(alpha = 0.09f), RoundedCornerShape(100.dp))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIcon(statusGlyph, tint = accent, size = 15.dp)
                Text(status, color = accent, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            }
            if (preview) {
                Text(
                    if (pose == DevicePose.CHARGING) s("充电动效", "Charging effect") else s(pose.label, pose.enLabel),
                    style = MaterialTheme.typography.headlineSmall,
                    color = PloomText, fontWeight = FontWeight.SemiBold
                )
            } else {
                Column {
                    Text(s("电量", "Battery"), color = PloomMuted, fontSize = 12.sp)
                    Text(
                        battery?.let { "$it%" } ?: "—",
                        color = if (liveLevel != null) liquidTint ?: PloomText else PloomText,
                        fontSize = 39.sp,
                        lineHeight = 47.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1
                    )
                    if (batteryDetail != null) {
                        Text(batteryDetail, color = PloomMuted, fontSize = 11.sp, lineHeight = 16.sp)
                    } else if (sticksLeft != null) {
                        Text(
                            s("预计剩余 $sticksLeft 支", "$sticksLeft estimated left"),
                            color = PloomMuted, fontSize = 11.sp, lineHeight = 16.sp
                        )
                    }
                }
            }
            if (onTap != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        when {
                            preview && pose == DevicePose.CHARGING -> s("退出预览", "Exit preview")
                            preview -> s("下一个姿态", "Next pose")
                            else -> s("查看姿态", "Preview poses")
                        },
                        color = PloomMuted, fontSize = 11.sp
                    )
                    AppIcon(UiGlyph.CHEVRON_RIGHT, tint = PloomMuted, size = 14.dp)
                }
            }
        }
    }
}

private class DeviceShellPainter(
    private val source: Painter,
    private val pose: DevicePose,
    color: DeviceBodyColor
) : Painter() {
    override val intrinsicSize: Size get() = source.intrinsicSize

    private val gradient = if (color.swatch == color.endSwatch) null else {
        val bottom = Color(color.endSwatch)
        val shellEnd = if (pose == DevicePose.CHARGING) 0.87f else 1f
        Brush.verticalGradient(0f to Color(color.swatch), shellEnd to bottom)
    }
    private val finish = tintMatrix(
        if (gradient == null) Color(color.swatch) else Color.White,
        if (color == DeviceBodyColor.GLACIER_WHITE) 14f else 0f
    )
    private val layerPaint = Paint()
    private var maskSize = Size.Unspecified
    private val shell = Path()

    override fun DrawScope.onDraw() {
        val fitted = size
        if (pose == DevicePose.CLOSED) {
            drawFinish(fitted)
            return
        }
        if (maskSize != fitted) updateMask(fitted)
        clipPath(shell) { drawFinish(fitted) }
        clipPath(shell, ClipOp.Difference) { with(source) { draw(fitted) } }
    }

    private fun DrawScope.drawFinish(fitted: Size) {
        if (gradient == null) {
            with(source) { draw(fitted, colorFilter = finish) }
        } else {
            drawIntoCanvas { canvas ->
                canvas.withSaveLayer(Rect(Offset.Zero, fitted), layerPaint) {
                    with(source) { draw(fitted, colorFilter = finish) }
                    drawRect(gradient, size = fitted, blendMode = BlendMode.Modulate)
                }
            }
        }
    }

    private fun tintMatrix(tint: Color, lift: Float): ColorFilter = ColorFilter.colorMatrix(
        ColorMatrix(floatArrayOf(
            0.213f * tint.red, 0.715f * tint.red, 0.072f * tint.red, 0f, lift,
            0.213f * tint.green, 0.715f * tint.green, 0.072f * tint.green, 0f, lift,
            0.213f * tint.blue, 0.715f * tint.blue, 0.072f * tint.blue, 0f, lift,
            0f, 0f, 0f, 1f, 0f
        ))
    )

    private fun updateMask(fitted: Size) {
        maskSize = fitted
        val x = fitted.width / 560f
        val y = fitted.height / 1753f
        shell.reset()
        shell.fillType = PathFillType.EvenOdd
        if (pose == DevicePose.CHARGING) {
            // Follow the bottom of the shell where it overlaps the USB-C plug.
            shell.moveTo(0f, 0f)
            shell.lineTo(fitted.width, 0f)
            shell.lineTo(fitted.width, 1523f * y)
            shell.lineTo(375f * x, 1523f * y)
            shell.lineTo(345f * x, 1538f * y)
            shell.lineTo(315f * x, 1549f * y)
            shell.lineTo(275f * x, 1555f * y)
            shell.lineTo(225f * x, 1546f * y)
            shell.lineTo(0f, 1546f * y)
            shell.close()
            shell.addRect(Rect(153f * x, 524f * y, 169f * x, 695f * y))
        } else {
            shell.addRect(Rect(0f, 0f, fitted.width, fitted.height))
            shell.addRect(Rect(141f * x, 538f * y, 155f * x, 714f * y))
        }
    }
}

@Composable
private fun batteryGlass(level: Int, tint: Color, moving: Boolean): Modifier {
    val wave = if (moving) rememberInfiniteTransition(label = "battery glass").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 2_600, easing = LinearEasing)),
        label = "liquid surface"
    ) else null

    return Modifier.drawWithCache {
        // The charging, open and closed artwork share these bounds and ContentScale.Fit.
        val imageScale = minOf(size.width / 560f, size.height / 1753f)
        if (imageScale <= 0f) return@drawWithCache onDrawWithContent { drawContent() }
        val imageOrigin = Offset((size.width - 560f * imageScale) / 2f, (size.height - 1753f * imageScale) / 2f)
        fun point(x: Float, y: Float) = imageOrigin + Offset(x, y) * imageScale

        val glass = Rect(point(143f, 760f), point(366f, 1446f))
        val rim = CornerRadius(glass.width * 0.39f)
        val aperture = Path().apply { addRoundRect(RoundRect(glass, rim)) }
        val dark = Color(0xFF181A20)
        val wall = Brush.horizontalGradient(
            0f to dark.copy(alpha = 0.81f),
            0.28f to dark.copy(alpha = 0.55f),
            0.7f to dark.copy(alpha = 0.63f),
            1f to dark.copy(alpha = 0.85f),
            startX = glass.left, endX = glass.right
        )
        val refraction = Brush.horizontalGradient(
            0f to Color.White.copy(alpha = 0.46f),
            0.11f to Color.White.copy(alpha = 0.12f),
            0.30f to Color.White.copy(alpha = 0f),
            0.81f to Color.White.copy(alpha = 0.03f),
            1f to Color.White.copy(alpha = 0.22f),
            startX = glass.left, endX = glass.right
        )
        val outline = Brush.linearGradient(
            0f to Color.White.copy(alpha = 0.85f),
            0.55f to Color.White.copy(alpha = 0.34f),
            1f to tint.copy(alpha = 0.68f),
            start = glass.topLeft, end = glass.bottomRight
        )

        val lightCenter = point(303f, 1040f)
        val lightRadius = minOf(430f * imageScale, size.width * 0.49f)
        val ambient = Brush.radialGradient(
            0f to tint.copy(alpha = 0.37f),
            0.55f to tint.copy(alpha = 0.18f),
            1f to tint.copy(alpha = 0f),
            center = lightCenter, radius = lightRadius
        )
        val fraction = (level / 100f).coerceIn(0f, 1f)
        val levelY = glass.bottom - glass.height * fraction
        val clearance = minOf(fraction, 1f - fraction) * glass.height
        val ripple = minOf(3.5.dp.toPx(), clearance * 0.58f)
        val liquid = Brush.verticalGradient(
            0f to tint.copy(alpha = 0.87f),
            0.44f to tint.copy(alpha = 0.67f),
            1f to tint.copy(alpha = 0.98f),
            startY = levelY - ripple, endY = glass.bottom
        )
        val liquidShape = Path()
        val surface = Path()
        val rimStroke = Stroke(width = 1.dp.toPx())
        val surfaceStroke = Stroke(width = 1.2.dp.toPx())

        onDrawWithContent {
            val phase = 2 * PI * (wave?.value ?: 0f)
            val sheen = (1f - cos(phase).toFloat()) * 0.5f
            scale(scaleX = 1f, scaleY = 1.6f, pivot = lightCenter) {
                drawCircle(ambient, lightRadius, lightCenter, alpha = 0.72f + 0.28f * sheen)
            }
            drawContent()

            clipPath(aperture) {
                drawRoundRect(wall, glass.topLeft, glass.size, rim)
                if (fraction > 0f) {
                    liquidShape.reset()
                    surface.reset()
                    for (segment in 0..20) {
                        val along = segment / 20f
                        val x = glass.left + glass.width * along
                        val angle = 2 * PI * along
                        val y = levelY + ripple * (
                            0.77f * sin(angle - phase).toFloat() +
                                0.17f * sin(2 * angle + phase).toFloat()
                            )
                        if (segment == 0) {
                            surface.moveTo(x, y)
                            liquidShape.moveTo(x, y)
                        } else {
                            surface.lineTo(x, y)
                            liquidShape.lineTo(x, y)
                        }
                    }
                    liquidShape.lineTo(glass.right, glass.bottom)
                    liquidShape.lineTo(glass.left, glass.bottom)
                    liquidShape.close()
                    drawPath(liquidShape, liquid)
                    drawPath(surface, Color.White, alpha = 0.64f, style = surfaceStroke)
                }
                drawRoundRect(refraction, glass.topLeft, glass.size, rim)
            }
            drawRoundRect(outline, glass.topLeft, glass.size, rim, style = rimStroke)
        }
    }
}
