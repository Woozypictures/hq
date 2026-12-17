package uk.woozy.hq

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Task(val title: String, val area: String, val lane: String, val score: Double, val due: String, val url: String, val id: String = "", val priority: String = "", val done: Boolean = false)
data class Countdown(val name: String, val date: String, val days: Long, val url: String)
data class Event(val id: Long, val title: String, val start: Long, val end: Long, val allDay: Boolean)
data class Health(
    val steps: Long?, val sleepMin: Long?, val restingHr: Long?,
    val activeKcal: Double?, val totalKcal: Double?, val eatenKcal: Double?, val weightKg: Double?,
)
/** Read-only summary from Woozy Fit (uk.woozy.fit). Null fields mean the provider had no value. */
data class FitSummary(
    val date: String, val kcal: Double?, val proteinG: Double?, val netCarbsG: Double?, val fatG: Double?, val waterMl: Double?,
    val kcalTarget: Double?, val proteinTarget: Double?, val netCarbsTarget: Double?, val fatTarget: Double?,
    val weightKg: Double?, val weightAt: Long?,
    val workoutToday: String?, val workoutDone: Boolean, val doneWeek: Int?, val plannedWeek: Int?,
    val checkinDate: String?, val checkinMood: Boolean, val checkinMetrics: Boolean, val checkinPhoto: Boolean,
    val readAt: Long, val stepsTarget: Double? = null,
) {
    fun toJson() = JSONObject().apply {
        fun p(k: String, v: Any?) = put(k, v ?: JSONObject.NULL)
        p("date", date); p("kcal", kcal); p("p", proteinG); p("c", netCarbsG); p("f", fatG); p("w", waterMl)
        p("kt", kcalTarget); p("pt", proteinTarget); p("ct", netCarbsTarget); p("ft", fatTarget)
        p("kg", weightKg); p("kga", weightAt); p("wo", workoutToday); put("wd", workoutDone); p("dw", doneWeek); p("pw", plannedWeek)
        p("cd", checkinDate); put("cm", checkinMood); put("cx", checkinMetrics); put("cp", checkinPhoto); put("at", readAt); p("st", stepsTarget)
    }
    companion object {
        private fun JSONObject.d(k: String): Double? = if (has(k) && !isNull(k)) getDouble(k) else null
        private fun JSONObject.l(k: String): Long? = if (has(k) && !isNull(k)) getLong(k) else null
        private fun JSONObject.i(k: String): Int? = if (has(k) && !isNull(k)) getInt(k) else null
        private fun JSONObject.s(k: String): String? = if (has(k) && !isNull(k)) getString(k).takeIf { it.isNotBlank() && !it.equals("null", true) } else null
        fun from(o: JSONObject) = FitSummary(o.optString("date"), o.d("kcal"), o.d("p"), o.d("c"), o.d("f"), o.d("w"),
            o.d("kt"), o.d("pt"), o.d("ct"), o.d("ft"), o.d("kg"), o.l("kga"), o.s("wo"), o.optBoolean("wd"), o.i("dw"), o.i("pw"),
            o.s("cd"), o.optBoolean("cm"), o.optBoolean("cx"), o.optBoolean("cp"), o.optLong("at"), o.d("st"))
    }
}
data class Session(val start: Long, val type: String, val min: Long)
/** Workouts from the last 7 days and heart rate variability, read from Health Connect (Samsung Health). */
data class SportData(val at: Long, val sessions: List<Session>, val hrvLatest: Double?, val hrvAvg7: Double?) {
    fun toJson() = JSONObject().apply {
        put("at", at); put("hl", hrvLatest ?: JSONObject.NULL); put("ha", hrvAvg7 ?: JSONObject.NULL)
        put("s", JSONArray(sessions.map { JSONObject().put("t", it.start).put("y", it.type).put("m", it.min) }))
    }
    companion object {
        fun from(o: JSONObject): SportData {
            val a = o.optJSONArray("s") ?: JSONArray()
            return SportData(o.optLong("at"),
                (0 until a.length()).map { a.getJSONObject(it).let { x -> Session(x.optLong("t"), x.optString("y"), x.optLong("m")) } },
                if (o.has("hl") && !o.isNull("hl")) o.getDouble("hl") else null,
                if (o.has("ha") && !o.isNull("ha")) o.getDouble("ha") else null)
        }
    }
}

