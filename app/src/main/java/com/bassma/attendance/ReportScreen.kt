package com.bassma.attendance

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth

private fun monthShifts(state: AppState, month: YearMonth, filter: String?): List<Shift> =
    state.shifts
        .filter { YearMonth.from(it.date()) == month && (filter == null || it.jobId == filter) }
        .sortedBy { it.start }

private data class Totals(val days: Int, val millis: Long, val overtime: Long)

private fun totals(list: List<Shift>): Totals {
    val closed = list.filter { !it.isOpen }
    val openDates = list.filter { it.isOpen }.map { it.date() }.toSet()
    val days = closed.map { it.date() }.toSet().minus(openDates).size
    val ot = overtimeByShift(list).values.sum()
    return Totals(days, closed.sumOf { it.workedMillis() }, ot)
}

private fun reportText(state: AppState, month: YearMonth, list: List<Shift>): String {
    val ots = overtimeByShift(list)
    val sb = StringBuilder()
    sb.append("التقرير الشهري ${month.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM", US))}\n")
    list.forEach { s ->
        val d = s.date()
        sb.append("${dayName(d)} ${fmtD(d)}")
        if (state.jobs.size > 1) sb.append(" | ${state.jobName(s.jobId)}")
        sb.append(" | دخول ${fmtT(s.start)}")
        s.breaks.forEach { b -> sb.append(" | مغادرة ${fmtT(b.start)} عودة ${fmtT(b.end)}") }
        sb.append(" | خروج ${fmtT(s.end)} | ${fmtHM(s.workedMillis())}")
        val o = ots[s.id] ?: 0L
        if (o > 0) sb.append(" | إضافي ${fmtHM(o)}")
        sb.append("\n")
    }
    val t = totals(list)
    sb.append("أيام مكتملة: ${t.days} — إجمالي الساعات: ${fmtHM(t.millis)}")
    sb.append("\nالساعات الإضافية (بعد 8 ساعات يوميًا): ${fmtHM(t.overtime)}")
    return sb.toString()
}

@Composable
fun ReportScreen(state: AppState, onBack: () -> Unit, onEdit: (LocalDate) -> Unit) {
    val ctx = LocalContext.current
    var month by remember { mutableStateOf(YearMonth.now()) }
    var filter by remember { mutableStateOf<String?>(null) }
    val list = monthShifts(state, month, filter)
    val t = totals(list)
    val ots = overtimeByShift(list)

    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(C.Bg2, C.Bg)))
    ) {
        // الشريط العلوي
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "رجوع", tint = C.Text)
            }
            Text("التقرير الشهري", color = C.Gold, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            IconButton(onClick = {
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("report", reportText(state, month, list)))
                Toast.makeText(ctx, "تم نسخ التقرير", Toast.LENGTH_SHORT).show()
            }) { Text("📋", fontSize = 20.sp) }
            IconButton(onClick = {
                val i = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, reportText(state, month, list))
                }
                ctx.startActivity(Intent.createChooser(i, "مشاركة التقرير"))
            }) { Icon(Icons.Filled.Share, "مشاركة", tint = C.Text) }
            IconButton(onClick = { onEdit(LocalDate.now()) }) {
                Icon(Icons.Filled.Add, "إضافة", tint = C.Gold)
            }
        }

        // تنقّل الشهر
        Row(
            Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { month = month.minusMonths(1) }) {
                Icon(Icons.Filled.KeyboardArrowRight, "الشهر السابق", tint = C.Text)
            }
            Text(
                month.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM", US)),
                color = C.Text, fontSize = 24.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 18.dp)
            )
            IconButton(onClick = { month = month.plusMonths(1) }) {
                Icon(Icons.Filled.KeyboardArrowLeft, "الشهر التالي", tint = C.Text)
            }
        }

        // فلتر الأعمال
        if (state.jobs.size > 1) {
            LazyRow(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item { JobChip("الكل", filter == null) { filter = null } }
                items(state.jobs) { j -> JobChip(j.name, filter == j.id) { filter = j.id } }
            }
        }

        Spacer(Modifier.height(8.dp))
        TableRow(header = true, "اليوم", "التاريخ", "الدخول", "مغادرة", "عودة", "الخروج", "المدة")
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.Muted.copy(alpha = 0.5f)))

        if (list.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("لا توجد سجلات في هذا الشهر", color = C.Muted, fontSize = 16.sp)
            }
        } else {
            LazyColumn(Modifier.weight(1f)) {
                items(list, key = { it.id }) { s ->
                    val d = s.date()
                    Column(Modifier.clickable { onEdit(d) }) {
                        TableRow(
                            header = false,
                            dayName(d),
                            fmtD(d),
                            fmtT(s.start),
                            if (s.breaks.isEmpty()) "-" else s.breaks.joinToString("\n") { fmtT(it.start) },
                            if (s.breaks.isEmpty()) "-" else s.breaks.joinToString("\n") { if (it.end == null) "-" else fmtT(it.end) },
                            if (s.isOpen) "-" else fmtT(s.end),
                            if (s.isOpen) "..." else fmtHM(s.workedMillis()) +
                                ((ots[s.id] ?: 0L).takeIf { it > 0 }?.let { "\n+" + fmtHM(it) } ?: "")
                        )
                        if (state.jobs.size > 1) {
                            Text(
                                state.jobName(s.jobId),
                                color = C.Gold.copy(alpha = 0.8f),
                                fontSize = 12.sp,
                                modifier = Modifier.padding(start = 14.dp, bottom = 4.dp)
                            )
                        }
                        Box(Modifier.fillMaxWidth().height(1.dp).background(C.Muted.copy(alpha = 0.25f)))
                    }
                }
            }
        }

        // الإجماليات
        Column(
            Modifier
                .fillMaxWidth()
                .background(C.Stone)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text(
                "أيام مكتملة: ${t.days} — إجمالي الساعات: ${fmtHM(t.millis)}",
                color = C.Gold, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center
            )
            Text(
                "الساعات الإضافية (بعد 8 ساعات): ${fmtHM(t.overtime)}",
                color = C.Amber, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center
            )
            if (state.jobs.size > 1 && filter == null) {
                state.jobs.forEach { j ->
                    val jt = totals(list.filter { it.jobId == j.id })
                    if (jt.millis > 0) {
                        Text(
                            "${j.name}: ${fmtHM(jt.millis)}" +
                                if (jt.overtime > 0) "  (إضافي ${fmtHM(jt.overtime)})" else "",
                            color = C.Text.copy(alpha = 0.8f), fontSize = 14.sp,
                            modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun JobChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text,
        color = if (selected) androidx.compose.ui.graphics.Color.Black else C.Text,
        fontSize = 14.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) C.Gold else C.StoneHi)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 7.dp)
    )
}

private val weights = listOf(1.05f, 1.6f, 0.9f, 0.9f, 0.85f, 0.9f, 0.85f)

@Composable
private fun TableRow(header: Boolean, vararg cells: String) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = if (header) 10.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        cells.forEachIndexed { i, c ->
            Text(
                c,
                modifier = Modifier.weight(weights[i]),
                textAlign = TextAlign.Center,
                color = if (header) C.Gold else C.Text,
                fontSize = if (header) 13.sp else 13.sp,
                fontWeight = if (header) FontWeight.Bold else FontWeight.Normal,
                maxLines = 3
            )
        }
    }
}
