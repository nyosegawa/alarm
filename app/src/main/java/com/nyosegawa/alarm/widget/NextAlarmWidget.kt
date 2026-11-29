package com.nyosegawa.alarm.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.nyosegawa.alarm.MainActivity
import com.nyosegawa.alarm.data.AlarmStore
import com.nyosegawa.alarm.data.UpcomingAlarm
import com.nyosegawa.alarm.ui.Formats

/** Home screen widget built from the upcoming list the scheduler saves. */
class NextAlarmWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Responsive(setOf(SMALL, WIDE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val upcoming = AlarmStore.get(context).upcoming()
        provideContent { Content(upcoming) }
    }

    @Composable
    private fun Content(upcoming: List<UpcomingAlarm>) {
        val wide = LocalSize.current.width >= WIDE.width
        val root = GlanceModifier
            .fillMaxSize()
            .cornerRadius(28.dp)
            .clickable(actionStartActivity<MainActivity>())
        if (wide) Wide(upcoming, root) else Small(upcoming.firstOrNull(), root)
    }

    @Composable
    private fun Small(next: UpcomingAlarm?, modifier: GlanceModifier) {
        Column(modifier.background(INK).padding(16.dp)) {
            Text("次のアラーム", style = TextStyle(color = ColorProvider(HERO_ACCENT), fontSize = 12.sp, fontWeight = FontWeight.Bold))
            Spacer(GlanceModifier.defaultWeight())
            if (next == null) {
                Text("予定なし", style = TextStyle(color = ColorProvider(WHITE), fontSize = 20.sp, fontWeight = FontWeight.Bold))
            } else {
                Text(Formats.time(next.alarmAt), style = TextStyle(color = ColorProvider(WHITE), fontSize = 40.sp, fontWeight = FontWeight.Bold))
                Spacer(GlanceModifier.defaultWeight())
                Text(next.title, maxLines = 1, style = TextStyle(color = ColorProvider(WHITE), fontSize = 14.sp, fontWeight = FontWeight.Bold))
                Text(detail(next), maxLines = 1, style = TextStyle(color = ColorProvider(HERO_MUTED), fontSize = 12.sp))
            }
        }
    }

    @Composable
    private fun Wide(upcoming: List<UpcomingAlarm>, modifier: GlanceModifier) {
        val next = upcoming.firstOrNull()
        Row(modifier.background(SURFACE).padding(16.dp)) {
            Column(
                GlanceModifier.width(124.dp).fillMaxHeight().cornerRadius(20.dp).background(ACCENT_CONTAINER).padding(14.dp),
            ) {
                Text("次のアラーム", style = TextStyle(color = ColorProvider(ON_ACCENT_CONTAINER), fontSize = 12.sp, fontWeight = FontWeight.Bold))
                Spacer(GlanceModifier.defaultWeight())
                Text(
                    next?.let { Formats.time(it.alarmAt) } ?: "--:--",
                    style = TextStyle(color = ColorProvider(ON_ACCENT_CONTAINER), fontSize = 32.sp, fontWeight = FontWeight.Bold),
                )
                Spacer(GlanceModifier.defaultWeight())
                Text(
                    next?.title ?: "予定なし",
                    maxLines = 1,
                    style = TextStyle(color = ColorProvider(ON_ACCENT_CONTAINER), fontSize = 12.sp, fontWeight = FontWeight.Medium),
                )
            }
            Spacer(GlanceModifier.width(14.dp))
            Column(GlanceModifier.defaultWeight().fillMaxHeight()) {
                Text("このあと鳴る予定", style = TextStyle(color = ColorProvider(MUTED), fontSize = 12.sp, fontWeight = FontWeight.Bold))
                Spacer(GlanceModifier.height(8.dp))
                if (upcoming.isEmpty()) {
                    Text("アラームはありません", style = TextStyle(color = ColorProvider(MUTED), fontSize = 13.sp))
                }
                upcoming.take(3).forEach { item ->
                    Row(GlanceModifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (item.allDay) "終日" else Formats.time(item.begin),
                            style = TextStyle(color = ColorProvider(INK), fontSize = 14.sp, fontWeight = FontWeight.Bold),
                            modifier = GlanceModifier.width(48.dp),
                        )
                        Text(item.title, maxLines = 1, style = TextStyle(color = ColorProvider(INK), fontSize = 14.sp))
                    }
                }
            }
        }
    }

    private fun detail(item: UpcomingAlarm): String =
        if (item.allDay) "終日の予定" else "${Formats.time(item.begin)} から"

    companion object {
        private val SMALL = DpSize(110.dp, 110.dp)
        private val WIDE = DpSize(250.dp, 110.dp)

        private val INK = Color(0xFF10131A)
        private val WHITE = Color(0xFFFFFFFF)
        private val SURFACE = Color(0xFFFFFFFF)
        private val MUTED = Color(0xFF5B6270)
        private val HERO_ACCENT = Color(0xFFFFB38A)
        private val HERO_MUTED = Color(0xFFC9CED8)
        private val ACCENT_CONTAINER = Color(0xFFFFE8DC)
        private val ON_ACCENT_CONTAINER = Color(0xFF7C2D12)

        suspend fun updateAll(context: Context) {
            runCatching { NextAlarmWidget().updateAll(context) }
        }
    }
}

class NextAlarmWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NextAlarmWidget()
}
