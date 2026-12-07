package com.bassma.attendance

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.List
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalDateTime

@Composable
fun HomeScreen(
    state: AppState,
    sound: SoundManager,
    onAct: (Act) -> Unit,
    onReport: () -> Unit,
    onEditToday: () -> Unit,
    onJobs: () -> Unit
) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(1000)
        }
    }

    val active = state.activeShift
    val today = now.toLocalDate()
    val todays = state.shiftsOn(today)
    val disp = active ?: todays.lastOrNull()
    val nowMs = System.currentTimeMillis()
    val lastBreak = disp?.breaks?.lastOrNull()
    val todayOt = overtimeByShift(todays, nowMs)
    val todayOtTotal = todayOt.values.sum()

    val inSub = when {
        active != null -> fmtT(active.start)
        todays.isNotEmpty() -> "وردية جديدة"
        else -> "--:--"
    }
    val leaveSub = lastBreak?.let { fmtT(it.start) } ?: "--:--"
    val backSub = lastBreak?.end?.let { fmtT(it) } ?: "--:--"
    val outSub = disp?.end?.let { fmtT(it) } ?: "--:--"

    val jobId = active?.jobId ?: state.selectedJobId
    var menu by remember { mutableStateOf(false) }

    val pulse by rememberInfiniteTransition(label = "rings").animateFloat(
        initialValue = 0.10f,
        targetValue = 0.42f,
        animationSpec = infiniteRepeatable(tween(2800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse"
    )

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(C.Bg2, C.Bg)))
    ) {
        // حلقات ذهبية خافتة تشبه بصمة / قوس معبد
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(360.dp)
                .align(Alignment.TopCenter)
        ) {
            val c = Offset(size.width / 2f, size.height * 0.52f)
            for (i in 1..8) {
                val r = size.width * 0.065f * i
                drawArc(
                    color = C.Gold.copy(alpha = (pulse * (1f - i / 10f)).coerceIn(0f, 1f)),
                    startAngle = 195f + i * 9f,
                    sweepAngle = 255f,
                    useCenter = false,
                    topLeft = Offset(c.x - r, c.y - r),
                    size = Size(r * 2, r * 2),
                    style = Stroke(width = 3.5f, cap = StrokeCap.Round)
                )
            }
        }

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            // الشريط العلوي
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("بصمة الدوام", color = C.Gold, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onEditToday) {
                    Icon(Icons.Filled.DateRange, contentDescription = "تعديل اليوم", tint = C.Text)
                }
                IconButton(onClick = onReport) {
                    Icon(Icons.Filled.List, contentDescription = "التقرير", tint = C.Text)
                }
            }

            Spacer(Modifier.height(18.dp))

            // الساعة
            Text(
                androidx.compose.ui.text.buildAnnotatedString {
                    append(now.format(java.time.format.DateTimeFormatter.ofPattern("h:mm:ss", US)))
                    withStyle(androidx.compose.ui.text.SpanStyle(fontSize = 24.sp)) {
                        append(if (now.hour < 12) " ص" else " م")
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                style = TextStyle(
                    color = C.Text,
                    fontSize = 62.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    shadow = Shadow(C.Gold.copy(alpha = 0.55f), blurRadius = 36f)
                )
            )
            Text(
                "${dayName(today)}  ${fmtD(today)}",
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                color = C.Muted,
                fontSize = 17.sp
            )

            Spacer(Modifier.height(14.dp))

            // العمل + الحالة
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(C.StoneHi)
                            .border(1.dp, C.Gold.copy(alpha = 0.6f), RoundedCornerShape(50))
                            .clickable { menu = true }
                            .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("العمل: ${state.jobName(jobId)}", color = C.Text, fontSize = 15.sp)
                        Icon(Icons.Filled.ArrowDropDown, null, tint = C.Gold)
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        state.jobs.forEach { j ->
                            DropdownMenuItem(
                                text = { Text((if (j.id == jobId) "✓  " else "") + j.name) },
                                enabled = active == null,
                                onClick = { state.selectJob(j.id); menu = false }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("＋  إدارة الأعمال", color = C.Gold) },
                            onClick = { menu = false; onJobs() }
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            val status = when {
                active == null -> "خارج الدوام"
                active.onBreak -> "في مغادرة منذ ${fmtT(active.breaks.last().start)}"
                else -> "على رأس العمل منذ ${fmtT(active.start)}  •  ${fmtHM(active.workedMillis(nowMs))}"
            }
            val statusColor = when {
                active == null -> C.Muted
                active.onBreak -> C.Amber
                else -> C.Green
            }
            Text(
                status,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                color = statusColor,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(Modifier.height(18.dp))

            // الأزرار الأربعة (دخول | خروج) / (مغادرة | عودة)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ActionCard("دخول", "🏛️", inSub, C.Green, active == null, Modifier.weight(1f)) { onAct(Act.IN) }
                ActionCard("خروج", "🚪", outSub, C.Red, active != null, Modifier.weight(1f)) { onAct(Act.OUT) }
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ActionCard(
                    "مغادرة", "🚶", leaveSub, C.Amber,
                    active != null && !active.onBreak, Modifier.weight(1f)
                ) { onAct(Act.LEAVE) }
                ActionCard(
                    "عودة", "↩️", backSub, C.Sky,
                    active?.onBreak == true, Modifier.weight(1f)
                ) { onAct(Act.BACK) }
            }

            Spacer(Modifier.height(22.dp))

            // سجل اليوم
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("سجل اليوم", color = C.Gold, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                if (todays.isNotEmpty()) {
                    Text(
                        "الإجمالي: ${fmtHM(todays.sumOf { it.workedMillis(nowMs) })}",
                        color = C.Text,
                        fontSize = 15.sp
                    )
                }
            }
            if (todayOtTotal > 0) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "ساعات إضافية اليوم (بعد 8 ساعات): ${fmtHM(todayOtTotal)}",
                    color = C.Amber, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Start
                )
            }
            Spacer(Modifier.height(8.dp))
            if (todays.isEmpty()) {
                Text("لا توجد ورديات اليوم بعد", color = C.Muted, fontSize = 15.sp)
            } else {
                todays.forEachIndexed { i, s ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(C.Stone)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (state.jobs.size > 1) state.jobName(s.jobId) else "وردية ${i + 1}",
                                color = C.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "${fmtT(s.start)} – ${if (s.isOpen) "..." else fmtT(s.end)}",
                                color = C.Muted, fontSize = 14.sp
                            )
                        }
                        Text(
                            fmtHM(s.workedMillis(nowMs)),
                            color = if (s.isOpen) C.Green else C.Gold,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Text(
                "أخطأت؟ استخدم زر تعديل اليوم في الأعلى",
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                color = C.Muted,
                fontSize = 14.sp
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
fun ActionCard(
    label: String,
    emoji: String,
    sub: String,
    color: Color,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val a by animateFloatAsState(if (enabled) 1f else 0.38f, label = "enabled")
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier
            .height(150.dp)
            .alpha(a)
            .clip(shape)
            .background(Brush.linearGradient(listOf(color.copy(alpha = 0.26f), C.Stone)))
            .border(1.6.dp, color.copy(alpha = if (enabled) 0.95f else 0.3f), shape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(emoji, fontSize = 34.sp)
            Spacer(Modifier.height(6.dp))
            Text(label, color = color, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(1.dp))
            Text(sub, color = C.Text.copy(alpha = 0.8f), fontSize = 15.sp)
        }
    }
}
