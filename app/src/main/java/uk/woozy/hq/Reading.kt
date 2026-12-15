package uk.woozy.hq

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.pow
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Create > Reading: the books database (All Books), its authors and the yearly challenge, read and edited here. */
object ReadingSrc {
    private const val BOOKS = "14fe072c-8e6e-485a-aa5e-3d47edf43611"
    private const val AUTHORS = "e73351e0-62ec-42bb-8338-16dc1da47e97"
    private const val CHALLENGE = "32c66ded-36c4-489a-ada1-7922eff3298e"
    const val PAGE = "abb746c59e624c53adc15daeea7ebefe"
    val STATUSES = listOf("Reading", "Want to Read", "Read", "Wish List")

    data class Book(
        val id: String, val name: String, val status: String, val rating: Int, val chapters: Int, val done: Int,
        val started: String, val finished: String, val summary: String, val authors: List<String>, val cover: String?,
    )
    data class Data(val quote: String, val books: List<Book>, val target: Int)

    private fun rows(token: String, ds: String): List<org.json.JSONObject> {
        val out = mutableListOf<org.json.JSONObject>(); var cursor: String? = null
        do {
            val body = org.json.JSONObject().put("page_size", 100); cursor?.let { body.put("start_cursor", it) }
            val r = NotionSrc.call(token, "POST", "data_sources/$ds/query", body)
            val a = r.optJSONArray("results") ?: org.json.JSONArray()
            for (i in 0 until a.length()) out += a.getJSONObject(i)
            cursor = if (r.optBoolean("has_more")) r.optString("next_cursor") else null
        } while (cursor != null)
        return out
    }

    fun load(token: String): Data {
        val authors = runCatching { rows(token, AUTHORS).associate { it.optString("id").replace("-", "") to titleOf(it) } }.getOrDefault(emptyMap())
        val books = rows(token, BOOKS).map { p ->
            val props = p.optJSONObject("properties")
            val rel = props?.optJSONObject("Authors")?.optJSONArray("relation")
            val cover = props?.optJSONObject("cover")?.optJSONArray("files")?.optJSONObject(0)?.let { f ->
                f.optJSONObject("file")?.optString("url") ?: f.optJSONObject("external")?.optString("url")
            } ?: p.optJSONObject("cover")?.let { c -> c.optJSONObject("file")?.optString("url") ?: c.optJSONObject("external")?.optString("url") }
            Book(
                p.optString("id"), titleOf(p), NotionSrc.prop(p, "status").ifBlank { "Want to Read" },
                NotionSrc.prop(p, "rating").count { it == '⭐' }, NotionSrc.prop(p, "chapters").toDoubleOrNull()?.toInt() ?: 0,
                NotionSrc.prop(p, "chapters completed").toDoubleOrNull()?.toInt() ?: 0, NotionSrc.prop(p, "date started"), NotionSrc.prop(p, "date finished"),
                NotionSrc.prop(p, "summary"),
                (0 until (rel?.length() ?: 0)).mapNotNull { authors[rel!!.getJSONObject(it).optString("id").replace("-", "")] }, cover?.takeIf { it.isNotBlank() },
            )
        }
        val target = runCatching { rows(token, CHALLENGE).firstOrNull { it.optJSONObject("properties") != null }?.let { NotionSrc.prop(it, "Target").toDoubleOrNull()?.toInt() } }.getOrNull() ?: 10
        val quote = runCatching {
            val r = NotionSrc.call(token, "GET", "blocks/$PAGE/children?page_size=10").optJSONArray("results")
            (0 until (r?.length() ?: 0)).map { r!!.getJSONObject(it) }.firstOrNull { it.optString("type") == "callout" || it.optString("type") == "quote" }
                ?.let { b -> NotionSrc.joinText(b.optJSONObject(b.optString("type"))?.optJSONArray("rich_text")) }
        }.getOrNull().orEmpty()
        return Data(quote, books, target)
    }

