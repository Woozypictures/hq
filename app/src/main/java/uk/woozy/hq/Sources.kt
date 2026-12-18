package uk.woozy.hq

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.aggregate.AggregateMetric
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.NutritionRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit


/** Notion page links. Opening these URLs hands off to the Notion app. */
object Links {
    fun n(id: String) = "https://app.notion.com/p/" + id.replace("-", "")
    val DASHBOARD = n("ea4d45cd57594ee7987f9120609c8293")
    val TODAY = n("4134afc9-3b00-814e-b6ca-eb472646712a")
    val LIFE = n("4134afc9-3b00-81d7-8080-e75c4a5c171b")
    val HEALTH = n("4134afc9-3b00-813e-865f-cc8dd311d02c")
    val CAREER = n("4134afc9-3b00-8186-b7a4-e51c931d8447")
    val CREATE = n("4134afc9-3b00-81b6-849a-e0d8bf7d4f6c")
    val TASKS = n("89e4f6a36ea9414ca8b4684774ec4284")

    val LIFE_PAGES = listOf("Apartment" to n("31d4afc93b0080d09181e30de2acf638"), "Finances" to n("a2c45a544a724dd69cdafdf8eb48697d"),
        "Travel" to n("99e37ebcb21a4a55a229d5e2e7e74bfc"), "Personal care" to n("3bd6e2d57eb545d3ab6d821b2d5d1bbd"),
        "Portfolios" to n("926465794aad4a5197de71eb21e5f8f8"), "Archive" to n("595c786542d74f239295aebce0022e22"))
    val HEALTH_PAGES = listOf("Fitness" to n("835ca4fa122e41ef9956d58451935cb1"), "Habits" to n("7ce78dd4e707420c846c9be153232c34"))
    val CAREER_PAGES = listOf("Work" to "", "CIMA" to n("697d8747766a419c83a05a500c5d2dbf"), "Goals" to n("8e5b030f904e4b8ab1cda6d8974719cf"), "Be Greater" to n("d06bec76307649c287d8db606ea4f487"))
    /** Create sub-pages. The planner pages and Posts are HQ's own (no Notion link), then the Notion pages. */
    val CREATE_PAGES = listOf("Ideas" to "", "Develop" to "", "Film" to "", "Calendar" to "", "Posts" to "", "Notes" to "", "Content" to n("e5fc16e75b32433d995b3c9524d84c3c"), "Music" to n("7fecbd7641b04a1493871bfd467b73a4"),
        "Moodboard" to n("a715bad2ea2349fda7b72b7368f66726"), "Reading" to n("abb746c59e624c53adc15daeea7ebefe"))
}

fun friendly(m: String): String = when {
    "HTTP 401" in m -> "Notion rejected the token. Re-copy it from your HQ connection and paste it in Settings."
    "HTTP 404" in m || "object_not_found" in m -> "Notion can't see that page. On T O D A Y (and each hub) open the ... menu > Connections > add HQ."
    "HTTP 403" in m -> "HQ's Notion connection doesn't have permission for that page."
    "HTTP 429" in m -> "Notion is busy (rate limited). HQ waited and retried; it will try again on the next refresh."
    "UnknownHost" in m || "Unable to resolve" in m -> "No internet."
    else -> m
}

/**
 * HTTP with polite retries: a 429 (Notion's rate limit, about 3 requests a second) waits for Retry-After, and a
 * 500/502/503/504 or a dropped connection backs off 1s then 2s. Three tries at most, never more than 8s per wait.
 */
private fun http(url: String, method: String = "GET", headers: Map<String, String> = emptyMap(), body: String? = null): String {
    var attempt = 0
    while (true) {
        attempt++
        try {
            return httpOnce(url, method, headers, body)
        } catch (e: RetryableHttp) {
            if (attempt >= 3) throw IOException(e.message)
            Thread.sleep((e.waitMs ?: (1000L shl (attempt - 1))).coerceIn(250L, 8000L))
        } catch (e: java.net.SocketTimeoutException) {
            if (attempt >= 3) throw e
            Thread.sleep(1000L shl (attempt - 1))
        }
    }
}

private class RetryableHttp(msg: String, val waitMs: Long?) : Exception(msg)

private fun httpOnce(url: String, method: String, headers: Map<String, String>, body: String?): String {
    val c = URL(url).openConnection() as HttpURLConnection
    c.requestMethod = method
    c.connectTimeout = 15000
    c.readTimeout = 20000
    headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
    if (body != null) {
        c.doOutput = true
        c.outputStream.use { it.write(body.toByteArray()) }
    }
    val code = c.responseCode
    val txt = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
    if (code == 429 || code in 500..504) {
        val wait = c.getHeaderField("Retry-After")?.trim()?.toDoubleOrNull()?.let { (it * 1000).toLong() }
        throw RetryableHttp("HTTP $code ${txt.take(160)}", wait)
    }
    if (code !in 200..299) throw IOException("HTTP $code ${txt.take(160)}")
    return txt
}

/** At most three Notion requests in flight across HQ (tasks, countdowns, feed, pages and the avatar run in parallel). */
private val notionGate = java.util.concurrent.Semaphore(3)

data class Block(val kind: String, val text: String, val url: String, val checked: Boolean)

object NotionSrc {
    private const val TASKS_DS = "b9b6a15d-50d6-46bd-901b-0b332aba7157"
    private const val COUNTDOWNS_DS = "7ec5d191-6cfa-4977-953f-9889beef130a"
    private const val FEED_PAGE = "4144afc9-3b00-8116-889c-f5fc44bf53df"

    internal fun call(token: String, method: String, path: String, body: JSONObject? = null): JSONObject {
        notionGate.acquire()
        try {
            return JSONObject(http("https://api.notion.com/v1/$path", method, mapOf(
                "Authorization" to "Bearer $token",
                "Notion-Version" to "2025-09-03",
                "Content-Type" to "application/json",
            ), body?.toString()))
        } finally { notionGate.release() }
    }

    internal fun joinText(a: JSONArray?): String =
        if (a == null) "" else (0 until a.length()).joinToString("") { a.getJSONObject(it).optString("plain_text") }

    /** Reads any property as display text, whatever its type. */
    internal fun prop(page: JSONObject, name: String): String {
        val p = page.optJSONObject("properties")?.optJSONObject(name) ?: return ""
        return when (val t = p.optString("type")) {
            "title", "rich_text" -> joinText(p.optJSONArray(t))
            "select", "status" -> p.optJSONObject(t)?.optString("name") ?: ""
            "multi_select" -> p.optJSONArray(t)?.let { a -> (0 until a.length()).joinToString(", ") { a.getJSONObject(it).optString("name") } } ?: ""
            "number" -> if (p.isNull("number")) "" else p.optDouble("number").toString()
            "date" -> p.optJSONObject("date")?.optString("start") ?: ""
            "checkbox" -> p.optBoolean("checkbox").toString()
            "formula" -> p.optJSONObject("formula")?.let { f ->
                when (f.optString("type")) {
                    "string" -> f.optString("string")
                    "number" -> if (f.isNull("number")) "" else f.optDouble("number").toString()
                    "boolean" -> f.optBoolean("boolean").toString()
                    "date" -> f.optJSONObject("date")?.optString("start") ?: ""
                    else -> ""
                }
            } ?: ""
            else -> ""
        }
    }

