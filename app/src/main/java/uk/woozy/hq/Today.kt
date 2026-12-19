package uk.woozy.hq

import org.json.JSONArray
import androidx.compose.foundation.border
import androidx.compose.ui.draw.alpha
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import android.Manifest
import android.content.ClipboardManager
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.shape.CircleShape
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.CalendarContract
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.Icon
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.IntrinsicSize
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.zIndex
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.graphics.PathEffect

// ===== Home's day view, laid out like the planner Mahesh liked: a hero with how much of the day is done, a week strip
// with a ring per day, then the day's schedule, trackers and habits. The desktop draws the same thing (today.js).

private fun nfmt(v: Double): String = java.text.NumberFormat.getIntegerInstance(java.util.Locale.UK).format(Math.round(v))

/** One part of the day's score, for the hero's breakdown. */
internal data class DayPart(val name: String, val done: Int, val total: Int, val col: Color)

/** What counts towards "done" on [d]: the workout, food and water, and habits. */
internal fun dayParts(d: java.time.LocalDate, s: Snapshot, cfg: Settings, cols: List<Color>): List<DayPart> {
    val k = d.toString(); val today = java.time.LocalDate.now()
    val fit = s.plan?.optJSONObject("fit")
    val out = mutableListOf<DayPart>()
    // Workout: what Woozy Fit planned that day (skipped ones do not count), done if ticked or a session was logged.
    val wo = fit?.optJSONObject("workouts")?.optJSONArray(k)
    val planned = if (wo == null) 0 else (0 until wo.length()).count { wo.optJSONArray(it)?.optString(1) != "skipped" }
    val doneOn = fit?.optJSONArray("done_on")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
    var woDone = if (wo == null) 0 else (0 until wo.length()).count { wo.optJSONArray(it)?.optString(1) == "done" }
    if (d == today && s.fit?.workoutDone == true) woDone = maxOf(woDone, 1)
    if (k in doneOn) woDone = maxOf(woDone, 1)
    val woTotal = maxOf(planned, woDone)
    if (woTotal > 0) out += DayPart("Workout", minOf(woDone, woTotal), woTotal, cols[0])
    // Food and water: something logged, and the water target reached. Only for today and earlier.
    if (!d.isAfter(today)) {
        val log = fit?.optJSONObject("days")?.optJSONObject(k)
        val kcal = if (d == today) s.fit?.kcal ?: log?.optDouble("k") else log?.optDouble("k")
        val water = if (d == today) s.fit?.waterMl ?: log?.optDouble("w") else log?.optDouble("w")
        val wt = fit?.optInt("water_target", 2000)?.takeIf { it > 0 } ?: 2000
        out += DayPart("Food and water", (if ((kcal ?: 0.0) > 0) 1 else 0) + (if ((water ?: 0.0) >= wt) 1 else 0), 2, cols[1])
    }
    val items = PlanCfg.habits(cfg)
    if (items.isNotEmpty()) out += DayPart("Habits", PlanCfg.habitsDone(cfg, k).count { it in items }, items.size, cols[2])
    return out
}

/** Fraction of the day done, or null when nothing counts that day. */
internal fun dayFraction(parts: List<DayPart>): Float? { val t = parts.sumOf { it.total }; return if (t == 0) null else parts.sumOf { it.done }.toFloat() / t }

@Composable
private fun Ring(frac: Float?, size: androidx.compose.ui.unit.Dp, stroke: androidx.compose.ui.unit.Dp, col: Color, track: Color, parts: List<DayPart>? = null) {
    Canvas(Modifier.size(size)) {
        val sw = stroke.toPx(); val inset = sw / 2
        val box = androidx.compose.ui.geometry.Size(this.size.width - sw, this.size.height - sw)
        drawArc(track, 0f, 360f, false, Offset(inset, inset), box, style = Stroke(sw))
        if (parts != null) {
            // One coloured arc per part, in order, each as long as its share of what got done.
            val total = parts.sumOf { it.total }.toFloat().takeIf { it > 0 } ?: return@Canvas
            var a = -90f
            parts.forEach { p -> val sweep = 360f * p.done / total; if (sweep > 0) drawArc(p.col, a, sweep, false, Offset(inset, inset), box, style = Stroke(sw, cap = androidx.compose.ui.graphics.StrokeCap.Butt)); a += 360f * p.total / total }
        } else if (frac != null && frac > 0) drawArc(col, -90f, 360f * frac, false, Offset(inset, inset), box, style = Stroke(sw, cap = androidx.compose.ui.graphics.StrokeCap.Round))
    }
}