    private fun titleOf(p: org.json.JSONObject): String {
        val props = p.optJSONObject("properties") ?: return ""
        return props.keys().asSequence().map { props.getJSONObject(it) }.firstOrNull { it.optString("type") == "title" }?.let { NotionSrc.joinText(it.optJSONArray("title")) }.orEmpty()
    }

    fun update(token: String, id: String, props: org.json.JSONObject) { NotionSrc.call(token, "PATCH", "pages/${id.replace("-", "")}", org.json.JSONObject().put("properties", props)) }
    fun num(v: Int) = org.json.JSONObject().put("number", v)
    fun sel(v: String) = org.json.JSONObject().put("select", org.json.JSONObject().put("name", v))
    fun date(v: LocalDate) = org.json.JSONObject().put("date", org.json.JSONObject().put("start", v.toString()))
    fun add(token: String, name: String, status: String) {
        val props = org.json.JSONObject()
            .put("Name", org.json.JSONObject().put("title", org.json.JSONArray().put(org.json.JSONObject().put("type", "text").put("text", org.json.JSONObject().put("content", name)))))
            .put("status", sel(status))
        NotionSrc.call(token, "POST", "pages", org.json.JSONObject().put("parent", org.json.JSONObject().put("type", "data_source_id").put("data_source_id", BOOKS)).put("properties", props))
    }

    /** Book covers, kept for the session (Notion's file links are signed and short-lived, so not saved). */
    private val covers = android.util.LruCache<String, android.graphics.Bitmap>(40)
    fun cover(url: String): android.graphics.Bitmap? {
        val key = url.substringBefore('?')
        covers.get(key)?.let { return it }
        if (!url.startsWith("https://")) return null
        return runCatching {
            val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
            c.connectTimeout = 10000; c.readTimeout = 15000
            c.inputStream.use { s ->
                val bytes = s.readBytes()
                val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
                var sample = 1; while (o.outWidth / sample > 600) sample *= 2
                android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample })
            }
        }.getOrNull()?.also { covers.put(key, it) }
    }
}

private typealias Book = ReadingSrc.Book

/**
 * Create > Reading, built from the Notion page: the quote, the year's challenge as a shelf of books, what you are
 * reading with chapters to tick on, then the list by status. A book opens as a 3D book with its details.
 */