    /**
     * The picture icon of the DASHBOARD page (the profile picture): (stable id, download url), or null when the icon
     * is an emoji or empty. Uploaded icons come as short-lived signed links, so the id is the link without its query.
     */
    fun pageIcon(token: String): Pair<String, String>? {
        val icon = call(token, "GET", "pages/${Avatar.DASHBOARD_PAGE}").optJSONObject("icon") ?: return null
        val url = when (icon.optString("type")) {
            "file" -> icon.optJSONObject("file")?.optString("url")
            "external" -> icon.optJSONObject("external")?.optString("url")
            else -> null
        }?.takeIf { it.isNotBlank() } ?: return null
        return url.substringBefore('?') to url
    }

    /** Sets a page icon to a JPEG through Notion's file upload. Returns the new icon as (stable id, url). */
    fun setPageIcon(token: String, page: String, jpeg: ByteArray): Pair<String, String>? {
        val up = call(token, "POST", "file_uploads", JSONObject().put("mode", "single_part").put("filename", "avatar.jpg").put("content_type", "image/jpeg"))
        val id = up.getString("id")
        notionGate.acquire()
        try {
            val boundary = "hq" + System.nanoTime()
            val conn = java.net.URL("https://api.notion.com/v1/file_uploads/$id/send").openConnection() as java.net.HttpURLConnection
            conn.requestMethod = "POST"; conn.doOutput = true; conn.connectTimeout = 15000; conn.readTimeout = 30000
            conn.setRequestProperty("Authorization", "Bearer $token")
            conn.setRequestProperty("Notion-Version", "2025-09-03")
            conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            conn.outputStream.use { o ->
                o.write("--$boundary\r\nContent-Disposition: form-data; name=\"file\"; filename=\"avatar.jpg\"\r\nContent-Type: image/jpeg\r\n\r\n".toByteArray())
                o.write(jpeg)
                o.write("\r\n--$boundary--\r\n".toByteArray())
            }
            if (conn.responseCode !in 200..299) throw java.io.IOException("Picture upload to Notion: HTTP ${conn.responseCode}")
        } finally { notionGate.release() }
        call(token, "PATCH", "pages/${page.replace("-", "")}", JSONObject().put("icon", JSONObject().put("type", "file_upload").put("file_upload", JSONObject().put("id", id))))
        return pageIcon(token)
    }

    /** Contents of a Notion page as simple blocks, for the sub-page views. Nested blocks are not expanded. */
    fun page(token: String, id: String): List<Block> {
        val r = call(token, "GET", "blocks/${id.replace("-", "")}/children?page_size=100")
        val res = r.getJSONArray("results")
        val out = mutableListOf<Block>()
        for (i in 0 until res.length()) {
            val b = res.getJSONObject(i)
            val t = b.optString("type")
            val o = b.optJSONObject(t)
            when (t) {
                "child_page" -> out += Block("page", o?.optString("title") ?: "", Links.n(b.optString("id")), false)
                "child_database" -> out += Block("page", o?.optString("title") ?: "", Links.n(b.optString("id")), false)
                "heading_1", "heading_2", "heading_3" -> joinText(o?.optJSONArray("rich_text")).takeIf { it.isNotBlank() }?.let { out += Block("h", it, "", false) }
                "to_do" -> joinText(o?.optJSONArray("rich_text")).takeIf { it.isNotBlank() }?.let { out += Block("todo", it, "", o?.optBoolean("checked") == true) }
                "paragraph", "callout", "quote", "bulleted_list_item", "numbered_list_item" ->
                    joinText(o?.optJSONArray("rich_text")).takeIf { it.isNotBlank() }?.let { out += Block(if (t.endsWith("list_item")) "li" else if (t == "quote" || t == "callout") "q" else "p", it, "", false) }
                "link_to_page" -> {
                    val pid = o?.optString("page_id") ?: ""
                    if (pid.isNotEmpty()) out += Block("page", "Linked page", Links.n(pid), false)
                }
            }
        }
        return out
    }

    /** Open tasks (Park only when it has a due date in the next two weeks, so a dated task always shows), plus tasks
     *  done that were due in the last or next two weeks (done = true), for the Work page's counts. */
    fun tasks(token: String): List<Task> {
        val today = java.time.LocalDate.now(Cfg.zone)
        val lo = today.minusDays(14).toString(); val hi = today.plusDays(14).toString()
        // Open tasks, or ones due in the window: done tasks from long ago never crowd out the 100.
        val filter = JSONObject().put("or", JSONArray()
            .put(JSONObject().put("property", "Status").put("status", JSONObject().put("does_not_equal", "Done")))
            .put(JSONObject().put("property", "Due").put("date", JSONObject().put("on_or_after", lo))))
        val r = call(token, "POST", "data_sources/$TASKS_DS/query", JSONObject().put("page_size", 100).put("filter", filter))
        val res = r.getJSONArray("results")
        return (0 until res.length()).map { res.getJSONObject(it) }.mapNotNull { p ->
            val lane = prop(p, "Lane")
            val status = prop(p, "Status")
            val due = prop(p, "Due")
            val inWindow = due.length >= 10 && due.take(10) in lo..hi
            val done = status == "Done" || lane == "Done" || prop(p, "Done") == "true"
            if (done && !inWindow) return@mapNotNull null
            if (!done && lane == "Park" && !inWindow) return@mapNotNull null
            Task(prop(p, "Task"), prop(p, "Area"), lane, prop(p, "Score").toDoubleOrNull() ?: 0.0,
                due, p.optString("url"), p.optString("id"), prop(p, "Priority"), done)
        }.sortedWith(compareBy<Task> { if (it.lane == "Do now") 0 else 1 }.thenByDescending { it.score })
    }

    /** New task in the Tasks database. [due] is yyyy-mm-dd or empty; [priority] High, Normal, Low or empty. */
    fun createTask(token: String, title: String, area: String, due: String, priority: String) {
        val props = JSONObject().put("Task", JSONObject().put("title", JSONArray().put(JSONObject().put("text", JSONObject().put("content", title)))))
            .put("Status", JSONObject().put("status", JSONObject().put("name", "To do")))
        if (area.isNotBlank()) props.put("Area", JSONObject().put("select", JSONObject().put("name", area)))
        if (priority.isNotBlank()) props.put("Priority", JSONObject().put("select", JSONObject().put("name", priority)))
        if (due.isNotBlank()) props.put("Due", JSONObject().put("date", JSONObject().put("start", due)))
        call(token, "POST", "pages", JSONObject().put("parent", JSONObject().put("type", "data_source_id").put("data_source_id", TASKS_DS)).put("properties", props))
    }

    /** Tick a task done or back to to do. */
    fun setTaskDone(token: String, id: String, done: Boolean) {
        call(token, "PATCH", "pages/${id.replace("-", "")}", JSONObject().put("properties", JSONObject()
            .put("Status", JSONObject().put("status", JSONObject().put("name", if (done) "Done" else "To do")))
            .put("Done", JSONObject().put("checkbox", done))))
    }

