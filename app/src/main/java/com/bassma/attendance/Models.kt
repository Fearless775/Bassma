package com.bassma.attendance

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import java.util.UUID

// ---------- أدوات تنسيق (أرقام لاتينية دائمًا) ----------
val US: Locale = Locale.US
val TF: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm", US)
val DF: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", US)
fun zone(): ZoneId = ZoneId.systemDefault()

/** وقت بنظام 12 ساعة: 8:00 ص ، 4:00 م */
fun fmtLT(t: LocalTime): String = t.format(TF) + if (t.hour < 12) " ص" else " م"

fun fmtT(ms: Long?): String =
    if (ms == null) "--:--" else fmtLT(Instant.ofEpochMilli(ms).atZone(zone()).toLocalTime())

fun fmtD(d: LocalDate): String = d.format(DF)

fun fmtHM(ms: Long): String {
    val m = ms / 60000
    return String.format(US, "%d:%02d", m / 60, m % 60)
}

fun dayName(d: LocalDate): String = d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale("ar"))

// ---------- الساعات الإضافية ----------
/** الساعات الإضافية = ما زاد عن 8 ساعات عمل فعلي في اليوم (لكل عمل على حدة، بعد خصم المغادرات). */
const val OVERTIME_AFTER_MS: Long = 8L * 60 * 60 * 1000

/**
 * يحسب الإضافي لكل وردية: ترتّب ورديات نفس العمل في نفس اليوم، وما يتجاوز 8 ساعات تراكميًا يُحسب إضافيًا.
 * الورديات المفتوحة تُحسب حتى [now] لو أُعطي، وإلا تُتجاهل.
 */
fun overtimeByShift(list: List<Shift>, now: Long? = null): Map<String, Long> {
    val out = HashMap<String, Long>()
    list.groupBy { it.jobId to it.date() }.values.forEach { group ->
        var cum = 0L
        group.sortedBy { it.start }.forEach { s ->
            if (s.isOpen && now == null) { out[s.id] = 0L; return@forEach }
            val w = s.workedMillis(now ?: System.currentTimeMillis())
            val before = (cum - OVERTIME_AFTER_MS).coerceAtLeast(0L)
            val after = (cum + w - OVERTIME_AFTER_MS).coerceAtLeast(0L)
            out[s.id] = after - before
            cum += w
        }
    }
    return out
}

// ---------- النماذج ----------
data class Job(val id: String, val name: String)

data class Brk(val start: Long, val end: Long?)

data class Shift(
    val id: String,
    val jobId: String,
    val start: Long,
    val end: Long?,
    val breaks: List<Brk>
) {
    val isOpen: Boolean get() = end == null
    val onBreak: Boolean get() = end == null && breaks.isNotEmpty() && breaks.last().end == null

    fun date(): LocalDate = Instant.ofEpochMilli(start).atZone(zone()).toLocalDate()

    fun workedMillis(now: Long = System.currentTimeMillis()): Long {
        val e = end ?: now
        var total = e - start
        for (b in breaks) {
            val be = b.end ?: e
            total -= (minOf(be, e) - maxOf(b.start, start)).coerceAtLeast(0L)
        }
        return total.coerceAtLeast(0L)
    }
}

