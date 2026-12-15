package uk.woozy.hq

import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * A Notion page as a tree, for pages that are more than a list of lines: toggles, columns, to-dos and the pages
 * inside it. Life > Archive (DEEP STORAGE) is built from it.
 */
object TreeSrc {
    data class Node(val id: String, val kind: String, val text: String, val color: String, val checked: Boolean, val children: List<Node>)

    private val TEXT = setOf("paragraph", "bulleted_list_item", "numbered_list_item", "to_do", "toggle", "callout", "quote", "heading_1", "heading_2", "heading_3")

    fun load(token: String, id: String, depth: Int = 0): List<Node> {
        val out = mutableListOf<Node>()
        var cursor: String? = null
        do {
            val r = NotionSrc.call(token, "GET", "blocks/${id.replace("-", "")}/children?page_size=100" + (cursor?.let { "&start_cursor=$it" } ?: ""))
            val res = r.optJSONArray("results") ?: org.json.JSONArray()
            for (i in 0 until res.length()) {
                val b = res.getJSONObject(i)
                val t = b.optString("type"); val o = b.optJSONObject(t)
                val bid = b.optString("id")
                val kids = if (b.optBoolean("has_children") && t != "child_page" && t != "child_database" && depth < 4) load(token, bid, depth + 1) else emptyList()
                when (t) {
                    // Columns are only layout in Notion: on a phone their contents follow one another.
                    "column_list", "column" -> out += kids
                    "child_page", "child_database" -> out += Node(bid, "page", o?.optString("title").orEmpty(), "", false, emptyList())
                    "link_to_page" -> o?.optString("page_id")?.takeIf { it.isNotEmpty() }?.let { out += Node(it, "page", "Linked page", "", false, emptyList()) }
                    "divider" -> Unit
                    in TEXT -> {
                        val txt = NotionSrc.joinText(o?.optJSONArray("rich_text"))
                        if (txt.isNotBlank() || kids.isNotEmpty())
                            out += Node(bid, if (t.startsWith("heading") && o?.optBoolean("is_toggleable") == true) "toggle" else t, txt, o?.optString("color").orEmpty(), o?.optBoolean("checked") == true, kids)
                    }
                }
            }
            cursor = if (r.optBoolean("has_more")) r.optString("next_cursor") else null
        } while (cursor != null)
        return out
    }

    /** A whole page or database: blocks for a page; for a database, one row per entry (each opens as a page). */
    fun loadAny(token: String, id: String): List<Node> = try { load(token, id) } catch (e: Exception) {
        val db = runCatching { NotionSrc.call(token, "GET", "databases/${id.replace("-", "")}") }.getOrNull() ?: throw e
        val ds = db.optJSONArray("data_sources")?.optJSONObject(0)?.optString("id") ?: throw e
        val r = NotionSrc.call(token, "POST", "data_sources/$ds/query", org.json.JSONObject().put("page_size", 100))
        val res = r.optJSONArray("results") ?: org.json.JSONArray()
        (0 until res.length()).map { res.getJSONObject(it) }.mapNotNull { pg ->
            val props = pg.optJSONObject("properties") ?: return@mapNotNull null
            val title = props.keys().asSequence().map { props.getJSONObject(it) }.firstOrNull { it.optString("type") == "title" }
                ?.let { joinText(it.optJSONArray("title")) }.orEmpty()
            Node(pg.optString("id"), "page", title.ifBlank { "Untitled" }, "", false, emptyList())
        }
    }

    private fun rich(text: String) = org.json.JSONObject().put("rich_text", org.json.JSONArray().put(org.json.JSONObject().put("type", "text").put("text", org.json.JSONObject().put("content", text))))
    private fun joinText(a: org.json.JSONArray?) = NotionSrc.joinText(a)