    /** Move a task to another day (yyyy-mm-dd). */
    fun setTaskDue(token: String, id: String, due: String) {
        call(token, "PATCH", "pages/${id.replace("-", "")}", JSONObject().put("properties", JSONObject()
            .put("Due", JSONObject().put("date", JSONObject().put("start", due)))))
    }

    fun countdowns(token: String): List<Countdown> {
        val r = call(token, "POST", "data_sources/$COUNTDOWNS_DS/query", JSONObject()
            .put("filter", JSONObject().put("property", "Show on Today").put("checkbox", JSONObject().put("equals", true)))
            .put("sorts", JSONArray().put(JSONObject().put("property", "Date").put("direction", "ascending"))))
        val res = r.getJSONArray("results")
        val today = LocalDate.now(Cfg.zone)
        return (0 until res.length()).map { res.getJSONObject(it) }.mapNotNull { p ->
            val d = prop(p, "Date").take(10)
            if (d.length < 10) return@mapNotNull null
            val days = ChronoUnit.DAYS.between(today, LocalDate.parse(d))
            if (days < 0) null else Countdown(prop(p, "Event"), d, days, p.optString("url"))
        }
    }

    private const val FLAT_ACCOUNTS_DS = "38ee41c7-40a1-4cbc-8922-c85658af8f29"
    private const val FLAT_EXPENSES_DS = "6ae6ed32-3a30-433e-a575-0d0418d5028b"
    private const val FLAT_INCOME_DS = "2f5adcfe-4f55-4289-8078-addf08ff9d64"

    internal fun rows(token: String, ds: String, body: JSONObject = JSONObject()): List<JSONObject> {
        val out = mutableListOf<JSONObject>()
        var cursor: String? = null
        do {
            val b = JSONObject(body.toString()).put("page_size", 100)
            if (cursor != null) b.put("start_cursor", cursor)
            val r = call(token, "POST", "data_sources/$ds/query", b)
            val res = r.getJSONArray("results")
            for (i in 0 until res.length()) out += res.getJSONObject(i)
            cursor = if (r.optBoolean("has_more")) r.optString("next_cursor") else null
        } while (cursor != null && out.size < 1000)
        return out
    }

    private fun num(p: JSONObject, name: String) = prop(p, name).toDoubleOrNull() ?: 0.0

    /** Notion > Life > Apartment: budgets from Flat Accounts, this month's bills and lodger money. */
    fun flat(token: String): FlatMoney {
        val today = LocalDate.now(Cfg.zone)
        val from = today.withDayOfMonth(1).toString()
        val after = JSONObject().put("filter", JSONObject().put("property", "Date").put("date", JSONObject().put("on_or_after", from)))
        val accounts = rows(token, FLAT_ACCOUNTS_DS)
        val expenses = rows(token, FLAT_EXPENSES_DS, after)
        val income = rows(token, FLAT_INCOME_DS, JSONObject().put("filter", JSONObject().put("property", "Month").put("date", JSONObject().put("on_or_after", from))))
        val renewal = accounts.mapNotNull { a -> prop(a, "Contract end").take(10).takeIf { it.length == 10 && it >= today.toString() }?.let { it to prop(a, "Account") } }
            .minByOrNull { it.first }
        return FlatMoney(
            budget = accounts.sumOf { num(it, "Monthly budget") },
            lodgerBudget = accounts.sumOf { num(it, "Monthly budget") * num(it, "Lodger share %") },
            spent = expenses.sumOf { num(it, "Amount") },
            bills = expenses.size,
            expected = income.sumOf { num(it, "Expected") },
            received = income.sumOf { num(it, "Received") },
            renewalDate = renewal?.first ?: "", renewalName = renewal?.second ?: "",
        )
    }

    /** The morning Claude task writes a JSON code block into the HQ Feed page. */
    fun feed(token: String): JSONObject? {
        val r = call(token, "GET", "blocks/$FEED_PAGE/children?page_size=50")
        val res = r.getJSONArray("results")
        for (i in 0 until res.length()) {
            val b = res.getJSONObject(i)
            if (b.optString("type") == "code") {
                val txt = joinText(b.getJSONObject("code").optJSONArray("rich_text"))
                return JSONObject(txt)
            }
        }
        return null
    }

    private const val HEALTH_PAGE = "4194afc9-3b00-81f2-8f9a-e102823ba49d"

    /** Replaces the JSON code block on the HQ Health page. The desktop page reads it. */
    fun writeHealth(token: String, payload: String) = writeCode(token, HEALTH_PAGE, payload)

    /** The text of the first code block on a page, or null. */
    fun readCode(token: String, page: String): String? {
        val res = call(token, "GET", "blocks/${page.replace("-", "")}/children?page_size=20").getJSONArray("results")
        for (i in 0 until res.length()) {
            val b = res.getJSONObject(i)
            if (b.optString("type") == "code") return joinText(b.getJSONObject("code").optJSONArray("rich_text"))
        }
        return null
    }

    /** Replaces the first code block on a page (Notion allows 100 text pieces of up to 2,000 characters). */
    fun writeCode(token: String, page: String, payload: String) {
        require(payload.length <= 180_000) { "too large for one Notion code block" }
        val res = call(token, "GET", "blocks/${page.replace("-", "")}/children?page_size=20").getJSONArray("results")
        var id: String? = null
        for (i in 0 until res.length()) {
            val b = res.getJSONObject(i)
            if (b.optString("type") == "code") { id = b.getString("id"); break }
        }
        val blockId = id ?: error("That Notion page has no code block")
        val rt = JSONArray()
        payload.chunked(1800).forEach { rt.put(JSONObject().put("type", "text").put("text", JSONObject().put("content", it))) }
        call(token, "PATCH", "blocks/$blockId", JSONObject().put("code", JSONObject().put("rich_text", rt).put("language", "json")))
    }
}

object CalendarSrc {
    fun granted(c: Context) = c.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    fun read(c: Context): List<Event> {
        if (!granted(c)) throw SecurityException("Calendar access not granted")
        val zone = ZoneId.systemDefault()
        val start = LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli()
        val end = start + Duration.ofDays(36).toMillis()
        val timedLimit = start + Duration.ofDays(3).toMillis()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, start); ContentUris.appendId(it, end)
        }.build()
        val now = System.currentTimeMillis()
        val out = mutableListOf<Event>()
        c.contentResolver.query(uri, arrayOf(
            CalendarContract.Instances.EVENT_ID, CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN, CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY, CalendarContract.Instances.VISIBLE,
        ), null, null, CalendarContract.Instances.BEGIN + " ASC")?.use { cur ->
            while (cur.moveToNext()) {
                if (cur.getInt(5) == 0) continue
                val allDay = cur.getInt(4) == 1
                var b = cur.getLong(2); var e = cur.getLong(3)
                if (allDay) { // all-day instances are stored in UTC midnight; shift to local midnight
                    val off = zone.rules.getOffset(Instant.ofEpochMilli(b)).totalSeconds * 1000L
                    b -= off; e -= off
                }
                if (e <= now) continue
                if (!allDay && b >= timedLimit) continue
                out += Event(cur.getLong(0), cur.getString(1) ?: "(no title)", b, e, allDay)
            }
        }
        return out.take(80)
    }
}

