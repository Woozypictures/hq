package uk.woozy.hq

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** One muscle region from Woozy Fit: working sets over 7 and 30 days, and when it was last worked. */
data class MuscleRow(val key: String, val name: String, val week: Double, val month: Double, val lastHit: Long?)

/** Reads Woozy Fit's muscle map (content://uk.woozy.fit.summary/muscles). Null when Woozy Fit is missing or too old. */
object FitMuscles {
    private val URI = android.net.Uri.parse("content://uk.woozy.fit.summary/muscles")
    val MAIN = listOf("chest", "shoulders", "biceps", "triceps", "abs", "lats", "upperback", "glutes", "quads", "hamstrings", "calves")

    fun read(c: Context): List<MuscleRow>? {
        if (!FitSrc.installed(c)) return null
        return runCatching {
            c.contentResolver.query(URI, null, null, null, null)?.use { q ->
                val k = q.getColumnIndex("region"); val n = q.getColumnIndex("name"); val w = q.getColumnIndex("week_sets")
                val m = q.getColumnIndex("month_sets"); val l = q.getColumnIndex("last_hit_ms")
                if (k < 0 || w < 0) return@use null
                val out = ArrayList<MuscleRow>()
                while (q.moveToNext()) out += MuscleRow(q.getString(k), q.getString(n), q.getDouble(w), q.getDouble(m), if (q.isNull(l)) null else q.getLong(l))
                out
            }
        }.getOrNull()
    }
}

/** HQ's muscle card body: the same front and back map as Woozy Fit, with Week, 30 days and Recovery. */
@Composable
internal fun MuscleMapContent(rows: List<MuscleRow>?, accent: Color) {
    val th = LocalTh.current
    if (rows == null) { T("Open Woozy Fit once to share your muscle map.", 14.sp, th.muted); return }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(50)).background(lerp(th.panel, th.fg, 0.06f)).padding(3.dp)) {
        listOf("Week", "30 days", "Recovery").forEachIndexed { i, label ->
            Box(
                Modifier.weight(1f).heightIn(min = 40.dp).clip(RoundedCornerShape(50)).background(if (tab == i) th.panel else Color.Transparent)
                    .tickable(role = androidx.compose.ui.semantics.Role.Tab) { tab = i }.semantics { selected = tab == i },
                contentAlignment = androidx.compose.ui.Alignment.Center,
            ) { T(label, 13.sp, if (tab == i) th.fg else th.muted, weight = if (tab == i) FontWeight.SemiBold else FontWeight.Normal) }
        }
    }
    val now = System.currentTimeMillis()
    val values: Map<String, Float> = when (tab) {
        0 -> rows.associate { it.key to (it.week / 10.0).toFloat().coerceIn(0f, 1f) }
        1 -> rows.associate { it.key to (it.month / (10.0 * 30 / 7)).toFloat().coerceIn(0f, 1f) }
        else -> rows.associate { r -> r.key to (r.lastHit?.let { 1f - (now - it) / (72f * 3_600_000f) } ?: 0f).coerceIn(0f, 1f) }
    }
    val hot = if (tab == 2) th.warn else accent
    // The summary lines below say the same in words, so the drawing itself is skipped by screen readers.
    HqBodyMap(values, hot, Modifier.fillMaxWidth().aspectRatio(1.3f).clearAndSetSemantics { })
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceAround) {
        T("Front", 12.sp, th.muted); T("Back", 12.sp, th.muted)
    }
    // Key: what the shading means on this view (starts at the colour of an untrained muscle).
    val base = lerp(th.panel, th.fg, if (th.dark) 0.16f else 0.12f)
    Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 8.dp).clearAndSetSemantics { }, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        T(if (tab == 2) "Rested" else "None", 12.sp, th.muted)
        Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(50)).background(Brush.horizontalGradient(listOf(base, lerp(base, hot, 0.25f), hot))))
        T(when (tab) { 0 -> "10+ sets"; 1 -> "10+ sets a week"; else -> "Just trained" }, 12.sp, th.muted)
    }
    val names = rows.associate { it.key to it.name }
    if (tab == 2) {
        val rec = rows.filter { it.lastHit != null && now - it.lastHit < 48 * 3_600_000L }.sortedByDescending { it.lastHit }.map { it.name.lowercase() }
        T(if (rec.isEmpty()) "Everything is rested." else "Recovering: " + rec.joinToString(", "), 14.sp, th.fg, weight = FontWeight.SemiBold)
    } else {
        val sets = rows.associate { it.key to if (tab == 0) it.week else it.month }
        val weeks = if (tab == 0) 1.0 else 30.0 / 7
        if (sets.values.all { it == 0.0 }) T(if (tab == 0) "No workouts in the last 7 days." else "No workouts in the last 30 days.", 14.sp, th.muted)
        else {
            val behind = FitMuscles.MAIN.map { it to (sets[it] ?: 0.0) }.filter { it.second < 10.0 * weeks / 3 }.sortedBy { it.second }.take(3).map { names[it.first]?.lowercase() ?: it.first }
            if (behind.isEmpty()) T("Every main muscle is getting work.", 14.sp, th.ok, weight = FontWeight.SemiBold)
            else T("Falling behind: " + behind.joinToString(", "), 14.sp, th.warn, weight = FontWeight.SemiBold)
            val top = sets.filter { it.value > 0 }.toList().sortedByDescending { it.second }.take(3)
            T("Most worked: " + top.joinToString(", ") { (k, v) -> "${names[k]?.lowercase() ?: k} ${if (v % 1.0 == 0.0) v.toInt() else String.format(java.util.Locale.UK, "%.1f", v)}" } + " sets", 13.sp, th.muted)
        }
    }
}

/** Front and back figures, the same shapes as Woozy Fit and the desktop (BodyShapes.kt). */
@Composable
internal fun HqBodyMap(values: Map<String, Float>, hot: Color, modifier: Modifier = Modifier) {
    val th = LocalTh.current
    val skin = lerp(th.panel, th.fg, if (th.dark) 0.09f else 0.06f)
    val base = lerp(th.panel, th.fg, if (th.dark) 0.16f else 0.12f)
    Canvas(modifier) { drawBodyMap(values, hot, skin, base, th.panel) }
}