    /** Adds a line (a note or a to-do) to the end of a page or inside a toggle. */
    fun append(token: String, parent: String, text: String, todo: Boolean) {
        val type = if (todo) "to_do" else "paragraph"
        val block = org.json.JSONObject().put("object", "block").put("type", type).put(type, rich(text).apply { if (todo) put("checked", false) })
        NotionSrc.call(token, "PATCH", "blocks/${parent.replace("-", "")}/children", org.json.JSONObject().put("children", org.json.JSONArray().put(block)))
    }

    /** Rewrites one line's text, keeping its kind. */
    fun update(token: String, n: Node, text: String) {
        NotionSrc.call(token, "PATCH", "blocks/${n.id.replace("-", "")}", org.json.JSONObject().put(n.kind, rich(text)))
    }

    /** Moves the line to Notion's trash (it can be restored there for 30 days). */
    fun delete(token: String, id: String) { NotionSrc.call(token, "DELETE", "blocks/${id.replace("-", "")}") }

    fun setChecked(token: String, blockId: String, on: Boolean) {
        NotionSrc.call(token, "PATCH", "blocks/${blockId.replace("-", "")}", org.json.JSONObject().put("to_do", org.json.JSONObject().put("checked", on)))
    }

    /** Kept for the session, so going back and forth does not reload. */
    val cache = HashMap<String, List<Node>>()
}

/** Toggles named like these hold logins or codes: their contents stay hidden until you tap Show. */
private val SECRET = Regex("(?i)login|password|passcode|backup code|\\bcodes?\\b|pin\\b")

private fun Node.flat(): String = text + " " + children.joinToString(" ") { it.flat() }
private typealias Node = TreeSrc.Node

/** What a page can do to its Notion lines. HQ edits Notion in the background; nothing opens Notion. */
internal class TreeEdit(val tick: (Node, Boolean) -> Unit, val edit: (Node) -> Unit, val add: (String) -> Unit)

/**
 * A Notion page drawn in HQ, as it is laid out in Notion: its pages first, then toggles as cards in their Notion
 * colour (closed until tapped), then notes, lists and to-dos. Search looks inside. Tap a to-do to tick it, hold any
 * line to change or delete it, and Add puts a new note or to-do on the page or inside a toggle. Pages and database
 * entries open here, with Back.
 */