/** The hero: how much of the day is done, with each part's count, and a ring split by part. */
@Composable
internal fun DayHero(d: java.time.LocalDate, s: Snapshot, cfg: Settings, wide: Boolean, name: String = "", onToday: () -> Unit = {}) {
    val th = LocalTh.current
    val parts = dayParts(d, s, cfg, th.tab.drop(1))
    val total = parts.sumOf { it.total }; val done = parts.sumOf { it.done }
    val pct = if (total == 0) 0 else (done * 100f / total).roundToInt()
    val today = java.time.LocalDate.now()
    val label = if (d == today) "Today" else d.format(java.time.format.DateTimeFormatter.ofPattern("EEEE d MMM", java.util.Locale.UK))
    val wo = s.plan?.optJSONObject("fit")?.optJSONObject("workouts")?.optJSONArray(d.toString())?.optJSONArray(0)?.optString(0)
        ?: if (d == today) s.fit?.workoutToday else null
    val ring: @Composable () -> Unit = {
        Box(contentAlignment = Alignment.Center) {
            Ring(null, if (wide) 132.dp else 88.dp, if (wide) 13.dp else 10.dp, th.fg, lerp(th.panel, th.fg, 0.08f), parts)
            RollingT("$pct%", if (wide) 32.sp else 22.sp, th.fg, weight = if (wide) FontWeight.ExtraBold else FontWeight.Bold)
        }
    }
    val list: @Composable (Modifier) -> Unit = { mod ->
        Column(mod, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (!wide) T(label + (wo?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""), 13.sp, th.muted, weight = FontWeight.Medium, maxLines = 1)
            T(if (total == 0) "Nothing to tick off" else "$done of $total done", if (wide) 22.sp else 18.sp, th.fg, weight = if (wide) FontWeight.Bold else FontWeight.SemiBold)
            parts.forEach { p ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(p.col))
                    T(p.name, 14.sp, th.fg, Modifier.weight(1f))
                    RollingT("${p.done}/${p.total}", 14.sp, th.muted, weight = FontWeight.Medium)
                }
            }
        }
    }
    if (wide) {
        // One big card, like Pebble's: the greeting (or the day's name) and date on the left, the ring and its parts on the right.
        val hour = java.time.LocalTime.now().hour
        val head = if (d == today) (if (hour < 12) "Good morning" else if (hour < 18) "Good afternoon" else "Good evening") + (if (name.isNotBlank()) ", $name" else "") else d.format(java.time.format.DateTimeFormatter.ofPattern("EEEE", java.util.Locale.UK))
        Row(Modifier.riseIn("hq:hero", 0).scrollAway().fillMaxWidth().card(28.dp).heightIn(min = 320.dp).padding(horizontal = 48.dp, vertical = 44.dp).semantics(mergeDescendants = true) { contentDescription = "$label: $pct percent done, $done of $total" },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(56.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                T(head, 52.sp, th.fg, weight = FontWeight.ExtraBold, maxLines = 2, tracking = (-1.4).sp)
                T(d.format(java.time.format.DateTimeFormatter.ofPattern("EEE d MMMM", java.util.Locale.UK)), 16.sp, th.muted)
                wo?.takeIf { it.isNotBlank() }?.let { T(it, 14.sp, th.fg, weight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp)) }
                if (d != today) Box(Modifier.padding(top = 10.dp)) { HqChip("Back to today", false, th.tab[0]) { onToday() } }
            }
            Ring(null, 190.dp, 16.dp, th.fg, lerp(th.panel, th.fg, 0.08f), parts)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                RollingT("$pct%", 64.sp, th.fg, weight = FontWeight.ExtraBold)
                T(if (total == 0) "Nothing to tick off" else "$done of $total done", 16.sp, th.muted, Modifier.padding(bottom = 6.dp))
                parts.forEach { p ->
                    Row(Modifier.widthIn(max = 480.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(p.col))
                        T(p.name, 15.sp, th.fg, Modifier.weight(1f))
                        RollingT("${p.done}/${p.total}", 15.sp, th.muted, weight = FontWeight.Medium)
                    }
                }
            }
        }
        return
    }
    Row(Modifier.riseIn("hq:hero", 0).scrollAway().fillMaxWidth().card(22.dp).padding(horizontal = 22.dp, vertical = 20.dp).semantics(mergeDescendants = true) { contentDescription = "$label: $pct percent done, $done of $total" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        ring()
        list(Modifier.weight(1f))
    }
}

