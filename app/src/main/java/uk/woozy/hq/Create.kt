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

// ===== Create: the planner (Ideas, Develop, Film, Calendar), Posts, and the new Create cards =====
// The planner reads and writes the Notion Ideas database with HQ's own Notion token. The desktop does the same through
// the Notion connector, so both show the same ideas, stages, scripts and shot lists.

internal val PLANNER_PAGES = listOf("Ideas", "Develop", "Film", "Calendar", "Posts")
internal val STAGE_COL = mapOf("Idea" to Color(0xFF8A8F98), "Research/Planning" to Color(0xFFC9A227), "Scripting" to Color(0xFFD16BA5), "Filming" to Color(0xFF8E6CD1),
    "Filmed" to Color(0xFFE08A3C), "Editing" to Color(0xFF3F7FD9), "Published" to Color(0xFF3A9A5B), "Standby" to Color(0xFF9AA0A6))
internal val PRIO_COL = mapOf("High" to Color(0xFFD64545), "Medium" to Color(0xFFC9A227), "Low" to Color(0xFF9AA0A6))
private val TRACK = listOf("Filming" to "Need to film", "Filmed" to "Filmed", "Editing" to "Editing", "Published" to "Posted")
private val IN_FILM = setOf("Scripting", "Filming", "Filmed", "Editing")
internal fun stageName(s: String) = if (s == "Research/Planning") "Planning" else s
internal fun kShort(n: Double): String = when {
    n >= 1e6 -> String.format(java.util.Locale.UK, if (n >= 1e7) "%.0fM" else "%.1fM", n / 1e6).replace(".0M", "M")
    n >= 1e3 -> String.format(java.util.Locale.UK, if (n >= 1e4) "%.0fK" else "%.1fK", n / 1e3).replace(".0K", "K")
    else -> n.roundToInt().toString()
}
private fun fdx(x: String): String = runCatching { Fmt.date(java.time.LocalDate.parse(x.take(10))) }.getOrDefault(x)
private fun JSONArray?.objsC(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

/** What the Create pages need from the activity. */
internal class PlanCtx(val tc: Color, val wide: Boolean, val token: String, val scope: kotlinx.coroutines.CoroutineScope, val toast: (String) -> Unit, val open: (String) -> Unit, val go: (String) -> Unit)

/** One copy of the Ideas list and the page choices, shared by every Create page. */
internal object Planner {
    var ideas by mutableStateOf<List<Idea>?>(null)
    var err by mutableStateOf<String?>(null)
    var sel by mutableStateOf<String?>(null)
    var calSel by mutableStateOf<String?>(null)
    var q by mutableStateOf(""); var stage by mutableStateOf(""); var prio by mutableStateOf("")
    var calMode by mutableStateOf("month"); var calMonth by mutableStateOf(java.time.YearMonth.now())
    var pq by mutableStateOf(""); var pnet by mutableStateOf(""); var psort by mutableStateOf("date"); var popen by mutableStateOf<String?>(null)
    private var loadedAt = 0L
    private val pending = mutableMapOf<String, Any?>()

    fun load(c: PlanCtx, force: Boolean = false) {
        if (c.token.isEmpty()) { err = "Add your Notion token in Settings > Data and connections"; return }
        if (!force && ideas != null && System.currentTimeMillis() - loadedAt < 60_000) return
        loadedAt = System.currentTimeMillis()
        c.scope.launch {
            try {
                val l = withContext(Dispatchers.IO) { IdeasSrc.list(c.token) }
                val waiting = ideas.orEmpty().filter { it.saving && l.none { x -> x.title.equals(it.title, true) } }
                ideas = l.map { o -> pending.entries.filter { it.key.startsWith(o.id + ":") }.fold(o) { a, e -> withField(a, e.key.substringAfter(':'), e.value) } } + waiting
                err = null
            } catch (e: Exception) { if (ideas == null) err = friendly(e.message ?: "") }
        }
    }
    fun byId(id: String?) = ideas?.firstOrNull { it.id == id }

    @Suppress("UNCHECKED_CAST")
    fun withField(o: Idea, f: String, v: Any?): Idea {
        val s = (v as? String) ?: ""
        return when (f) {
            "t" -> o.copy(title = s); "st" -> o.copy(stage = s); "ty" -> o.copy(type = s); "pr" -> o.copy(priority = s); "pl" -> o.copy(platforms = (v as? List<String>) ?: emptyList())
            "hook" -> o.copy(hook = s); "hooks" -> o.copy(hooks = s); "notes" -> o.copy(notes = s); "links" -> o.copy(links = s); "script" -> o.copy(script = s)
            "cap" -> o.copy(caption = s); "shots" -> o.copy(shots = s); "pub" -> o.copy(publish = s); "film" -> o.copy(filming = s); else -> o
        }
    }
    fun set(c: PlanCtx, id: String, f: String, v: Any?) {
        val o = byId(id) ?: return
        if (o.saving) { c.toast("Still saving that idea. Try again in a moment."); return }
        if (f == "t" && (v as? String).isNullOrBlank()) return
        ideas = ideas?.map { if (it.id == id) withField(it, f, v) else it }
        pending["$id:$f"] = v
        c.scope.launch {
            try { withContext(Dispatchers.IO) { IdeasSrc.update(c.token, id, f, v) } }
            catch (e: Exception) { c.toast("Couldn't save to Notion. " + friendly(e.message ?: "")); loadedAt = 0 }
            finally { pending.remove("$id:$f") }
        }
    }
    fun add(c: PlanCtx, title: String, hook: String) {
        val t = title.trim(); if (t.isEmpty()) return
        ideas = ideas.orEmpty() + Idea("tmp" + System.currentTimeMillis(), "", t, "Idea", "", "", emptyList(), hook.trim(), "", "", "", "", "", "", "", "", java.time.Instant.now().toString(), saving = true)
        c.scope.launch {
            try { withContext(Dispatchers.IO) { IdeasSrc.create(c.token, t, hook.trim()) }; load(c, true) }
            catch (e: Exception) { c.toast("Couldn't add the idea. " + friendly(e.message ?: "")); ideas = ideas?.filterNot { it.saving && it.title == t } }
        }
    }
}

// ---------- Script and shots (same format as the desktop) ----------
internal data class ScriptParts(val hook: String, val main: String, val cta: String)
internal fun scriptParts(s: String): ScriptParts {
    val buf = mapOf("hook" to mutableListOf<String>(), "main" to mutableListOf(), "cta" to mutableListOf()); var cur = "main"
    s.split("\n").forEach { l ->
        when (l.trim().trimStart('#').trim().removeSuffix(":").lowercase()) { "hook" -> cur = "hook"; "main" -> cur = "main"; "call to action", "cta" -> cur = "cta"; else -> buf.getValue(cur) += l }
    }
    return ScriptParts(buf.getValue("hook").joinToString("\n").trim(), buf.getValue("main").joinToString("\n").trim(), buf.getValue("cta").joinToString("\n").trim())
}
internal fun scriptJoin(p: ScriptParts) = if (p.hook.isEmpty() && p.main.isEmpty() && p.cta.isEmpty()) "" else "Hook\n${p.hook}\n\nMain\n${p.main}\n\nCall to action\n${p.cta}"
internal fun onScreen(s: String) = Regex("\\[([^\\]]+)]").findAll(s).map { it.groupValues[1].trim() }.toList()
internal fun wordCount(s: String) = s.replace(Regex("\\[[^\\]]*]"), " ").split(Regex("\\s+")).count { it.isNotBlank() }
internal data class Shot(val done: Boolean, val text: String)
internal fun shotsOf(o: Idea) = o.shots.split("\n").map { it.trim() }.filter { it.isNotEmpty() }.map { l -> val d = Regex("^x\\s+", RegexOption.IGNORE_CASE).containsMatchIn(l); Shot(d, if (d) l.replace(Regex("^x\\s+", RegexOption.IGNORE_CASE), "") else l) }
internal fun shotsJoin(a: List<Shot>) = a.joinToString("\n") { (if (it.done) "x " else "") + it.text }

// ---------- Small pieces ----------
@Composable
private fun Tag(text: String, col: Color) {
    val th = LocalTh.current
    Box(Modifier.clip(RoundedCornerShape(50)).background(if (th.glass) Color(0x26FFFFFF) else lerp(th.panel, col, 0.18f)).padding(horizontal = 9.dp, vertical = 3.dp)) {
        T(text, 11.sp, if (th.glass) th.fg else lerp(col, th.fg, 0.45f), weight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun PField(label: String, value: String, hint: String, multi: Boolean = false, onSave: (String) -> Unit) {
    val th = LocalTh.current
    var txt by remember(value) { mutableStateOf(value) }
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    fun commit() { val v = txt.trimEnd(); if (v != value) onSave(v) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (label.isNotEmpty()) T(label, 13.sp, th.muted, weight = FontWeight.Medium)
        BasicTextField(
            value = txt, onValueChange = { txt = it }, singleLine = !multi, minLines = if (multi) 3 else 1,
            keyboardOptions = KeyboardOptions(imeAction = if (multi) androidx.compose.ui.text.input.ImeAction.Default else androidx.compose.ui.text.input.ImeAction.Done),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { commit(); focus.clearFocus() }),
            textStyle = TextStyle(fontFamily = GSans, fontSize = 15.sp, color = th.fg), cursorBrush = SolidColor(th.fg),
            decorationBox = { inner -> Box { if (txt.isEmpty()) T(hint, 15.sp, th.muted); inner() } },
            modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused) commit() }
                .clip(RoundedCornerShape(12.dp)).background(if (th.glass) Color(0x1FFFFFFF) else lerp(th.panel, th.fg, 0.06f)).padding(horizontal = 12.dp, vertical = 10.dp),
        )
    }
}

/** A plain text box that hands back what you typed (search and quick add). */
@Composable
private fun PInput(value: String, hint: String, modifier: Modifier = Modifier, onDone: (() -> Unit)? = null, onChange: (String) -> Unit) {
    val th = LocalTh.current
    BasicTextField(
        value = value, onValueChange = onChange, singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = if (onDone != null) androidx.compose.ui.text.input.ImeAction.Done else androidx.compose.ui.text.input.ImeAction.Search),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { onDone?.invoke() }),
        textStyle = TextStyle(fontFamily = GSans, fontSize = 15.sp, color = th.fg), cursorBrush = SolidColor(th.fg),
        decorationBox = { inner -> Box { if (value.isEmpty()) T(hint, 15.sp, th.muted); inner() } },
        modifier = modifier.clip(RoundedCornerShape(12.dp)).background(if (th.glass) Color(0x1FFFFFFF) else lerp(th.panel, th.fg, 0.06f)).padding(horizontal = 12.dp, vertical = 11.dp),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PDate(label: String, value: String, tc: Color, onSave: (String) -> Unit) {
    val th = LocalTh.current
    var open by remember { mutableStateOf(false) }
    val d = runCatching { java.time.LocalDate.parse(value) }.getOrNull()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        T(label, 13.sp, th.muted, weight = FontWeight.Medium)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HqChip(d?.let { Fmt.date(it) } ?: "Set date", d != null, tc) { open = true }
            if (d != null) HqChip("Clear", false, tc) { onSave("") }
        }
    }
    if (open) {
        val utc = java.time.ZoneOffset.UTC
        val state = androidx.compose.material3.rememberDatePickerState(initialSelectedDateMillis = (d ?: java.time.LocalDate.now()).atStartOfDay(utc).toInstant().toEpochMilli())
        androidx.compose.material3.DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = { HqChip("Save", true, tc) { state.selectedDateMillis?.let { onSave(java.time.Instant.ofEpochMilli(it).atZone(utc).toLocalDate().toString()) }; open = false } },
            dismissButton = { HqChip("Cancel", false, tc) { open = false } },
        ) { androidx.compose.material3.DatePicker(state) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipRow(items: List<String>, isOn: (String) -> Boolean, tc: Color, name: (String) -> String = { it }, onPick: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { x -> HqChip(name(x), isOn(x), tc) { onPick(x) } }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IdeaCard(o: Idea, selected: Boolean, tc: Color, modifier: Modifier = Modifier, onClick: () -> Unit, extra: @Composable (() -> Unit)? = null) {
    val th = LocalTh.current
    Column(
        modifier.fillMaxWidth().card(18.dp).then(if (selected) Modifier.border(2.dp, tc, RoundedCornerShape(18.dp)) else Modifier)
            .alpha(if (o.saving) 0.6f else 1f).tickable(onClickLabel = "Open ${o.title}") { onClick() }.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        T(o.title, 15.sp, th.fg, weight = FontWeight.SemiBold, maxLines = 3)
        if (o.hook.isNotBlank()) T(o.hook, 13.sp, th.muted, maxLines = 2)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Tag(stageName(o.stage), STAGE_COL[o.stage] ?: th.muted)
            if (o.priority.isNotBlank()) Tag(o.priority, PRIO_COL[o.priority] ?: th.muted)
            o.platforms.forEach { Tag(it, tc) }
        }
        if (o.publish.isNotBlank()) T("Publish " + fdx(o.publish), 12.sp, th.muted)
        extra?.invoke()
    }
}

@Composable
private fun Grid(items: List<Idea>, cols: Int, gap: androidx.compose.ui.unit.Dp = 12.dp, cell: @Composable (Idea, Modifier) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
        items.chunked(cols).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(gap)) {
                row.forEach { cell(it, Modifier.weight(1f).fillMaxHeight()) }
                repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Every detail of one idea. Changes save to Notion as you finish each field. */
@Composable
private fun IdeaPanel(c: PlanCtx, o: Idea, onClose: () -> Unit) {
    val th = LocalTh.current
    val set = { f: String, v: Any? -> Planner.set(c, o.id, f, v) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { PField("", o.title, "Title") { set("t", it) } }
            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = th.muted, modifier = Modifier.size(44.dp).clip(CircleShape).tickable { onClose() }.padding(10.dp))
        }
        if (o.saving) T("Saving to Notion", 12.sp, th.muted)
        T("Stage", 13.sp, th.muted, weight = FontWeight.Medium)
        ChipRow(IdeasSrc.STAGES, { it == o.stage }, c.tc, ::stageName) { set("st", it) }
        T("Platforms", 13.sp, th.muted, weight = FontWeight.Medium)
        ChipRow(IdeasSrc.PLATS, { it in o.platforms }, c.tc) { p -> set("pl", if (p in o.platforms) o.platforms - p else o.platforms + p) }
        T("Priority", 13.sp, th.muted, weight = FontWeight.Medium)
        ChipRow(IdeasSrc.PRIOS, { it == o.priority }, c.tc) { set("pr", if (o.priority == it) "" else it) }
        PField("Hook", o.hook, "The opening line") { set("hook", it) }
        PField("Other hooks", o.hooks, "One per line", true) { set("hooks", it) }
        PField("Notes", o.notes, "", true) { set("notes", it) }
        PField("Inspiration links", o.links, "One link per line", true) { set("links", it) }
        o.links.split("\n").map { it.trim() }.filter { it.startsWith("http") }.forEach { l ->
            T(l.removePrefix("https://").removePrefix("http://").removePrefix("www.").take(48), 13.sp, c.tc, Modifier.tickable(onClickLabel = "Open link") { c.open(l) }.padding(vertical = 4.dp), maxLines = 1)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            PDate("Publish date", o.publish, c.tc) { set("pub", it) }
            PDate("Filming date", o.filming, c.tc) { set("film", it) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("Develop") { Planner.sel = o.id; c.go("Develop") }
            Pill("Film") { Planner.sel = o.id; c.go("Film") }
        }
    }
}

/** Side panel on a tablet, a sheet from the bottom on a phone. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WithPanel(c: PlanCtx, open: Idea?, onClose: () -> Unit, content: @Composable () -> Unit) {
    val th = LocalTh.current
    if (c.wide && open != null) Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(Modifier.weight(1f)) { content() }
        Column(Modifier.width(380.dp).card(22.dp).padding(16.dp)) { IdeaPanel(c, open, onClose) }
    } else {
        content()
        if (open != null) androidx.compose.material3.ModalBottomSheet(onDismissRequest = onClose, containerColor = th.panel) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp)) { IdeaPanel(c, open, onClose) }
        }
    }
}

@Composable
private fun Loading(c: PlanCtx): Boolean {
    LaunchedEffect(c.token) { Planner.load(c) }
    if (Planner.ideas != null) return false
    Section("Ideas") { Panel { Muted(Planner.err ?: "Reading your Ideas list from Notion") } }
    return true
}

@Composable
internal fun PlannerPage(c: PlanCtx, sub: String, feed: JSONObject?) {
    when (sub) {
        "Ideas" -> IdeasPage(c); "Develop" -> DevelopPage(c); "Film" -> FilmPage(c); "Calendar" -> CalendarPage(c); else -> PostsPage(c, feed)
    }
}

// ---------- Ideas ----------
@Composable
private fun IdeasPage(c: PlanCtx) {
    if (Loading(c)) return
    val th = LocalTh.current
    var nt by remember { mutableStateOf("") }; var nh by remember { mutableStateOf("") }
    val add = { Planner.add(c, nt, nh); if (nt.isNotBlank()) c.toast("Idea added"); nt = ""; nh = "" }
    Section("Ideas") {
        if (c.wide) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            PInput(nt, "New idea", Modifier.weight(1f), add) { nt = it }; PInput(nh, "Hook, optional", Modifier.weight(1f), add) { nh = it }; Pill("Add") { add() }
        } else {
            PInput(nt, "New idea", Modifier.fillMaxWidth(), add) { nt = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { PInput(nh, "Hook, optional", Modifier.weight(1f), add) { nh = it }; Pill("Add") { add() } }
        }
        PInput(Planner.q, "Search ideas", Modifier.fillMaxWidth()) { Planner.q = it }
        ChipRow(listOf("") + IdeasSrc.STAGES, { it == Planner.stage }, c.tc, { if (it.isEmpty()) "All stages" else stageName(it) }) { Planner.stage = it }
        ChipRow(listOf("", "High", "Medium", "Low"), { it == Planner.prio }, c.tc, { it.ifEmpty { "Any priority" } }) { Planner.prio = it }
    }
    val q = Planner.q.lowercase()
    val list = Planner.ideas.orEmpty().filter { (Planner.stage.isEmpty() || it.stage == Planner.stage) && (Planner.prio.isEmpty() || it.priority == Planner.prio) && (q.isEmpty() || "${it.title} ${it.hook} ${it.notes}".lowercase().contains(q)) }
        .sortedWith(compareBy<Idea> { IdeasSrc.PRIOS.indexOf(it.priority).let { i -> if (i < 0) 9 else i } }.thenByDescending { it.created })
    val open = Planner.byId(Planner.sel)
    WithPanel(c, open, { Planner.sel = null }) {
        if (list.isEmpty()) Panel { Muted(if (Planner.ideas.isNullOrEmpty()) "No ideas yet. Add one above." else "No ideas match.") }
        else Grid(list, if (!c.wide) 1 else if (open != null) 2 else 3) { o, m -> IdeaCard(o, o.id == Planner.sel, c.tc, m, { Planner.sel = if (Planner.sel == o.id) null else o.id }) }
    }
}

// ---------- Develop ----------
@Composable
private fun DevelopPage(c: PlanCtx) {
    if (Loading(c)) return
    val th = LocalTh.current
    val list = Planner.ideas.orEmpty().filter { it.stage != "Published" && it.stage != "Standby" }
    val o = Planner.byId(Planner.sel)?.takeIf { it in list } ?: list.firstOrNull()
    val picker: @Composable () -> Unit = {
        Section("Pick an idea") { Panel {
            if (list.isEmpty()) Muted("No ideas in progress.")
            list.forEach { x ->
                Row(Modifier.fillMaxWidth().background(if (x == o) lerp(th.panel, c.tc, 0.12f) else Color.Transparent).tickable { Planner.sel = x.id }.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    T(x.title, 14.sp, th.fg, Modifier.weight(1f), weight = FontWeight.Medium, maxLines = 2); Tag(stageName(x.stage), STAGE_COL[x.stage] ?: th.muted)
                }
            }
        } }
    }
    val editor: @Composable () -> Unit = {
        if (o != null) Section("Develop") {
            Column(Modifier.fillMaxWidth().card(22.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                T(o.title, 18.sp, th.fg, weight = FontWeight.SemiBold); Tag(stageName(o.stage), STAGE_COL[o.stage] ?: th.muted)
                PField("Hook", o.hook, "The opening line") { Planner.set(c, o.id, "hook", it) }
                PField("Other hooks", o.hooks, "One per line", true) { Planner.set(c, o.id, "hooks", it) }
                val sp = scriptParts(o.script)
                T("Script", 15.sp, th.fg, weight = FontWeight.SemiBold)
                T("Put on-screen text in [square brackets] on its own line.", 12.sp, th.muted)
                PField("Hook", sp.hook, "First 3 seconds", true) { Planner.set(c, o.id, "script", scriptJoin(sp.copy(hook = it.trim()))) }
                PField("Main", sp.main, "The video", true) { Planner.set(c, o.id, "script", scriptJoin(sp.copy(main = it.trim()))) }
                PField("Call to action", sp.cta, "What you want them to do", true) { Planner.set(c, o.id, "script", scriptJoin(sp.copy(cta = it.trim()))) }
                val all = listOf(sp.hook, sp.main, sp.cta).joinToString("\n"); val w = wordCount(all)
                T("$w words, about ${maxOf(1, (w / 2.5).roundToInt())} seconds spoken", 12.sp, th.muted)
                val os = onScreen(all)
                if (os.isNotEmpty()) { T("On-screen text", 13.sp, th.muted, weight = FontWeight.Medium); os.forEach { T("• $it", 14.sp, th.fg) } }
                PField("Caption", o.caption, "Caption for the post", true) { Planner.set(c, o.id, "cap", it) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (o.stage == "Idea" || o.stage == "Research/Planning") Pill("Move to scripting") { Planner.set(c, o.id, "st", "Scripting") }
                    if (o.stage != "Filming") Pill("Ready to film") { Planner.set(c, o.id, "st", "Filming") }
                }
            }
        }
    }
    if (c.wide) Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) { Box(Modifier.width(300.dp)) { picker() }; Box(Modifier.weight(1f)) { editor() } }
    else Column(verticalArrangement = Arrangement.spacedBy(20.dp)) { editor(); picker() }
}

// ---------- Film ----------
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilmPage(c: PlanCtx) {
    if (Loading(c)) return
    val th = LocalTh.current
    val all = Planner.ideas.orEmpty()
    Section("Tracker") {
        val col: @Composable (Int, Modifier) -> Unit = { i, m ->
            val (st, label) = TRACK[i]
            var items = all.filter { it.stage == st }.sortedBy { it.publish.ifEmpty { "9" } }
            if (st == "Published") items = items.sortedByDescending { it.publish }.take(6)
            Column(m.clip(RoundedCornerShape(18.dp)).background(if (th.glass) Color(0x14FFFFFF) else lerp(th.bg, th.fg, 0.03f)).padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                T("$label · ${items.size}", 12.sp, th.muted, weight = FontWeight.SemiBold)
                items.forEach { o ->
                    val sh = shotsOf(o)
                    IdeaCard(o, false, c.tc, onClick = { Planner.sel = o.id }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (i > 0) T("‹", 20.sp, th.muted, Modifier.size(36.dp).clip(CircleShape).tickable(onClickLabel = "Move back to ${TRACK[i - 1].second}") { Planner.set(c, o.id, "st", TRACK[i - 1].first) }.padding(top = 4.dp), center = true) else Spacer(Modifier.size(36.dp))
                            T(if (sh.isNotEmpty()) "${sh.count { it.done }} of ${sh.size} shots" else "", 12.sp, th.muted, Modifier.weight(1f), center = true)
                            if (i < TRACK.size - 1) T("›", 20.sp, th.muted, Modifier.size(36.dp).clip(CircleShape).tickable(onClickLabel = "Move to ${TRACK[i + 1].second}") { Planner.set(c, o.id, "st", TRACK[i + 1].first) }.padding(top = 4.dp), center = true) else Spacer(Modifier.size(36.dp))
                        }
                    }
                }
            }
        }
        if (c.wide) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { TRACK.indices.forEach { col(it, Modifier.weight(1f)) } }
        else Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) { TRACK.indices.forEach { col(it, Modifier.width(260.dp)) } }
    }
    val cand = all.filter { it.stage in IN_FILM }
    val o = Planner.byId(Planner.sel)?.takeIf { it in cand } ?: cand.firstOrNull()
    if (o != null) {
        ChipRow(cand.map { it.id }, { it == o.id }, c.tc, { id -> cand.first { it.id == id }.title }) { Planner.sel = it }
        val shots: @Composable () -> Unit = {
            Section("Shot list") {
                Column(Modifier.fillMaxWidth().card(22.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    T(o.title, 18.sp, th.fg, weight = FontWeight.SemiBold)
                    val sh = shotsOf(o)
                    if (sh.isEmpty()) T("No shots yet", 14.sp, th.muted)
                    sh.forEachIndexed { i, s ->
                        Row(Modifier.fillMaxWidth().tickable(onClickLabel = if (s.done) "Mark not filmed" else "Mark filmed") { Planner.set(c, o.id, "shots", shotsJoin(sh.mapIndexed { j, x -> if (j == i) x.copy(done = !x.done) else x })) }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(if (s.done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null, tint = if (s.done) c.tc else th.muted, modifier = Modifier.size(22.dp))
                            T(s.text, 14.sp, if (s.done) th.muted else th.fg, Modifier.weight(1f))
                            Icon(Icons.Rounded.Close, contentDescription = "Remove shot", tint = th.muted, modifier = Modifier.size(40.dp).clip(CircleShape).tickable { Planner.set(c, o.id, "shots", shotsJoin(sh.filterIndexed { j, _ -> j != i })) }.padding(10.dp))
                        }
                    }
                    var ns by remember(o.id) { mutableStateOf("") }
                    val addShot = { if (ns.isNotBlank()) { Planner.set(c, o.id, "shots", shotsJoin(shotsOf(o) + Shot(false, ns.trim()))); ns = "" } }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { PInput(ns, "Add a shot", Modifier.weight(1f), addShot) { ns = it }; Pill("Add") { addShot() } }
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        PDate("Filming date", o.filming, c.tc) { Planner.set(c, o.id, "film", it) }
                        PDate("Publish date", o.publish, c.tc) { Planner.set(c, o.id, "pub", it) }
                    }
                }
            }
        }
        val script: @Composable () -> Unit = {
            Section("Script") {
                Column(Modifier.fillMaxWidth().card(22.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val sp = scriptParts(o.script)
                    if (sp.hook.isEmpty() && sp.main.isEmpty() && sp.cta.isEmpty()) T("No script yet. Write it on Develop.", 14.sp, th.muted)
                    listOf("Hook" to sp.hook, "Main" to sp.main, "Call to action" to sp.cta).filter { it.second.isNotEmpty() }.forEach { (h, body) ->
                        T(h, 12.sp, th.muted, weight = FontWeight.SemiBold)
                        body.split("\n").forEach { l ->
                            val m = Regex("^\\[(.+)]$").find(l.trim())
                            if (m != null) Box(Modifier.clip(RoundedCornerShape(8.dp)).background(lerp(th.panel, c.tc, 0.14f)).padding(horizontal = 10.dp, vertical = 4.dp)) { T(m.groupValues[1], 14.sp, th.fg, weight = FontWeight.SemiBold) }
                            else T(l, 14.sp, th.fg)
                        }
                    }
                }
            }
        }
        if (c.wide) Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) { Box(Modifier.weight(1f)) { shots() }; Box(Modifier.weight(1f)) { script() } }
        else { shots(); script() }
    }
    val today = java.time.LocalDate.now().toString()
    val days: @Composable (Boolean) -> Unit = { film ->
        val g = all.mapNotNull { x -> (if (film) x.filming else x.publish).takeIf { it.isNotBlank() && it >= today }?.let { it to x } }.groupBy({ it.first }, { it.second }).toSortedMap().entries.take(8)
        Section(if (film) "Filming days" else "Posting days") { Panel {
            if (g.isEmpty()) Muted(if (film) "No filming days set. Add a filming date to batch your shoots." else "Nothing scheduled to post.")
            g.forEach { (d, l) -> Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) { T(fdx(d), 15.sp, th.fg, weight = FontWeight.Medium); T(l.joinToString(", ") { it.title }, 13.sp, th.muted) } }
        } }
    }
    if (c.wide) Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) { Box(Modifier.weight(1f)) { days(true) }; Box(Modifier.weight(1f)) { days(false) } }
    else { days(true); days(false) }
}

// ---------- Calendar ----------
@Composable
private fun CalendarPage(c: PlanCtx) {
    if (Loading(c)) return
    val th = LocalTh.current
    val all = Planner.ideas.orEmpty()
    Section("Calendar") { ChipRow(listOf("month", "board", "list"), { it == Planner.calMode }, c.tc, { mapOf("month" to "Month", "board" to "Board", "list" to "List").getValue(it) }) { Planner.calMode = it } }
    val open = Planner.byId(Planner.calSel)
    WithPanel(c, open, { Planner.calSel = null }) {
        when (Planner.calMode) {
            "board" -> Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IdeasSrc.STAGES.forEach { s ->
                    val items = all.filter { it.stage == s }.sortedBy { it.publish.ifEmpty { "9" } }
                    Column(Modifier.width(230.dp).clip(RoundedCornerShape(18.dp)).background(if (th.glass) Color(0x14FFFFFF) else lerp(th.bg, th.fg, 0.03f)).padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        T("${stageName(s)} · ${items.size}", 12.sp, th.muted, weight = FontWeight.SemiBold)
                        items.forEach { o -> IdeaCard(o, o.id == Planner.calSel, c.tc, onClick = { Planner.calSel = if (Planner.calSel == o.id) null else o.id }) }
                    }
                }
            }
            "list" -> {
                val ev = all.flatMap { o -> listOfNotNull(o.publish.takeIf { it.isNotBlank() }?.let { Triple(it, "Publish", o) }, o.filming.takeIf { it.isNotBlank() }?.let { Triple(it, "Film", o) }) }.sortedBy { it.first }
                val today = java.time.LocalDate.now().toString()
                val row: @Composable (Triple<String, String, Idea>) -> Unit = { (d, k, o) ->
                    Row(Modifier.fillMaxWidth().tickable { Planner.calSel = o.id }.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        T(fdx(d), 13.sp, th.muted, Modifier.width(92.dp)); T(o.title, 14.sp, th.fg, Modifier.weight(1f), weight = FontWeight.Medium, maxLines = 2); T(k, 12.sp, th.muted); Tag(stageName(o.stage), STAGE_COL[o.stage] ?: th.muted)
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Panel { val up = ev.filter { it.first >= today }; if (up.isEmpty()) Muted("Nothing dated ahead."); up.forEach { row(it) } }
                    val past = ev.filter { it.first < today }.reversed().take(10)
                    if (past.isNotEmpty()) { T("Earlier", 13.sp, th.muted, weight = FontWeight.SemiBold); Panel { past.forEach { row(it) } } }
                }
            }
            else -> {
                val m = Planner.calMonth
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        T("‹", 22.sp, th.fg, Modifier.size(40.dp).clip(CircleShape).tickable(onClickLabel = "Previous month") { Planner.calMonth = m.minusMonths(1) }.padding(top = 4.dp), center = true)
                        T(m.format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", java.util.Locale.UK)), 16.sp, th.fg, Modifier.widthIn(min = 150.dp), weight = FontWeight.SemiBold, center = true)
                        T("›", 22.sp, th.fg, Modifier.size(40.dp).clip(CircleShape).tickable(onClickLabel = "Next month") { Planner.calMonth = m.plusMonths(1) }.padding(top = 4.dp), center = true)
                        HqChip("This month", false, c.tc) { Planner.calMonth = java.time.YearMonth.now() }
                    }
                    Row { listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach { T(it, 12.sp, th.muted, Modifier.weight(1f), weight = FontWeight.SemiBold, center = true) } }
                    val first = m.atDay(1); val start = first.minusDays((first.dayOfWeek.value - 1).toLong()); val today = java.time.LocalDate.now()
                    val weeks = ((first.dayOfWeek.value - 1) + m.lengthOfMonth() + 6) / 7
                    repeat(weeks) { w ->
                        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            repeat(7) { dI ->
                                val d = start.plusDays((w * 7 + dI).toLong()); val k = d.toString()
                                val items = all.filter { it.publish == k || it.filming == k }
                                Column(Modifier.weight(1f).fillMaxHeight().heightIn(min = if (c.wide) 88.dp else 60.dp).card(12.dp)
                                    .then(if (d == today) Modifier.border(2.dp, c.tc, RoundedCornerShape(12.dp)) else Modifier).alpha(if (d.month != m.month) 0.45f else 1f).padding(4.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    T("${d.dayOfMonth}", 11.sp, th.muted, weight = FontWeight.SemiBold)
                                    items.forEach { o ->
                                        val col = STAGE_COL[o.stage] ?: th.muted
                                        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(lerp(th.panel, col, 0.2f)).tickable(onClickLabel = "Open ${o.title}") { Planner.calSel = o.id }.padding(horizontal = 4.dp, vertical = 2.dp)) {
                                            T((if (o.filming == k && o.publish != k) "Film: " else "") + o.title, if (c.wide) 11.sp else 9.sp, lerp(col, th.fg, 0.45f), weight = FontWeight.Medium, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------- Posts ----------
private fun engOf(p: JSONObject): Double { val v = p.optDouble("views", 0.0); return if (v > 0) (listOf("likes", "comments", "saves", "shares").sumOf { if (p.isNull(it)) 0.0 else p.optDouble(it, 0.0) }) / v else 0.0 }
private fun netName(n: String) = mapOf("youtube" to "YouTube", "instagram" to "Instagram", "tiktok" to "TikTok")[n.lowercase()] ?: n
internal fun allPosts(feed: JSONObject?): List<JSONObject> {
    val c = feed?.optJSONObject("content_stats") ?: return emptyList()
    val a = c.optJSONArray("all_posts").objsC()
    return (a.ifEmpty { c.optJSONArray("posts").objsC() }).mapIndexed { i, p -> p.put("_i", p.optString("id").ifEmpty { p.optString("url").ifEmpty { "$i" } }) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PostsPage(c: PlanCtx, feed: JSONObject?) {
    val th = LocalTh.current
    val list = allPosts(feed)
    if (list.isEmpty()) { Section("Posts") { Panel { Muted("Your posts arrive with the 06:15 Metricool run.") } }; return }
    val keys = listOf("views", "likes", "comments", "saves")
    val avg = list.groupBy { it.optString("network").lowercase() }.mapValues { (_, ps) ->
        (keys.associateWith { k -> ps.filter { !it.isNull(k) && it.has(k) }.map { it.optDouble(k, 0.0) }.takeIf { it.isNotEmpty() }?.average() }) +
            ("eng" to ps.filter { it.optDouble("views", 0.0) > 0 }.map { engOf(it) }.takeIf { it.isNotEmpty() }?.average())
    }
    val q = Planner.pq.lowercase()
    val f = list.filter { (Planner.pnet.isEmpty() || it.optString("network").lowercase() == Planner.pnet) && (q.isEmpty() || it.optString("title").lowercase().contains(q)) }.let { l ->
        when (Planner.psort) { "views" -> l.sortedByDescending { it.optDouble("views", 0.0) }; "eng" -> l.sortedByDescending { engOf(it) }; else -> l.sortedByDescending { it.optString("date") } }
    }
    Section("Posts") {
        PInput(Planner.pq, "Search posts", Modifier.fillMaxWidth()) { Planner.pq = it }
        ChipRow(listOf("", "instagram", "youtube"), { it == Planner.pnet }, c.tc, { if (it.isEmpty()) "All" else netName(it) }) { Planner.pnet = it }
        ChipRow(listOf("date", "views", "eng"), { it == Planner.psort }, c.tc, { mapOf("date" to "Newest", "views" to "Most views", "eng" to "Best engagement").getValue(it) }) { Planner.psort = it }
        T("${f.size} of ${list.size} posts from the last 90 days. Percentages compare each post with your average on that platform. Tap a post for its audit.", 12.sp, th.muted)
        Panel {
            if (f.isEmpty()) Muted("No posts match.")
            f.forEachIndexed { idx, p ->
                val a = avg[p.optString("network").lowercase()].orEmpty(); val id = p.optString("_i"); val open = Planner.popen == id
                if (idx > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(th.hair))
                Column(Modifier.fillMaxWidth().tickable(onClickLabel = if (open) "Hide audit" else "Show audit") { Planner.popen = if (open) null else id }.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    T(p.optString("title").ifBlank { "Untitled" }, 15.sp, th.fg, weight = FontWeight.Medium, maxLines = 2)
                    T(listOf(netName(p.optString("network")), p.optString("format"), p.optString("date").takeIf { it.isNotBlank() }?.let { fdx(it) } ?: "").filter { it.isNotBlank() }.joinToString(" · "), 12.sp, th.muted)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        keys.forEach { k ->
                            if (p.has(k) && !p.isNull(k)) {
                                val v = p.optDouble(k, 0.0); val r = a[k]?.takeIf { it > 0 }?.let { v / it }
                                val col = when { r == null -> th.fg; r >= 1.15 -> th.ok; r <= 0.85 -> th.warn; else -> th.fg }
                                Box(Modifier.clip(RoundedCornerShape(50)).background(lerp(th.panel, th.fg, 0.06f)).padding(horizontal = 9.dp, vertical = 4.dp)) {
                                    T(k.replaceFirstChar { it.uppercase() } + " " + kShort(v) + (r?.let { " · " + (if (it >= 1) "+" else "") + ((it - 1) * 100).roundToInt() + "%" } ?: ""), 12.sp, col, weight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                    if (open) {
                        val lines = mutableListOf<Pair<Double, String>>()
                        keys.forEach { k -> val av = a[k]; if (p.has(k) && !p.isNull(k) && av != null && av > 0) { val v = p.optDouble(k, 0.0); val r = v / av
                            lines += r to (k.replaceFirstChar { it.uppercase() } + ": " + kShort(v) + " against an average of " + kShort(av) + if (r >= 1) ", " + String.format(java.util.Locale.UK, "%.1f", r) + "x." else ", " + ((1 - r) * 100).roundToInt() + "% below.") } }
                        a["eng"]?.takeIf { it > 0 }?.let { ea -> val er = engOf(p); lines += (er / ea) to "Engagement: ${String.format(java.util.Locale.UK, "%.1f", er * 100)}% of viewers liked, commented, saved or shared, against ${String.format(java.util.Locale.UK, "%.1f", ea * 100)}% on your average ${netName(p.optString("network"))} post." }
                        lines.sortedByDescending { it.first }.forEach { (r, t) -> T(t, 13.sp, if (r >= 1.15) th.ok else if (r <= 0.85) th.warn else th.fg) }
                        p.optString("url").takeIf { it.startsWith("http") }?.let { u -> T("Open the post", 13.sp, c.tc, Modifier.tickable { c.open(u) }.padding(vertical = 4.dp), weight = FontWeight.SemiBold) }
                    }
                }
            }
        }
    }
}

// ---------- Create overview cards ----------
@Composable
internal fun HeadlineCard(feed: JSONObject?, tc: Color) {
    val h = feed?.optJSONObject("content_stats")?.optString("headline")?.takeIf { it.isNotBlank() && it != "null" } ?: return
    val th = LocalTh.current
    Box(Modifier.fillMaxWidth().card(22.dp, tc).padding(18.dp)) { T(h, 18.sp, th.fg, weight = FontWeight.SemiBold) }
}

@Composable
internal fun ChangesCard(feed: JSONObject?) {
    val w = feed?.optJSONArray("week_changes").objsC(); if (w.isEmpty()) return
    val th = LocalTh.current
    // One change for the week ahead, backed by the numbers above (Mondays, from the morning task).
    val next = feed?.optJSONObject("next_change")?.takeIf { it.optString("text").isNotBlank() }
    Section("Biggest changes this week") { Panel {
        if (next != null) Column(Modifier.fillMaxWidth().padding(4.dp).clip(RoundedCornerShape(18.dp)).background(th.fg).padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            T("One change for this week", 12.sp, th.panel.copy(alpha = 0.75f), weight = FontWeight.SemiBold)
            T(next.optString("text"), 16.sp, th.panel, weight = FontWeight.SemiBold)
            next.optString("why").takeIf { it.isNotBlank() }?.let { T(it, 13.sp, th.panel.copy(alpha = 0.8f)) }
        }
        w.take(3).forEach { o -> val d = o.optString("dir")
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                T(if (d == "up") "↑" else if (d == "down") "↓" else "→", 15.sp, if (d == "up") th.ok else if (d == "down") th.warn else th.muted, weight = FontWeight.Bold)
                T(o.optString("text"), 15.sp, th.fg, Modifier.weight(1f), weight = FontWeight.Medium)
            }
        }
    } }
}

@Composable
internal fun WorkingCard(feed: JSONObject?, onPosts: () -> Unit) {
    val c = feed?.optJSONObject("content_stats") ?: return
    val w = c.optJSONArray("working").objsC(); val n = c.optJSONArray("not_working").objsC(); if (w.isEmpty() && n.isEmpty()) return
    val th = LocalTh.current
    val item: @Composable (JSONObject, Boolean) -> Unit = { o, ok ->
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Box(Modifier.width(3.dp).fillMaxHeight().background(if (ok) th.ok else th.warn))
            Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                T(o.optString("title"), 15.sp, th.fg, weight = FontWeight.Medium); o.optString("detail").takeIf { it.isNotBlank() }?.let { T(it, 13.sp, th.muted) }
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Section("What's working", null, onPosts) { Panel { if (w.isEmpty()) Muted("Nothing stands out yet"); w.forEach { item(it, true) } } }
        if (n.isNotEmpty()) Section("What's not") { Panel { n.forEach { item(it, false) } } }
    }
}

@Composable
internal fun ViewsCard(feed: JSONObject?, tc: Color) {
    val d = feed?.optJSONObject("content_stats")?.optJSONArray("daily").objsC(); if (d.size < 2) return
    val th = LocalTh.current
    val nets = listOf("youtube" to "YouTube", "instagram" to "Instagram").filter { (k, _) -> d.any { it.has(k) && !it.isNull(k) } }; if (nets.isEmpty()) return
    val max = maxOf(1.0, d.maxOf { r -> nets.maxOf { (k, _) -> r.optDouble(k, 0.0).takeIf { !it.isNaN() } ?: 0.0 } })
    val ig = lerp(tc, th.panel, 0.5f)
    Section("Views by day") {
        Column(Modifier.fillMaxWidth().card(18.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            T(kShort(max), 11.sp, th.muted)
            Canvas(Modifier.fillMaxWidth().height(110.dp).semantics { contentDescription = "Views per day, last 30 days" }) {
                drawLine(th.hair, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
                nets.forEach { (k, _) ->
                    val p = androidx.compose.ui.graphics.Path(); var started = false
                    d.forEachIndexed { i, r -> if (r.has(k) && !r.isNull(k)) {
                        val x = i * size.width / (d.size - 1); val y = size.height - (r.optDouble(k, 0.0) / max).toFloat() * (size.height - 4.dp.toPx())
                        if (!started) { p.moveTo(x, y); started = true } else p.lineTo(x, y) } }
                    drawPath(p, if (k == "youtube") tc else ig, style = Stroke(2.dp.toPx(), pathEffect = if (k == "instagram") PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())) else null))
                }
            }
            Row { T(fdx(d.first().optString("d")), 11.sp, th.muted, Modifier.weight(1f)); T(fdx(d.last().optString("d")), 11.sp, th.muted) }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                nets.forEach { (k, n) -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(if (k == "youtube") tc else ig)); T("$n " + kShort(d.sumOf { it.optDouble(k, 0.0).takeIf { v -> !v.isNaN() } ?: 0.0 }), 12.sp, th.fg, weight = FontWeight.SemiBold) } }
            }
        }
    }
}

@Composable
internal fun BestDayCard(feed: JSONObject?, tc: Color) {
    val b = feed?.optJSONObject("content_stats")?.optJSONObject("by_weekday") ?: return
    val th = LocalTh.current
    val days = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    val rows = listOf("youtube" to "YouTube", "instagram" to "Instagram").mapNotNull { (k, n) -> b.optJSONArray(k)?.let { a -> n to (0 until 7).map { i -> if (a.isNull(i)) null else a.optDouble(i) } }?.takeIf { r -> r.second.any { it != null } } }
    if (rows.isEmpty()) return
    Section("Best day to post") {
        Column(Modifier.fillMaxWidth().card(18.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rows.forEach { (n, vals) ->
                T(n, 12.sp, th.muted, weight = FontWeight.SemiBold)
                val mx = vals.maxOf { it ?: 0.0 }.coerceAtLeast(1.0); val top = vals.indexOf(vals.maxByOrNull { it ?: -1.0 })
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
                    vals.forEachIndexed { i, v ->
                        Column(Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = "${days[i]}: " + (v?.let { kShort(it) + " median views" } ?: "no posts") }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            T(v?.let { kShort(it) } ?: "", 10.sp, if (i == top) th.fg else th.muted)
                            Box(Modifier.widthIn(max = 28.dp).fillMaxWidth().height(if (v == null) 2.dp else (4 + (v / mx * 60)).dp).clip(RoundedCornerShape(6.dp)).background(if (i == top) tc else lerp(th.panel, tc, 0.35f)))
                            T(days[i], 11.sp, if (i == top) th.fg else th.muted, weight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            T("Median views of posts published on each day, last 90 days.", 12.sp, th.muted)
        }
    }
}
