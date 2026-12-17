package uk.woozy.hq

import android.content.Context
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.time.TimeRangeFilter
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.Period
import java.time.YearMonth
import java.time.ZoneId

/**
 * Your plans, kept in Settings so they sync to the tablet and the desktop like every other setting (newest change wins):
 *   year: {theme, goals: [{name, start, target, current, unit, auto}]}   auto: weight, instagram, youtube or ""
 *   checklist: {day, items: [text], done: {"2026-12": [text]}}         the monthly money-day list
 *   days: {MON: "Office day", ...}                                      a theme per weekday for the week board
 *   hashtags: [text]                                                    tracked for Trending
 *   habits: {items: [text], done: {"2026-12-09": [text]}}               daily habits for Home (ticked per day)
 *   paused: [text]                                                      hashtags paused (kept, but the morning task skips them)
 *   ideas: [{t, note, at}]                                              saved from Trending; the morning task files them in Notion
 */
/** Pauses [tag] if it is tracked, or resumes it if it is paused. */
fun togglePaused(p: JSONObject, tag: String) {
    val a = p.optJSONArray("paused") ?: JSONArray().also { p.put("paused", it) }
    val i = (0 until a.length()).firstOrNull { a.optString(it).equals(tag, true) }
    if (i != null) a.remove(i) else a.put(tag)
}

object PlanCfg {
    val DEFAULT: String = JSONObject()
        .put("year", JSONObject().put("theme", "").put("goals", JSONArray()))
        .put("checklist", JSONObject().put("day", 1).put("items", JSONArray(listOf(
            "Move money to savings", "Check spending against the budget", "Pay anything not on direct debit",
            "Update savings goals in Notion", "Submit meter readings", "Review subscriptions",
        ))).put("done", JSONObject()))
        .put("days", JSONObject())
        .put("hashtags", JSONArray())
        .put("ideas", JSONArray())
        .toString()

    // Reading the plan happens many times per recomposition (every day ring, habit and card), so the parsed plan is kept
    // until the text changes. Callers of [of] only read it; [edit] always works on its own copy.
    private class Parsed(val text: String, val json: JSONObject)
    @Volatile private var memo: Parsed? = null
    private fun parse(t: String): JSONObject = runCatching { JSONObject(t) }.getOrElse { JSONObject(DEFAULT) }
    fun of(s: Settings): JSONObject {
        memo?.let { if (it.text == s.plan) return it.json }
        return parse(s.plan).also { memo = Parsed(s.plan, it) }
    }

    /** Returns settings with [edit] applied to a copy of the plan. */
    fun edit(s: Settings, edit: (JSONObject) -> Unit): Settings { val o = parse(s.plan); edit(o); return s.copy(plan = o.toString()) }

    fun month(d: LocalDate = LocalDate.now(Cfg.zone)) = YearMonth.from(d).toString()

    fun checklist(s: Settings): Pair<List<String>, Set<String>> {
        val c = of(s).optJSONObject("checklist") ?: JSONObject()
        val items = c.optJSONArray("items").let { a -> if (a == null) emptyList() else (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() } }
        val done = c.optJSONObject("done")?.optJSONArray(month()).let { a -> if (a == null) emptySet() else (0 until a.length()).map { a.optString(it) }.toSet() }
        return items to done
    }

    /** Daily habits (her planner's Habits card): items, and the ones ticked on each day (last 60 days kept). */
    val DEFAULT_HABITS = listOf("Wake up by 9:30", "Take vitamins", "CIMA study", "Phone management", "Update finances")

    fun habits(s: Settings): List<String> {
        val h = of(s).optJSONObject("habits") ?: return DEFAULT_HABITS
        val a = h.optJSONArray("items") ?: return DEFAULT_HABITS
        return (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() }
    }

    fun habitsDone(s: Settings, date: String): Set<String> =
        of(s).optJSONObject("habits")?.optJSONObject("done")?.optJSONArray(date).let { a -> if (a == null) emptySet() else (0 until a.length()).map { a.optString(it) }.toSet() }

    fun toggleHabit(s: Settings, date: String, item: String): Settings = edit(s) { o ->
        val h = o.optJSONObject("habits") ?: JSONObject().put("items", JSONArray(DEFAULT_HABITS)).also { o.put("habits", it) }
        if (!h.has("items")) h.put("items", JSONArray(DEFAULT_HABITS))
        val done = h.optJSONObject("done") ?: JSONObject().also { h.put("done", it) }
        val cur = done.optJSONArray(date).let { a -> if (a == null) mutableListOf() else (0 until a.length()).map { a.optString(it) }.toMutableList() }
        if (item in cur) cur.remove(item) else cur.add(item)
        done.put(date, JSONArray(cur))
        val cut = LocalDate.now(Cfg.zone).minusDays(60).toString()
        done.keys().asSequence().toList().filter { it < cut }.forEach { done.remove(it) }
    }