@Composable
internal fun TreePage(rootId: String, tc: Color, search: Boolean = true) {
    val th = LocalTh.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var stack by remember(rootId) { mutableStateOf(listOf(rootId to "")) }
    val (id, title) = stack.last()
    var nodes by remember(id) { mutableStateOf(TreeSrc.cache[id]) }
    var err by remember(id) { mutableStateOf<String?>(null) }
    var q by remember(id) { mutableStateOf("") }
    var reload by remember { mutableStateOf(0) }
    var editing by remember { mutableStateOf<Node?>(null) }
    var adding by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(id, reload) {
        val t = Store.token(ctx)
        if (t.isEmpty()) { err = "Add your Notion token in Settings > Data and connections"; return@LaunchedEffect }
        runCatching { withContext(Dispatchers.IO) { TreeSrc.loadAny(t, id) } }
            .onSuccess { nodes = it; TreeSrc.cache[id] = it; err = null }
            .onFailure { if (nodes == null) err = friendly(it.message ?: "Couldn't load the page") }
    }
    fun bg(block: suspend (String) -> Unit) = scope.launch {
        runCatching { withContext(Dispatchers.IO) { block(Store.token(ctx)) } }
            .onFailure { err = "Couldn't save to Notion: " + friendly(it.message ?: "") }
        reload++
    }
    val ed = TreeEdit(
        tick = { n, on -> bg { t -> TreeSrc.setChecked(t, n.id, on) } },
        edit = { n -> editing = n },
        add = { parent -> adding = parent },
    )
    androidx.activity.compose.BackHandler(stack.size > 1) { stack = stack.dropLast(1) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (stack.size > 1) Row(
            Modifier.clip(RoundedCornerShape(50)).tickable(onClickLabel = "Back") { stack = stack.dropLast(1) }.padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) { T("< " + unspace(title).ifBlank { "Back" }, 15.sp, th.fg, weight = FontWeight.SemiBold) }
        err?.let { Panel { Muted(it) } }
        val n = nodes
        if (n == null && err == null) Panel { SkeletonBlock(th.fg.copy(alpha = 0.10f), lines = 4) }
        if (n == null) return@Column
        if (search && n.size > 4) {
            BasicTextField(
                value = q, onValueChange = { q = it }, singleLine = true,
                textStyle = TextStyle(fontFamily = GSans, fontSize = 15.sp, color = th.fg), cursorBrush = SolidColor(th.fg),
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(lerp(th.panel, th.fg, 0.06f)).padding(horizontal = 18.dp, vertical = 12.dp),
                decorationBox = { inner -> Box { if (q.isEmpty()) T("Search this page", 15.sp, th.muted); inner() } },
            )
        }
        val pages = n.filter { it.kind == "page" }.filter { q.isBlank() || it.text.contains(q.trim(), ignoreCase = true) }
        val rest = n.filter { it.kind != "page" }.filter { q.isBlank() || it.flat().contains(q.trim(), ignoreCase = true) }
        if (pages.isNotEmpty()) {
            // A few pages sit side by side (as at the top of DEEP STORAGE); a long list (a database) is a column.
            if (pages.size <= 3) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pages.forEach { p -> PageTile(p, tc, Modifier.weight(1f)) { stack = stack + (p.id to p.text) } }
            } else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                pages.forEach { p -> PageTile(p, tc, Modifier.fillMaxWidth()) { stack = stack + (p.id to p.text) } }
            }
        }
        // Toggles are cards; the loose lines between them are grouped into one panel each.
        var loose = mutableListOf<Node>()
        val groups = mutableListOf<List<Node>>()
        rest.forEach { b -> if (b.kind == "toggle") { if (loose.isNotEmpty()) { groups += loose; loose = mutableListOf() }; groups += listOf(b) } else loose += b }
        if (loose.isNotEmpty()) groups += loose
        groups.forEach { g ->
            if (g.size == 1 && g[0].kind == "toggle") NodeCard(g[0], tc, q, ed)
            else Column(Modifier.fillMaxWidth().card(18.dp, tc).padding(horizontal = 16.dp, vertical = 12.dp)) { NodeLines(g, ed) }
        }
        if (rest.isEmpty() && pages.isEmpty()) Panel { Muted(if (q.isBlank()) "Nothing on this page yet" else "Nothing matches \"$q\"") }
        // A database (all entries) gets no Add: new entries belong in the app that owns them.
        val isDb = n.size > 3 && n.all { it.kind == "page" }
        if (q.isBlank() && !isDb) AddRow(tc) { adding = id }
    }
    editing?.let { e ->
        LineSheet(e.text, if (e.kind == "to_do") "To-do" else "Line", onDismiss = { editing = null },
            onDelete = { editing = null; bg { t -> TreeSrc.delete(t, e.id) } }) { txt -> editing = null; if (txt != e.text) bg { t -> TreeSrc.update(t, e, txt) } }
    }
    adding?.let { parent ->
        AddSheet(onDismiss = { adding = null }) { txt, todo -> adding = null; bg { t -> TreeSrc.append(t, parent, txt, todo) } }
    }
}

