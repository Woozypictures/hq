package uk.woozy.hq

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAccessor
import java.util.Locale
import kotlin.math.roundToInt

val HOME_CARDS = listOf("schedule", "trackers", "habits", "one", "brief", "headsup", "tasks", "week", "slipping", "checklist", "since", "waiting", "hints", "vitals", "calories", "events", "countdowns", "feed", "steps", "sleep", "rhr")
/** The quick-glance Home: the morning view without the cards other widgets and tabs already cover. */
val GLANCE_ORDER = listOf("one", "brief", "events", "countdowns", "tasks", "calories", "vitals", "habits", "week", "headsup", "since", "slipping")
val HOME_NAMES = mapOf(
    "schedule" to "Day schedule", "trackers" to "Trackers", "habits" to "Habits", "one" to "Today's one thing", "week" to "This week", "slipping" to "Improving or slipping", "checklist" to "Money day checklist",
    "brief" to "Morning brief and quote", "headsup" to "Heads up", "since" to "Since yesterday", "waiting" to "Waiting on others", "hints" to "Connect hints",
    "tasks" to "Priority tasks", "vitals" to "Steps, sleep and heart rate (small cards)", "calories" to "Health: macros, steps, sleep, heart rate",
    "steps" to "Steps (wide card)", "sleep" to "Sleep (wide card)", "rhr" to "Resting heart rate (wide card)",
    "events" to "Upcoming events", "countdowns" to "Countdowns", "feed" to "HQ Feed",
)
val HEALTH_CARDS = listOf("plan", "sport", "recovery", "muscles", "photos", "steps", "sleep", "rhr", "weight", "nutrition", "fitness", "activity", "weekly")
val HEALTH_NAMES = mapOf(
    "plan" to "Training plan and suggestion", "sport" to "Workouts this week", "recovery" to "Recovery", "muscles" to "Muscle map", "photos" to "Progress photos",
    "steps" to "Steps", "sleep" to "Sleep", "rhr" to "Resting heart rate", "weight" to "Weight",
    "nutrition" to "Nutrition", "fitness" to "Woozy Fit (workout and check-in)", "activity" to "Calories burned", "weekly" to "Weekly overview",
)
val THEME_IDS = setOf("woozy", "everfit", "hq", "frosted", "colourful", "standard", "calm", "seventies", "japandi", "riviera", "editorial", "notebook", "riso", "solarpunk", "bauhaus", "chrome", "digital", "noir", "athletic", "arcade")
val INTERVALS = listOf(15, 30, 60, 120, 240, 360)

