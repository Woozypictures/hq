package uk.woozy.hq

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// Career > Work and Career > Goals, after Pebble Planner's Work and Goals pages. Work reads and writes the Notion
// Tasks database (areas Work and CIMA); Goals live in the plan, so they sync with the desktop (work.js part of index.html).

private val PRIO = listOf("High", "Normal", "Low")
private fun prioRank(p: String) = when (p) { "High" -> 0; "Normal" -> 1; "Low" -> 2; else -> 3 }
private val DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.UK)

@Composable
private fun Bar(f: Float, tc: Color) {
    val th = LocalTh.current
    Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(lerp(th.panel, th.fg, 0.08f))) {
        Box(Modifier.fillMaxWidth(f.coerceIn(0f, 1f)).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(tc))
    }
}

@Composable
private fun PrioTag(p: String) {
    val th = LocalTh.current
    if (p.isBlank()) return
    val c = when (p) { "High" -> th.warn; "Normal" -> th.amber; else -> th.muted }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(c)); T(p, 12.sp, th.muted, weight = FontWeight.Medium)
    }
}

/** One task: tick on the left, name (opens it in Notion), priority and area on the right. */
@Composable
private fun TaskRow(t: Task, tc: Color, showDue: Boolean, onTick: (Task) -> Unit, onOpen: (String) -> Unit, trailing: (@Composable () -> Unit)? = null) {
    val th = LocalTh.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(40.dp).clip(CircleShape).tickable(onClickLabel = if (t.done) "Mark ${t.title} not done" else "Mark ${t.title} done") { onTick(t) }
            .semantics { contentDescription = if (t.done) "Done" else "Not done" }, contentAlignment = Alignment.Center) {
            Icon(if (t.done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null, tint = if (t.done) tc else th.muted, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f).then(if (t.url.isNotEmpty()) Modifier.tickable(onClickLabel = "Open ${t.title}") { onOpen(t.url) } else Modifier).padding(vertical = 6.dp)) {
            T(t.title, 15.sp, if (t.done) th.muted else th.fg, weight = FontWeight.Medium, maxLines = 2)
            val meta = listOfNotNull(t.area.takeIf { it.isNotBlank() }, if (showDue && t.due.length >= 10) runCatching { LocalDate.parse(t.due.take(10)).format(DAY) }.getOrNull() else null).joinToString(", ")
            if (meta.isNotEmpty()) T(meta, 12.sp, th.muted)
        }
        PrioTag(t.priority)
        trailing?.invoke()
    }
}