@Composable
internal fun ReadingPage(tc: Color) {
    val th = LocalTh.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf<ReadingSrc.Data?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }
    var filter by remember { mutableStateOf("Reading") }
    var open by remember { mutableStateOf<Book?>(null) }
    var adding by remember { mutableStateOf(false) }
    LaunchedEffect(reload) {
        val t = Store.token(ctx)
        if (t.isEmpty()) { err = "Add your Notion token in Settings > Data and connections"; return@LaunchedEffect }
        runCatching { withContext(Dispatchers.IO) { ReadingSrc.load(t) } }.onSuccess { data = it; err = null }.onFailure { if (data == null) err = friendly(it.message ?: "Couldn't load the books") }
    }
    fun save(id: String, props: org.json.JSONObject, local: (Book) -> Book) {
        data = data?.let { d -> d.copy(books = d.books.map { if (it.id == id) local(it) else it }) }
        open = open?.let { if (it.id == id) local(it) else it }
        scope.launch { runCatching { withContext(Dispatchers.IO) { ReadingSrc.update(Store.token(ctx), id, props) } }.onFailure { err = "Couldn't save to Notion: " + friendly(it.message ?: "") } }
    }
    err?.let { Panel { Muted(it) } }
    val d = data ?: run { if (err == null) Panel { SkeletonBlock(th.fg.copy(alpha = 0.10f), lines = 4) }; return }
    if (d.quote.isNotBlank()) T("“" + d.quote.trim('"', '“', '”', ' ') + "”", 18.sp, th.fg, Modifier.padding(horizontal = 4.dp), weight = FontWeight.Medium, italic = true)

    // The challenge: one spine per book you aim to read this year, filled as they are finished.
    val year = LocalDate.now(Cfg.zone).year
    val readThisYear = d.books.filter { it.status == "Read" && it.finished.startsWith("$year") }
    Column(Modifier.fillMaxWidth().card(22.dp, tc).padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        T("$year challenge", 13.sp, th.muted, weight = FontWeight.Medium)
        T("${readThisYear.size} of ${d.target} books", 28.sp, th.fg, weight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth().height(54.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.Bottom) {
            (0 until d.target.coerceIn(1, 52)).forEach { i ->
                val on = i < readThisYear.size
                val h = listOf(1f, 0.86f, 0.94f, 0.8f, 0.9f)[i % 5]
                Box(Modifier.weight(1f).fillMaxHeight(h).clip(RoundedCornerShape(4.dp)).background(if (on) tc else th.fg.copy(alpha = 0.08f)))
            }
        }
        T(when { readThisYear.size >= d.target -> "Done for the year"; else -> "${d.target - readThisYear.size} to go" }, 13.sp, th.muted)
    }

    // Currently reading, with chapters to tick on.
    val reading = d.books.filter { it.status == "Reading" }
    if (reading.isNotEmpty()) Section("Reading now") {
        reading.forEach { b ->
            Row(Modifier.fillMaxWidth().card(20.dp, tc).pressable { open = b }.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Cover(b, tc, Modifier.width(58.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    T(b.name, 16.sp, th.fg, weight = FontWeight.SemiBold, maxLines = 2)
                    if (b.authors.isNotEmpty()) T(b.authors.joinToString(", "), 13.sp, th.muted, maxLines = 1)
                    if (b.chapters > 0) {
                        Segments(b.done.toFloat() / b.chapters, tc, 8.dp)
                        T("Chapter ${b.done} of ${b.chapters}", 12.sp, th.muted)
                    }
                }
                if (b.chapters > 0 && b.done < b.chapters) Box(
                    Modifier.size(40.dp).clip(CircleShape).background(tc.copy(alpha = 0.16f)).tickable(onClickLabel = "Chapter done") {
                        val n = b.done + 1
                        save(b.id, org.json.JSONObject().put("chapters completed", ReadingSrc.num(n))) { it.copy(done = n) }
                    },
                    contentAlignment = Alignment.Center,
                ) { T("+1", 13.sp, tc, weight = FontWeight.Bold) }
            }
        }
    }

    // The list by status.
    Section("Books") {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ReadingSrc.STATUSES.forEach { st ->
                val on = filter == st
                val n = d.books.count { it.status == st }
                Box(Modifier.clip(RoundedCornerShape(50)).background(if (on) tc else th.fg.copy(alpha = 0.07f)).tickable { filter = st }.padding(horizontal = 14.dp, vertical = 8.dp)) {
                    T("$st  $n", 13.sp, if (on) Color.White else th.fg, weight = FontWeight.Medium)
                }
            }
        }
        val list = d.books.filter { it.status == filter }.sortedByDescending { it.finished.ifBlank { it.started } }
        if (list.isEmpty()) Panel { Muted("No books here yet") }
        list.forEach { b ->
            Row(Modifier.fillMaxWidth().card(16.dp, tc).pressable { open = b }.padding(horizontal = 14.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Cover(b, tc, Modifier.width(36.dp))
                Column(Modifier.weight(1f)) {
                    T(b.name, 15.sp, th.fg, weight = FontWeight.SemiBold, maxLines = 2)
                    T(listOfNotNull(b.authors.joinToString(", ").ifBlank { null }, if (b.rating > 0) "★".repeat(b.rating) else null).joinToString("  ·  "), 12.sp, th.muted, maxLines = 1)
                }
            }
        }
        Box(Modifier.clip(RoundedCornerShape(50)).background(tc.copy(alpha = 0.14f)).tickable(onClickLabel = "Add a book") { adding = true }.padding(horizontal = 16.dp, vertical = 9.dp)) {
            T("+ Add a book", 14.sp, tc, weight = FontWeight.SemiBold)
        }
    }

    // Authors you read most.
    val byAuthor = d.books.flatMap { b -> b.authors.map { it to b } }.groupBy({ it.first }, { it.second }).entries.sortedByDescending { it.value.size }.take(6)
    if (byAuthor.isNotEmpty()) Section("Authors") {
        Panel { byAuthor.forEach { (a, bs) -> Line2(a, if (bs.size == 1) "1 book" else "${bs.size} books") } }
    }

    open?.let { b -> BookSheet(b, tc, onDismiss = { open = null }, onSave = { props, local -> save(b.id, props, local) }) }
    if (adding) AddBookSheet(onDismiss = { adding = false }) { name, st ->
        adding = false
        scope.launch { runCatching { withContext(Dispatchers.IO) { ReadingSrc.add(Store.token(ctx), name, st) } }; reload++ }
    }
}

@Composable
private fun Line2(a: String, b: String) {
    val th = LocalTh.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        T(a, 14.sp, th.fg, Modifier.weight(1f), maxLines = 1)
        T(b, 13.sp, th.muted)
    }
}

