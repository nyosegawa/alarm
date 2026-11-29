package com.nyosegawa.alarm.ui.ringing

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nyosegawa.alarm.ring.RingPayload
import com.nyosegawa.alarm.ui.Formats
import com.nyosegawa.alarm.ui.theme.AppTheme
import java.time.LocalDate
import kotlinx.coroutines.delay

@Composable
fun RingingScreen(payload: RingPayload, onStop: () -> Unit, onSnooze: () -> Unit) {
    val c = AppTheme.colors
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }
    val first = payload.events.first()
    val others = payload.events.drop(1)

    Column(
        Modifier
            .fillMaxSize()
            .background(c.background)
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 32.dp),
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(Formats.date(LocalDate.now()), color = c.heroMuted, fontSize = 15.sp)
            Text(Formats.time(now), color = c.ink, fontSize = 88.sp, lineHeight = 88.sp, fontWeight = FontWeight.ExtraBold)
        }

        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            PulsingBell()
        }

        Surface(shape = RoundedCornerShape(28.dp), color = c.surface, contentColor = c.ink, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(startsLabel(first.begin, first.allDay, now), color = c.accent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(first.title, fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(Formats.eventTimeRange(first.begin, first.end, first.allDay), color = c.heroMuted, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    if (first.location.isNotBlank()) {
                        Spacer(Modifier.width(16.dp))
                        Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = c.heroMuted, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(first.location, color = c.heroMuted, fontSize = 14.sp, maxLines = 1)
                    }
                }
                others.forEach { other ->
                    Text(
                        "ほかに ${Formats.time(other.begin)} から「${other.title}」",
                        color = c.heroMuted,
                        fontSize = 13.sp,
                    )
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        Button(
            onClick = onStop,
            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
            shape = RoundedCornerShape(34.dp),
            modifier = Modifier.fillMaxWidth().height(68.dp),
        ) {
            Text("止める", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = onSnooze,
            border = BorderStroke(1.5.dp, c.outline),
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) {
            Text("5分後にもう一度鳴らす", color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        }
    }
}

private fun startsLabel(begin: Long, allDay: Boolean, now: Long): String = when {
    allDay -> "今日は終日の予定があります"
    begin <= now -> "始まっています"
    else -> "${Formats.remaining(begin - now)}後に始まります"
}

@Composable
private fun PulsingBell() {
    val c = AppTheme.colors
    val transition = rememberInfiniteTransition(label = "ring")
    val rings = (0 until 3).map { index ->
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(2400, delayMillis = index * 800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "ring$index",
        )
    }
    val swing by transition.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 1600
                0f at 0
                14f at 160 using FastOutSlowInEasing
                -12f at 320
                9f at 480
                -6f at 640
                0f at 800
            },
        ),
        label = "swing",
    )
    Box(Modifier.size(220.dp), contentAlignment = Alignment.Center) {
        rings.forEach { progress ->
            val p = progress.value
            Box(
                Modifier
                    .size(220.dp)
                    .graphicsLayer {
                        val scale = 0.55f + 0.7f * p
                        scaleX = scale
                        scaleY = scale
                        alpha = 0.55f * (1f - p)
                    }
                    .border(2.dp, c.accent, CircleShape),
            )
        }
        Box(
            Modifier.size(112.dp).background(c.accent, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.Notifications,
                contentDescription = null,
                tint = c.onAccent,
                modifier = Modifier.size(52.dp).graphicsLayer { rotationZ = swing },
            )
        }
    }
}
