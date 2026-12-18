package uk.woozy.hq

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

// The top bar's actions on tablets (GlassTopBar in GlassNav.kt): search, quick add and Needs you, each a centred card.
// The desktop draws the same three as popovers (drawBell, drawAdd and the search palette in index.html).

/** One thing that needs you: an overdue or due task, a planned workout, a renewal, a heads-up problem. */
internal data class Need(val bad: Boolean, val title: String, val sub: String, val url: String? = null, val tab: Int = -1)

internal fun needsYou(s: Snapshot): List<Need> {
    val today = LocalDate.now(Cfg.zone).toString()
    val out = mutableListOf<Need>()
    s.tasks.orEmpty().filter { it.due.length >= 10 && it.due.take(10) <= today }.forEach { t ->
        val late = t.due.take(10) < today
        out += Need(late, t.title, (if (late) "Overdue, " else "Due today, ") + t.area.ifBlank { "task" }, url = t.url)
    }
    s.fit?.let { f -> if (!f.workoutToday.isNullOrBlank() && !f.workoutDone) out += Need(false, f.workoutToday, "Workout planned today", tab = 2) }
    s.feed?.optJSONObject("money")?.optJSONArray("renewals")?.let { a ->
        (0 until a.length()).mapNotNull { a.optJSONObject(it) }.forEach { r ->
            val d = if (r.isNull("days_left")) -1 else r.optInt("days_left", -1)
            if (d in 0..30) out += Need(false, r.optString("name").ifBlank { "Renewal" }, "Renews in $d " + (if (d == 1) "day" else "days"), tab = 1)
        }
    }
    s.feed?.optJSONArray("heads_up")?.let { a ->
        (0 until a.length()).mapNotNull { a.optJSONObject(it) }.filter { it.optString("level") == "bad" }.forEach { out += Need(true, it.optString("text"), "Heads up") }
    }
    return out
}