    fun setHabits(s: Settings, items: List<String>): Settings = edit(s) { o ->
        val h = o.optJSONObject("habits") ?: JSONObject().also { o.put("habits", it) }
        h.put("items", JSONArray(items.map { it.trim() }.filter { it.isNotEmpty() }.distinct()))
    }

    fun toggle(s: Settings, item: String): Settings = edit(s) { o ->
        val c = o.optJSONObject("checklist") ?: JSONObject().also { o.put("checklist", it) }
        val done = c.optJSONObject("done") ?: JSONObject().also { c.put("done", it) }
        val m = month()
        val cur = done.optJSONArray(m).let { a -> if (a == null) mutableListOf() else (0 until a.length()).map { a.optString(it) }.toMutableList() }
        if (item in cur) cur.remove(item) else cur.add(item)
        // Keep the last 12 months of ticks only.
        done.keys().asSequence().toList().sorted().dropLast(12).forEach { done.remove(it) }
        done.put(m, JSONArray(cur))
    }

    /** Mood and energy for a day (Pebble's trackers): plan.checkin[date] = {m, e}. Tapping the same value again clears it. */
    val MOODS = listOf("Heavy", "Low", "Okay", "Good", "Great")
    fun checkin(s: Settings, date: String): Pair<String?, Int?> {
        val o = of(s).optJSONObject("checkin")?.optJSONObject(date) ?: return null to null
        return o.optString("m").takeIf { it in MOODS } to o.optInt("e", 0).takeIf { it in 1..5 }
    }
    fun setCheckin(s: Settings, date: String, mood: String?, energy: Int?): Settings = edit(s) { o ->
        val c = o.optJSONObject("checkin") ?: JSONObject().also { o.put("checkin", it) }
        val cur = c.optJSONObject(date) ?: JSONObject()
        if (mood != null) { if (cur.optString("m") == mood) cur.remove("m") else cur.put("m", mood) }
        if (energy != null) { if (cur.optInt("e", 0) == energy) cur.remove("e") else cur.put("e", energy) }
        if (cur.length() == 0) c.remove(date) else c.put(date, cur)
        val cut = LocalDate.now(Cfg.zone).minusDays(60).toString()
        c.keys().asSequence().toList().filter { it < cut }.forEach { c.remove(it) }
    }

    /** Goals with dated steps (Pebble's Goals, on Career): plan.goals = [{id, name, done, steps: [{t, d, done}]}]. */
    data class Step(val t: String, val d: String, val done: Boolean)
    data class Goal(val id: String, val name: String, val done: Boolean, val steps: List<Step>)
    fun goals(s: Settings): List<Goal> {
        val a = of(s).optJSONArray("goals") ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { g ->
            val st = g.optJSONArray("steps")
            Goal(g.optString("id"), g.optString("name"), g.optBoolean("done"),
                if (st == null) emptyList() else (0 until st.length()).mapNotNull { st.optJSONObject(it) }.map { Step(it.optString("t"), it.optString("d"), it.optBoolean("done")) })
        }
    }
    fun setGoals(s: Settings, list: List<Goal>): Settings = edit(s) { o ->
        o.put("goals", JSONArray(list.map { g ->
            JSONObject().put("id", g.id).put("name", g.name).put("done", g.done)
                .put("steps", JSONArray(g.steps.map { JSONObject().put("t", it.t).put("d", it.d).put("done", it.done) }))
        }))
    }

    fun dayTheme(s: Settings, d: LocalDate): String = of(s).optJSONObject("days")?.optString(d.dayOfWeek.name.take(3)).orEmpty()
}

/** One line of "Improving or slipping". [good] is +1 when higher is better, -1 when lower is better. */
data class Trend(val name: String, val last3: Double, val prev3: Double, val unit: String, val good: Int) {
    val change: Double get() = if (prev3 == 0.0) 0.0 else (last3 - prev3) / prev3 * 100
    /** "improving", "steady" or "slipping": within 2% either way counts as steady. */
    val verdict: String get() = when { kotlin.math.abs(change) < 2 -> "steady"; change * good > 0 -> "improving"; else -> "slipping" }
}

