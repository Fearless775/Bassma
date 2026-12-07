package com.bassma.attendance

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

// ---------- نماذج التحرير ----------
class EditBreak(l: LocalTime?, r: LocalTime?) {
    var leave by mutableStateOf(l)
    var ret by mutableStateOf(r)
}

class EditShift(val id: String, job: String, inT: LocalTime?, outT: LocalTime?, br: List<EditBreak>) {
    var jobId by mutableStateOf(job)
    var tin by mutableStateOf(inT)
    var tout by mutableStateOf(outT)
    val breaks = mutableStateListOf<EditBreak>().also { it.addAll(br) }

    companion object {
        private fun lt(ms: Long): LocalTime =
            Instant.ofEpochMilli(ms).atZone(zone()).toLocalTime().withSecond(0).withNano(0)

        fun from(s: Shift) = EditShift(
            s.id, s.jobId, lt(s.start), s.end?.let { lt(it) },
            s.breaks.map { EditBreak(lt(it.start), it.end?.let { e -> lt(e) }) }
        )

        fun blank(job: String) = EditShift(UUID.randomUUID().toString(), job, null, null, emptyList())
    }
}

private fun resolveNext(prev: Long, t: LocalTime): Long {
    val pd = Instant.ofEpochMilli(prev).atZone(zone()).toLocalDate()
    var c = pd.atTime(t).atZone(zone()).toInstant().toEpochMilli()
    if (c < prev) c = pd.plusDays(1).atTime(t).atZone(zone()).toInstant().toEpochMilli()
    return c
}

/** يحوّل نموذج التحرير إلى ورديات. يرجع (النتيجة، رسالة خطأ). */
private fun buildShifts(state: AppState, date: LocalDate, edits: List<EditShift>): Pair<List<Shift>?, String?> {
    val result = mutableListOf<Shift>()
    for (e in edits) {
        val tin = e.tin
        if (tin == null) {
            val empty = e.tout == null && e.breaks.all { it.leave == null && it.ret == null }
            if (empty) continue
            return null to "الدخول مطلوب في كل وردية"
        }
        val start = date.atTime(tin).atZone(zone()).toInstant().toEpochMilli()
        var cursor = start
        val brs = mutableListOf<Brk>()
        for (b in e.breaks) {
            val l = b.leave
            if (l == null) {
                if (b.ret != null) return null to "المغادرة مطلوبة قبل العودة"
                continue
            }
            val ls = resolveNext(cursor, l)
            val rs = b.ret?.let { resolveNext(ls, it) }
            brs.add(Brk(ls, rs))
            cursor = rs ?: ls
        }
        val out = e.tout?.let { resolveNext(cursor, it) }
        val fixed = ArrayList<Brk>()
        for ((i, b) in brs.withIndex()) {
            if (b.end == null) {
                if (out != null) fixed.add(b.copy(end = out))
                else if (i == brs.lastIndex) fixed.add(b)
                else return null to "كل مغادرة تحتاج وقت عودة"
            } else fixed.add(b)
        }
        result.add(Shift(e.id, e.jobId, start, out, fixed))
    }
    val opens = result.filter { it.isOpen }
    if (opens.size > 1) return null to "لا يمكن وجود أكثر من دخول مفتوح"
    if (opens.isNotEmpty() && state.shifts.any { it.isOpen && it.date() != date }) {
        return null to "يوجد دخول مفتوح في يوم آخر، سجّل خروجه أولاً"
    }
    return result to null
}

// ---------- نافذة التعديل ----------
@Composable
fun EditorDialog(state: AppState, initialDate: LocalDate, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var date by remember { mutableStateOf(initialDate) }
    val shifts = remember { mutableStateListOf<EditShift>() }

    LaunchedEffect(date) {
        shifts.clear()
        shifts.addAll(state.shiftsOn(date).map { EditShift.from(it) })
        if (shifts.isEmpty()) shifts.add(EditShift.blank(state.selectedJobId))
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = C.Stone,
            border = androidx.compose.foundation.BorderStroke(1.dp, C.Gold.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.9f)
        ) {
            Column(Modifier.padding(20.dp)) {
                Text("تعديل التسجيل", color = C.Gold, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))

                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    // التاريخ
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("التاريخ", color = C.Text, fontSize = 16.sp, modifier = Modifier.weight(1f))
                        ValueChip(fmtD(date)) {
                            DatePickerDialog(
                                ctx,
                                { _, y, m, d -> date = LocalDate.of(y, m + 1, d) },
                                date.year, date.monthValue - 1, date.dayOfMonth
                            ).show()
                        }
                    }

                    shifts.forEachIndexed { idx, sh ->
                        ShiftCard(state, idx, sh, canRemove = shifts.size > 1 || sh.tin != null) {
                            shifts.remove(sh)
                            if (shifts.isEmpty()) shifts.add(EditShift.blank(state.selectedJobId))
                        }
                    }

                    TextButton(onClick = { shifts.add(EditShift.blank(state.selectedJobId)) }) {
                        Text("＋  إضافة وردية", color = C.Gold, fontSize = 16.sp)
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = {
                            val (res, err) = buildShifts(state, date, shifts)
                            if (res == null) {
                                Toast.makeText(ctx, err, Toast.LENGTH_LONG).show()
                            } else {
                                state.replaceDay(date, res)
                                onClose()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = C.Gold, contentColor = Color.Black)
                    ) { Text("حفظ", fontWeight = FontWeight.Bold) }
                    TextButton(onClick = onClose) { Text("إلغاء", color = C.Text) }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = {
                        state.replaceDay(date, emptyList())
                        onClose()
                    }) { Text("حذف", color = C.Red) }
                }
            }
        }
    }
}

