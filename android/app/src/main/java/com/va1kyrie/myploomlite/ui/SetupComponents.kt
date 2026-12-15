package com.va1kyrie.myploomlite.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.va1kyrie.myploomlite.R
import com.va1kyrie.myploomlite.core.s
import com.va1kyrie.myploomlite.ui.theme.PloomBg
import com.va1kyrie.myploomlite.ui.theme.PloomGold
import com.va1kyrie.myploomlite.ui.theme.PloomMuted
import com.va1kyrie.myploomlite.ui.theme.PloomRed
import com.va1kyrie.myploomlite.ui.theme.PloomSurface
import com.va1kyrie.myploomlite.ui.theme.PloomText

@Composable
internal fun SetupScaffold(
    header: String,
    onBack: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    scrollState: ScrollState = rememberScrollState(),
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(Modifier.fillMaxSize().background(PloomBg).systemBarsPadding().imePadding()) {
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 540.dp)
                .fillMaxWidth()
                .fillMaxHeight()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (onBack != null) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .background(PloomSurface, RoundedCornerShape(14.dp))
                    ) {
                        AppIcon(UiGlyph.CHEVRON_LEFT, tint = PloomText, size = 19.dp,
                            contentDescription = s("返回", "Back"))
                    }
                } else {
                    SetupIcon(UiGlyph.DEVICE)
                }
                Text(
                    header,
                    modifier = Modifier.weight(1f),
                    color = PloomMuted,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                trailing?.invoke()
            }
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(start = 22.dp, top = 14.dp, end = 22.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                content = content
            )
            if (footer != null) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(PloomText.copy(alpha = 0.08f)))
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    content = footer
                )
            }
        }
    }
}

@Composable
internal fun SetupHeading(title: String, description: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            title,
            modifier = Modifier.semantics { heading() },
            color = PloomText,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold
        )
        description?.let {
            Text(it, color = PloomMuted, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
internal fun SetupProgress(current: Int, total: Int) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            s("第 $current 步，共 $total 步", "Step $current of $total"),
            color = PloomMuted,
            style = MaterialTheme.typography.labelMedium
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(total) { index ->
                Box(
                    Modifier.weight(1f).height(3.dp).clip(CircleShape).background(
                        when {
                            index + 1 == current -> PloomGold
                            index < current -> PloomGold.copy(alpha = 0.40f)
                            else -> PloomText.copy(alpha = 0.12f)
                        }
                    )
                )
            }
        }
    }
}

@Composable
internal fun SetupPanel(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(19.dp)
    Column(
        modifier.fillMaxWidth().clip(shape).background(PloomSurface)
            .border(1.dp, PloomText.copy(alpha = 0.10f), shape)
            .padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content
    )
}

@Composable
internal fun SetupIcon(glyph: UiGlyph, tint: Color = PloomGold) {
    Box(
        Modifier.size(36.dp).background(tint.copy(alpha = 0.13f), RoundedCornerShape(11.dp)),
        contentAlignment = Alignment.Center
    ) {
        AppIcon(glyph, tint = tint, size = 18.dp)
    }
}

@Composable
internal fun SetupInfoRow(
    glyph: UiGlyph,
    title: String,
    detail: String,
    warning: Boolean = false
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SetupIcon(glyph, tint = if (warning) PloomRed else PloomGold)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = PloomText, style = MaterialTheme.typography.titleSmall)
            Text(detail, color = PloomMuted, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
internal fun SetupTextAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    glyph: UiGlyph? = null
) {
    Row(
        modifier.clip(RoundedCornerShape(9.dp)).clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        glyph?.let { AppIcon(it, tint = PloomGold, size = 16.dp) }
        Text(text, color = PloomGold, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
internal fun SetupInstructionList(lines: List<String>) {
    SetupPanel {
        lines.forEachIndexed { index, instruction ->
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    Modifier.size(24.dp).background(PloomGold.copy(alpha = 0.12f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text("${index + 1}", color = PloomGold, style = MaterialTheme.typography.labelMedium)
                }
                Text(
                    instruction, Modifier.weight(1f).padding(top = 2.dp),
                    color = PloomText, style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
internal fun SetupProductPanel(detail: String) {
    val accent = PloomGold
    val shape = RoundedCornerShape(22.dp)
    Box(
        Modifier.fillMaxWidth().height(158.dp).clip(shape)
            .background(PloomSurface).border(1.dp, PloomText.copy(alpha = 0.10f), shape)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width * 0.78f, size.height * 0.52f)
            drawCircle(
                brush = Brush.radialGradient(listOf(accent.copy(alpha = 0.21f), Color.Transparent),
                    center, size.height * 0.73f),
                radius = size.height * 0.73f,
                center = center
            )
            listOf(0.37f, 0.49f).forEach { ring ->
                drawCircle(accent.copy(alpha = 0.20f), size.height * ring, center, style = Stroke(1.dp.toPx()))
            }
        }
        Image(
            painterResource(R.drawable.ploom_closed),
            contentDescription = null,
            modifier = Modifier.align(Alignment.CenterEnd).width(110.dp).fillMaxHeight()
                .padding(end = 35.dp, top = 9.dp, bottom = 9.dp)
                .graphicsLayer { rotationZ = 10f }
        )
        Column(
            Modifier.align(Alignment.CenterStart).fillMaxWidth(0.57f).padding(horizontal = 17.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("Ploom AURA", color = PloomText, style = MaterialTheme.typography.titleLarge)
            Text(detail, color = PloomMuted, fontSize = 12.sp, lineHeight = 18.sp)
        }
    }
}