/**
 * Countdowns from the calendar: the next important all-day events (exams, trips, films, holidays and the like),
 * soonest first. Chores and reminders are left out. Names are cut short to fit a widget.
 */
object CountdownSrc {
    private val IGNORE = listOf(
        "bedsheet", "bed sheet", "car wash", "priest", "money", "birthday", "bday", "voxi", "renewal", "renew",
        "bin", "payday", "pay day", "rent", "bill", "direct debit", "laundry", "clean", "reminder", "pay ",
    )

    fun read(c: Context, max: Int = 5): List<Countdown> {
        if (!CalendarSrc.granted(c)) throw SecurityException("Calendar access not granted")
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val start = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = start + Duration.ofDays(400).toMillis()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also { ContentUris.appendId(it, start); ContentUris.appendId(it, end) }.build()
        val seen = HashSet<String>()
        val out = mutableListOf<Countdown>()
        c.contentResolver.query(uri, arrayOf(
            CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN, CalendarContract.Instances.ALL_DAY, CalendarContract.Instances.VISIBLE,
            CalendarContract.Instances.DESCRIPTION, CalendarContract.Instances.EVENT_ID,
        ), null, null, CalendarContract.Instances.BEGIN + " ASC")?.use { cur ->
            while (cur.moveToNext() && out.size < max) {
                if (cur.getInt(3) == 0 || cur.getInt(2) != 1) continue
                val title = cur.getString(0)?.trim().orEmpty()
                if (title.isEmpty()) continue
                val low = " " + title.lowercase() + " "
                if (IGNORE.any { low.contains(it) }) continue
                if (!seen.add(title.lowercase())) continue // a multi-day event counts once, from its first day
                // All-day instances are stored at UTC midnight.
                val day = Instant.ofEpochMilli(cur.getLong(1)).atZone(java.time.ZoneOffset.UTC).toLocalDate()
                if (day.isBefore(today)) continue
                out += Countdown(short(title, cur.getString(4)), day.toString(), java.time.temporal.ChronoUnit.DAYS.between(today, day), "content://com.android.calendar/events/" + cur.getLong(5))
            }
        }
        return out
    }

    private val STOP = setOf("the", "a", "an", "my", "our", "to", "at", "for", "with", "w", "and", "go", "see", "trip")

    /**
     * One short word for a small widget: "Date w Antonia" is Date, "Avengers: Doomsday" is Doom, "Watch Tour / Echo
     * Team Day" is Watch. After a colon the second half is the name; "-day" endings are dropped from long words.
     * Write "short: Name" in the event's description to choose it yourself.
     */
    fun short(t: String, note: String? = null): String {
        note?.lineSequence()?.map { it.trim() }?.firstOrNull { it.startsWith("short:", ignoreCase = true) }
            ?.substringAfter(':')?.trim()?.takeIf { it.isNotEmpty() }?.let { return it.take(10) }
        val clean = t.replace(Regex("(\\p{Ll})w/?(\\p{Lu})"), "$1 w $2").replace(Regex("[\\(\\[].*?[\\)\\]]"), " ").replace(Regex("[^\\p{L}\\p{N}:/ &'-]"), " ").replace(Regex("\\s+"), " ").trim()
        val part = (if (clean.contains(':')) clean.substringAfter(':') else clean).split('/', '-', '&').first().trim()
        val word = part.split(' ').map { it.trim('\'', ':') }.firstOrNull { it.isNotEmpty() && it.lowercase() !in STOP } ?: part.ifEmpty { clean }
        var w = word
        if (w.length > 6) w = w.removeSuffix("sday").removeSuffix("day").removeSuffix("Day").ifEmpty { word }
        if (w.length > 8) w = w.take(7)
        return if (w.length <= 5 && w.all { it.isUpperCase() || it.isDigit() }) w else w.lowercase().replaceFirstChar { it.uppercase() }
    }
}

/**
 * Sends the countdowns to KWGT: $br(hq, cd1_name)$, $br(hq, cd1_days)$, $br(hq, cd1_date)$, $br(hq, cd1_link)$ ... up to cd5,
 * and cd_count. cdN_link is hq://event/<id> for a KWGT Open link touch action: HQ opens that event in Samsung Calendar
 * (EventLinkActivity). It is empty for a countdown that came from Notion.
 */
object Kustom {
    fun send(c: Context, list: List<Countdown>) {
        val names = ArrayList<String>(); val values = ArrayList<String>()
        for (i in 0 until 5) {
            val cd = list.getOrNull(i)
            names += "cd${i + 1}_name"; values += cd?.name.orEmpty()
            names += "cd${i + 1}_days"; values += cd?.days?.toString().orEmpty()
            names += "cd${i + 1}_link"; values += cd?.url?.takeIf { it.startsWith("content://com.android.calendar/events/") }?.let { "hq://event/" + it.substringAfterLast('/') }.orEmpty()
            names += "cd${i + 1}_date"; values += cd?.date?.let { runCatching { LocalDate.parse(it).format(java.time.format.DateTimeFormatter.ofPattern("d MMM", java.util.Locale.UK)) }.getOrNull() }.orEmpty()
        }
        names += "cd_count"; values += list.size.toString()
        val i = android.content.Intent("org.kustom.action.SEND_VAR")
            .putExtra("org.kustom.action.EXT_NAME", "hq")
            .putExtra("org.kustom.action.VAR_NAME_ARRAY", names.toTypedArray())
            .putExtra("org.kustom.action.VAR_VALUE_ARRAY", values.toTypedArray())
        // Kustom's widget, wallpaper and lock screen apps; an explicit package so Android delivers it.
        listOf("org.kustom.widget", "org.kustom.wallpaper", "org.kustom.lockscreen").forEach { pkg ->
            runCatching { c.sendBroadcast(android.content.Intent(i).setPackage(pkg)) }
        }
    }
}