/** Everything the app and widget show. Any section can be null if its source failed and has never worked. */
data class Snapshot(
    val updated: Long = 0,
    val tasks: List<Task>? = null,
    /** Tasks ticked done that were due in the last or next two weeks, for "X of Y done" on the Work page. */
    val doneTasks: List<Task>? = null,
    val countdowns: List<Countdown>? = null,
    val events: List<Event>? = null,
    val health: Health? = null,
    val feed: JSONObject? = null,
    val healthX: HealthExtra? = null,
    val history: HealthHistory? = null,
    val fit: FitSummary? = null,
    val sport: SportData? = null,
    /** Woozy Fit's plan (dinners, week's workouts, monthly figures) and Health Connect monthly steps and sleep. */
    val plan: JSONObject? = null,
    val errors: List<String> = emptyList(),
)

object Store {
    private fun prefs(c: Context) = c.getSharedPreferences("hq", Context.MODE_PRIVATE)

    fun token(c: Context): String = prefs(c).getString("token", "") ?: ""
    /** When on-device sources (Health Connect, watch, Woozy Fit) were last read, full or local refresh. */
    fun localAt(c: Context): Long = prefs(c).getLong("local_at", 0L)
    fun setLocalAt(c: Context, t: Long) = prefs(c).edit().putLong("local_at", t).apply()
    fun setToken(c: Context, t: String) = prefs(c).edit().putString("token", t.trim()).apply()
    fun dob(c: Context): String = prefs(c).getString("dob", "") ?: ""
    fun setDob(c: Context, d: String) = prefs(c).edit().putString("dob", d.trim()).apply()
    /** Profile: same name and height fields as Woozy Fit's Settings > Profile. */
    fun name(c: Context): String = prefs(c).getString("name", null)?.takeIf { it.isNotBlank() } ?: "Mahesh"
    fun setName(c: Context, v: String) = prefs(c).edit().putString("name", v.trim()).apply()
    fun heightCm(c: Context): String = prefs(c).getFloat("height", 0f).takeIf { it > 0f }?.let { if (it % 1f == 0f) it.toInt().toString() else it.toString() } ?: ""
    fun setHeightCm(c: Context, v: String) = prefs(c).edit().putFloat("height", v.trim().toFloatOrNull() ?: 0f).apply()
    /** Step target now lives in Settings. 0 (not set) falls back to 10,000 for the widget bar. */
    fun stepGoal(c: Context): Int = Cfg.get(c).stepsTarget.let { if (it <= 0) 10000 else it }
    fun pageCache(c: Context, id: String): List<Block>? = try {
        prefs(c).getString("pg_$id", null)?.let { raw -> JSONArray(raw).let { a -> (0 until a.length()).map { i -> a.getJSONObject(i).let { o ->
            Block(o.optString("k"), o.optString("t"), o.optString("u"), o.optBoolean("c")) } } } }
    } catch (_: Exception) { null }
    fun savePage(c: Context, id: String, l: List<Block>) = prefs(c).edit().putString("pg_$id",
        JSONArray(l.map { JSONObject().put("k", it.kind).put("t", it.text).put("u", it.url).put("c", it.checked) }).toString()).apply()
    fun asked(c: Context): Boolean = prefs(c).getBoolean("asked", false)
    fun setAsked(c: Context) = prefs(c).edit().putBoolean("asked", true).apply()

    fun load(c: Context): Snapshot {
        val raw = prefs(c).getString("snap", null) ?: return Snapshot()
        return try { fromJson(JSONObject(raw)) } catch (e: Exception) { Snapshot() }
    }

    fun save(c: Context, s: Snapshot) = prefs(c).edit().putString("snap", toJson(s).toString()).apply()

