package uk.woozy.hq

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.format.DateTimeFormatter

/**
 * One note. Title and body each carry the time they were last changed, so an edit to one never wipes out an edit to
 * the other on another device. [older] keeps up to five earlier versions of the body when two devices changed it at
 * the same time, so nothing written is lost.
 */
data class Note(
    val id: String, val title: String = "", val body: String = "", val tt: Long = 0, val tb: Long = 0,
    val deleted: Boolean = false, val td: Long = 0, val older: List<String> = emptyList(),
)

/** Merging two copies of the notes: the newest change wins, field by field. Same input on either side gives the same result. */
object NotesMerge {
    fun merge(a: List<Note>, b: List<Note>, since: Long): List<Note> {
        val am = a.associateBy { it.id }
        val bm = b.associateBy { it.id }
        return (am.keys + bm.keys).map { id ->
            val x = am[id]; val y = bm[id]
            when { x == null -> y!!; y == null -> x; else -> one(x, y, since) }
        }
    }

    private fun one(x: Note, y: Note, since: Long): Note {
        val title = if (y.tt > x.tt) y else x
        val body = if (y.tb > x.tb) y else x
        val loser = if (body === y) x else y
        var older = (x.older + y.older).distinct()
        // Both devices changed the body since they last met: keep the other version as an older copy.
        if (x.body != y.body && x.tb > since && y.tb > since && loser.body.isNotBlank()) older = (listOf(loser.body) + older).distinct()
        older = older.take(5)
        val td = maxOf(x.td, y.td)
        val flag = if (y.td > x.td) y.deleted else x.deleted
        // An edit made after the delete brings the note back.
        val edited = maxOf(title.tt, body.tb)
        return Note(x.id, title.title, body.body, title.tt, body.tb, flag && edited <= td, td, older)
    }
}

object NotesCodec {
    fun encode(notes: List<Note>, device: String): String {
        val a = JSONArray()
        notes.forEach { n ->
            a.put(JSONObject().put("id", n.id).put("t", n.title).put("b", n.body).put("tt", n.tt).put("tb", n.tb)
                .put("d", n.deleted).put("td", n.td).put("o", JSONArray(n.older)))
        }
        return JSONObject().put("v", 1).put("device", device).put("updated", System.currentTimeMillis()).put("notes", a).toString()
    }

    fun decode(json: String): List<Note> {
        val a = JSONObject(json).optJSONArray("notes") ?: return emptyList()
        return (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            val old = o.optJSONArray("o")
            Note(o.getString("id"), o.optString("t"), o.optString("b"), o.optLong("tt"), o.optLong("tb"), o.optBoolean("d"), o.optLong("td"),
                if (old == null) emptyList() else (0 until old.length()).map { old.getString(it) })
        }
    }
}

/** The notes on this phone: one private file, written whole. */
object NotesStore {
    private val lock = Any()
    private fun file(c: Context) = File(c.filesDir, "notes.json")
    private fun prefs(c: Context) = c.getSharedPreferences("hq", Context.MODE_PRIVATE)

    fun load(c: Context): List<Note> = synchronized(lock) { runCatching { NotesCodec.decode(file(c).readText()) }.getOrDefault(emptyList()) }
    fun save(c: Context, notes: List<Note>) = synchronized(lock) {
        val tmp = File(c.filesDir, "notes.json.tmp")
        tmp.writeText(NotesCodec.encode(notes, "phone"))
        tmp.renameTo(file(c))
        Unit
    }
    /** Edit one note and save at once. */
    fun edit(c: Context, id: String, f: (Note) -> Note): List<Note> = synchronized(lock) {
        val all = load(c).map { if (it.id == id) f(it) else it }
        save(c, all); all
    }
    fun add(c: Context, n: Note): List<Note> = synchronized(lock) { val all = load(c) + n; save(c, all); all }

    fun lastSync(c: Context): Long = prefs(c).getLong("notes_sync_at", 0L)
    fun setLastSync(c: Context, t: Long) = prefs(c).edit().putLong("notes_sync_at", t).apply()
    fun sentHash(c: Context): Int = prefs(c).getInt("notes_sent", 0)
    fun setSentHash(c: Context, h: Int) = prefs(c).edit().putInt("notes_sent", h).apply()
}

/** Phone side of the sync: read the desktop's file, merge, save, then write the phone's own file. */
object NotesSync {
    private val gate = Any()
    private const val PHONE = "phone-notes.json"
    private const val DESK = "desk-notes"

    /** Returns a short status ("Synced", "Sign in to Drive" and so on). Blocks, so call it off the main thread. */
    fun run(c: Context): String = synchronized(gate) {
        if (!DriveAuth.enabled(c)) return "Not signed in to Drive"
        val tok = DriveAuth.token(c) ?: return "Sign in to Drive again"
        val folder = DriveApi.folder(tok)
        val deskId = DriveApi.findLatest(tok, DESK, folder)
        val remote = deskId?.let { runCatching { NotesCodec.decode(DriveApi.read(tok, it)) }.getOrNull() } ?: emptyList()
        val merged = NotesMerge.merge(NotesStore.load(c), remote, NotesStore.lastSync(c))
        NotesStore.save(c, merged)
        val body = NotesCodec.encode(merged, "phone")
        val h = merged.hashCode()
        val phoneId = DriveApi.find(tok, PHONE, folder)
        if (phoneId == null || h != NotesStore.sentHash(c)) { DriveApi.upsert(tok, folder, PHONE, body, phoneId); NotesStore.setSentHash(c, h) }
        NotesStore.setLastSync(c, System.currentTimeMillis())
        "Synced"
    }
}