object HealthSrc {
    val PERMS = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(SleepSessionRecord::class),
        HealthPermission.getReadPermission(RestingHeartRateRecord::class),
        HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(NutritionRecord::class),
        HealthPermission.getReadPermission(WeightRecord::class),
        HealthPermission.getReadPermission(androidx.health.connect.client.records.ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord::class),
    )
    const val BACKGROUND = "android.permission.health.READ_HEALTH_DATA_IN_BACKGROUND"

    fun available(c: Context) = HealthConnectClient.getSdkStatus(c) == HealthConnectClient.SDK_AVAILABLE

    suspend fun read(c: Context): Health {
        if (!available(c)) throw IllegalStateException("Health Connect not available")
        val hc = HealthConnectClient.getOrCreate(c)
        val granted = hc.permissionController.getGrantedPermissions()
        if (granted.none { it in PERMS }) throw SecurityException("Health access not granted")
        fun has(k: kotlin.reflect.KClass<out androidx.health.connect.client.records.Record>) =
            HealthPermission.getReadPermission(k) in granted

        val zone = ZoneId.systemDefault()
        val dayStart = LocalDate.now(zone).atStartOfDay(zone).toInstant()
        val now = Instant.now()
        val today = TimeRangeFilter.between(dayStart, now)

        val metrics = buildSet<AggregateMetric<*>> {
            if (has(StepsRecord::class)) add(StepsRecord.COUNT_TOTAL)
            if (has(ActiveCaloriesBurnedRecord::class)) add(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)
            if (has(TotalCaloriesBurnedRecord::class)) add(TotalCaloriesBurnedRecord.ENERGY_TOTAL)
            if (has(NutritionRecord::class)) add(NutritionRecord.ENERGY_TOTAL)
        }
        val agg = if (metrics.isEmpty()) null else hc.aggregate(AggregateRequest(metrics, today))

        val sleep = if (has(SleepSessionRecord::class)) {
            // last night: sessions overlapping 6pm yesterday to now
            hc.aggregate(AggregateRequest(setOf(SleepSessionRecord.SLEEP_DURATION_TOTAL),
                TimeRangeFilter.between(dayStart.minus(Duration.ofHours(6)), now)))[SleepSessionRecord.SLEEP_DURATION_TOTAL]?.toMinutes()
        } else null

        val rhr = if (has(RestingHeartRateRecord::class)) hc.readRecords(ReadRecordsRequest(
            RestingHeartRateRecord::class, TimeRangeFilter.between(now.minus(Duration.ofDays(7)), now),
            ascendingOrder = false, pageSize = 1)).records.firstOrNull()?.beatsPerMinute else null

        val weight = if (has(WeightRecord::class)) hc.readRecords(ReadRecordsRequest(
            WeightRecord::class, TimeRangeFilter.between(now.minus(Duration.ofDays(30)), now),
            ascendingOrder = false, pageSize = 1)).records.firstOrNull()?.weight?.inKilograms else null

        return Health(
            // A new day with nothing recorded yet is 0, not a dash; a dash only means the permission is off.
            steps = if (has(StepsRecord::class)) (agg?.get(StepsRecord.COUNT_TOTAL) ?: 0L) else null,
            sleepMin = sleep,
            restingHr = rhr,
            activeKcal = if (has(ActiveCaloriesBurnedRecord::class)) (agg?.get(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)?.inKilocalories ?: 0.0) else null,
            totalKcal = agg?.get(TotalCaloriesBurnedRecord.ENERGY_TOTAL)?.inKilocalories,
            eatenKcal = agg?.get(NutritionRecord.ENERGY_TOTAL)?.inKilocalories,
            weightKg = weight,
        )
    }
}

/** Reads Woozy Fit's signature-protected summary. Returns null when Woozy Fit is not installed (not an error). */
object FitSrc {
    private const val PKG = "uk.woozy.fit"
    private val URI = android.net.Uri.parse("content://uk.woozy.fit.summary/today")
    private const val SUPPORTED_VERSION = 1

    fun installed(c: Context): Boolean = try { c.packageManager.getPackageInfo(PKG, 0); true } catch (_: Exception) { false }

    fun read(c: Context): FitSummary? {
        if (!installed(c)) return null
        fun ask() = try { c.contentResolver.query(URI, null, null, null, null) }
        catch (e: SecurityException) { throw SecurityException("Woozy Fit permission not granted. Reinstall HQ after Woozy Fit") }
        // The first ask can come back empty while Woozy Fit is still waking up, so wait a moment and ask once more.
        val cur = ask() ?: run { Thread.sleep(1500); ask() }
            ?: throw IllegalStateException("Woozy Fit did not answer. Open Woozy Fit once, then pull to refresh")
        cur.use { q ->
            if (!q.moveToFirst()) throw IllegalStateException("Woozy Fit data not available. Open Woozy Fit once")
            fun idx(n: String) = q.getColumnIndex(n).takeIf { it >= 0 && !q.isNull(it) }
            fun str(n: String) = idx(n)?.let { q.getString(it) }?.takeIf { it.isNotBlank() }
            fun dbl(n: String) = idx(n)?.let { i -> try { q.getDouble(i) } catch (_: Exception) { q.getString(i)?.toDoubleOrNull() } }
            fun lng(n: String) = idx(n)?.let { i -> try { q.getLong(i) } catch (_: Exception) { q.getString(i)?.toLongOrNull() } }
            val version = lng("version")?.toInt() ?: 0
            if (version != SUPPORTED_VERSION) throw IllegalStateException("Woozy Fit summary version $version is newer than HQ understands")
            val workout = str("workout_today")
            return FitSummary(
                date = str("date") ?: "", kcal = dbl("kcal"), proteinG = dbl("protein_g"), netCarbsG = dbl("net_carbs_g"),
                fatG = dbl("fat_g"), waterMl = dbl("water_ml"),
                kcalTarget = dbl("kcal_target"), proteinTarget = dbl("protein_target_g"),
                netCarbsTarget = dbl("net_carbs_target_g"), fatTarget = dbl("fat_target_g"),
                weightKg = dbl("weight_kg"), weightAt = lng("weight_at_ms"),
                workoutToday = workout?.takeIf { it != "0" && !it.equals("false", true) && !it.equals("null", true) },
                workoutDone = (lng("workout_today_done") ?: 0L) != 0L || str("workout_today_done").equals("true", true),
                doneWeek = lng("workouts_done_week")?.toInt(), plannedWeek = lng("workouts_planned_week")?.toInt(),
                // The three check-in columns are 1 when ticked, 0 when not.
                checkinDate = str("checkin_date"), checkinMood = (lng("checkin_mood") ?: 0L) != 0L,
                checkinMetrics = (lng("checkin_metrics") ?: 0L) != 0L, checkinPhoto = (lng("checkin_photo") ?: 0L) != 0L,
                readAt = System.currentTimeMillis(), stepsTarget = dbl("steps_target")?.takeIf { it > 0 },
            )
        }
    }

    private val HIST_URI = android.net.Uri.parse("content://uk.woozy.fit.summary/history")
    private val WEIGHTS_URI = android.net.Uri.parse("content://uk.woozy.fit.summary/weights")

    /** Woozy Fit's last 30 days of food and weights. Null when Woozy Fit is not installed or has no history path (older Woozy Fit). */
    fun readHistory(c: Context): Pair<Map<String, Pair<Double, Double>>, List<WeightPt>>? {
        if (!installed(c)) return null
        val days = HashMap<String, Pair<Double, Double>>()
        val cur = c.contentResolver.query(HIST_URI, null, null, null, null) ?: return null
        cur.use { q ->
            val di = q.getColumnIndex("date"); val ki = q.getColumnIndex("kcal"); val pi = q.getColumnIndex("protein_g"); val vi = q.getColumnIndex("version")
            while (q.moveToNext()) {
                if (di < 0 || ki < 0 || pi < 0 || (vi >= 0 && q.getInt(vi) != SUPPORTED_VERSION)) return null
                days[q.getString(di)] = q.getDouble(ki) to q.getDouble(pi)
            }
        }
        val weights = ArrayList<WeightPt>()
        c.contentResolver.query(WEIGHTS_URI, null, null, null, null)?.use { q ->
            val ti = q.getColumnIndex("weight_at_ms"); val wi = q.getColumnIndex("weight_kg")
            while (q.moveToNext()) if (ti >= 0 && wi >= 0) weights += WeightPt(q.getLong(ti), q.getDouble(wi))
        }
        return days to weights
    }

