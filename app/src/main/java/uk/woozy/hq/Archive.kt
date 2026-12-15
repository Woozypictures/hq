package uk.woozy.hq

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

/**
 * Life > Archive, as DEEP STORAGE is laid out in Notion: its pages first, then every toggle as a card in its
 * Notion colour, closed until tapped. Search looks inside them. Ticks save to Notion; pages open here, not in Notion.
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
    LaunchedEffect(id) {
        val t = Store.token(ctx)
        if (t.isEmpty()) { err = "Add your Notion token in Settings > Data and connections"; return@LaunchedEffect }
        runCatching { withContext(Dispatchers.IO) { TreeSrc.load(t, id) } }
            .onSuccess { nodes = it; TreeSrc.cache[id] = it; err = null }
            .onFailure { if (nodes == null) err = friendly(it.message ?: "Couldn't load the page") }
    }
    androidx.activity.compose.BackHandler(stack.size > 1) { stack = stack.dropLast(1) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (stack.size > 1) Row(
            Modifier.clip(RoundedCornerShape(50)).tickable(onClickLabel = "Back") { stack = stack.dropLast(1) }.padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) { T("< " + title.ifBlank { "Back" }, 15.sp, th.fg, weight = FontWeight.SemiBold) }
        err?.let { Panel { Muted(it) } }
        val n = nodes
        if (n == null && err == null) Panel { SkeletonBlock(th.fg.copy(alpha = 0.10f), lines = 4) }
        if (n == null) return@Column
        if (search && n.size > 4) {
            BasicTextField(
                value = q, onValueChange = { q = it }, singleLine = true,
                textStyle = TextStyle(fontFamily = GSans, fontSize = 15.sp, color = th.fg), cursorBrush = SolidColor(th.fg),
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(lerp(th.panel, th.fg, 0.06f)).padding(horizontal = 18.dp, vertical = 12.dp),
                decorationBox = { inner -> if (q.isEmpty()) T("Search this page", 15.sp, th.muted); inner() },
            )
        }
        val pages = n.filter { it.kind == "page" }
        val rest = n.filter { it.kind != "page" }.filter { q.isBlank() || it.flat().contains(q.trim(), ignoreCase = true) }
        if (pages.isNotEmpty() && q.isBlank()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            pages.forEach { p ->
                Box(
                    Modifier.weight(1f).card(18.dp, tc).pressable { stack = stack + (p.id to p.text) }.padding(horizontal = 14.dp, vertical = 16.dp),
                ) { T(p.text.ifBlank { "Untitled" }.let(::unspace), 14.sp, th.fg, weight = FontWeight.SemiBold, maxLines = 2) }
            }
        }
        rest.forEach { node -> NodeCard(node, tc, q) { b, on -> scope.launch { runCatching { withContext(Dispatchers.IO) { TreeSrc.setChecked(Store.token(ctx), b, on) } } } } }
        if (rest.isEmpty() && pages.isEmpty()) Panel { Muted(if (q.isBlank()) "Nothing on this page yet" else "Nothing matches \"$q\"") }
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
private fun NodeCard(n: Node, tc: Color, q: String, onTick: (String, Boolean) -> Unit) {
    val th = LocalTh.current
    if (n.kind != "toggle") { Panel { NodeLines(listOf(n), onTick) }; return }
    val secret = SECRET.containsMatchIn(n.text)
    var open by remember(n.id) { mutableStateOf(false) }
    var shown by remember(n.id) { mutableStateOf(false) }
    val expanded = open || (q.isNotBlank() && !secret)
    Column(Modifier.fillMaxWidth().card(18.dp, tc).animateContentSize()) {
        Row(
            Modifier.fillMaxWidth().tickable(onClickLabel = if (expanded) "Close" else "Open") { open = !open }.padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(notionColour(n.color, th)))
            T(unspace(n.text), 15.sp, th.fg, Modifier.weight(1f), weight = FontWeight.SemiBold, maxLines = 2)
            T(if (expanded) "-" else "+", 18.sp, th.muted, weight = FontWeight.Medium)
        }
        if (expanded) Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) {
            if (secret && !shown) Row(verticalAlignment = Alignment.CenterVertically) {
                Muted("Hidden: logins and codes")
                Box(Modifier.padding(start = 10.dp).clip(RoundedCornerShape(50)).background(tc.copy(alpha = 0.16f)).tickable { shown = true }.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    T("Show", 13.sp, tc, weight = FontWeight.SemiBold)
                }
            } else NodeLines(n.children, onTick)
        }
    }
}

@Composable
private fun NodeLines(list: List<Node>, onTick: (String, Boolean) -> Unit, indent: Int = 0) {
    val th = LocalTh.current
    var num = 0
    list.forEach { b -> androidx.compose.runtime.key(b.id) {
        num = if (b.kind == "numbered_list_item") num + 1 else 0
        val pad = Modifier.padding(start = (indent * 14).dp, top = 3.dp, bottom = 3.dp)
        when (b.kind) {
            "to_do" -> {
                var on by remember(b.id) { mutableStateOf(b.checked) }
                Row(pad.fillMaxWidth().clip(RoundedCornerShape(8.dp)).tickable(role = androidx.compose.ui.semantics.Role.Checkbox) { on = !on; onTick(b.id, on) }, verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(18.dp).clip(RoundedCornerShape(5.dp)).background(if (on) th.ok else th.fg.copy(alpha = 0.10f)), contentAlignment = Alignment.Center) { if (on) T("✓", 12.sp, Color.White) }
                    T(b.text.ifBlank { " " }, 14.sp, if (on) th.muted else th.fg, Modifier.padding(start = 10.dp))
                }
            }
            "heading_1", "heading_2", "heading_3" -> T(b.text, 15.sp, th.fg, pad, weight = FontWeight.Bold)
            "quote", "callout" -> T("“" + b.text + "”", 14.sp, th.fg, pad, italic = true)
            "toggle" -> {
                T(b.text, 14.sp, th.fg, pad, weight = FontWeight.SemiBold)
            }
            // "------ Personal ------" style dividers in a list read as a small heading.
            "bulleted_list_item", "paragraph" -> {
                val hd = Regex("^-?\\s*-{3,}\\s*(.*?)\\s*-{3,}$").find(b.text)?.groupValues?.get(1)
                if (hd != null) { if (hd.isNotBlank()) T(hd, 14.sp, th.fg, pad, weight = FontWeight.Bold) }
                else T((if (b.kind == "bulleted_list_item") "\u2022  " else "") + b.text, 14.sp, th.fg, pad)
            }
            else -> T((if (b.kind == "bulleted_list_item") "•  " else if (b.kind == "numbered_list_item") "$num.  " else "") + b.text, 14.sp, th.fg, pad)
        }
        if (b.children.isNotEmpty()) NodeLines(b.children, onTick, indent + 1)
    } }
}