/** Seven days with a ring each; tap a day to see it below. Arrows move a week. */
@Composable
internal fun DayStrip(sel: java.time.LocalDate, s: Snapshot, cfg: Settings, wide: Boolean = false, onPick: (java.time.LocalDate) -> Unit) {
    val th = LocalTh.current
    val today = java.time.LocalDate.now()
    val monday = sel.with(java.time.DayOfWeek.MONDAY)
    val fmt = java.time.format.DateTimeFormatter.ofPattern("d MMM", java.util.Locale.UK)
    if (wide) {
        // Pebble's strip: a round arrow each side, seven tall tiles between them, "Sat · today" on today's.
        val arrow: @Composable (String, String, () -> Unit) -> Unit = { glyph, label, tap ->
            Box(Modifier.size(44.dp).clip(CircleShape).background(if (th.glass) Color(0x14FFFFFF) else th.panel).tickable(onClickLabel = label) { tap() }, contentAlignment = Alignment.Center) { T(glyph, 22.sp, th.fg, Modifier.padding(bottom = 3.dp)) }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            arrow("‹", "Previous week") { onPick(sel.minusWeeks(1)) }
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                (0..6).forEach { i ->
                    val d = monday.plusDays(i.toLong()); val on = d == sel
                    val f = if (d.isAfter(today)) null else dayFraction(dayParts(d, s, cfg, th.tab.drop(1)))
                    Column(
                        Modifier.weight(1f).height(88.dp).clip(RoundedCornerShape(20.dp)).background(if (on) th.fg else if (th.glass) Color(0x14FFFFFF) else th.panel)
                            .then(if (on || th.glass) Modifier else Modifier.border(1.dp, th.hair, RoundedCornerShape(20.dp)))
                            .tickable(onClickLabel = d.format(java.time.format.DateTimeFormatter.ofPattern("EEEE d MMMM", java.util.Locale.UK))) { onPick(d) },
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                    ) {
                        T(d.format(java.time.format.DateTimeFormatter.ofPattern("EEE", java.util.Locale.UK)) + if (d == today) " · today" else "", 13.sp, if (on) th.panel else th.fg, weight = FontWeight.Bold, maxLines = 1)
                        Box(contentAlignment = Alignment.Center) {
                            Ring(f, 38.dp, 3.dp, if (on) th.panel else th.tab[0], if (on) th.panel.copy(alpha = 0.3f) else lerp(th.panel, th.fg, 0.08f))
                            T("${d.dayOfMonth}", 13.sp, if (on) th.panel else th.fg, weight = FontWeight.Bold)
                        }
                    }
                }
            }
            arrow("›", "Next week") { onPick(sel.plusWeeks(1)) }
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            T("‹", 20.sp, th.fg, Modifier.size(40.dp).clip(CircleShape).tickable(onClickLabel = "Previous week") { onPick(sel.minusWeeks(1)) }.padding(top = 6.dp), center = true)
            T(monday.format(fmt) + " - " + monday.plusDays(6).format(fmt), 13.sp, th.muted, weight = FontWeight.Medium)
            T("›", 20.sp, th.fg, Modifier.size(40.dp).clip(CircleShape).tickable(onClickLabel = "Next week") { onPick(sel.plusWeeks(1)) }.padding(top = 6.dp), center = true)
            if (sel != today) HqChip("Today", false, th.tab[0]) { onPick(today) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (0..6).forEach { i ->
                val d = monday.plusDays(i.toLong()); val on = d == sel
                val f = if (d.isAfter(today)) null else dayFraction(dayParts(d, s, cfg, th.tab.drop(1)))
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(if (on) th.fg else if (th.glass) Color(0x14FFFFFF) else th.panel)
                        .then(if (on || th.glass) Modifier else Modifier.border(1.dp, th.hair, RoundedCornerShape(16.dp)))
                        .tickable(onClickLabel = d.format(java.time.format.DateTimeFormatter.ofPattern("EEEE d MMMM", java.util.Locale.UK))) { onPick(d) }
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    T(d.format(java.time.format.DateTimeFormatter.ofPattern("EEE", java.util.Locale.UK)), 11.sp, if (on) th.panel else th.muted, weight = FontWeight.SemiBold)
                    Box(contentAlignment = Alignment.Center) {
                        Ring(f, 30.dp, 3.dp, if (on) th.panel else th.tab[0], if (on) th.panel.copy(alpha = 0.3f) else lerp(th.panel, th.fg, 0.08f))
                        T("${d.dayOfMonth}", 12.sp, if (on) th.panel else th.fg, weight = if (d == today) FontWeight.Bold else FontWeight.Medium)
                    }
                }
            }
        }
    }
}