    /**
     * Where Woozy Fit has a day, its kcal and protein replace Health Connect's for that day (no double counting with Cronometer).
     * Days Woozy Fit has no entries for keep Health Connect's value, so history from before Woozy Fit is not lost.
     * Weights: from Woozy Fit's first reading onwards only Woozy Fit's are used, earlier ones stay as they were.
     */
    fun overlayHistory(h: HealthHistory, fit: Pair<Map<String, Pair<Double, Double>>, List<WeightPt>>?): HealthHistory {
        if (fit == null) return h
        val (days, weights) = fit
        val today = LocalDate.now().toString() // today comes live from the main read, not this cached history
        val nd = h.days.map { d -> days[d.date]?.takeIf { d.date != today }?.let { (k, p) -> d.copy(kcal = k.takeIf { it > 0 }, protein = p.takeIf { k > 0 && it > 0 }) } ?: d }
        val firstFit = weights.minOfOrNull { it.t }
        val nw = if (firstFit == null) h.weights else (h.weights.filter { it.t < firstFit } + weights).sortedBy { it.t }
        return h.copy(days = nd, weights = nw)
    }

    /** Woozy Fit owns food, water and weight. Where it answered, its values replace Health Connect's so nothing is counted twice. */
    fun overlay(h: Health?, x: HealthExtra?, f: FitSummary?): Pair<Health?, HealthExtra?> {
        if (f == null || h == null) return h to x
        val nh = h.copy(eatenKcal = f.kcal, weightKg = f.weightKg ?: h.weightKg)
        val base = x ?: HealthExtra(null, null, null, null, null, null, null, null, null, 0)
        val nx = base.copy(
            proteinG = f.proteinG, carbsG = f.netCarbsG, fibreG = null, fatG = f.fatG,
            nutritionAt = if ((f.kcal ?: 0.0) > 0) f.readAt else null,
            weightAt = f.weightAt ?: base.weightAt,
        )
        return nh to nx
    }
}

object Repo {
    /**
     * Fast on-device refresh: Health Connect, Galaxy Watch readings and Woozy Fit only (no network, no Notion).
     * Runs on resume and every two minutes while HQ is open, so steps, heart rate and food feel live.
     */
    private val storeLock = Any()

    suspend fun refreshLocal(c: Context): Snapshot = withContext(Dispatchers.IO) {
        runCatching { UiSync.reconcile(c) }
        val old = Store.load(c)
        coroutineScope {
            val health = async { runCatching { HealthSrc.read(c) }.getOrNull() }
            val extra = async { runCatching { HealthExtraSrc.readExtra(c) }.getOrNull() }
            val sport = async { runCatching { HealthExtraSrc.readSport(c) }.getOrNull() }
            val fit = async { runCatching { FitSrc.read(c) }.getOrNull() }
            val f = fit.await() ?: old.fit
            val (h, x) = FitSrc.overlay(health.await() ?: old.health, extra.await() ?: old.healthX, f)
            val sp = sport.await()
            // Re-read the stored snapshot at save time: a slow Notion refresh may have saved fresh tasks while this ran.
            val s = synchronized(storeLock) {
                val cur = Store.load(c).copy(health = h, healthX = x, sport = sp ?: old.sport, fit = f)
                Store.save(c, cur); cur
            }
            Store.setLocalAt(c, System.currentTimeMillis())
            HqWidget.updateAll(c)
            s
        }
    }

    /** Pulls every source in parallel. A failed source keeps its last good value (if retaining is on) and is logged. */
    suspend fun refresh(c: Context, manual: Boolean = false): Snapshot = withContext(Dispatchers.IO) {
        val cfg = Cfg.get(c)
        val startedAt = System.currentTimeMillis()
        val old = Store.load(c)
        val token = Store.token(c)
        val errors = mutableListOf<String>()
        var failed = 0

        fun <T> track(name: String, r: Result<T>, prev: T?): T? {
            val kept = if (cfg.retainData) prev else null
            return r.fold({ v -> Diag.record(c, name, null, false); v }, { e ->
                val m = friendly(e.message ?: e.javaClass.simpleName).take(200)
                Diag.record(c, name, m, kept != null)
                errors += "$name: $m"; failed++
                kept
            })
        }
        val needsToken = "Add the Notion token in Settings > Data and connections"

        coroutineScope {
            val tasks = async { runCatching { if (token.isEmpty()) error(needsToken) else NotionSrc.tasks(token) } }
            // Countdowns come from the calendar now (all-day events); Notion is only a fallback without calendar access.
            val cds = async { runCatching { CountdownSrc.read(c) }.recoverCatching { if (token.isEmpty()) error(needsToken) else NotionSrc.countdowns(token) } }
            val feed = async { runCatching { if (token.isEmpty()) error(needsToken) else NotionSrc.feed(token) } }
            val avatar = async { runCatching { if (token.isNotEmpty()) Avatar.syncWithNotion(c, token); Unit } }
            val events = async { runCatching { CalendarSrc.read(c) } }
            val health = async { runCatching { HealthSrc.read(c) } }
            val extra = async { runCatching { HealthExtraSrc.readExtra(c) } }
            val sportR = async { runCatching { HealthExtraSrc.readSport(c) } }
            val fitR = async { runCatching { FitSrc.read(c) } }
            val planR = async { runCatching { PlanSrc.read(c) } }
            val stale = manual || System.currentTimeMillis() - (old.history?.at ?: 0) > 3 * 3_600_000L
            val history = async {
                if (stale) runCatching { HealthExtraSrc.readHistory(c) }.map { h -> FitSrc.overlayHistory(h, runCatching { FitSrc.readHistory(c) }.getOrNull()) } else null
            }

            val hr = health.await()
            val fit = track("Woozy Fit", fitR.await(), old.fit)
            val hist = history.await()
            track<Unit>("Profile picture", avatar.await(), null)
            val hVal = track("Health", hr, old.health)
            val xVal = if (hr.isSuccess) track("Health details", extra.await(), old.healthX) else old.healthX
            val (hOut, xOut) = FitSrc.overlay(hVal, xVal, fit)
            val s0 = Snapshot(
                updated = System.currentTimeMillis(),
                tasks = track("Notion tasks", tasks.await(), old.tasks?.let { it + old.doneTasks.orEmpty() })?.filter { !it.done },
                doneTasks = tasks.await().getOrNull()?.filter { it.done } ?: old.doneTasks,
                countdowns = track("Countdowns", cds.await(), old.countdowns),
                feed = track("HQ Feed", feed.await(), old.feed),
                events = track("Calendar", events.await(), old.events),
                health = hOut,
                healthX = xOut,
                sport = if (hr.isSuccess) (track("Workouts and recovery", sportR.await(), old.sport) ?: old.sport) else old.sport,
                fit = fit,
                history = if (hist == null) old.history else track("Health history", hist, old.history),
                plan = planR.await().getOrNull() ?: old.plan,
                errors = errors.toList(),
            )
            // If the on-device refresh saved newer health/Fit readings while Notion was slow, keep those.
            val s = synchronized(storeLock) {
                val cur = Store.load(c)
                val out = if (Store.localAt(c) > startedAt) s0.copy(health = cur.health, healthX = cur.healthX, sport = cur.sport, fit = cur.fit) else s0
                Store.save(c, out); out
            }
            Store.setLocalAt(c, System.currentTimeMillis())
            HqWidget.updateAll(c)
            s.countdowns?.let { runCatching { Kustom.send(c, it) } }
            if (token.isNotEmpty() || DriveAuth.enabled(c)) {
                // Desktop changes first (they can change the look), then the snapshot the desktop reads.
                runCatching { FitDesk.sync(c, token, manual) }
                    .onSuccess { Diag.record(c, "Desktop workouts", null, false) }
                    .onFailure { e -> Diag.record(c, "Desktop workouts", friendly(e.message ?: e.javaClass.simpleName).take(200), false) }
                runCatching { HealthShare.push(c, token, s, manual) }
                    .onSuccess { Diag.record(c, "Health snapshot", null, false) }
                    .onFailure { e -> Diag.record(c, "Health snapshot", friendly(e.message ?: e.javaClass.simpleName).take(200), false) }
            }
            if (!manual) Notifier.afterRefresh(c, s, failed, 6)
            s
        }
    }
}