@Composable
private fun PageTile(p: Node, tc: Color, modifier: Modifier, onOpen: () -> Unit) {
    val th = LocalTh.current
    Row(modifier.card(18.dp, tc).pressable(onClick = onOpen).padding(horizontal = 16.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
        T(unspace(p.text).ifBlank { "Untitled" }, 14.sp, th.fg, Modifier.weight(1f), weight = FontWeight.SemiBold, maxLines = 2)
        T(">", 14.sp, th.muted)
    }
}

@Composable
private fun AddRow(tc: Color, onAdd: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(50)).background(tc.copy(alpha = 0.14f)).tickable(onClickLabel = "Add a line") { onAdd() }.padding(horizontal = 16.dp, vertical = 9.dp)) {
        T("+ Add", 14.sp, tc, weight = FontWeight.SemiBold)
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun LineSheet(text: String, label: String, onDismiss: () -> Unit, onDelete: () -> Unit, onSave: (String) -> Unit) {
    val th = LocalTh.current
    var t by remember { mutableStateOf(text) }
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss, containerColor = th.panel) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            T(label, 19.sp, th.fg, weight = FontWeight.SemiBold)
            SheetField(t) { t = it }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SheetBtn("Delete", th.warn.copy(alpha = 0.16f), th.warn, Modifier.weight(1f), onDelete)
                SheetBtn("Save", th.tab[1], th.onTab, Modifier.weight(1f)) { if (t.isNotBlank()) onSave(t.trim()) }
            }
            T("Changes save to Notion. A deleted line can be restored from Notion's trash for 30 days.", 12.sp, th.muted)
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun AddSheet(onDismiss: () -> Unit, onSave: (String, Boolean) -> Unit) {
    val th = LocalTh.current
    var t by remember { mutableStateOf("") }
    var todo by remember { mutableStateOf(false) }
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss, containerColor = th.panel) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            T("Add", 19.sp, th.fg, weight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(false to "Note", true to "To-do").forEach { (v, l) ->
                    val on = todo == v
                    Box(Modifier.clip(RoundedCornerShape(50)).background(if (on) th.tab[1] else lerp(th.panel, th.fg, 0.08f)).tickable { todo = v }.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        T(l, 14.sp, if (on) th.onTab else th.fg, weight = FontWeight.Medium)
                    }
                }
            }
            SheetField(t) { t = it }
            SheetBtn("Add", th.tab[1], th.onTab, Modifier.fillMaxWidth()) { if (t.isNotBlank()) onSave(t.trim(), todo) }
        }
    }
}

@Composable
private fun SheetField(v: String, onChange: (String) -> Unit) {
    val th = LocalTh.current
    BasicTextField(
        value = v, onValueChange = onChange,
        textStyle = TextStyle(fontFamily = GSans, fontSize = 16.sp, color = th.fg), cursorBrush = SolidColor(th.fg),
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(16.dp)).background(lerp(th.panel, th.fg, 0.06f)).padding(14.dp),
    )
}

@Composable
private fun SheetBtn(label: String, bg: Color, fg: Color, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.clip(RoundedCornerShape(50)).background(bg).tickable(onClick = onClick).padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
        T(label, 15.sp, fg, weight = FontWeight.SemiBold)
    }
}

/** "D E E P   S T O R A G E" reads as "Deep Storage"; ordinary titles are left alone. */
internal fun unspace(s: String): String {
    val t = s.trim()
    val words = t.split(Regex(" {2,}"))
    val spaced = t.length > 3 && t.contains(' ') && words.all { w -> w.split(' ').all { it.length == 1 } }
    return if (!spaced) t else words.joinToString(" ") { w -> w.replace(" ", "").lowercase().replaceFirstChar { it.uppercase() } }
}

private fun notionColour(c: String, th: Th): Color = when (c.removeSuffix("_background")) {
    "green" -> Color(0xFF4F9A6A); "yellow" -> Color(0xFFD4A72C); "red" -> Color(0xFFD0574E); "blue" -> Color(0xFF4A86C8)
    "purple" -> Color(0xFF8E6BC4); "pink" -> Color(0xFFC9608F); "orange" -> Color(0xFFD9822B); "brown" -> Color(0xFF9A6B4F)
    else -> th.muted
}