/** Every user preference lives here. Targets of 0 mean "not set". */
data class Settings(
    val theme: String = "woozy",
    val appearance: String = "system",
    val homeWide: Set<String> = emptySet(),
    val tempUnit: String = "C",
    val distanceUnit: String = "km",
    val weightUnit: String = "kg",
    val currency: String = "GBP",
    val dateFormat: String = "DD/MM/YYYY",
    val timezone: String = "Europe/London",
    val weekStart: String = "MON",
    val address: String = "they",
    val language: String = "en-GB",
    val time24: Boolean = true,
    val stepsTarget: Int = 10000,
    val sleepTargetMin: Int = 480,
    val caloriesTarget: Int = 2297,
    val proteinTarget: Int = 150,
    val carbsTarget: Int = 260,
    val fatTarget: Int = 70,
    val fibreTarget: Int = 0,
    val waterTargetMl: Int = 0,
    val weighInsPerWeek: Int = 0,
    val healthHidden: Set<String> = emptySet(),
    val homeOrder: List<String> = HOME_CARDS,
    val homeHidden: Set<String> = HOME_CARDS.toSet() - GLANCE_ORDER.toSet(),
    val tabOrder: Map<String, List<String>> = emptyMap(),
    val autoRefresh: Boolean = true,
    val intervalMin: Int = 30,
    val refreshOnLaunch: Boolean = true,
    val retainData: Boolean = true,
    val showErrors: Boolean = true,
    /** Reduce effects: still background lines, solid glass, pages fade. Shared with Woozy Fit and the desktop. */
    val reduceEffects: Boolean = false,
    /** Text size: "normal" or "large". Start page: "last", "home", "life", "health", "career" or "create". Hidden pages are "tab/Page". */
    val textSize: String = "normal",
    val startPage: String = "last",
    val quietOn: Boolean = false,
    val quietFrom: String = "22:30",
    val quietTo: String = "07:00",
    val nMorning: Boolean = false,
    val morningAt: String = "07:30",
    val hiddenPages: Set<String> = emptySet(),
    /** Privacy mode: money is blurred until the eye in the Life header is pressed. Kept on this device only. */
    val hideMoney: Boolean = true,
    val nOverdue: Boolean = false,
    val nCountdowns: Boolean = false,
    val nFailed: Boolean = false,
    val nSources: Boolean = false,
    /** Year plan, money-day checklist, day themes, tracked hashtags and saved ideas (see PlanCfg). */
    val plan: String = PlanCfg.DEFAULT,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("theme", theme); put("appearance", appearance); put("homeWide", JSONArray(homeWide.toList())); put("macroSeed", true); put("carbsTarget", carbsTarget); put("fatTarget", fatTarget); put("tempUnit", tempUnit); put("distanceUnit", distanceUnit); put("weightUnit", weightUnit)
        put("currency", currency); put("dateFormat", dateFormat); put("timezone", timezone); put("weekStart", weekStart); put("address", address); put("language", language)
        put("time24", time24); put("stepsTarget", stepsTarget); put("sleepTargetMin", sleepTargetMin)
        put("caloriesTarget", caloriesTarget); put("proteinTarget", proteinTarget); put("fibreTarget", fibreTarget)
        put("waterTargetMl", waterTargetMl); put("weighInsPerWeek", weighInsPerWeek)
        put("healthHidden", JSONArray(healthHidden.toList())); put("homeOrder", JSONArray(homeOrder)); put("homeV2", true); put("homeV3", true)
        put("homeHidden", JSONArray(homeHidden.toList()))
        put("tabOrder", JSONObject().also { o -> tabOrder.forEach { (k, v) -> o.put(k, JSONArray(v)) } })
        put("autoRefresh", autoRefresh); put("intervalMin", intervalMin); put("refreshOnLaunch", refreshOnLaunch)
        put("retainData", retainData); put("showErrors", showErrors); put("reduceEffects", reduceEffects); put("privacyOn", hideMoney)
        put("textSize", textSize); put("startPage", startPage); put("quietOn", quietOn); put("quietFrom", quietFrom); put("quietTo", quietTo); put("nMorning", nMorning); put("morningAt", morningAt); put("hiddenPages", JSONArray(hiddenPages.toList()))
        put("nOverdue", nOverdue); put("nCountdowns", nCountdowns); put("nFailed", nFailed); put("nSources", nSources)
        put("planSeed", true)
        put("plan", runCatching { JSONObject(plan) }.getOrElse { JSONObject(PlanCfg.DEFAULT) })
    }

    companion object {
        /** Reads any subset of keys; missing or invalid values fall back to [b]. */
        fun fromJson(o: JSONObject, b: Settings = Settings()): Settings {
            fun str(k: String, ok: Set<String>, d: String) = if (o.has(k)) o.optString(k, d).takeIf { it in ok } ?: d else d
            fun int(k: String, d: Int, lo: Int, hi: Int) = if (o.has(k)) o.optInt(k, d).coerceIn(lo, hi) else d
            fun bool(k: String, d: Boolean) = if (o.has(k)) o.optBoolean(k, d) else d
            fun list(k: String): List<String>? = o.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.optString(it) } }
            // Targets saved before the Cronometer defaults existed (still 0) are filled once with those defaults.
            fun tgt(k: String, seed: Int, d: Int, hi: Int): Int =
                if (!o.has(k)) d else o.optInt(k, d).coerceIn(0, hi).let { if (it == 0 && !o.optBoolean("macroSeed", false)) seed else it }
            val saved = list("homeOrder")?.filter { it in HOME_CARDS }?.distinct()
            // New cards: Today's one thing goes first, the rest come after Priority tasks.
            val order0 = if (saved != null && "vitals" in saved) saved else b.homeOrder
            // 15 Dec: Home leads with Today's one thing, Morning brief and Upcoming events; Day schedule (same as
            // Upcoming events) and Trackers (same as the macros and steps cards) are hidden. Done once.
            val v2 = o.optBoolean("homeV2", false)
            val order1 = if (v2) order0 else GLANCE_ORDER + order0.filter { it !in GLANCE_ORDER }
            val order = order1.let { o ->
                var l = o
                if ("one" !in l) l = listOf("one") + l
                listOf("week", "slipping", "checklist").reversed().forEach { k -> if (k !in l) { val i = l.indexOf("tasks"); l = if (i >= 0) l.take(i + 1) + k + l.drop(i + 1) else l + k } }
                l
            }
            val tz = if (o.has("timezone")) o.optString("timezone") else b.timezone
            return Settings(
                theme = str("theme", THEME_IDS, b.theme),
                appearance = str("appearance", setOf("system", "light", "dark"), b.appearance),
                homeWide = list("homeWide")?.filter { it in setOf("steps", "sleep", "rhr") }?.toSet() ?: b.homeWide,
                carbsTarget = tgt("carbsTarget", 260, b.carbsTarget, 1000), fatTarget = tgt("fatTarget", 70, b.fatTarget, 500),
                tempUnit = str("tempUnit", setOf("C", "F"), b.tempUnit),
                distanceUnit = str("distanceUnit", setOf("km", "mi"), b.distanceUnit),
                weightUnit = str("weightUnit", setOf("kg", "lb", "st"), b.weightUnit),
                currency = str("currency", setOf("GBP", "USD", "EUR", "INR", "AUD", "CAD", "CHF", "JPY", "AED"), b.currency),
                dateFormat = str("dateFormat", setOf("DD/MM/YYYY", "MM/DD/YYYY", "YYYY-MM-DD", "D MMM YYYY"), b.dateFormat),
                timezone = if (tz == "device" || runCatching { ZoneId.of(tz) }.isSuccess) tz else b.timezone,
                weekStart = str("weekStart", setOf("MON", "SUN"), b.weekStart),
                address = str("address", setOf("he", "she", "they"), b.address),
                language = str("language", setOf("en-GB", "en-US"), b.language),
                time24 = bool("time24", b.time24),
                stepsTarget = int("stepsTarget", b.stepsTarget, 0, 100000),
                sleepTargetMin = int("sleepTargetMin", b.sleepTargetMin, 0, 960),
                caloriesTarget = tgt("caloriesTarget", 2297, b.caloriesTarget, 10000),
                proteinTarget = tgt("proteinTarget", 150, b.proteinTarget, 1000),
                fibreTarget = int("fibreTarget", b.fibreTarget, 0, 500),
                waterTargetMl = int("waterTargetMl", b.waterTargetMl, 0, 20000),
                weighInsPerWeek = int("weighInsPerWeek", b.weighInsPerWeek, 0, 21),
                healthHidden = list("healthHidden")?.filter { it in HEALTH_CARDS }?.toSet() ?: b.healthHidden,
                homeOrder = order + HOME_CARDS.filter { it !in order },
                // Settings saved before the plan cards existed: keep the money-day list off Home (it lives on Life).
                homeHidden = (list("homeHidden")?.filter { it in HOME_CARDS }?.toSet() ?: b.homeHidden) + (if (o.has("homeHidden") && !o.optBoolean("planSeed")) setOf("checklist") else emptySet()) +
                    (if (!o.optBoolean("homeV2", false)) setOf("schedule", "trackers") else emptySet()) - (if (!o.optBoolean("homeV2", false)) setOf("one", "brief", "events", "calories", "vitals") else emptySet()) +
                    // 15 Dec (v3): the Health card now holds steps, sleep and heart rate under the macros, so the separate row hides. Once.
                    (if (!o.optBoolean("homeV3", false)) setOf("vitals") else emptySet()) - (if (!o.optBoolean("homeV3", false)) setOf("calories") else emptySet()),
                tabOrder = o.optJSONObject("tabOrder")?.let { to -> to.keys().asSequence().associateWith { k -> to.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList() } } ?: b.tabOrder,
                autoRefresh = bool("autoRefresh", b.autoRefresh),
                intervalMin = int("intervalMin", b.intervalMin, 15, 1440),
                refreshOnLaunch = bool("refreshOnLaunch", b.refreshOnLaunch),
                retainData = bool("retainData", b.retainData),
                showErrors = bool("showErrors", b.showErrors),
                reduceEffects = bool("reduceEffects", b.reduceEffects),
                textSize = o.optString("textSize", b.textSize).let { if (it == "large") "large" else "normal" },
                quietOn = bool("quietOn", b.quietOn), quietFrom = o.optString("quietFrom", b.quietFrom), quietTo = o.optString("quietTo", b.quietTo),
                nMorning = bool("nMorning", b.nMorning), morningAt = o.optString("morningAt", b.morningAt),
                startPage = o.optString("startPage", b.startPage).let { if (it in listOf("last", "home", "life", "health", "career", "create")) it else "last" },
                hiddenPages = list("hiddenPages")?.toSet() ?: b.hiddenPages,
                hideMoney = bool("privacyOn", b.hideMoney),
                nOverdue = bool("nOverdue", b.nOverdue), nCountdowns = bool("nCountdowns", b.nCountdowns),
                nFailed = bool("nFailed", b.nFailed), nSources = bool("nSources", b.nSources),
                plan = o.optJSONObject("plan")?.toString() ?: b.plan,
            )
        }
    }
}

