package com.va1kyrie.myploomlite.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.va1kyrie.myploomlite.ui.theme.PloomText

enum class UiGlyph(internal val outline: String) {
    DEVICE("M10,3 H14 C16,3 17,4.4 17,6.4 V18.2 C17,20 15.8,21 14,21 H10 C8.2,21 7,20 7,18.2 V6.4 C7,4.4 8,3 10,3 Z M7.2,7 H16.8 M12,10.6 V13.2"),
    HEAT("M12.6,3 C14,6.5 18.7,9.4 18.7,14 C18.7,18.3 15.9,21 12,21 C8.1,21 5.2,18.3 5.2,14.5 C5.2,12 6.5,9.8 8.8,8.1 C9,10.1 9.7,10.9 10.4,11.4 C12.2,9.5 13.4,6.8 12.6,3 Z M12,20.7 C10.5,20 9.6,18.9 9.7,17.4 C9.8,16.3 10.8,15.4 12.1,14 C13.4,15.3 14.3,16.4 14.3,17.6 C14.3,19 13.2,20.1 12,20.7"),
    CHART("M4,4 V18 C4,19.1 4.9,20 6,20 H20 M8,16 V12 M12,16 V8.5 M16,16 V11 M20,16 V5"),
    SETTINGS("M9.8,3 H14.2 L14.7,5.5 L16.2,6.4 L18.6,5.7 L20.8,9.5 L18.9,11.2 V12.8 L20.8,14.5 L18.6,18.3 L16.2,17.6 L14.7,18.5 L14.2,21 H9.8 L9.3,18.5 L7.8,17.6 L5.4,18.3 L3.2,14.5 L5.1,12.8 V11.2 L3.2,9.5 L5.4,5.7 L7.8,6.4 L9.3,5.5 Z M14.7,12 A2.7,2.7 0 1,1 9.3,12 A2.7,2.7 0 1,1 14.7,12 Z"),
    BATTERY("M4.5,7 H17.5 A2,2 0 0,1 19.5,9 V15 A2,2 0 0,1 17.5,17 H4.5 A2,2 0 0,1 2.5,15 V9 A2,2 0 0,1 4.5,7 Z M22,10 V14 M6,12 H13"),
    BLUETOOTH("M8,7 L17,16 L12,21 V3 L17,8 L8,17"),
    VIBRATION("M9,5 H15 A2,2 0 0,1 17,7 V17 A2,2 0 0,1 15,19 H9 A2,2 0 0,1 7,17 V7 A2,2 0 0,1 9,5 Z M4.1,7.8 Q1.4,12 4.1,16.2 M19.9,7.8 Q22.6,12 19.9,16.2 M11,16 H13"),
    PALETTE("M12,3 C7,3 3,6.8 3,11.9 C3,16.6 7.1,20.8 11.7,21 C13.2,21.1 14,20.2 14,19.2 C14,18.2 13.2,17.6 13.2,16.7 C13.2,15.8 13.9,15.2 14.8,15.2 H17.1 C19.4,15.2 21,13.7 21,11.5 C21,6.8 17,3 12,3 Z M7.2,11 H7.4 M10.1,7.5 H10.3 M14.3,7.6 H14.5 M17.2,10.5 H17.4"),
    INFO("M21,12 A9,9 0 1,1 3,12 A9,9 0 1,1 21,12 Z M12,11 V16 M12,7.8 V7.9"),
    REFRESH("M19.9,9 A8.5,8.5 0 0,0 5.4,6.7 L4.2,8 M4,4.2 V8.5 H8.3 M4.1,15 A8.5,8.5 0 0,0 18.6,17.3 L19.8,16 M20,19.8 V15.5 H15.7"),
    CHEVRON_RIGHT("M9.2,5.4 L15.8,12 L9.2,18.6"),
    CHEVRON_LEFT("M14.8,5.4 L8.2,12 L14.8,18.6"),
    BOOK("M12,6 C9.3,3.9 6.1,4 3.5,4.8 V18 C6.2,17.2 9.2,17.5 12,20 C14.8,17.5 17.8,17.2 20.5,18 V4.8 C17.9,4 14.7,3.9 12,6 Z M12,6 V20"),
    SHIELD("M12,3 L19.6,6 V11.7 C19.6,16 16.6,19 12,21 C7.4,19 4.4,16 4.4,11.7 V6 Z M8.7,11.9 L10.9,14.1 L15.3,9.7"),
    BELL("M18,9.5 A6,6 0 0,0 6,9.5 C6,14.7 3.7,15.3 3.7,17 H20.3 C20.3,15.3 18,14.7 18,9.5 Z M9.8,20 A2.4,2.4 0 0,0 14.2,20"),
    GLOBE("M21,12 A9,9 0 1,1 3,12 A9,9 0 1,1 21,12 Z M3.5,12 H20.5 M12,3 C9.5,5.5 8.5,8.4 8.5,12 C8.5,15.6 9.5,18.5 12,21 C14.5,18.5 15.5,15.6 15.5,12 C15.5,8.4 14.5,5.5 12,3"),
    TOOLS("M14.2,4.4 A5.2,5.2 0 0,0 7.5,10.6 L3.8,14.4 A2.5,2.5 0 0,0 7.4,18 L11.2,14.2 A5.2,5.2 0 0,0 17.6,7.7 L14.6,10.3 L11.8,7.5 Z M13.7,16.2 L17.7,20.2 A1.8,1.8 0 0,0 20.2,17.7 L17.1,14.6"),
    USB("M12,21 V4 M9.5,6.5 L12,4 L14.5,6.5 M12,15 L7,10 V8 M12,17 L17,12 V10 M6.9,6.7 H7.1 M16.7,9.4 H17.3"),
    CHECK("M5,12.4 L9.7,17 L19.2,7.1"),
    CLOSE("M6.2,6.2 L17.8,17.8 M17.8,6.2 L6.2,17.8"),
    LINK("M10,15 L14,9 M8.7,16.5 L7.5,18.3 A3,3 0 1,1 2.6,14.9 L5.3,11 A3,3 0 0,1 9.6,10.3 M15.3,7.5 L16.5,5.7 A3,3 0 1,1 21.4,9.1 L18.7,13 A3,3 0 0,1 14.4,13.7"),
    POWER("M12,3 V11.5 M7.2,6.8 A8,8 0 1,0 16.8,6.8"),
    ALERT("M21,12 A9,9 0 1,1 3,12 A9,9 0 1,1 21,12 Z M12,7.5 V12.6 M12,16.1 V16.2"),
    PLAY("M8,5.3 L18.6,12 L8,18.7 Z"),
    CLOCK("M21,12 A9,9 0 1,1 3,12 A9,9 0 1,1 21,12 Z M12,7 V12 L15.6,14.5"),
    FIRMWARE("M7,7 H17 V17 H7 Z M9,3.5 V7 M15,3.5 V7 M9,17 V20.5 M15,17 V20.5 M3.5,9 H7 M3.5,15 H7 M17,9 H20.5 M17,15 H20.5 M12,10 V14 M10,12 H14")
}

@Composable
fun AppIcon(
    glyph: UiGlyph,
    modifier: Modifier = Modifier,
    tint: Color = PloomText,
    size: Dp = 22.dp,
    contentDescription: String? = null
) {
    val outline = remember(glyph) { PathParser().parsePathString(glyph.outline).toPath() }
    val descriptionModifier = if (contentDescription == null) Modifier else Modifier.semantics {
        this.contentDescription = contentDescription
    }
    Canvas(modifier.size(size).then(descriptionModifier)) {
        scale(this.size.width / 24f, this.size.height / 24f, pivot = Offset.Zero) {
            drawPath(outline, tint, style = Stroke(1.65f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