@Composable
private fun NodeCard(n: Node, tc: Color, q: String, ed: TreeEdit) {
    val th = LocalTh.current
    val secret = SECRET.containsMatchIn(n.text)
    var open by remember(n.id) { mutableStateOf(false) }
    var shown by remember(n.id) { mutableStateOf(false) }
    val expanded = open || (q.isNotBlank() && !secret)
    Column(Modifier.fillMaxWidth().card(18.dp, tc).animateContentSize()) {
        Row(
            Modifier.fillMaxWidth().holdable(onHold = { ed.edit(n) }) { open = !open }.padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(notionColour(n.color, th)))
            T(unspace(n.text), 15.sp, th.fg, Modifier.weight(1f), weight = FontWeight.SemiBold, maxLines = 2)
            T(if (expanded) "-" else "+", 18.sp, th.muted, weight = FontWeight.Medium)
        }
        if (expanded) Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (secret && !shown) Row(verticalAlignment = Alignment.CenterVertically) {
                Muted("Hidden: logins and codes")
                Box(Modifier.padding(start = 10.dp).clip(RoundedCornerShape(50)).background(tc.copy(alpha = 0.16f)).tickable { shown = true }.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    T("Show", 13.sp, tc, weight = FontWeight.SemiBold)
                }
            } else {
                NodeLines(n.children, ed)
                AddRow(tc) { ed.add(n.id) }
            }
        }
    }
}

/** Tap does [onTap]; a long press does [onHold] (with a tick). */
private fun Modifier.holdable(onHold: () -> Unit, onTap: () -> Unit): Modifier = composed {
    val view = androidx.compose.ui.platform.LocalView.current
    this.pointerInput(onHold, onTap) {
        detectTapGestures(
            onTap = { crispTick(view); onTap() },
            onLongPress = { view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); onHold() },
        )
    }
}

@Composable
private fun NodeLines(list: List<Node>, ed: TreeEdit, indent: Int = 0) {
    val th = LocalTh.current
    var num = 0
    list.forEach { b -> androidx.compose.runtime.key(b.id) {
        num = if (b.kind == "numbered_list_item") num + 1 else 0
        val pad = Modifier.fillMaxWidth().padding(start = (indent * 14).dp).clip(RoundedCornerShape(8.dp))
        when (b.kind) {
            "to_do" -> {
                var on by remember(b.id, b.checked) { mutableStateOf(b.checked) }
                Row(pad.holdable(onHold = { ed.edit(b) }) { on = !on; ed.tick(b, on) }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(18.dp).clip(RoundedCornerShape(5.dp)).background(if (on) th.ok else th.fg.copy(alpha = 0.10f)), contentAlignment = Alignment.Center) { if (on) T("\u2713", 12.sp, Color.White) }
                    T(b.text.ifBlank { " " }, 14.sp, if (on) th.muted else th.fg, Modifier.padding(start = 10.dp))
                }
            }
            "page" -> T(unspace(b.text) + "  >", 14.sp, th.fg, pad.padding(vertical = 4.dp), weight = FontWeight.SemiBold)
            else -> {
                // "------ Personal ------" style dividers in a list read as a small heading.
                val hd = Regex("^-?\\s*-{3,}\\s*(.*?)\\s*-{3,}$").find(b.text)?.groupValues?.get(1)
                val line = when {
                    hd != null -> hd
                    b.kind == "bulleted_list_item" -> "\u2022  " + b.text
                    b.kind == "numbered_list_item" -> "$num.  " + b.text
                    b.kind == "quote" || b.kind == "callout" -> "\u201C" + b.text + "\u201D"
                    else -> b.text
                }
                val bold = hd != null || b.kind.startsWith("heading") || b.kind == "toggle"
                if (line.isNotBlank()) T(line, if (b.kind.startsWith("heading")) 15.sp else 14.sp, th.fg, pad.holdable(onHold = { ed.edit(b) }) {}.padding(vertical = 4.dp),
                    weight = if (bold) FontWeight.Bold else FontWeight.Normal, italic = b.kind == "quote" || b.kind == "callout")
            }
        }
        if (b.children.isNotEmpty()) NodeLines(b.children, ed, indent + 1)
    } }
}