/** Settings live in their own file, apart from the cached data and the Notion token. */
object SettingsStore {
    private fun sp(c: Context) = c.getSharedPreferences("hq_settings", Context.MODE_PRIVATE)

    fun load(c: Context): Settings {
        val raw = sp(c).getString("json", null)
        if (raw != null) return try { Settings.fromJson(JSONObject(raw)) } catch (_: Exception) { Settings() }
        // First run of this version: copy theme and step goal from the old store. The old values are left untouched.
        val old = c.getSharedPreferences("hq", Context.MODE_PRIVATE)
        var s = Settings()
        if (old.contains("theme")) s = s.copy(theme = old.getString("theme", "hq")?.takeIf { it in THEME_IDS } ?: "hq")
        if (old.contains("stepGoal")) s = s.copy(stepsTarget = old.getInt("stepGoal", 10000).coerceIn(0, 100000))
        save(c, s)
        return s
    }

    fun save(c: Context, s: Settings) { sp(c).edit().putString("json", s.toJson().toString()).apply() }
}

/** In-memory copy of the settings, shared by the app, widget and background worker. */
object Cfg {
    @Volatile private var cur: Settings? = null
    fun get(c: Context): Settings = cur ?: SettingsStore.load(c).also { cur = it }
    fun set(c: Context, s: Settings) { cur = s; SettingsStore.save(c, s) }
    val s: Settings get() = cur ?: Settings()
    val zone: ZoneId get() = if (s.timezone == "device") ZoneId.systemDefault() else runCatching { ZoneId.of(s.timezone) }.getOrDefault(ZoneId.of("Europe/London"))
}

