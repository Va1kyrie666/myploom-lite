package com.va1kyrie.myploomlite.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.va1kyrie.myploomlite.core.AppCore
import com.va1kyrie.myploomlite.core.Lang
import com.va1kyrie.myploomlite.core.UsageDay
import com.va1kyrie.myploomlite.core.s
import com.va1kyrie.myploomlite.ui.theme.PloomBg
import com.va1kyrie.myploomlite.ui.theme.PloomGold
import com.va1kyrie.myploomlite.ui.theme.PloomMuted
import com.va1kyrie.myploomlite.ui.theme.PloomSurfaceHigh
import com.va1kyrie.myploomlite.ui.theme.PloomText
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ShortDate = DateTimeFormatter.ofPattern("M/d", Locale.ROOT)
private val ChineseDate = DateTimeFormatter.ofPattern("M月d日 EEEE", Locale.SIMPLIFIED_CHINESE)
private val EnglishDate = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH)

@Composable
fun WeeklyUsageScreen() {
    LaunchedEffect(Unit) { AppCore.refreshWeeklyUsage() }
    val days = AppCore.state.weeklyUsage
    val total = days.sumOf { it.sessions.toLong() }
    val dateFormatter = if (Lang.en) EnglishDate else ChineseDate

    Column(
        Modifier.fillMaxSize().background(PloomBg).verticalScroll(rememberScrollState())
    ) {
        ScreenHeader(s("使用统计", "Usage"))
        Column(
            Modifier.padding(start = 20.dp, top = 4.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(s("最近 7 天", "Last 7 days"), color = PloomMuted, fontSize = 12.sp)
                            Text(
                                total.toString(), color = PloomText, fontWeight = FontWeight.Medium,
                                fontFamily = FontFamily.Monospace, fontSize = 42.sp, lineHeight = 49.sp
                            )
                            Text(s("已完成加热", "Completed heat sessions"), color = PloomMuted, fontSize = 12.sp)
                        }
                        Box(
                            Modifier.size(46.dp).background(PloomGold.copy(alpha = 0.1f), RoundedCornerShape(15.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            AppIcon(UiGlyph.CHART, tint = PloomGold, size = 24.dp)
                        }
                    }
                    WeeklyBarChart(days, dateFormatter)
                    if (total == 0L) {
                        Text(
                            s("暂无本机记录。蓝牙连接期间收到完整的使用会话后，统计会从当天开始累计。",
                                "No sessions recorded on this phone. A complete session received over Bluetooth counts toward that day."),
                            color = PloomMuted, style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(s("每日明细", "Daily breakdown"), color = PloomText, style = MaterialTheme.typography.titleMedium)
                SectionCard {
                    Column {
                        days.asReversed().forEachIndexed { index, day ->
                            if (index > 0) Divider()
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 42.dp)
                                    .semantics(mergeDescendants = true) {}.padding(vertical = 7.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    day.date.format(dateFormatter), Modifier.weight(1f),
                                    color = PloomText, fontSize = 13.sp, lineHeight = 18.sp
                                )
                                Text(
                                    sessionCount(day.sessions.toLong()),
                                    color = if (day.sessions == 0) PloomMuted else PloomGold,
                                    fontSize = 13.sp, fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklyBarChart(days: List<UsageDay>, dateFormatter: DateTimeFormatter) {
    if (days.isEmpty()) return
    val maximum = days.maxOf { it.sessions }.coerceAtLeast(1).toFloat()
    val chartSummary = days.joinToString(s("，", ", ")) {
        "${it.date.format(dateFormatter)} ${sessionCount(it.sessions.toLong())}"
    }
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = chartSummary },
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        days.forEachIndexed { index, day ->
            val today = index == days.lastIndex
            val shape = RoundedCornerShape(6.dp)
            Column(
                Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    day.sessions.toString(),
                    color = if (day.sessions > 0) PloomText else PloomMuted,
                    fontFamily = FontFamily.Monospace, fontSize = 11.sp
                )
                Box(
                    Modifier.fillMaxWidth(0.68f).height(76.dp).clip(shape).background(PloomSurfaceHigh),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    if (day.sessions > 0) {
                        Box(
                            Modifier.fillMaxWidth().fillMaxHeight(day.sessions / maximum)
                                .background(if (today) PloomGold else PloomGold.copy(alpha = 0.64f), shape)
                        )
                    }
                }
                Text(
                    if (today) s("今天", "Today") else day.date.format(ShortDate),
                    color = if (today) PloomGold else PloomMuted, fontSize = 10.sp, maxLines = 1
                )
            }
        }
    }
}

private fun sessionCount(count: Long): String =
    s("$count 次", if (count == 1L) "1 session" else "$count sessions")