object Trends {
    /** Last 3 whole months against the 3 before. Needs at least one value in each half. Index 6 is this month (left out). */
    fun of(plan: JSONObject?, feed: JSONObject?): List<Trend> {
        if (plan == null) return emptyList()
        val out = ArrayList<Trend>()
        fun arr(a: JSONArray?): List<Double?> = if (a == null) emptyList() else (0 until a.length()).map { if (a.isNull(it)) null else a.optDouble(it).takeIf { v -> !v.isNaN() } }
        fun add(name: String, a: List<Double?>, unit: String, good: Int, zeroIsData: Boolean = false) {
            if (a.size < 7) return
            fun avg(l: List<Double?>) = l.filterNotNull().filter { zeroIsData || it > 0 }.takeIf { it.isNotEmpty() }?.average()
            val p = avg(a.subList(0, 3)) ?: return
            val l = avg(a.subList(3, 6)) ?: return
            out += Trend(name, l, p, unit, good)
        }
        val fit = plan.optJSONObject("fit")
        val hc = plan.optJSONObject("hc")
        add("Steps a day", arr(hc?.optJSONArray("steps")), "", 1)
        add("Sleep a night", arr(hc?.optJSONArray("sleep")), "min", 1)
        add("Workouts a month", arr(fit?.optJSONArray("workouts_n")).map { it ?: 0.0 }, "", 1, zeroIsData = true)
        add("Protein a day", arr(fit?.optJSONArray("protein")), "g", 1)
        add("Weight", arr(fit?.optJSONArray("weight")), "kg", -1)
        // Followers and subscribers at the end of each month, from the Metricool task (content_stats.monthly).
        val mon = feed?.optJSONObject("content_stats")?.optJSONObject("monthly")
        add("Instagram followers", arr(mon?.optJSONArray("instagram")), "", 1)
        add("YouTube subscribers", arr(mon?.optJSONArray("youtube")), "", 1)
        return out
    }
}

/** Reads Woozy Fit's plan (dinners, this week's workouts, monthly figures) and six months of steps and sleep. */
object PlanSrc {
    private val URI = android.net.Uri.parse("content://uk.woozy.fit.summary")

    suspend fun read(c: Context): JSONObject {
        val out = JSONObject()
        runCatching {
            val b = c.contentResolver.call(URI, "plan", null, null)
            b?.getString("json")?.let { out.put("fit", JSONObject(it)) }
        }
        runCatching { out.put("hc", monthly(c)) }
        out.put("at", System.currentTimeMillis())
        return out
    }

    /** Average steps a day and sleep a night for each of the last 6 months and this month, oldest first. */
    private suspend fun monthly(c: Context): JSONObject {
        val (hc, g) = HealthExtraSrc.client(c)
        val zone = ZoneId.systemDefault()
        val now = YearMonth.now(zone)
        val months = (6 downTo 0).map { now.minusMonths(it.toLong()) }
        val start = months.first().atDay(1)
        val today = LocalDate.now(zone)
        val steps = ArrayList<Any>(); val sleep = ArrayList<Any>()
        val stepDays = HashMap<YearMonth, MutableList<Long>>()
        if (HealthExtraSrc.has(g, StepsRecord::class)) {
            hc.aggregateGroupByPeriod(AggregateGroupByPeriodRequest(setOf(StepsRecord.COUNT_TOTAL),
                TimeRangeFilter.between(start.atStartOfDay(), today.plusDays(1).atStartOfDay()), Period.ofDays(1))).forEach { r ->
                val v = r.result[StepsRecord.COUNT_TOTAL] ?: return@forEach
                if (v > 0) stepDays.getOrPut(YearMonth.from(r.startTime.toLocalDate())) { mutableListOf() }.add(v)
            }
        }
        val sleepDays = HashMap<YearMonth, MutableList<Long>>()
        if (HealthExtraSrc.has(g, SleepSessionRecord::class)) {
            hc.aggregateGroupByPeriod(AggregateGroupByPeriodRequest(setOf(SleepSessionRecord.SLEEP_DURATION_TOTAL),
                TimeRangeFilter.between(start.minusDays(1).atTime(18, 0), today.atTime(18, 0)), Period.ofDays(1))).forEach { r ->
                val m = r.result[SleepSessionRecord.SLEEP_DURATION_TOTAL]?.toMinutes() ?: return@forEach
                if (m > 0) sleepDays.getOrPut(YearMonth.from(r.startTime.toLocalDate().plusDays(1))) { mutableListOf() }.add(m)
            }
        }
        months.forEach { m ->
            steps.add(stepDays[m]?.average()?.let { Math.round(it) } ?: JSONObject.NULL)
            sleep.add(sleepDays[m]?.average()?.let { Math.round(it) } ?: JSONObject.NULL)
        }
        return JSONObject().put("months", JSONArray(months.map { it.toString() })).put("steps", JSONArray(steps)).put("sleep", JSONArray(sleep))
    }
}