/** Career > Work: plan for the day (Notion tasks in Work and CIMA), carried over, this week and the next 7 days. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WorkPage(
    s: Snapshot, tc: Color, wide: Boolean,
    onTick: (Task) -> Unit, onMove: (List<Task>, String) -> Unit, onAdd: (String, String, String, String) -> Unit, onOpen: (String) -> Unit,
) {
    val th = LocalTh.current
    val today = LocalDate.now(Cfg.zone)
    var dayS by rememberSaveable { mutableStateOf(today.toString()) }
    val day = LocalDate.parse(dayS)
    var filter by rememberSaveable { mutableStateOf("All") }
    val areas = if (filter == "All") setOf("Work", "CIMA") else setOf(filter)
    val open = s.tasks.orEmpty().filter { it.area in areas }
    val done = s.doneTasks.orEmpty().filter { it.area in areas }
    fun on(d: LocalDate, l: List<Task>) = l.filter { it.due.take(10) == d.toString() }
    val dayOpen = on(day, open).sortedBy { prioRank(it.priority) }
    val dayDone = on(day, done)
    val late = if (day == today) open.filter { it.due.length >= 10 && it.due.take(10) < today.toString() }.sortedBy { it.due } else emptyList()

    // Day picker and area filter.
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        T("\u2039", 22.sp, th.fg, Modifier.size(40.dp).clip(CircleShape).tickable(onClickLabel = "Previous day") { dayS = day.minusDays(1).toString() }.padding(top = 5.dp), center = true)
        T(if (day == today) "Today, " + day.format(DAY) else day.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.UK)), 16.sp, th.fg, weight = FontWeight.SemiBold)
        T("\u203A", 22.sp, th.fg, Modifier.size(40.dp).clip(CircleShape).tickable(onClickLabel = "Next day") { dayS = day.plusDays(1).toString() }.padding(top = 5.dp), center = true)
        if (day != today) HqChip("Today", false, tc) { dayS = today.toString() }
        Box(Modifier.weight(1f))
        listOf("All", "Work", "CIMA").forEach { f -> HqChip(f, f == filter, tc) { filter = f } }
    }

    @Composable fun plan() {
        var title by remember { mutableStateOf("") }
        var prio by remember { mutableStateOf("Normal") }
        var area by remember { mutableStateOf("Work") }
        val add = { if (title.isNotBlank()) { onAdd(title.trim(), area, day.toString(), prio); title = "" } }
        val total = dayOpen.size + dayDone.size
        Section("Plan for the day") { Panel {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    T(if (total == 0) "Nothing planned" else "${dayDone.size} of $total done", 15.sp, th.fg, Modifier.weight(1f), weight = FontWeight.SemiBold)
                }
                Bar(if (total == 0) 0f else dayDone.size.toFloat() / total, tc)
                PInput(title, "Add a task for " + (if (day == today) "today" else day.format(DAY)), Modifier.fillMaxWidth(), onDone = add) { title = it }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PRIO.forEach { p -> HqChip(p, p == prio, tc) { prio = p } }
                    Box(Modifier.width(8.dp))
                    listOf("Work", "CIMA").forEach { a -> HqChip(a, a == area, tc) { area = a } }
                    Box(Modifier.width(8.dp))
                    Box(Modifier.clip(RoundedCornerShape(50)).background(if (title.isBlank()) th.muted.copy(alpha = 0.3f) else th.fg).tickable(onClickLabel = "Add task") { add() }.padding(horizontal = 18.dp, vertical = 8.dp)) {
                        T("Add", 14.sp, th.panel, weight = FontWeight.SemiBold)
                    }
                }
            }
            if (total == 0) EmptyNote("No work tasks for this day", "Add one above. The priority goes into Notion with it.")
            dayOpen.forEach { TaskRow(it, tc, false, onTick, onOpen) }
            dayDone.forEach { TaskRow(it, tc, false, onTick, onOpen) }
        } }
        if (late.isNotEmpty()) Section("Carried over") { Panel {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                T("${late.size} from earlier days", 14.sp, th.muted, Modifier.weight(1f))
                Pill("Move all to today") { onMove(late, today.toString()) }
            }
            late.forEach { TaskRow(it, tc, true, onTick, onOpen) }
        } }
    }

    @Composable fun week() {
        val mon = day.with(java.time.DayOfWeek.MONDAY)
        Section("This week") { Panel {
            (0..6).forEach { i ->
                val d = mon.plusDays(i.toLong()); val o = on(d, open).size; val dn = on(d, done).size; val pick = d == day
                Row(Modifier.fillMaxWidth().tickable(onClickLabel = "Show " + d.format(DAY)) { dayS = d.toString() }
                    .background(if (pick) tc.copy(alpha = 0.10f) else Color.Transparent).padding(horizontal = 16.dp, vertical = 10.dp).semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        T(d.format(DAY), 15.sp, th.fg, weight = if (pick) FontWeight.SemiBold else FontWeight.Medium)
                        T(if (o + dn == 0) "Free" else "${o + dn} " + (if (o + dn == 1) "task" else "tasks") + ", $dn done", 12.sp, th.muted)
                    }
                    if (d == today) Box(Modifier.clip(RoundedCornerShape(50)).background(th.fg).padding(horizontal = 10.dp, vertical = 3.dp)) { T("today", 11.sp, th.panel, weight = FontWeight.SemiBold) }
                }
            }
        } }
        val next = (1..7).map { day.plusDays(it.toLong()) }.associateWith { on(it, open) }.filterValues { it.isNotEmpty() }
        Section("Next 7 days") { Panel {
            if (next.isEmpty()) EmptyNote("Nothing booked in", "Tasks with a date in the next week show here.")
            next.forEach { (d, l) ->
                Box(Modifier.padding(start = 16.dp, top = 10.dp)) { T(d.format(DAY), 12.sp, th.muted, weight = FontWeight.Bold, caps = true) }
                l.sortedBy { prioRank(it.priority) }.forEach { TaskRow(it, tc, false, onTick, onOpen) }
            }
        } }
        val undated = open.filter { it.due.isBlank() }.sortedBy { prioRank(it.priority) }.take(8)
        if (undated.isNotEmpty()) Section("No date") { Panel {
            undated.forEach { t -> TaskRow(t, tc, false, onTick, onOpen) { HqChip(if (day == today) "Today" else day.format(DAY), false, tc) { onMove(listOf(t), day.toString()) } } }
        } }
    }

    if (wide) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1.4f), verticalArrangement = Arrangement.spacedBy(20.dp)) { plan() }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(20.dp)) { week() }
    } else { plan(); week() }
}

/** Career > Goals: goals broken into steps with dates; progress counts itself. Kept in the plan, so it syncs. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GoalsPage(cfg: Settings, tc: Color, wide: Boolean, onCfg: (Settings) -> Unit, onNotion: () -> Unit) {
    val th = LocalTh.current
    var show by rememberSaveable { mutableStateOf("Active") }
    val all = PlanCfg.goals(cfg)
    val list = all.filter { if (show == "Done") it.done else !it.done }
    fun save(l: List<PlanCfg.Goal>) = onCfg(PlanCfg.setGoals(cfg, l))
    fun change(g: PlanCfg.Goal, f: (PlanCfg.Goal) -> PlanCfg.Goal) = save(all.map { if (it.id == g.id) f(it) else it })

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("Active", "Done").forEach { x -> HqChip(x + " " + all.count { (x == "Done") == it.done }, x == show, tc) { show = x } }
        Box(Modifier.weight(1f))
        Pill("Goals page in Notion", onNotion)
    }
    var name by remember { mutableStateOf("") }
    val addGoal = { if (name.isNotBlank()) { save(all + PlanCfg.Goal(System.currentTimeMillis().toString(36), name.trim(), false, emptyList())); name = ""; show = "Active" } }
    Section("New goal") { Panel {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            T("Name the goal, then break it into steps with dates. Progress counts itself.", 13.sp, th.muted)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PInput(name, "For example: pass E2 by March", Modifier.weight(1f), onDone = addGoal) { name = it }
                Box(Modifier.clip(RoundedCornerShape(50)).background(if (name.isBlank()) th.muted.copy(alpha = 0.3f) else th.fg).tickable(onClickLabel = "Add goal") { addGoal() }.padding(horizontal = 18.dp, vertical = 10.dp)) {
                    T("Add", 14.sp, th.panel, weight = FontWeight.SemiBold)
                }
            }
        }
    } }
    if (list.isEmpty()) Panel { EmptyNote(if (show == "Done") "No finished goals yet" else "No goals yet", if (show == "Done") "Goals you mark done move here." else "Add one above.") }
    val cards = list.map { g -> @Composable { GoalCard(g, tc, { f -> change(g, f) }, { save(all - g) }) } }
    if (wide) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        listOf(0, 1).forEach { c -> Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) { cards.filterIndexed { i, _ -> i % 2 == c }.forEach { it() } } }
    } else cards.forEach { it() }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GoalCard(g: PlanCfg.Goal, tc: Color, onChange: ((PlanCfg.Goal) -> PlanCfg.Goal) -> Unit, onDelete: () -> Unit) {
    val th = LocalTh.current
    val today = LocalDate.now(Cfg.zone)
    val n = g.steps.size; val d = g.steps.count { it.done }
    var step by remember { mutableStateOf("") }
    var due by remember { mutableStateOf("") }
    var sure by remember { mutableStateOf(false) }
    val addStep = { if (step.isNotBlank()) { onChange { it.copy(steps = it.steps + PlanCfg.Step(step.trim(), due, false)) }; step = "" } }
    val dates = listOf("" to "No date", today.with(java.time.DayOfWeek.SUNDAY).toString() to "This week",
        today.withDayOfMonth(today.lengthOfMonth()).toString() to "This month", today.plusMonths(3).toString() to "In 3 months")
    Column(Modifier.fillMaxWidth().card(20.dp).padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            T(g.name, 17.sp, th.fg, weight = FontWeight.SemiBold, maxLines = 3)
            T(if (n == 0) "No steps yet" else "$d of $n steps done", 13.sp, th.muted)
            Bar(if (n == 0) 0f else d.toFloat() / n, tc)
        }
        g.steps.sortedWith(compareBy({ it.done }, { it.d.ifEmpty { "9" } })).forEach { st ->
            val lateStep = !st.done && st.d.isNotEmpty() && st.d < today.toString()
            Row(Modifier.fillMaxWidth().tickable(onClickLabel = if (st.done) "Mark ${st.t} not done" else "Mark ${st.t} done") {
                onChange { gg -> gg.copy(steps = gg.steps.map { if (it == st) it.copy(done = !it.done) else it }) }
            }.padding(horizontal = 12.dp, vertical = 6.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(if (st.done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null, tint = if (st.done) tc else th.muted, modifier = Modifier.size(22.dp))
                T(st.t, 15.sp, if (st.done) th.muted else th.fg, Modifier.weight(1f), maxLines = 2)
                if (st.d.isNotEmpty()) T(runCatching { LocalDate.parse(st.d).format(DAY) }.getOrDefault(st.d), 12.sp, if (lateStep) th.warn else th.muted, weight = FontWeight.Medium)
            }
        }
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PInput(step, "Add a step", Modifier.fillMaxWidth(), onDone = addStep) { step = it }
            if (step.isNotBlank()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                dates.forEach { (k, l) -> HqChip(l, k == due, tc) { due = k } }
                Pill("Add step") { addStep() }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(if (g.done) "Make active again" else "Mark goal done") { onChange { it.copy(done = !it.done) } }
                Pill(if (sure) "Tap again to delete" else "Delete") { if (sure) onDelete() else sure = true }
            }
        }
    }
}