/** One month of flat money, read from the three Flat databases in Notion. */
data class FlatMoney(
    val budget: Double, val lodgerBudget: Double, val spent: Double, val bills: Int,
    val expected: Double, val received: Double, val renewalDate: String, val renewalName: String,
)


/** Sends a plain-JSON copy of today's health, Fit and 30-day history to Notion so the desktop page can show it. */
object HealthShare {
    private fun p(o: JSONObject, k: String, v: Any?) { o.put(k, v ?: JSONObject.NULL) }

    fun build(s: Snapshot): JSONObject {
        val o = JSONObject()
        s.health?.let { h ->
            val t = JSONObject()
            p(t, "steps", h.steps); p(t, "sleepMin", h.sleepMin); p(t, "restingHr", h.restingHr)
            p(t, "activeKcal", h.activeKcal); p(t, "totalKcal", h.totalKcal); p(t, "eatenKcal", h.eatenKcal); p(t, "weightKg", h.weightKg)
            o.put("today", t)
        }
        s.fit?.let { f ->
            val x = JSONObject()
            p(x, "date", f.date); p(x, "kcal", f.kcal); p(x, "protein", f.proteinG); p(x, "netCarbs", f.netCarbsG); p(x, "fat", f.fatG); p(x, "waterMl", f.waterMl)
            p(x, "kcalTarget", f.kcalTarget); p(x, "proteinTarget", f.proteinTarget); p(x, "netCarbsTarget", f.netCarbsTarget); p(x, "fatTarget", f.fatTarget)
            p(x, "stepsTarget", f.stepsTarget); p(x, "weightKg", f.weightKg)
            p(x, "workoutToday", f.workoutToday); x.put("workoutDone", f.workoutDone); p(x, "doneWeek", f.doneWeek); p(x, "plannedWeek", f.plannedWeek)
            o.put("fit", x)
        }
        s.sport?.let { sp ->
            o.put("sessions", JSONArray(sp.sessions.map { JSONObject().put("t", it.start).put("type", it.type).put("min", it.min) }))
            val r = JSONObject(); p(r, "hrvLatest", sp.hrvLatest); p(r, "hrvAvg7", sp.hrvAvg7); o.put("recovery", r)
        }
        s.history?.let { h ->
            o.put("days", JSONArray(h.days.map { d ->
                val j = JSONObject().put("d", d.date)
                p(j, "steps", d.steps); p(j, "sleepMin", d.sleepMin); p(j, "rhr", d.rhr); p(j, "kcal", d.kcal); p(j, "protein", d.protein); j
            }))
            o.put("weights", JSONArray(h.weights.map { JSONObject().put("t", it.t).put("kg", it.kg) }))
        }
        return o
    }

    /** Whenever something changed (or every 6 hours regardless), so the desktop is as fresh as HQ's last refresh. */
    fun push(c: Context, token: String, s: Snapshot, force: Boolean) {
        val pr = c.getSharedPreferences("hq", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val last = pr.getLong("hs_at", 0L)
        val body = build(s)
        if (body.length() == 0) return
        // The desktop follows the phone's look: same colour scheme and light/dark setting.
        val cf = Cfg.get(c)
        body.put("ui", JSONObject().put("theme", cf.theme).put("appearance", cf.appearance).put("reduce", cf.reduceEffects).put("at", UiSync.at(c)).put("name", Store.name(c))
            .put("avatar", Avatar.small(c) ?: JSONObject.NULL).put("avatarAt", Avatar.at(c)))
        // Everything HQ shows, so the desktop draws the same cards from the same data.
        if (token.isNotEmpty()) runCatching { Mirror.add(c, token, s, body) }
        val hash = body.toString().hashCode()
        if (!force && hash == pr.getInt("hs_hash", 0) && now - last < 6 * 3_600_000L) return
        body.put("updated", java.time.LocalDateTime.now().withSecond(0).withNano(0).toString())
        if (!DeskDrive.put(c, "phone-health.json", body.toString())) NotionSrc.writeHealth(token, body.toString())
        pr.edit().putLong("hs_at", now).putInt("hs_hash", hash).putLong("hs_ui", UiSync.at(c) + Avatar.at(c) + Mirror.cfgAt(c)).apply()
    }
}

/**
 * Carries Woozy Fit changes between the phone and the desktop page through Notion.
 * Desktop -> phone: HQ reads the HQ Fit Inbox page and hands new ops to Woozy Fit (provider call `desk_apply`).
 * Phone -> desktop: HQ asks Woozy Fit for `desk_export` and writes it to the HQ Fit Sync page when it changes.
 * Woozy Fit remembers which ops it applied, so running this twice is harmless.
 */
object FitDesk {
    private const val SYNC_PAGE = "4194afc9-3b00-81ac-a727-e6b815af9d99"
    private const val INBOX_PAGE = "4194afc9-3b00-815d-8e61-d86f0329bfa2"
    private val URI = android.net.Uri.parse("content://uk.woozy.fit.summary")

    private fun fit(c: Context, method: String, ops: String? = null): JSONObject? {
        if (!FitSrc.installed(c)) return null
        val extras = ops?.let { android.os.Bundle().apply { putString("ops", it) } }
        val b = c.contentResolver.call(URI, method, null, extras) ?: return null
        b.getString("error")?.let { throw IllegalStateException(if (it == "locked") "Woozy Fit is locked. Open it once" else it) }
        return b.getString("json")?.let { JSONObject(it) }
    }