/** The day's timed list: calendar events, then the workout. */
@Composable
internal fun ScheduleCard(d: java.time.LocalDate, s: Snapshot, onOpen: () -> Unit) {
    val th = LocalTh.current
    val zone = java.time.ZoneId.systemDefault()
    val evs = s.events.orEmpty().filter { e -> java.time.Instant.ofEpochMilli(e.start).atZone(zone).toLocalDate() == d }.sortedBy { it.start }
    val wo = s.plan?.optJSONObject("fit")?.optJSONObject("workouts")?.optJSONArray(d.toString())
    val now = System.currentTimeMillis()
    val title = (if (d == java.time.LocalDate.now()) "Today" else d.format(java.time.format.DateTimeFormatter.ofPattern("EEEE", java.util.Locale.UK))) + "'s schedule"
    Section(title, "Open", onOpen) { Panel {
        if (evs.isEmpty() && (wo == null || wo.length() == 0)) EmptyNote("Free all day", "Calendar events and planned workouts show here.", "Open calendar", onOpen)
        evs.forEach { e ->
            val past = !e.allDay && e.end in 1 until now
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                T(if (e.allDay) "All day" else java.time.Instant.ofEpochMilli(e.start).atZone(zone).format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")), 13.sp, th.muted, Modifier.width(52.dp))
                T(e.title, 15.sp, if (past) th.muted else th.fg, Modifier.weight(1f), weight = FontWeight.Medium, maxLines = 2)
                if (past) Icon(Icons.Rounded.CheckCircle, contentDescription = "Done", tint = th.muted, modifier = Modifier.size(18.dp))
            }
        }
        if (wo != null) (0 until wo.length()).forEach { i ->
            val w = wo.optJSONArray(i) ?: return@forEach
            if (w.optString(1) == "skipped") return@forEach
            val done = w.optString(1) == "done"
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                T("Gym", 13.sp, th.muted, Modifier.width(52.dp))
                T(w.optString(0), 15.sp, if (done) th.muted else th.fg, Modifier.weight(1f), weight = FontWeight.Medium, maxLines = 2)
                if (done) Icon(Icons.Rounded.CheckCircle, contentDescription = "Done", tint = th.ok, modifier = Modifier.size(18.dp))
            }
        }
    } }
}

/** Water, food and steps for today, from Woozy Fit and Health Connect. */
@Composable
internal fun TrackersCard(s: Snapshot, stepsGoal: Int, otherDay: Boolean, d: java.time.LocalDate, cfg: Settings, onCheck: (Settings) -> Unit, onFit: () -> Unit) {
    val th = LocalTh.current
    val fit = s.fit
    val wt = s.plan?.optJSONObject("fit")?.optInt("water_target", 2000)?.takeIf { it > 0 } ?: 2000
    Section(if (otherDay) "Trackers today" else "Trackers", "Open", onFit) { Panel {
        val glasses = ((fit?.waterMl ?: 0.0) / 250).toInt(); val target = maxOf(1, wt / 250)
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp).semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row { T("Water", 15.sp, th.fg, Modifier.weight(1f), weight = FontWeight.Medium); T("$glasses of $target glasses", 13.sp, th.muted) }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(minOf(target, 12)) { i -> Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(if (i < glasses) th.tab[2] else lerp(th.panel, th.fg, 0.08f))) }
            }
        }
        val bar: @Composable (String, Double?, Double?, String) -> Unit = { name, v, goal, unit ->
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp).semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row {
                    T(name, 15.sp, th.fg, Modifier.weight(1f), weight = FontWeight.Medium)
                    T((v?.let { nfmt(it) } ?: "-") + (goal?.takeIf { it > 0 }?.let { " of ${nfmt(it)}" } ?: "") + unit, 13.sp, th.muted)
                }
                Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(lerp(th.panel, th.fg, 0.08f))) {
                    val f = if (v != null && goal != null && goal > 0) (v / goal).toFloat().coerceIn(0f, 1f) else 0f
                    Box(Modifier.fillMaxWidth(f).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(th.tab[2]))
                }
            }
        }
        bar("Food", fit?.kcal, fit?.kcalTarget, " kcal")
        bar("Protein", fit?.proteinG, fit?.proteinTarget, " g")
        bar("Steps", s.health?.steps?.toDouble(), stepsGoal.toDouble(), "")
        if (!d.isAfter(java.time.LocalDate.now())) CheckIn(d, cfg, onCheck)
    } }
}