/** A book's cover from Notion, or a coloured cover with its title when there is none. */
@Composable
private fun Cover(b: Book, tc: Color, modifier: Modifier) {
    val bmp by produceState<android.graphics.Bitmap?>(null, b.cover) { value = b.cover?.let { u -> withContext(Dispatchers.IO) { ReadingSrc.cover(u) } } }
    val shape = RoundedCornerShape(topStart = 3.dp, bottomStart = 3.dp, topEnd = 6.dp, bottomEnd = 6.dp)
    Box(modifier.aspectRatio(0.66f).clip(shape).background(Brush.linearGradient(listOf(tc, lerp(tc, Color.Black, 0.35f)))), contentAlignment = Alignment.Center) {
        val bm = bmp
        if (bm != null) Image(bm.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else T(b.name.take(18), 9.sp, Color.White, Modifier.padding(4.dp), weight = FontWeight.SemiBold, center = true, maxLines = 4)
    }
}

/** The book open: a 3D book that turns as you drag it, then status, rating, chapters and the summary. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun BookSheet(b: Book, tc: Color, onDismiss: () -> Unit, onSave: (org.json.JSONObject, (Book) -> Book) -> Unit) {
    val th = LocalTh.current
    var turn by remember { mutableStateOf(-24f) }
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss, containerColor = th.panel) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            // The 3D book: the cover with a spine and page edge, turned with a drag.
            Box(
                Modifier.size(150.dp, 220.dp).pointerInput(Unit) {
                    detectHorizontalDragGestures { ch, dx -> ch.consume(); turn = (turn + dx / 3f).coerceIn(-70f, 70f) }
                },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.fillMaxSize().graphicsLayer { rotationY = turn; cameraDistance = 14f * density }) {
                    // Page edge behind the cover, visible as it turns.
                    Box(Modifier.fillMaxSize().padding(start = 6.dp, top = 4.dp, bottom = 4.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFFF3EFE6)))
                    Cover(b, tc, Modifier.fillMaxSize().padding(end = 6.dp))
                    // Spine shading.
                    Box(Modifier.fillMaxHeight().width(12.dp).background(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent))))
                }
            }
            T(b.name, 20.sp, th.fg, weight = FontWeight.Bold, center = true)
            if (b.authors.isNotEmpty()) T(b.authors.joinToString(", "), 14.sp, th.muted, center = true)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReadingSrc.STATUSES.forEach { st ->
                    val on = b.status == st
                    Box(Modifier.clip(RoundedCornerShape(50)).background(if (on) tc else th.fg.copy(alpha = 0.07f)).tickable {
                        val props = org.json.JSONObject().put("status", ReadingSrc.sel(st))
                        val today = LocalDate.now(Cfg.zone)
                        if (st == "Read" && b.finished.isBlank()) props.put("date finished", ReadingSrc.date(today))
                        if (st == "Reading" && b.started.isBlank()) props.put("date started", ReadingSrc.date(today))
                        onSave(props) { it.copy(status = st, finished = if (st == "Read" && it.finished.isBlank()) today.toString() else it.finished, started = if (st == "Reading" && it.started.isBlank()) today.toString() else it.started) }
                    }.padding(horizontal = 14.dp, vertical = 8.dp)) { T(st, 13.sp, if (on) Color.White else th.fg, weight = FontWeight.Medium) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                (1..5).forEach { i ->
                    T(if (i <= b.rating) "★" else "☆", 28.sp, if (i <= b.rating) tc else th.muted, Modifier.clip(CircleShape).tickable(onClickLabel = "$i stars") {
                        onSave(org.json.JSONObject().put("rating", ReadingSrc.sel("⭐".repeat(i)))) { it.copy(rating = i) }
                    }.padding(4.dp))
                }
            }
            if (b.chapters > 0 || b.status == "Reading") Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                T("Chapters", 15.sp, th.fg)
                listOf(-1, 1).forEach { dd ->
                    if (dd == 1) T("${b.done} of ${b.chapters}", 16.sp, th.fg, weight = FontWeight.SemiBold)
                    Box(Modifier.size(40.dp).clip(CircleShape).background(th.fg.copy(alpha = 0.08f)).tickable {
                        val n = (b.done + dd).coerceIn(0, maxOf(b.chapters, b.done + 1))
                        onSave(org.json.JSONObject().put("chapters completed", ReadingSrc.num(n))) { it.copy(done = n) }
                    }, contentAlignment = Alignment.Center) { T(if (dd < 0) "-" else "+", 18.sp, th.fg) }
                }
            }
            listOfNotNull(b.started.takeIf { it.isNotBlank() }?.let { "Started " + it.take(10) }, b.finished.takeIf { it.isNotBlank() }?.let { "Finished " + it.take(10) })
                .joinToString("  ·  ").takeIf { it.isNotBlank() }?.let { T(it, 13.sp, th.muted) }
            if (b.summary.isNotBlank()) T(b.summary, 14.sp, th.fg)
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun AddBookSheet(onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    val th = LocalTh.current
    var name by remember { mutableStateOf("") }
    var st by remember { mutableStateOf("Want to Read") }
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss, containerColor = th.panel) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            T("Add a book", 19.sp, th.fg, weight = FontWeight.SemiBold)
            BasicTextField(
                value = name, onValueChange = { name = it }, singleLine = true,
                textStyle = TextStyle(fontFamily = GSans, fontSize = 16.sp, color = th.fg), cursorBrush = SolidColor(th.fg),
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(lerp(th.panel, th.fg, 0.06f)).padding(14.dp),
                decorationBox = { inner -> Box { if (name.isEmpty()) T("Title", 16.sp, th.muted); inner() } },
            )
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReadingSrc.STATUSES.forEach { s ->
                    val on = st == s
                    Box(Modifier.clip(RoundedCornerShape(50)).background(if (on) th.tab[1] else th.fg.copy(alpha = 0.07f)).tickable { st = s }.padding(horizontal = 14.dp, vertical = 8.dp)) {
                        T(s, 13.sp, if (on) th.onTab else th.fg, weight = FontWeight.Medium)
                    }
                }
            }
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(th.tab[1]).tickable { if (name.isNotBlank()) onSave(name.trim(), st) }.padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                T("Add", 15.sp, th.onTab, weight = FontWeight.SemiBold)
            }
        }
    }
}