// ---------- حالة التطبيق والتخزين ----------
class AppState(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("attendance", Context.MODE_PRIVATE)

    var jobs by mutableStateOf(listOf<Job>())
        private set
    var shifts by mutableStateOf(listOf<Shift>())
        private set
    var selectedJobId by mutableStateOf("")

    init { load() }

    val activeShift: Shift? get() = shifts.firstOrNull { it.isOpen }

    fun jobName(id: String): String = jobs.firstOrNull { it.id == id }?.name ?: "—"

    fun shiftsOn(d: LocalDate): List<Shift> =
        shifts.filter { it.date() == d }.sortedBy { it.start }

    // ----- أحداث البصمة -----
    fun checkIn(now: Long = System.currentTimeMillis()) {
        if (activeShift != null) return
        shifts = shifts + Shift(UUID.randomUUID().toString(), selectedJobId, now, null, emptyList())
        save()
    }

    fun leave(now: Long = System.currentTimeMillis()) {
        val s = activeShift ?: return
        if (s.onBreak) return
        update(s.copy(breaks = s.breaks + Brk(now, null)))
    }

    fun comeBack(now: Long = System.currentTimeMillis()) {
        val s = activeShift ?: return
        if (!s.onBreak) return
        update(s.copy(breaks = s.breaks.dropLast(1) + s.breaks.last().copy(end = now)))
    }

    fun checkOut(now: Long = System.currentTimeMillis()) {
        val s = activeShift ?: return
        val b = if (s.onBreak) s.breaks.dropLast(1) + s.breaks.last().copy(end = now) else s.breaks
        update(s.copy(end = now, breaks = b))
    }

    private fun update(n: Shift) {
        shifts = shifts.map { if (it.id == n.id) n else it }
        save()
    }

    // ----- التعديل -----
    fun replaceDay(d: LocalDate, new: List<Shift>) {
        shifts = shifts.filter { it.date() != d } + new
        save()
    }

    // ----- الأعمال -----
    fun addJob(name: String) {
        val n = name.trim()
        if (n.isEmpty()) return
        val j = Job(UUID.randomUUID().toString(), n)
        jobs = jobs + j
        selectedJobId = j.id
        save()
    }

    fun renameJob(id: String, name: String) {
        val n = name.trim()
        if (n.isEmpty()) return
        jobs = jobs.map { if (it.id == id) it.copy(name = n) else it }
        save()
    }

    fun hasShifts(jobId: String) = shifts.any { it.jobId == jobId }

    fun deleteJob(id: String) {
        if (jobs.size <= 1 || hasShifts(id)) return
        jobs = jobs.filter { it.id != id }
        if (selectedJobId == id) selectedJobId = jobs.first().id
        save()
    }

    fun selectJob(id: String) {
        if (activeShift != null) return
        selectedJobId = id
        save()
    }

    // ----- التخزين -----
    private fun save() {
        val o = JSONObject()
        o.put("selected", selectedJobId)
        val ja = JSONArray()
        jobs.forEach { ja.put(JSONObject().put("id", it.id).put("name", it.name)) }
        o.put("jobs", ja)
        val sa = JSONArray()
        shifts.forEach { s ->
            val ba = JSONArray()
            s.breaks.forEach { b ->
                ba.put(JSONObject().put("s", b.start).put("e", b.end ?: JSONObject.NULL))
            }
            sa.put(
                JSONObject().put("id", s.id).put("job", s.jobId).put("start", s.start)
                    .put("end", s.end ?: JSONObject.NULL).put("breaks", ba)
            )
        }
        o.put("shifts", sa)
        prefs.edit().putString("data", o.toString()).apply()
    }

    private fun load() {
        val raw = prefs.getString("data", null)
        var js = listOf<Job>()
        var ss = listOf<Shift>()
        var sel = ""
        if (raw != null) {
            try {
                val o = JSONObject(raw)
                sel = o.optString("selected", "")
                val ja = o.getJSONArray("jobs")
                js = (0 until ja.length()).map {
                    val j = ja.getJSONObject(it)
                    Job(j.getString("id"), j.getString("name"))
                }
                val sa = o.getJSONArray("shifts")
                ss = (0 until sa.length()).map {
                    val s = sa.getJSONObject(it)
                    val ba = s.getJSONArray("breaks")
                    val brs = (0 until ba.length()).map { i ->
                        val b = ba.getJSONObject(i)
                        Brk(b.getLong("s"), if (b.isNull("e")) null else b.getLong("e"))
                    }
                    Shift(
                        s.getString("id"), s.getString("job"), s.getLong("start"),
                        if (s.isNull("end")) null else s.getLong("end"), brs
                    )
                }
            } catch (_: Exception) {
            }
        }
        if (js.isEmpty()) js = listOf(Job("main", "العمل الرئيسي"))
        if (js.none { it.id == sel }) sel = js.first().id
        jobs = js
        shifts = ss
        selectedJobId = sel
    }
}