    /** Returns a short status for diagnostics, e.g. "2 changes applied". */
    fun sync(c: Context, token: String, force: Boolean): String {
        if (!FitSrc.installed(c)) return "Woozy Fit not installed"
        val pr = c.getSharedPreferences("hq", Context.MODE_PRIVATE)
        var note = "up to date"
        var changed = false
        runCatching { UiSync.reconcile(c) }
        // Drive first (the desktop writes desk-inbox-*.json there); Notion's inbox page only while Drive isn't signed in.
        val inbox = (if (DriveAuth.enabled(c)) DeskDrive.latest(c, "desk-inbox") else runCatching { NotionSrc.readCode(token, INBOX_PAGE) }.getOrNull())
            ?.let { runCatching { JSONObject(it) }.getOrNull() }
        val ops = inbox?.optJSONArray("ops")
        if (ops != null && ops.length() > 0) {
            val done = pr.getStringSet("fd_done", emptySet()) ?: emptySet()
            val fresh = JSONArray()
            for (i in 0 until ops.length()) { val o = ops.getJSONObject(i); if (o.optString("id") !in done) fresh.put(o) }
            if (fresh.length() > 0) {
                // A look change from the desktop: HQ takes it here, Woozy Fit takes it in desk_apply.
                for (i in 0 until fresh.length()) {
                    val o = fresh.getJSONObject(i)
                    when (o.optString("op")) {
                        "ui.set" -> UiSync.adopt(c, o.optString("theme"), o.optString("appearance"), o.optLong("at"), if (o.has("reduce")) o.optBoolean("reduce") else null)
                        "cfg.set" -> Mirror.adoptSettings(c, o.optJSONObject("cfg") ?: JSONObject(), o.optJSONObject("profile"), o.optLong("at"))
                        "avatar.set" -> runCatching { Avatar.adopt(c, android.util.Base64.decode(o.optString("data"), android.util.Base64.DEFAULT), o.optLong("at")) }
                    }
                }
                val r = fit(c, "desk_apply", fresh.toString())
                val applied = r?.optJSONArray("applied")
                val errs = r?.optJSONObject("errors")
                val ids = HashSet(done)
                for (i in 0 until fresh.length()) ids += fresh.getJSONObject(i).optString("id")
                pr.edit().putStringSet("fd_done", ids.toList().takeLast(400).toSet()).apply()
                note = "${applied?.length() ?: 0} change(s) applied" + if ((errs?.length() ?: 0) > 0) ", ${errs!!.length()} failed" else ""
                changed = true
            }
        }
        val now = System.currentTimeMillis()
        val ex = fit(c, "desk_export") ?: return "Woozy Fit did not answer"
        ex.remove("at")
        var body = ex.toString()
        if (body.length > 170_000) { ex.remove("last"); body = ex.toString() }
        val hash = body.hashCode()
        val last = pr.getLong("fd_at", 0L)
        if (changed || force || hash != pr.getInt("fd_hash", 0) || now - last > 6 * 3_600_000L) {
            ex.put("updated", java.time.LocalDateTime.now().withSecond(0).withNano(0).toString())
            if (!DeskDrive.put(c, "phone-fit.json", ex.toString())) NotionSrc.writeCode(token, SYNC_PAGE, ex.toString())
            pr.edit().putLong("fd_at", now).putInt("fd_hash", hash).apply()
        }
        return note
    }
}

/** One video in the Notion Ideas database, the planner behind Create > Ideas, Develop, Film and Calendar. */
data class Idea(
    val id: String, val url: String, val title: String, val stage: String, val type: String, val priority: String, val platforms: List<String>,
    val hook: String, val hooks: String, val notes: String, val links: String, val script: String, val caption: String, val shots: String,
    val publish: String, val filming: String, val created: String, val saving: Boolean = false,
)

/** Reads and writes the Notion Ideas database. The desktop writes the same properties through the Notion connector. */
object IdeasSrc {
    const val DS = "65143f9d-bd2e-4026-a504-3b9cf8ee5152"
    val STAGES = listOf("Idea", "Research/Planning", "Scripting", "Filming", "Filmed", "Editing", "Published", "Standby")
    val PRIOS = listOf("High", "Medium", "Low")
    val PLATS = listOf("YouTube", "Shorts", "Instagram", "TikTok")
    /** Field key (shared with the desktop) to Notion property name. */
    val PROP = mapOf("t" to "Video Title", "st" to "Status", "ty" to "Type", "pr" to "Priority", "pl" to "Platforms", "hook" to "Hook", "hooks" to "Other hooks",
        "notes" to "Notes", "links" to "Links", "script" to "Script", "cap" to "Caption", "shots" to "Shots", "pub" to "Publish date", "film" to "Filming date")

    fun list(token: String): List<Idea> = NotionSrc.rows(token, DS).mapNotNull { p ->
        val t = NotionSrc.prop(p, "Video Title")
        if (t.isBlank() || t.contains("TEMPLATE", true)) return@mapNotNull null
        val pl = p.optJSONObject("properties")?.optJSONObject("Platforms")?.optJSONArray("multi_select")
        Idea(p.optString("id").replace("-", ""), p.optString("url"), t, NotionSrc.prop(p, "Status").ifBlank { "Idea" }, NotionSrc.prop(p, "Type"), NotionSrc.prop(p, "Priority"),
            if (pl == null) emptyList() else (0 until pl.length()).map { pl.getJSONObject(it).optString("name") },
            NotionSrc.prop(p, "Hook"), NotionSrc.prop(p, "Other hooks"), NotionSrc.prop(p, "Notes"), NotionSrc.prop(p, "Links"), NotionSrc.prop(p, "Script"),
            NotionSrc.prop(p, "Caption"), NotionSrc.prop(p, "Shots"), NotionSrc.prop(p, "Publish date").take(10), NotionSrc.prop(p, "Filming date").take(10), p.optString("created_time"))
    }

    private fun text(v: String) = JSONArray().also { a -> v.chunked(1900).forEach { a.put(JSONObject().put("type", "text").put("text", JSONObject().put("content", it))) } }

    /** The Notion API value for one field. [v] is a String, or a List of names for platforms. */
    fun value(field: String, v: Any?): JSONObject = when (field) {
        "t" -> JSONObject().put("title", text(v as String))
        "st", "pr", "ty" -> JSONObject().put("select", (v as? String)?.takeIf { it.isNotBlank() }?.let { JSONObject().put("name", it) } ?: JSONObject.NULL)
        "pl" -> JSONObject().put("multi_select", JSONArray().also { a -> (v as? List<*>)?.forEach { a.put(JSONObject().put("name", it.toString())) } })
        "pub", "film" -> JSONObject().put("date", (v as? String)?.takeIf { it.isNotBlank() }?.let { JSONObject().put("start", it) } ?: JSONObject.NULL)
        else -> JSONObject().put("rich_text", text((v as? String) ?: ""))
    }

    fun update(token: String, id: String, field: String, v: Any?) {
        NotionSrc.call(token, "PATCH", "pages/$id", JSONObject().put("properties", JSONObject().put(PROP.getValue(field), value(field, v))))
    }

    fun create(token: String, title: String, hook: String) {
        val props = JSONObject().put("Video Title", value("t", title)).put("Status", value("st", "Idea"))
        if (hook.isNotBlank()) props.put("Hook", value("hook", hook))
        NotionSrc.call(token, "POST", "pages", JSONObject().put("parent", JSONObject().put("type", "data_source_id").put("data_source_id", DS)).put("properties", props))
    }
}