/** Display formatting that follows the unit and format preferences. */
object Fmt {
    private val UK = Locale.UK
    fun temp(c: Double) = if (Cfg.s.tempUnit == "F") "${(c * 9 / 5 + 32).roundToInt()}°F" else "${c.roundToInt()}°C"

    fun weight(kg: Double): String = when (Cfg.s.weightUnit) {
        "lb" -> String.format(UK, "%.1f lb", kg * 2.20462)
        "st" -> { val lb = kg * 2.20462; val st = (lb / 14).toInt(); String.format(UK, "%d st %.0f lb", st, lb - st * 14) }
        else -> String.format(UK, "%.1f kg", kg)
    }

    fun weightDelta(kg: Double): String {
        val sign = if (kg >= 0) "+" else "-"
        val a = kotlin.math.abs(kg)
        return sign + if (Cfg.s.weightUnit == "kg") String.format(UK, "%.1f kg", a) else String.format(UK, "%.1f lb", a * 2.20462)
    }

    private fun datePattern() = when (Cfg.s.dateFormat) {
        "MM/DD/YYYY" -> "MM/dd/yyyy"; "YYYY-MM-DD" -> "yyyy-MM-dd"; "D MMM YYYY" -> "d MMM yyyy"; else -> "dd/MM/yyyy"
    }

    fun date(d: LocalDate): String = d.format(DateTimeFormatter.ofPattern(datePattern(), UK))
    fun dayMonth(d: LocalDate): String = d.format(DateTimeFormatter.ofPattern(if (Cfg.s.dateFormat == "MM/DD/YYYY") "MMM d" else "d MMM", UK))
    fun time(t: TemporalAccessor): String = DateTimeFormatter.ofPattern(if (Cfg.s.time24) "HH:mm" else "h:mm a", UK).format(t)

    /** Time if it was today, otherwise the day and time. */
    fun clock(epoch: Long): String {
        val z = Instant.ofEpochMilli(epoch).atZone(Cfg.zone)
        return if (z.toLocalDate() == LocalDate.now(Cfg.zone)) time(z) else dayMonth(z.toLocalDate()) + " " + time(z)
    }

    fun duration(min: Long) = "${min / 60}h ${min % 60}m"
}