private val shortTime = DateTimeFormatter.ofPattern("d MMM, HH:mm")

/** Create > Notes. Written here, saved on the phone at once, and kept in step with the desktop through Drive. */
@Composable
internal fun NotesPage(tc: Color) {
    val th = LocalTh.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var notes by remember { mutableStateOf(NotesStore.load(ctx).filter { !it.deleted }.sortedByDescending { maxOf(it.tt, it.tb) }) }
    var openId by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf(if (DriveAuth.enabled(ctx)) "Syncing" else "Not signed in to Drive") }
    var signed by remember { mutableStateOf(DriveAuth.enabled(ctx)) }
    var tick by remember { mutableStateOf(0) }

    fun reload() { notes = NotesStore.load(ctx).filter { !it.deleted }.sortedByDescending { maxOf(it.tt, it.tb) } }
    // Sync on opening the page, and shortly after each edit (a pause of two seconds, so typing is not interrupted).
    LaunchedEffect(tick, signed) {
        if (!signed) return@LaunchedEffect
        delay(if (tick == 0) 0 else 2000)
        status = "Syncing"
        status = runCatching { withContext(Dispatchers.IO) { NotesSync.run(ctx) } }.getOrElse { friendlyDrive(it.message) }
        reload()
    }

    if (!signed) Panel {
        EmptyNote("Notes sync through Google Drive", "Notes work here already. Sign in to Drive once to keep them in step with the desktop and backed up.", "Sign in to Drive") {
            DriveAuth.signIn(ctx) { ok, msg -> if (ok) { signed = true; status = "Syncing" } else status = msg }
        }
    }

    val cur = openId?.let { id -> notes.firstOrNull { it.id == id } }
    if (cur == null) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Pill("New note") {
                val now = System.currentTimeMillis()
                val n = Note(java.util.UUID.randomUUID().toString(), "", "", now, now)
                NotesStore.add(ctx, n); reload(); openId = n.id; tick++
            }
        }
        if (status != "Synced" && status != "Syncing") T(status, 12.sp, th.muted)
        if (notes.isEmpty()) Panel { EmptyNote("No notes yet", "Tap New note to write one.") }
        notes.forEach { n ->
            Column(Modifier.fillMaxWidth().card(20.dp, tc).pressable { openId = n.id }.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                T(n.title.ifBlank { "Untitled" }, 16.sp, th.fg, weight = FontWeight.SemiBold, maxLines = 1)
                if (n.body.isNotBlank()) T(n.body.trim(), 14.sp, th.muted, maxLines = 2)
                T(shortTime.format(Instant.ofEpochMilli(maxOf(n.tt, n.tb)).atZone(Cfg.zone)), 12.sp, th.muted)
            }
        }
        return
    }

    // One note open: the title and the body save as you type.
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Pill("Back") { openId = null; reload() }
        if (status != "Synced" && status != "Syncing") T(status, 12.sp, th.muted)
    }
    Column(Modifier.fillMaxWidth().card(22.dp, tc).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        NoteField(cur.title, "Title", 20.sp, FontWeight.SemiBold, true) { v ->
            notes = notes.map { if (it.id == cur.id) it.copy(title = v) else it }
            val now = System.currentTimeMillis(); NotesStore.edit(ctx, cur.id) { it.copy(title = v, tt = now) }; tick++
        }
        NoteField(cur.body, "Write here", 16.sp, FontWeight.Normal, false) { v ->
            notes = notes.map { if (it.id == cur.id) it.copy(body = v) else it }
            val now = System.currentTimeMillis(); NotesStore.edit(ctx, cur.id) { it.copy(body = v, tb = now) }; tick++
        }
    }
    if (cur.older.isNotEmpty()) Section("Earlier versions") {
        cur.older.forEach { o ->
            Column(Modifier.fillMaxWidth().card(18.dp).padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                T(o.trim(), 14.sp, th.muted, maxLines = 6)
                Pill("Use this one") {
                    val now = System.currentTimeMillis()
                    NotesStore.edit(ctx, cur.id) { it.copy(body = o, tb = now, older = (listOf(it.body) + it.older.filter { x -> x != o }).take(5)) }
                    reload(); tick++
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Pill("Delete note") {
            val now = System.currentTimeMillis()
            NotesStore.edit(ctx, cur.id) { it.copy(deleted = true, td = now) }
            openId = null; reload(); tick++
        }
    }
}

@Composable
private fun NoteField(value: String, hint: String, size: androidx.compose.ui.unit.TextUnit, weight: FontWeight, single: Boolean, onChange: (String) -> Unit) {
    val th = LocalTh.current
    BasicTextField(
        value = value, onValueChange = onChange, singleLine = single,
        textStyle = TextStyle(fontFamily = GSans, fontSize = size, color = th.fg, fontWeight = weight), cursorBrush = SolidColor(th.fg),
        decorationBox = { inner -> Box { if (value.isEmpty()) T(hint, size, th.muted); inner() } },
        modifier = Modifier.fillMaxWidth().then(if (single) Modifier else Modifier.heightIn(min = 240.dp)),
    )
}

private fun friendlyDrive(m: String?): String = when {
    m == null -> "Couldn't sync"
    "UnknownHost" in m || "Unable to resolve" in m -> "No internet"
    else -> m.take(120)
}