/** Mood and energy for the chosen day, one tap each (Pebble's trackers). Tap again to clear. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CheckIn(d: java.time.LocalDate, cfg: Settings, onCheck: (Settings) -> Unit) {
    val th = LocalTh.current
    val k = d.toString()
    val (mood, energy) = PlanCfg.checkin(cfg, k)
    val day = if (d == java.time.LocalDate.now()) "" else ", " + d.format(java.time.format.DateTimeFormatter.ofPattern("EEE d", java.util.Locale.UK))
    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        T("Mood$day", 15.sp, th.fg, weight = FontWeight.Medium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            PlanCfg.MOODS.forEach { m -> HqChip(m, m == mood, th.tab[2]) { onCheck(PlanCfg.setCheckin(cfg, k, m, null)) } }
        }
        T("Energy$day", 15.sp, th.fg, weight = FontWeight.Medium, modifier = Modifier.padding(top = 4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            (1..5).forEach { e -> HqChip("$e", e == energy, th.tab[2]) { onCheck(PlanCfg.setCheckin(cfg, k, null, e)) } }
        }
    }
}

/** One cell per tab with a short status, laid out like Pebble's Work / Fitness / Self-care row. Tap a cell to open its tab. */
@Composable
internal fun AreasCard(s: Snapshot, cfg: Settings, d: java.time.LocalDate, wide: Boolean, go: (Int) -> Unit) {
    val th = LocalTh.current
    val today = java.time.LocalDate.now().toString()
    fun tasks(vararg areas: String) = s.tasks.orEmpty().filter { it.area in areas }
    // The bar on a task area is the share of open tasks that are not overdue.
    fun onTime(t: List<Task>) = if (t.isEmpty()) 0f else t.count { !(it.due.length >= 10 && it.due.take(10) < today) }.toFloat() / t.size
    fun taskLines(t: List<Task>): Pair<String, String> {
        val late = t.count { it.due.length >= 10 && it.due.take(10) < today }
        val due = t.count { it.due.take(10) == today }
        return (if (t.isEmpty()) "Nothing open" else "${t.size} open") to when {
            late > 0 -> "$late overdue"
            due > 0 -> "$due due today"
            else -> "None due today"
        }
    }
    val parts = dayParts(d, s, cfg, th.tab.drop(1)).filter { it.name != "Habits" }
    val wo = s.plan?.optJSONObject("fit")?.optJSONObject("workouts")?.optJSONArray(d.toString())?.let { a ->
        (0 until a.length()).mapNotNull { a.optJSONArray(it) }.firstOrNull { it.optString(1) != "skipped" }?.optString(0)
    } ?: if (d.toString() == today) s.fit?.workoutToday else null
    val hDone = parts.sumOf { it.done }; val hTot = parts.sumOf { it.total }
    val cells = listOf(
        Triple(1, "Life", taskLines(tasks("Flat", "Money", "Travel", "Life admin"))),
        Triple(2, "Health", (wo?.takeIf { it.isNotBlank() } ?: "Rest day") to (if (hTot == 0) "Nothing logged yet" else "$hDone of $hTot done")),
        Triple(3, "Career", taskLines(tasks("CIMA", "Work"))),
        Triple(4, "Create", taskLines(tasks("Content", "Music"))),
    )
    @Composable fun Cell(c: Triple<Int, String, Pair<String, String>>, m: Modifier) {
        Column(m.tickable(onClickLabel = "Open ${c.second}") { go(c.first) }.padding(horizontal = 16.dp, vertical = 14.dp)
            .semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(th.tab[c.first]))
                T(c.second, 13.sp, th.muted, Modifier.weight(1f), weight = FontWeight.SemiBold, maxLines = 1)
                Icon(Icons.Rounded.ChevronRight, null, tint = th.muted, modifier = Modifier.size(16.dp))
            }
            T(c.third.first, 16.sp, th.fg, weight = FontWeight.SemiBold, maxLines = 1)
            T(c.third.second, 13.sp, th.muted, maxLines = 1)
        }
    }
    @Composable fun WideCell(c: Triple<Int, String, Pair<String, String>>, m: Modifier) {
        val none = c.third.first.startsWith("Nothing")
        val frac = if (c.first == 2) (if (hTot > 0) hDone.toFloat() / hTot else 0f) else when (c.first) { 1 -> onTime(tasks("Flat", "Money", "Travel", "Life admin")); 3 -> onTime(tasks("CIMA", "Work")); else -> onTime(tasks("Content", "Music")) }
        val value = if (c.first == 2) (if (hTot > 0) "$hDone/$hTot" else "-") else if (none) "-" else c.third.first.removeSuffix(" open")
        val text = if (c.first == 2) c.third.first else if (none) "No tasks" else c.third.first + (if (c.third.second.firstOrNull()?.isDigit() == true) ", " + c.third.second else "")
        Column(m.tickable(onClickLabel = "Open ${c.second}") { go(c.first) }.padding(horizontal = 26.dp, vertical = 22.dp).semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                T(c.second, 18.sp, th.fg, Modifier.weight(1f), weight = FontWeight.Bold, maxLines = 1)
                T(value, 18.sp, th.fg, weight = FontWeight.Bold)
            }
            Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(lerp(th.panel, th.tab[c.first], 0.22f))) {
                if (frac > 0f) Box(Modifier.fillMaxWidth(frac).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(th.tab[c.first]))
            }
            T(text, 13.sp, th.muted, maxLines = 1)
            T("Open →", 13.sp, th.fg, weight = FontWeight.SemiBold)
        }
    }
    val rule = if (th.glass) Color(0x1FFFFFFF) else th.hair
    Column(Modifier.riseIn("hq:areas", 1).scrollAway().fillMaxWidth().card(if (wide) 24.dp else 18.dp)) {
        if (wide) Row(Modifier.height(IntrinsicSize.Min)) {
            cells.forEachIndexed { i, c ->
                if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().padding(vertical = 20.dp).background(rule))
                WideCell(c, Modifier.weight(1f))
            }
        } else cells.chunked(2).forEachIndexed { r, pair ->
            if (r > 0) Box(Modifier.fillMaxWidth().height(1.dp).padding(horizontal = 16.dp).background(rule))
            Row(Modifier.height(IntrinsicSize.Min)) {
                Cell(pair[0], Modifier.weight(1f))
                Box(Modifier.width(1.dp).fillMaxHeight().padding(vertical = 14.dp).background(rule))
                Cell(pair[1], Modifier.weight(1f))
            }
        }
    }
}