@Composable
private fun ShiftCard(state: AppState, idx: Int, sh: EditShift, canRemove: Boolean, onRemove: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(C.StoneHi.copy(alpha = 0.6f))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("وردية ${idx + 1}", color = C.Gold, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
            if (state.jobs.size > 1) {
                Box {
                    Row(
                        Modifier.clip(RoundedCornerShape(50)).clickable { menu = true }
                            .background(C.Stone).padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(state.jobName(sh.jobId), color = C.Text, fontSize = 14.sp)
                        Icon(Icons.Filled.ArrowDropDown, null, tint = C.Gold)
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        state.jobs.forEach { j ->
                            DropdownMenuItem(text = { Text(j.name) }, onClick = { sh.jobId = j.id; menu = false })
                        }
                    }
                }
            }
            if (canRemove) {
                IconButton(onClick = onRemove) { Icon(Icons.Filled.Delete, "حذف الوردية", tint = C.Red.copy(alpha = 0.8f)) }
            }
        }

        TimeRow("الدخول", sh.tin) { sh.tin = it }
        sh.breaks.forEachIndexed { i, b ->
            Box(Modifier.fillMaxWidth().height(1.dp).background(C.Muted.copy(alpha = 0.2f)))
            TimeRow("المغادرة ${if (sh.breaks.size > 1) i + 1 else ""}".trim(), b.leave) { b.leave = it }
            TimeRow("العودة ${if (sh.breaks.size > 1) i + 1 else ""}".trim(), b.ret) { b.ret = it }
            TextButton(onClick = { sh.breaks.remove(b) }) { Text("إزالة هذه المغادرة", color = C.Muted, fontSize = 13.sp) }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.Muted.copy(alpha = 0.2f)))
        TimeRow("الخروج", sh.tout) { sh.tout = it }
        TextButton(onClick = { sh.breaks.add(EditBreak(null, null)) }) {
            Text("＋  إضافة مغادرة", color = C.Sky, fontSize = 14.sp)
        }
    }
}

@Composable
private fun ValueChip(text: String, onClick: () -> Unit) {
    Text(
        text,
        color = C.Text,
        fontSize = 16.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(C.Stone)
            .border(1.dp, C.Muted.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    )
}

@Composable
private fun TimeRow(label: String, value: LocalTime?, onChange: (LocalTime?) -> Unit) {
    val ctx = LocalContext.current
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = C.Text, fontSize = 16.sp, modifier = Modifier.weight(1f))
        ValueChip(value?.let { fmtLT(it) } ?: "--:--") {
            val base = value ?: LocalTime.now()
            TimePickerDialog(ctx, { _, h, m -> onChange(LocalTime.of(h, m)) }, base.hour, base.minute, false).show()
        }
        if (value != null) {
            IconButton(onClick = { onChange(null) }) { Icon(Icons.Filled.Close, "مسح", tint = C.Muted) }
        }
    }
}

// ---------- إدارة الأعمال ----------
@Composable
fun JobsDialog(state: AppState, onClose: () -> Unit) {
    val names = remember { mutableStateMapOf<String, String>().also { m -> state.jobs.forEach { m[it.id] = it.name } } }
    var newName by remember { mutableStateOf("") }

    fun commit() {
        names.forEach { (id, n) -> state.renameJob(id, n) }
        if (newName.isNotBlank()) state.addJob(newName)
    }

    Dialog(onDismissRequest = { commit(); onClose() }) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = C.Stone,
            border = androidx.compose.foundation.BorderStroke(1.dp, C.Gold.copy(alpha = 0.5f))
        ) {
            Column(Modifier.padding(20.dp)) {
                Text("إدارة الأعمال", color = C.Gold, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("لكل عمل سجل وساعات مستقلة", color = C.Muted, fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    state.jobs.forEach { j ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = names[j.id] ?: j.name,
                                onValueChange = { names[j.id] = it },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            val canDelete = state.jobs.size > 1 && !state.hasShifts(j.id)
                            IconButton(
                                enabled = canDelete,
                                onClick = { names.remove(j.id); state.deleteJob(j.id) }
                            ) {
                                Icon(
                                    Icons.Filled.Delete, "حذف",
                                    tint = if (canDelete) C.Red else C.Muted.copy(alpha = 0.4f)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        singleLine = true,
                        placeholder = { Text("اسم عمل جديد") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "لا يمكن حذف عمل له سجلات.",
                        color = C.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { commit(); onClose() },
                    colors = ButtonDefaults.buttonColors(containerColor = C.Gold, contentColor = Color.Black),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("تم", fontWeight = FontWeight.Bold) }
            }
        }
    }
}