/** A centred card over the page with a title, for the top bar's actions. */
@Composable
internal fun TopDialog(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val th = LocalTh.current
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.widthIn(max = 560.dp).fillMaxWidth().heightIn(max = 640.dp).clip(RoundedCornerShape(26.dp))
                .background(if (th.glass) Color(0xF22E2E2E) else th.panel).padding(vertical = 14.dp),
        ) {
            T(title, 18.sp, th.fg, Modifier.padding(horizontal = 20.dp, vertical = 6.dp), weight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
internal fun NeedsYouDialog(s: Snapshot, onDismiss: () -> Unit, onOpen: (String) -> Unit, onTab: (Int) -> Unit) {
    val th = LocalTh.current
    val list = needsYou(s)
    TopDialog("Needs you", onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            if (list.isEmpty()) Muted("Nothing needs you right now.")
            list.forEach { n ->
                Row(
                    Modifier.fillMaxWidth().tickable(onClickLabel = "Open ${n.title}") { onDismiss(); if (n.url != null) onOpen(n.url) else if (n.tab >= 0) onTab(n.tab) }
                        .padding(horizontal = 20.dp, vertical = 11.dp).semantics(mergeDescendants = true) {},
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(Modifier.padding(top = 6.dp).size(8.dp).clip(CircleShape).background(if (n.bad) th.warn else th.amber))
                    Column(Modifier.weight(1f)) {
                        T(n.title, 15.sp, th.fg, weight = FontWeight.Medium, maxLines = 2)
                        T(n.sub, 13.sp, th.muted)
                    }
                }
            }
        }
    }
}

/** Pages, tasks and settings in one search. Empty search lists the pages. */
@Composable
internal fun SearchDialog(s: Snapshot, onDismiss: () -> Unit, onPage: (Int, String) -> Unit, onOpen: (String) -> Unit, onSettings: (String) -> Unit) {
    val th = LocalTh.current
    var q by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val pages = TAB_NAMES.mapIndexed { i, n -> Triple(n, i, "") } +
        listOf(1 to Links.LIFE_PAGES, 2 to Links.HEALTH_PAGES, 3 to Links.CAREER_PAGES, 4 to Links.CREATE_PAGES).flatMap { (i, l) -> l.map { Triple(it.first, i, it.first) } }
    val k = q.trim().lowercase()
    val hitPages = pages.filter { k.isEmpty() || it.first.lowercase().contains(k) }
    val hitTasks = if (k.isEmpty()) emptyList() else s.tasks.orEmpty().filter { it.title.lowercase().contains(k) }.take(8)
    val hitSet = if (k.isEmpty()) emptyList() else PAGE_TITLES.entries.filter { it.value.lowercase().contains(k) }
    TopDialog("Search", onDismiss) {
        PInput(q, "Pages, tasks and settings", Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth().focusRequester(focus)) { q = it }
        Column(Modifier.verticalScroll(rememberScrollState())) {
            @Composable fun row(title: String, sub: String, go: () -> Unit) {
                Column(Modifier.fillMaxWidth().tickable(onClickLabel = "Open $title") { onDismiss(); go() }.padding(horizontal = 20.dp, vertical = 10.dp).semantics(mergeDescendants = true) {}) {
                    T(title, 15.sp, th.fg, weight = FontWeight.Medium, maxLines = 2); T(sub, 13.sp, th.muted)
                }
            }
            if (hitPages.isEmpty() && hitTasks.isEmpty() && hitSet.isEmpty()) Muted("Nothing matches \"$q\".")
            hitPages.forEach { (n, i, sub) -> row(n, if (sub.isEmpty()) "Tab" else TAB_NAMES[i]) { onPage(i, sub) } }
            hitTasks.forEach { t -> row(t.title, "Task" + (t.area.takeIf { it.isNotBlank() }?.let { ", $it" } ?: "")) { onOpen(t.url) } }
            hitSet.forEach { e -> row(e.value, "Settings") { onSettings(e.key) } }
        }
    }
}

internal val TASK_AREAS = listOf("Flat", "Health", "CIMA", "Content", "Money", "Life admin", "Work", "Music")

/** New Notion task: name, area, day and priority. [area] and [due] start from where it was opened. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QuickAddDialog(area: String, due: String, onDismiss: () -> Unit, onNote: (String) -> Unit = {}, onAdd: (title: String, area: String, due: String, priority: String) -> Unit) {
    val th = LocalTh.current
    var kind by remember { mutableStateOf("Task") }
    var title by remember { mutableStateOf("") }
    var a by remember { mutableStateOf(area) }
    var d by remember { mutableStateOf(due) }
    var p by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val today = LocalDate.now(Cfg.zone)
    val days = listOf("" to "No date", today.toString() to "Today", today.plusDays(1).toString() to "Tomorrow",
        today.with(java.time.temporal.TemporalAdjusters.next(java.time.DayOfWeek.MONDAY)).toString() to "Next Monday")
    val add = { if (title.isNotBlank()) { if (kind == "Note") onNote(title.trim()) else onAdd(title.trim(), a, d, p); onDismiss() } }
    TopDialog("Quick add", onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("Task", "Note").forEach { x -> HqChip(x, x == kind) { kind = x } } }
            PInput(title, if (kind == "Note") "Write a note" else "What needs doing", Modifier.fillMaxWidth().focusRequester(focus), onDone = add) { title = it }
            if (kind == "Task") {
            T("Area", 13.sp, th.muted, weight = FontWeight.Medium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TASK_AREAS.forEach { x -> HqChip(x, x == a) { a = if (a == x) "" else x } }
            }
            T("When", 13.sp, th.muted, weight = FontWeight.Medium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                (days + if (d.isNotEmpty() && days.none { it.first == d }) listOf(d to Fmt.date(LocalDate.parse(d))) else emptyList()).forEach { (k, n) -> HqChip(n, k == d) { d = k } }
            }
            T("Priority", 13.sp, th.muted, weight = FontWeight.Medium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("High", "Normal", "Low").forEach { x -> HqChip(x, x == p) { p = if (p == x) "" else x } }
            }
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.clip(RoundedCornerShape(50)).background(if (title.isBlank()) th.muted.copy(alpha = 0.3f) else th.fg).tickable(onClickLabel = "Add task") { add() }.padding(horizontal = 22.dp, vertical = 11.dp)) {
                    T("Add", 15.sp, th.panel, weight = FontWeight.SemiBold)
                }
            }
        }
    }
}