/** Habits for the chosen day: tap to tick. The dots are the last seven days, oldest first. */
@Composable
internal fun HabitsCard(d: java.time.LocalDate, cfg: Settings, onToggle: (String) -> Unit, onEdit: () -> Unit) {
    val th = LocalTh.current
    val items = PlanCfg.habits(cfg)
    val done = PlanCfg.habitsDone(cfg, d.toString())
    val week = (6 downTo 0).map { d.minusDays(it.toLong()) }.map { PlanCfg.habitsDone(cfg, it.toString()) }
    Section("Habits", "Edit", onEdit) { Panel {
        if (items.isEmpty()) EmptyNote("No habits yet", "Tick them here each day. The dots show the last 7 days.", "Add habits", onEdit)
        items.forEach { h ->
            val on = h in done
            Row(Modifier.fillMaxWidth().tickable(onClickLabel = if (on) "Untick $h" else "Tick $h") { onToggle(h) }.padding(horizontal = 16.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(if (on) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, contentDescription = null, tint = if (on) th.tab[3] else th.muted, modifier = Modifier.size(22.dp))
                T(h, 15.sp, th.fg, Modifier.weight(1f), weight = FontWeight.Medium, maxLines = 2)
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.semantics { contentDescription = "${week.count { h in it }} of the last 7 days" }) {
                    week.forEach { w -> Box(Modifier.size(6.dp).clip(CircleShape).background(if (h in w) th.tab[3] else lerp(th.panel, th.fg, 0.12f))) }
                }
            }
        }
    } }
}