    private fun JSONObject.dOrNull(k: String): Double? = if (has(k) && !isNull(k)) getDouble(k) else null
    private fun JSONObject.lOrNull(k: String): Long? = if (has(k) && !isNull(k)) getLong(k) else null

    private fun taskJson(t: Task) = JSONObject().put("title", t.title).put("area", t.area).put("lane", t.lane)
        .put("score", t.score).put("due", t.due).put("url", t.url).put("id", t.id).put("priority", t.priority).put("done", t.done)
    private fun taskOf(o: JSONObject) = Task(o.optString("title"), o.optString("area"), o.optString("lane"), o.optDouble("score"),
        o.optString("due"), o.optString("url"), o.optString("id"), o.optString("priority"), o.optBoolean("done"))

    internal fun toJson(s: Snapshot): JSONObject = JSONObject().apply {
        put("updated", s.updated)
        s.tasks?.let { l -> put("tasks", JSONArray(l.map(::taskJson))) }
        s.doneTasks?.let { l -> put("done_tasks", JSONArray(l.map(::taskJson))) }
        s.countdowns?.let { l -> put("countdowns", JSONArray(l.map {
            JSONObject().put("name", it.name).put("date", it.date).put("days", it.days).put("url", it.url)
        })) }
        s.events?.let { l -> put("events", JSONArray(l.map {
            JSONObject().put("id", it.id).put("title", it.title).put("start", it.start)
                .put("end", it.end).put("allDay", it.allDay)
        })) }
        s.health?.let { h -> put("health", JSONObject().apply {
            put("steps", h.steps ?: JSONObject.NULL); put("sleepMin", h.sleepMin ?: JSONObject.NULL)
            put("restingHr", h.restingHr ?: JSONObject.NULL); put("activeKcal", h.activeKcal ?: JSONObject.NULL)
            put("totalKcal", h.totalKcal ?: JSONObject.NULL); put("eatenKcal", h.eatenKcal ?: JSONObject.NULL)
            put("weightKg", h.weightKg ?: JSONObject.NULL)
        }) }
        s.feed?.let { put("feed", it) }
        s.healthX?.let { put("healthX", it.toJson()) }
        s.history?.let { put("history", it.toJson()) }
        s.fit?.let { put("fit", it.toJson()) }
        s.sport?.let { put("sport", it.toJson()) }
        s.plan?.let { put("plan", it) }
        put("errors", JSONArray(s.errors))
    }

    private fun <T> JSONObject.list(k: String, f: (JSONObject) -> T): List<T>? {
        val a = optJSONArray(k) ?: return null
        return (0 until a.length()).map { f(a.getJSONObject(it)) }
    }

    private fun fromJson(o: JSONObject) = Snapshot(
        updated = o.optLong("updated"),
        tasks = o.list("tasks", ::taskOf),
        doneTasks = o.list("done_tasks", ::taskOf),
        countdowns = o.list("countdowns") { Countdown(it.optString("name"), it.optString("date"),
            it.optLong("days"), it.optString("url")) },
        events = o.list("events") { Event(it.optLong("id"), it.optString("title"), it.optLong("start"),
            it.optLong("end"), it.optBoolean("allDay")) },
        health = o.optJSONObject("health")?.let { Health(it.lOrNull("steps"), it.lOrNull("sleepMin"),
            it.lOrNull("restingHr"), it.dOrNull("activeKcal"), it.dOrNull("totalKcal"),
            it.dOrNull("eatenKcal"), it.dOrNull("weightKg")) },
        feed = o.optJSONObject("feed"),
        healthX = o.optJSONObject("healthX")?.let { HealthExtra.from(it) },
        history = o.optJSONObject("history")?.let { HealthHistory.from(it) },
        fit = o.optJSONObject("fit")?.let { FitSummary.from(it) },
        sport = o.optJSONObject("sport")?.let { SportData.from(it) },
        plan = o.optJSONObject("plan"),
        errors = o.optJSONArray("errors")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList(),
    )
}
