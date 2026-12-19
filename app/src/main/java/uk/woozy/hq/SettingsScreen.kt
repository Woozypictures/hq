package uk.woozy.hq

import androidx.compose.ui.draw.rotate
import org.json.JSONObject
import org.json.JSONArray
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.Icons
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.SolidColor as SC
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.onFocusChanged
import kotlin.math.roundToInt
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.zIndex
import androidx.compose.runtime.getValue
import kotlinx.coroutines.launch
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val HANDLE: ImageVector = ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
    .addPath(pathData = addPathNodes("M3,15h18v-2L3,13v2zM3,19h18v-2L3,17v2zM3,11h18L21,9L3,9v2zM3,5v2h18L21,5L3,5z"), fill = SC(Color.Black)).build()

internal val BACK_ARROW: ImageVector = ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
    .addPath(pathData = addPathNodes("M20,11H7.83l5.59,-5.59L12,4l-8,8 8,8 1.41,-1.41L7.83,13H20v-2z"), fill = SC(Color.Black)).build()

class SettingsActions(
    val saveToken: (String) -> Unit,
    val saveDob: (String) -> Unit,
    val allowAccess: () -> Unit,
    val refreshNow: () -> Unit,
    val manageHealth: () -> Unit,
    val exportPrefs: () -> Unit,
    val importPrefs: () -> Unit,
    val clearCache: () -> Unit,
    val openRepo: () -> Unit,
    val openUrl: (String) -> Unit = {},
    val name: () -> String = { "Mahesh" },
    val saveName: (String) -> Unit = {},
    val height: () -> String = { "" },
    val saveHeight: (String) -> Unit = {},
    val openReleases: () -> Unit,
    val licenseText: () -> String,
    val pickPhoto: () -> Unit = {},
)

private val ALL_ZONES: List<String> by lazy { listOf("device") + java.time.ZoneId.getAvailableZoneIds().filter { it.contains('/') && !it.startsWith("Etc") && !it.startsWith("SystemV") }.sorted() }
private val HALF_HOURS: List<Pair<String, String>> = (0 until 48).map { "%02d:%02d".format(it / 2, if (it % 2 == 0) 0 else 30).let { t -> t to t } }
private val CURRENCIES = listOf("GBP" to "GBP - Pound", "USD" to "USD - US Dollar", "EUR" to "EUR - Euro", "INR" to "INR - Rupee", "AUD" to "AUD - Australian Dollar", "CAD" to "CAD - Canadian Dollar", "CHF" to "CHF - Swiss Franc", "JPY" to "JPY - Yen", "AED" to "AED - Dirham")
private val ZONES = listOf("Europe/London", "Europe/Dublin", "Europe/Paris", "America/New_York", "America/Los_Angeles", "Asia/Kolkata", "Australia/Sydney", "device")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    s: Settings, onChange: (Settings) -> Unit, tokenSaved: Boolean, dob: String,
    snap: Snapshot, diag: Map<String, SourceState>, errlog: List<ErrEntry>, start: String,
    versionText: String, actions: SettingsActions, onBack: () -> Unit = {},
) {
    val th = LocalTh.current
    // Tablet and desktop width: a menu on the left and the page's cards on the right, like HQ on the desktop.
    val wide = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 840
    var open by rememberSaveable { mutableStateOf(if (start.isEmpty() && wide) "profile" else start) }
    androidx.activity.compose.BackHandler(open.isNotEmpty() && !wide) { open = "" }
    var showLicence by rememberSaveable { mutableStateOf(false) }

    @Composable fun Chip(label: String, on: Boolean, click: () -> Unit) = HqChip(label, on, onClick = click)

    /** Few options: a sliding choice, as in Woozy Fit. Many options (date formats, time zones): chips. */
    @Composable fun Opts(title: String, options: List<Pair<String, String>>, cur: String, pick: (String) -> Unit) {
        Column(Modifier.padding(vertical = 6.dp)) {
            T(title, 13.sp, th.muted, weight = FontWeight.Medium)
            Spacer(Modifier.height(6.dp))
            if (options.size <= 3) {
                val idx = options.indexOfFirst { it.first == cur }.coerceAtLeast(0)
                DragSegments(options.size, idx, { pick(options[it].first) }, if (th.glass) Color(0x1FFFFFFF) else lerp(th.panel, th.fg, 0.10f), if (th.glass) Color(0x55FFFFFF) else th.tab[0]) { i, on ->
                    T(options[i].second, 14.sp, if (on && !th.glass) th.onTab else if (on) th.fg else th.muted, weight = FontWeight.SemiBold)
                }
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEach { (v, l) -> Chip(l, v == cur) { pick(v) } }
                }
            }
        }
    }

    /** A drop-down for long lists: the title on the left, the current choice in a pill on the right (Pebble's selects). */
    @Composable fun Sel(title: String, options: List<Pair<String, String>>, cur: String, pick: (String) -> Unit) {
        var open by remember { mutableStateOf(false) }
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            T(title, if (wide) 15.sp else 16.sp, th.fg, Modifier.weight(1f), weight = if (wide) FontWeight.SemiBold else FontWeight.Medium)
            Box {
                Row(
                    Modifier.clip(RoundedCornerShape(50)).background(if (th.glass) Color(0x1FFFFFFF) else lerp(th.panel, th.fg, 0.06f)).border(1.dp, th.hair, RoundedCornerShape(50))
                        .tickable { open = true }.padding(start = 16.dp, end = 10.dp, top = 9.dp, bottom = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    T(options.firstOrNull { it.first == cur }?.second ?: cur, 14.sp, th.fg, weight = FontWeight.Medium, maxLines = 1)
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = th.muted, modifier = Modifier.size(20.dp).rotate(90f))
                }
                GlassDropdownMenu(open, { open = false }) {
                    Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                        options.forEach { (v, l) -> GlassDropdownItem({ T(l, 15.sp, if (v == cur) th.tab[0] else th.fg, weight = if (v == cur) FontWeight.SemiBold else FontWeight.Normal) }) { pick(v); open = false } }
                    }
                }
            }
        }
    }

    @Composable fun Toggle(title: String, note: String?, on: Boolean, change: (Boolean) -> Unit) {
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                T(title, if (wide) 15.sp else 16.sp, th.fg, weight = if (wide) FontWeight.SemiBold else FontWeight.Medium)
                if (note != null) T(note, 12.sp, th.muted)
            }
            HapticSwitch(
                checked = on, onCheckedChange = change,
                colors = SwitchDefaults.colors(checkedTrackColor = if (th.glass) Color(0x99FFFFFF) else th.tab[0], checkedThumbColor = if (th.glass) Color(0xFF2E2E2E) else Color.White),
            )
        }
    }

    // Fields save when you finish (Done on the keyboard, or tapping elsewhere), never on each keystroke,
    // and say "Saved" for a moment so it's clear the change went through.
    @Composable fun SavedNote(tick: Long, idle: String) {
        var shown by remember { mutableStateOf(false) }
        LaunchedEffect(tick) { if (tick > 0) { shown = true; kotlinx.coroutines.delay(1800); shown = false } }
        T(if (shown) "Saved" else idle, 12.sp, if (shown) th.ok else th.muted)
    }

    /** A whole number in [unit]. [scale] lets hours be typed for minutes (7.5 hours = 450). */
    @Composable fun NumField(title: String, value: Int, unit: String, note: String? = null, scale: Int = 1, save: (Int) -> Unit) {
        fun show(v: Int) = if (v <= 0) "" else if (scale == 1) v.toString() else (v.toDouble() / scale).let { d -> if (d % 1.0 == 0.0) d.toInt().toString() else "%.1f".format(java.util.Locale.UK, d) }
        var txt by remember(value) { mutableStateOf(show(value)) }
        var tick by remember { mutableStateOf(0L) }
        val focus = androidx.compose.ui.platform.LocalFocusManager.current
        fun commit() {
            val v = if (scale == 1) txt.toIntOrNull() ?: 0 else ((txt.replace(',', '.').toDoubleOrNull() ?: 0.0) * scale).roundToInt()
            if (v != value) { save(v); tick = System.currentTimeMillis() }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                T(title, if (wide) 15.sp else 16.sp, th.fg, weight = if (wide) FontWeight.SemiBold else FontWeight.Medium)
                SavedNote(tick, note ?: if (value > 0) "" else "Not set")
            }
            BasicTextField(
                value = txt,
                onValueChange = { n -> txt = if (scale == 1) n.filter { it.isDigit() }.take(6) else n.replace(',', '.').filter { it.isDigit() || it == '.' }.take(4) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = if (scale == 1) KeyboardType.Number else KeyboardType.Decimal, imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { commit(); focus.clearFocus() }),
                textStyle = TextStyle(fontFamily = GSans, fontSize = 16.sp, color = th.fg, fontWeight = FontWeight.Medium),
                cursorBrush = SolidColor(th.fg),
                modifier = Modifier.width(88.dp).onFocusChanged { if (!it.isFocused) commit() }
                    .border(1.dp, th.hair, RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 8.dp),
            )
            T(" $unit", 13.sp, th.muted, Modifier.width(40.dp))
        }
    }

    /** Saves when you finish. A [secret] (the token) has a Save button instead and clears after saving. */
    @Composable fun TextField(title: String, value: String, hint: String, secret: Boolean = false, onSave: (String) -> Unit) {
        var txt by remember(value) { mutableStateOf(value) }
        var tick by remember { mutableStateOf(0L) }
        val focus = androidx.compose.ui.platform.LocalFocusManager.current
        fun commit() { if (!secret && txt.trim() != value) { onSave(txt.trim()); tick = System.currentTimeMillis() } }
        Column(Modifier.padding(vertical = 6.dp)) {
            T(title, 13.sp, th.muted, weight = FontWeight.Medium)
            Spacer(Modifier.height(4.dp))
            BasicTextField(
                value = txt, onValueChange = { txt = it }, singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { commit(); focus.clearFocus() }),
                textStyle = TextStyle(fontFamily = GSans, fontSize = 15.sp, color = th.fg),
                cursorBrush = SolidColor(th.fg),
                decorationBox = { inner -> Box { if (txt.isEmpty()) T(hint, 15.sp, th.muted); inner() } },
                modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused) commit() }
                    .border(1.dp, th.hair, RoundedCornerShape(8.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
            )
            Spacer(Modifier.height(6.dp))
            if (secret) Chip("Save token", false) { onSave(txt); txt = ""; tick = System.currentTimeMillis() }
            SavedNote(tick, "")
        }
    }

    /** Birthday: a calendar picker, so the date is always valid. */
    @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    @Composable fun DateField(title: String, value: String, onSave: (String) -> Unit) {
        var open by remember { mutableStateOf(false) }
        var tick by remember { mutableStateOf(0L) }
        val d = runCatching { java.time.LocalDate.parse(value) }.getOrNull()
        Column(Modifier.padding(vertical = 6.dp)) {
            T(title, 13.sp, th.muted, weight = FontWeight.Medium)
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                T(d?.let { Fmt.date(it) } ?: "Not set", 16.sp, th.fg, Modifier.weight(1f), weight = FontWeight.Medium)
                Chip(if (d == null) "Set" else "Change", false) { open = true }
            }
            SavedNote(tick, "")
        }
        if (open) {
            val utc = java.time.ZoneOffset.UTC
            val state = androidx.compose.material3.rememberDatePickerState(
                initialSelectedDateMillis = (d ?: java.time.LocalDate.now().minusYears(30)).atStartOfDay(utc).toInstant().toEpochMilli(),
            )
            androidx.compose.material3.DatePickerDialog(
                onDismissRequest = { open = false },
                confirmButton = { Chip("Save", true) { state.selectedDateMillis?.let { onSave(java.time.Instant.ofEpochMilli(it).atZone(utc).toLocalDate().toString()); tick = System.currentTimeMillis() }; open = false } },
                dismissButton = { Chip("Cancel", false) { open = false } },
            ) { androidx.compose.material3.DatePicker(state) }
        }
    }

    // Like Woozy Fit: a list of rows, each opening its own page. Only the open page draws its content.
    // The list of pages is drawn once at the top (with search); a Section only draws its page when it is open.
    @Composable fun Section(key: String, title: String, split: Boolean = false, content: @Composable () -> Unit) {
        if (open == key) {
            if (wide && split) TwoCols { content() }
            else Column(Modifier.fillMaxWidth().card(if (wide) 28.dp else if (th.flat) 22.dp else 18.dp).padding(if (wide) 22.dp else 16.dp)) { content() }
        }
    }

    /** One card of a page. On a wide screen it is its own card with a heading; on a phone it is a labelled group in the page's card. */
    @Composable fun Part(title: String, content: @Composable () -> Unit) {
        if (wide) Column(Modifier.fillMaxWidth().card(28.dp).padding(22.dp)) {
            T(title, 20.sp, th.fg, weight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            content()
        } else Column {
            T(title, 13.sp, th.muted, weight = FontWeight.Medium)
            content()
        }
    }

    @Composable fun Btn(label: String, click: () -> Unit) {
        Box(Modifier.padding(vertical = 4.dp)) { Chip(label, false, click) }
    }


    @Composable fun SchemePicker(cur: String, pick: (String) -> Unit) {
        Column(Modifier.padding(vertical = 6.dp)) {
            if (!wide) { T("Colour scheme", 13.sp, th.muted, weight = FontWeight.Medium); Spacer(Modifier.height(8.dp)) }
            val schemeItems: @Composable () -> Unit = {
                THEME_NAMES.forEach { (id, name) ->
                    val t = themeFor(id)
                    val on = id == cur
                    Column(Modifier.width(88.dp).tickable { pick(id) }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Column(
                            Modifier.width(88.dp).height(64.dp).clip(RoundedCornerShape(12.dp)).background(t.bg)
                                .border(if (on) 2.dp else 1.dp, if (on) th.fg else th.hair, RoundedCornerShape(12.dp)).padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(5.dp)).background(t.tab[0]))
                            Box(Modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(5.dp)).background(t.panel).border(1.dp, t.hair, RoundedCornerShape(5.dp)))
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                t.tab.take(5).forEach { Box(Modifier.size(5.dp).clip(CircleShape).background(it)) }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        T(name, 12.sp, if (on) th.fg else th.muted, weight = if (on) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, center = true)
                    }
                }
            }
            if (wide) FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { schemeItems() }
            else Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) { schemeItems() }
        }
    }

    // Shrinking title (as in Woozy Fit): a round back button over a big title that folds into a small centred one
    // as the page scrolls.
    val density = LocalDensity.current
    val bigPx = with(density) { 48.dp.toPx() }
    var fold by remember { mutableStateOf(0f) }
    LaunchedEffect(open) { fold = 0f }
    val conn = remember {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            override fun onPreScroll(available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                if (available.y >= 0f) return androidx.compose.ui.geometry.Offset.Zero
                val old = fold; fold = (fold - available.y).coerceAtMost(bigPx); return androidx.compose.ui.geometry.Offset(0f, old - fold)
            }
            override fun onPostScroll(consumed: androidx.compose.ui.geometry.Offset, available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                if (available.y <= 0f) return androidx.compose.ui.geometry.Offset.Zero
                val old = fold; fold = (fold - available.y).coerceAtLeast(0f); return androidx.compose.ui.geometry.Offset(0f, old - fold)
            }
        }
    }
    val frac = (fold / bigPx).coerceIn(0f, 1f)
    val title = PAGE_TITLES[open] ?: "Settings"
    var query by rememberSaveable { mutableStateOf("") }
    @Composable fun SearchBox() {
                Row(
                    Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(24.dp)).background(if (th.glass) Color(0x1FFFFFFF) else lerp(th.panel, th.fg, 0.08f)).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = th.muted, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) T("Search settings", 15.sp, th.muted)
                        BasicTextField(
                            value = query, onValueChange = { query = it }, singleLine = true,
                            textStyle = TextStyle(fontFamily = GSans, fontSize = 15.sp, color = th.fg), cursorBrush = SolidColor(th.fg),
                            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Search settings" },
                        )
                    }
                    if (query.isNotEmpty()) Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = th.muted, modifier = Modifier.size(32.dp).clip(CircleShape).tickable { query = "" }.padding(6.dp))
                }
    }
    @Composable fun WideMenu() {
        val onAccent = if (th.tab[0].luminance() > 0.5f) Color.Black else Color.White
        Column(Modifier.width(330.dp).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp).card(28.dp).padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            SearchBox()
            val q = query.trim().lowercase()
            val list = if (q.isEmpty()) SETTING_PAGES else SETTING_PAGES.filter { e -> q.split(' ').filter { it.isNotBlank() }.all { w -> "${e.title} ${e.caption} ${e.words}".lowercase().contains(w) } }
            if (list.isEmpty()) T("Nothing matches \u201c$query\u201d.", 14.sp, th.muted, Modifier.padding(8.dp))
            list.groupBy { it.group }.forEach { (group, rows) ->
                T(group.uppercase(), 12.sp, th.muted, Modifier.padding(start = 8.dp, top = 12.dp, bottom = 2.dp), weight = FontWeight.SemiBold, tracking = 1.sp)
                rows.forEach { e ->
                    val on = e.key == open
                    Row(
                        Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(22.dp)).background(if (on) th.tab[0] else Color.Transparent).tickable { query = ""; open = e.key }.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(e.icon, contentDescription = null, tint = if (on) onAccent else th.muted, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        T(e.title, 15.sp, if (on) onAccent else th.fg, weight = FontWeight.Medium, maxLines = 1)
                    }
                }
            }
        }
    }
    Column(Modifier.fillMaxSize().background(th.bg).statusBarsPadding().nestedScroll(conn)) {
        if (wide) Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(if (th.glass) Color(0x1FFFFFFF) else lerp(th.panel, th.fg, 0.08f)).tickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) { Icon(BACK_ARROW, contentDescription = "Back", tint = th.fg, modifier = Modifier.size(22.dp)) }
            Spacer(Modifier.width(14.dp))
            T("Settings", 40.sp, th.fg, weight = FontWeight.ExtraBold, maxLines = 1)
        } else {
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(if (th.glass) Color(0x1FFFFFFF) else lerp(th.panel, th.fg, 0.08f))
                    .tickable(onClick = { if (open.isNotEmpty()) open = "" else onBack() }),
                contentAlignment = Alignment.Center,
            ) { Icon(BACK_ARROW, contentDescription = "Back", tint = th.fg, modifier = Modifier.size(22.dp)) }
            T(title, 17.sp, th.fg, Modifier.align(Alignment.Center).padding(horizontal = 56.dp).graphicsLayer { alpha = ((frac - 0.5f) * 2f).coerceIn(0f, 1f) }, weight = FontWeight.SemiBold, maxLines = 1)
        }
        Box(Modifier.fillMaxWidth().height(with(density) { (bigPx - fold).coerceAtLeast(0f).toDp() }).clipToBounds().padding(horizontal = 20.dp), contentAlignment = Alignment.BottomStart) {
            T(title, 30.sp, th.fg, Modifier.graphicsLayer { alpha = 1f - frac }, weight = FontWeight.Bold, maxLines = 1)
        }
        }
        Row(
            Modifier.weight(1f).fillMaxWidth().then(if (wide) Modifier else Modifier.wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = 860.dp)).padding(horizontal = if (wide) 24.dp else 0.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
        if (wide) WideMenu()
        Column(
            Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).navigationBarsPadding()
                .padding(start = if (wide) 0.dp else 16.dp, end = if (wide) 0.dp else 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (open.isEmpty() && !wide) {
                // Same parts as Woozy Fit's Settings: outlined search with a magnifier, group labels, cards of icon rows.
                // The same search pill as everywhere else in the apps, with room under the title.
                Spacer(Modifier.height(10.dp))
                SearchBox()
                val q = query.trim().lowercase()
                if (q.isNotEmpty()) {
                    val hits = SETTING_PAGES.filter { e -> q.split(' ').filter { it.isNotBlank() }.all { w -> "${e.title} ${e.caption} ${e.words}".lowercase().contains(w) } }
                    if (hits.isEmpty()) T("Nothing matches \u201c$query\u201d.", 14.sp, th.muted, Modifier.padding(8.dp))
                    else Column(Modifier.fillMaxWidth().card(22.dp)) { hits.forEach { e -> SettingRow(e.icon, e.title, "${e.group} \u00b7 ${e.caption}") { query = ""; open = e.key } } }
                } else {
                    SETTING_PAGES.groupBy { it.group }.forEach { (group, rows) ->
                        T(group.uppercase(), 12.sp, th.muted, Modifier.padding(start = 4.dp, top = 8.dp), weight = FontWeight.SemiBold, tracking = 1.sp)
                        Column(Modifier.fillMaxWidth().card(22.dp)) { rows.forEach { e -> SettingRow(e.icon, e.title, e.caption) { open = e.key } } }
                    }
                }
            }
            Section("general", "Appearance", split = true) {
                Part("Theme") {
                Opts("Appearance", listOf("system" to "Match phone", "light" to "Light", "dark" to "Dark"), s.appearance) { onChange(s.copy(appearance = it)) }
                // Still background, solid glass, pages fade (GymMane's Saver). Same in Woozy Fit and on the desktop.
                Toggle("Reduce motion", null, s.reduceEffects) { onChange(s.copy(reduceEffects = it)) }
                Opts("Text size", listOf("normal" to "Normal", "large" to "Large"), s.textSize) { onChange(s.copy(textSize = it)) }
                }
                Part("Colour scheme") { SchemePicker(s.theme) { onChange(s.copy(theme = it)) } }
            }


            Section("profile", "Profile", split = true) {
                Part("You") {
                T("Profile picture", 13.sp, th.muted, weight = FontWeight.Medium)
                T("One picture everywhere.", 12.sp, th.muted)
                Btn("Change picture") { actions.pickPhoto() }
                TextField("Name", actions.name(), "Name") { actions.saveName(it) }
                DateField("Birthday", dob) { actions.saveDob(it) }
                Opts("How to address you", listOf("he" to "He", "she" to "She", "they" to "They"), s.address) { onChange(s.copy(address = it)) }
                }
                Part("Region and format") {
                Sel("Time zone", ALL_ZONES.map { it to (if (it == "device") "Same as this device" else it.replace('_', ' ')) }, s.timezone) { onChange(s.copy(timezone = it)) }
                Sel("Language", listOf("en-GB" to "English (UK)", "en-US" to "English (US)"), s.language) { onChange(s.copy(language = it)) }
                Opts("First day of the week", listOf("MON" to "Mon", "SUN" to "Sun"), s.weekStart) { onChange(s.copy(weekStart = it)) }
                Opts("Time format", listOf("12" to "12 h", "24" to "24 h"), if (s.time24) "24" else "12") { onChange(s.copy(time24 = it == "24")) }
                Sel("Date format", listOf("DD/MM/YYYY" to "DD/MM/YYYY", "MM/DD/YYYY" to "MM/DD/YYYY", "YYYY-MM-DD" to "YYYY-MM-DD", "D MMM YYYY" to "D MMM YYYY"), s.dateFormat) { onChange(s.copy(dateFormat = it)) }
                }
                Part("Units and currency") {
                Opts("Temperature", listOf("C" to "Celsius", "F" to "Fahrenheit"), s.tempUnit) { onChange(s.copy(tempUnit = it)) }
                Opts("Weight", listOf("kg" to "kg", "lb" to "lb", "st" to "st + lb"), s.weightUnit) { onChange(s.copy(weightUnit = it)) }
                Opts("Distance", listOf("km" to "km", "mi" to "miles"), s.distanceUnit) { onChange(s.copy(distanceUnit = it)) }
                Sel("Currency", CURRENCIES, s.currency) { onChange(s.copy(currency = it)) }
                }

                Part("Targets") {
                if (snap.fit != null) T("Calories, protein, carbs, fat and water come from Woozy Fit. Open Woozy Fit > Settings > Targets to change them.", 12.sp, th.muted)
                NumField("Daily steps", s.stepsTarget, "steps") { onChange(s.copy(stepsTarget = it)) }
                NumField("Sleep", s.sleepTargetMin, "hours", scale = 60) { onChange(s.copy(sleepTargetMin = it)) }
                if (snap.fit == null) NumField("Calories", s.caloriesTarget, "kcal") { onChange(s.copy(caloriesTarget = it)) }
                if (snap.fit == null) NumField("Protein", s.proteinTarget, "g") { onChange(s.copy(proteinTarget = it)) }
                if (snap.fit == null) NumField("Net carbs", s.carbsTarget, "g") { onChange(s.copy(carbsTarget = it)) }
                if (snap.fit == null) NumField("Fat", s.fatTarget, "g") { onChange(s.copy(fatTarget = it)) }
                if (snap.fit == null) NumField("Fibre", s.fibreTarget, "g") { onChange(s.copy(fibreTarget = it)) }
                if (snap.fit == null) NumField("Water", s.waterTargetMl, "ml", "Saved only") { onChange(s.copy(waterTargetMl = it)) }
                NumField("Weigh-ins per week", s.weighInsPerWeek, "") { onChange(s.copy(weighInsPerWeek = it)) }
                }
                Part("Health cards") {
                HEALTH_CARDS.forEach { k ->
                    Toggle(HEALTH_NAMES[k] ?: k, null, k !in s.healthHidden) { on ->
                        onChange(s.copy(healthHidden = if (on) s.healthHidden - k else s.healthHidden + k))
                    }
                }
                }
            }

            Section("dashboard", "Home cards") {
                // Live mini preview of Home, updating as you switch cards and move them (as in Woozy Fit).
                Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.Center) {
                    Column(
                        Modifier.width(132.dp).clip(RoundedCornerShape(22.dp)).background(th.bg).border(1.dp, th.hair, RoundedCornerShape(22.dp)).padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(Modifier.width(60.dp).height(9.dp).clip(RoundedCornerShape(4.dp)).background(th.fg.copy(alpha = 0.7f)))
                        val vis = s.homeOrder.filter { it !in s.homeHidden }
                        var i = 0
                        while (i < vis.size) {
                            val k = vis[i]
                            val small = k in listOf("steps", "sleep", "rhr") && k !in s.homeWide
                            if (small) {
                                val run = vis.drop(i).takeWhile { it in listOf("steps", "sleep", "rhr") && it !in s.homeWide }.take(3)
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { run.forEach { _ -> Box(Modifier.weight(1f).height(22.dp).clip(RoundedCornerShape(6.dp)).background(th.panel)) } }
                                i += run.size
                            } else {
                                Box(Modifier.fillMaxWidth().height(if (i == 0) 40.dp else 26.dp).clip(RoundedCornerShape(7.dp)).background(if (i == 0) th.tab[0].copy(alpha = 0.55f) else th.panel))
                                i++
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                }
                val keys = s.homeOrder.filter { it !in listOf("steps", "sleep", "rhr") }
                val cur by rememberUpdatedState(s)
                val change by rememberUpdatedState(onChange)
                var dragKey by remember { mutableStateOf<String?>(null) }
                var off by remember { mutableStateOf(0f) }
                val rowH = with(LocalDensity.current) { 56.dp.toPx() }
                // Keyed by card, so a row keeps its drag (and its handle's gesture) when the list reorders under it.
                keys.forEach { k -> androidx.compose.runtime.key(k) {
                    val dragging = dragKey == k
                    Row(
                        Modifier.fillMaxWidth().height(56.dp).graphicsLayer { if (dragging) { translationY = off; shadowElevation = 16f } }.zIndex(if (dragging) 1f else 0f)
                            .background(if (dragging) th.panel else Color.Transparent),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Dragging needs a finger; screen readers get Move up and Move down actions on the same handle.
                        fun move(by: Int) {
                            val order = cur.homeOrder
                            val vis = order.filter { it !in listOf("steps", "sleep", "rhr") }
                            val other = vis.getOrNull(vis.indexOf(k) + by) ?: return
                            val n = order.toMutableList()
                            val a = n.indexOf(k); val b = n.indexOf(other); n[a] = other; n[b] = k
                            change(cur.copy(homeOrder = n))
                        }
                        Icon(HANDLE, contentDescription = "Reorder " + (HOME_NAMES[k] ?: k), tint = th.muted,
                            modifier = Modifier.size(40.dp).semantics {
                                customActions = listOf(
                                    CustomAccessibilityAction("Move up") { move(-1); true },
                                    CustomAccessibilityAction("Move down") { move(1); true },
                                )
                            }.padding(8.dp).pointerInput(k) {
                                detectDragGestures(
                                    onDragStart = { dragKey = k; off = 0f },
                                    onDragEnd = { dragKey = null; off = 0f },
                                    onDragCancel = { dragKey = null; off = 0f },
                                ) { ch, d ->
                                    ch.consume()
                                    off += d.y
                                    val order = cur.homeOrder
                                    val vis = order.filter { it !in listOf("steps", "sleep", "rhr") }
                                    val i = vis.indexOf(k)
                                    val other = when { off > rowH / 2 && i < vis.lastIndex -> vis[i + 1]; off < -rowH / 2 && i > 0 -> vis[i - 1]; else -> null }
                                    if (other != null) {
                                        val n = order.toMutableList()
                                        n.removeAt(n.indexOf(k)); n.add(n.indexOf(other).let { if (off > 0) it + 1 else it }, k)
                                        change(cur.copy(homeOrder = n))
                                        off += if (off > 0) -rowH else rowH
                                    }
                                }
                            })
                        T(HOME_NAMES[k] ?: k, 15.sp, th.fg, Modifier.weight(1f).padding(start = 4.dp), weight = FontWeight.Medium)
                        HapticSwitch(
                            checked = k !in s.homeHidden, onCheckedChange = { on -> onChange(s.copy(homeHidden = if (on) s.homeHidden - k else s.homeHidden + k)) },
                            colors = SwitchDefaults.colors(checkedTrackColor = if (th.glass) Color(0x99FFFFFF) else th.tab[0], checkedThumbColor = if (th.glass) Color(0xFF2E2E2E) else Color.White),
                        )
                    }
                } }
                Spacer(Modifier.height(8.dp))
                T("Steps, sleep and heart rate", 13.sp, th.muted, weight = FontWeight.Medium)
                T("Small cards share one row. Switch one to wide for a full-width card (you can also do this from Home by long-pressing).", 12.sp, th.muted)
                listOf("steps" to "Steps", "sleep" to "Sleep", "rhr" to "Heart rate").forEach { (k, name) ->
                    Toggle("Show $name", null, k !in s.homeHidden) { on -> onChange(s.copy(homeHidden = if (on) s.homeHidden - k else s.homeHidden + k)) }
                    Toggle("$name as wide card", null, k in s.homeWide) { on -> onChange(s.copy(homeWide = if (on) s.homeWide + k else s.homeWide - k)) }
                }
                Btn("Quick glance layout") { onChange(s.copy(homeOrder = GLANCE_ORDER + HOME_CARDS.filter { it !in GLANCE_ORDER }, homeHidden = HOME_CARDS.toSet() - GLANCE_ORDER.toSet(), homeWide = emptySet())) }
                Btn("Reset order") { onChange(s.copy(homeOrder = HOME_CARDS, homeHidden = emptySet(), homeWide = emptySet())) }
            }


            Section("planning", "Plans") {
                val plan = PlanCfg.of(s)
                fun ed(f: (JSONObject) -> Unit) = onChange(PlanCfg.edit(s) { f(it) })
                T("HABITS", 12.sp, th.muted, weight = FontWeight.SemiBold, tracking = 1.sp)
                TextField("Daily habits", PlanCfg.habits(s).joinToString(", "), "Wake up by 9:30, Take vitamins") { v -> onChange(PlanCfg.setHabits(s, v.split(',').take(12))) }
                T("Ticked on Home. Workout, food and water count by themselves from Woozy Fit.", 12.sp, th.muted)
                Spacer(Modifier.height(12.dp))
                val year = plan.optJSONObject("year") ?: JSONObject()
                T("YEAR PLAN", 12.sp, th.muted, weight = FontWeight.SemiBold, tracking = 1.sp)
                TextField("Theme for the year", year.optString("theme"), "For example: fewer, better videos") { v -> ed { it.optJSONObject("year")?.put("theme", v) ?: it.put("year", JSONObject().put("theme", v).put("goals", JSONArray())) } }
                val goals = year.optJSONArray("goals") ?: JSONArray()
                for (i in 0 until goals.length()) {
                    val g = goals.optJSONObject(i) ?: continue
                    fun setG(k: String, v: Any) = ed { o -> o.optJSONObject("year")?.optJSONArray("goals")?.optJSONObject(i)?.put(k, v) }
                    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp).border(1.dp, th.hair, RoundedCornerShape(14.dp)).padding(12.dp)) {
                        TextField("Goal", g.optString("name"), "For example: Weight") { setG("name", it) }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.weight(1f)) { TextField("Start", g.optString("start"), "0") { v -> setG("start", v.toDoubleOrNull() ?: 0.0) } }
                            Box(Modifier.weight(1f)) { TextField("Target", g.optString("target"), "0") { v -> setG("target", v.toDoubleOrNull() ?: 0.0) } }
                            Box(Modifier.weight(1f)) { TextField("Unit", g.optString("unit"), "Optional") { setG("unit", it) } }
                        }
                        Opts("Current value", listOf("" to "Type it", "weight" to "Weight", "instagram" to "Instagram", "youtube" to "YouTube"), g.optString("auto"), { setG("auto", it) })
                        if (g.optString("auto").isEmpty()) TextField("Current", g.optString("current"), "0") { v -> setG("current", v.toDoubleOrNull() ?: 0.0) }
                        Chip("Remove goal", false) { ed { o -> o.optJSONObject("year")?.optJSONArray("goals")?.remove(i) } }
                    }
                }
                Chip("Add goal", false) { ed { o ->
                    val y = o.optJSONObject("year") ?: JSONObject().also { o.put("year", it) }
                    (y.optJSONArray("goals") ?: JSONArray().also { y.put("goals", it) }).put(JSONObject().put("name", "").put("start", 0).put("target", 0).put("unit", "").put("auto", ""))
                } }

                Spacer(Modifier.height(12.dp))
                T("MONEY DAY CHECKLIST", 12.sp, th.muted, weight = FontWeight.SemiBold, tracking = 1.sp)
                val cl = plan.optJSONObject("checklist") ?: JSONObject()
                NumField("Money day", cl.optInt("day", 1), "of month") { v -> ed { o -> (o.optJSONObject("checklist") ?: JSONObject().also { o.put("checklist", it) }).put("day", v.coerceIn(1, 28)) } }
                val items = cl.optJSONArray("items") ?: JSONArray()
                for (i in 0 until items.length()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { TextField("Item ${i + 1}", items.optString(i), "") { v -> ed { o -> o.optJSONObject("checklist")?.optJSONArray("items")?.put(i, v) } } }
                        Icon(Icons.Rounded.Close, contentDescription = "Remove item ${i + 1}", tint = th.muted, modifier = Modifier.size(44.dp).clip(CircleShape).tickable { ed { o -> o.optJSONObject("checklist")?.optJSONArray("items")?.remove(i) } }.padding(10.dp))
                    }
                }
                Chip("Add item", false) { ed { o -> val c = o.optJSONObject("checklist") ?: JSONObject().also { o.put("checklist", it) }; (c.optJSONArray("items") ?: JSONArray().also { c.put("items", it) }).put("New item") } }

                Spacer(Modifier.height(12.dp))
                T("DAY THEMES FOR THIS WEEK", 12.sp, th.muted, weight = FontWeight.SemiBold, tracking = 1.sp)
                val days = plan.optJSONObject("days") ?: JSONObject()
                listOf("MON" to "Monday", "TUE" to "Tuesday", "WED" to "Wednesday", "THU" to "Thursday", "FRI" to "Friday", "SAT" to "Saturday", "SUN" to "Sunday").forEach { (k, n) ->
                    TextField(n, days.optString(k), "For example: Office day") { v -> ed { o -> (o.optJSONObject("days") ?: JSONObject().also { o.put("days", it) }).put(k, v) } }
                }

                Spacer(Modifier.height(12.dp))
                T("TRENDING", 12.sp, th.muted, weight = FontWeight.SemiBold, tracking = 1.sp)
                val tags = plan.optJSONArray("hashtags") ?: JSONArray()
                TextField("Hashtags to track", (0 until tags.length()).joinToString(", ") { tags.optString(it) }, "travelphotography, videoediting") { v ->
                    ed { o -> o.put("hashtags", JSONArray(v.split(',', ' ').map { it.trim().removePrefix("#") }.filter { it.isNotEmpty() }.distinct().take(12))) }
                }
                if (tags.length() > 0) {
                    val paused = plan.optJSONArray("paused")?.let { a -> (0 until a.length()).map { a.optString(it).lowercase() } } ?: emptyList()
                    T("Pause a hashtag", 13.sp, th.muted, weight = FontWeight.Medium, modifier = Modifier.padding(top = 8.dp))
                    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        (0 until tags.length()).map { tags.optString(it) }.forEach { t ->
                            val off = t.lowercase() in paused
                            HqChip((if (off) "Paused: #" else "#") + t, off) { ed { o -> togglePaused(o, t) } }
                        }
                    }
                }
                val ideas = plan.optJSONArray("ideas") ?: JSONArray()
                if (ideas.length() > 0) {
                    T("Saved ideas. The morning task files these in your Notion Ideas list.", 13.sp, th.muted, Modifier.padding(top = 8.dp))
                    for (i in 0 until ideas.length()) {
                        val o = ideas.optJSONObject(i) ?: continue
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            T(o.optString("t"), 15.sp, th.fg, Modifier.weight(1f))
                            Icon(Icons.Rounded.Close, contentDescription = "Remove idea", tint = th.muted, modifier = Modifier.size(44.dp).clip(CircleShape).tickable { ed { p -> p.optJSONArray("ideas")?.remove(i) } }.padding(10.dp))
                        }
                    }
                }
            }
            Section("connections", "Data", split = true) {
                val ctx = androidx.compose.ui.platform.LocalContext.current
                Part("Export") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Btn("Export preferences") { actions.exportPrefs() }; Btn("Import from clipboard") { actions.importPrefs() } }
                }
                Part("Trash") {
                    var tick by remember { mutableStateOf(0) }
                    val cut = System.currentTimeMillis() - 30L * 86_400_000L
                    val gone = remember(tick) { NotesStore.load(ctx).filter { it.deleted && it.td > cut }.sortedByDescending { it.td } }
                    if (gone.isEmpty()) T("Trash is empty.", 13.sp, th.muted)
                    gone.forEach { n ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            T(n.title.ifBlank { "Untitled" }, 15.sp, th.fg, Modifier.weight(1f), maxLines = 1)
                            Chip("Restore", false) { NotesStore.edit(ctx, n.id) { it.copy(deleted = false, tt = System.currentTimeMillis()) }; tick++ }
                        }
                    }
                }
                Part("Storage") {
                    Btn("Clear cached data") { actions.clearCache() }
                }
                Part("Refresh") {
                    Toggle("Refresh in the background", "Timing is approximate", s.autoRefresh) { onChange(s.copy(autoRefresh = it)) }
                    Sel("Every", INTERVALS.map { it to (if (it < 60) "$it min" else "${it / 60} h") }.map { it.first.toString() to it.second }, s.intervalMin.toString()) {
                        onChange(s.copy(intervalMin = it.toInt()))
                    }
                    Toggle("Refresh when HQ opens", null, s.refreshOnLaunch) { onChange(s.copy(refreshOnLaunch = it)) }
                    Toggle("Keep last good data if a source fails", null, s.retainData) { onChange(s.copy(retainData = it)) }
                    Toggle("Show source problems on Home", null, s.showErrors) { onChange(s.copy(showErrors = it)) }
                    Spacer(Modifier.height(6.dp))
                    Btn("Refresh now") { actions.refreshNow() }
                }
                Part("Notion and access") {
                    T(if (tokenSaved) "Notion token saved" else "No Notion token yet", 14.sp, if (tokenSaved) th.ok else th.warn, weight = FontWeight.SemiBold)
                    TextField(if (tokenSaved) "Replace Notion token" else "Notion token", "", "Paste token (ntn_...)", secret = true) { if (it.isNotBlank()) actions.saveToken(it) }
                    Spacer(Modifier.height(4.dp))
                    Btn("Allow calendar and Health Connect") { actions.allowAccess() }
                    Btn("Manage Health Connect") { actions.manageHealth() }
                }
            }

            Section("backup", "Account and sync", split = true) {
                val ctx = androidx.compose.ui.platform.LocalContext.current
                var signed by remember { mutableStateOf(DriveAuth.enabled(ctx)) }
                var status by remember { mutableStateOf("") }
                val scope = androidx.compose.runtime.rememberCoroutineScope()
                Part("Google Drive") {
                    T(if (signed) "Signed in. Notes, Woozy Fit and health data sync through the HQ folder in your Drive." else "Not signed in. Sign in once to keep notes in step with the desktop and backed up.", 14.sp, th.fg)
                    if (status.isNotEmpty()) T(status, 12.sp, th.muted)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!signed) Btn("Sign in to Drive") { DriveAuth.signIn(ctx) { ok, msg -> if (ok) { signed = true; status = "" } else status = msg } }
                        else {
                            Btn("Sync notes now") { status = "Syncing"; scope.launch { status = runCatching { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { NotesSync.run(ctx) } }.getOrElse { it.message ?: "Couldn't sync" } } }
                            Btn("Sign out") { DriveAuth.signOut(ctx); signed = false; status = "" }
                        }
                    }
                }
            }

            Section("menu", "Sections and menu", split = true) {
                Part("Groups and pages") {
                    listOf(1 to "Life", 2 to "Health", 3 to "Career", 4 to "Create").forEachIndexed { idx, (i, n) ->
                        T(n, 13.sp, th.muted, Modifier.padding(top = if (idx == 0) 0.dp else 10.dp), weight = FontWeight.Medium)
                        allPages(i).forEach { (name, _) -> val key = "$i/$name"; Toggle(name, null, key !in s.hiddenPages) { on -> onChange(s.copy(hiddenPages = if (on) s.hiddenPages - key else s.hiddenPages + key)) } }
                    }
                    T("Hidden pages leave the top bar and the menu. Search still finds them.", 12.sp, th.muted, Modifier.padding(top = 8.dp))
                }
                Part("Start page") {
                    Sel("Open", listOf("last" to "Where I left off", "home" to "Home", "life" to "Life", "health" to "Health", "career" to "Career", "create" to "Create"), s.startPage) { onChange(s.copy(startPage = it)) }
                }
                Part("Bottom bar on phone") {
                    listOf("Home", "Life", "Health", "Career", "Create").forEachIndexed { i, n ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) { T("Button ${i + 1}", 14.sp, th.fg, Modifier.weight(1f)); T(n, 14.sp, th.muted) }
                    }
                }
            }

            Section("notifications", "Notifications", split = true) {
                Part("Alerts") {
                    Toggle("Overdue tasks", null, s.nOverdue) { onChange(s.copy(nOverdue = it)) }
                    Toggle("Upcoming countdowns", "Within 3 days", s.nCountdowns) { onChange(s.copy(nCountdowns = it)) }
                    Toggle("Failed refreshes", null, s.nFailed) { onChange(s.copy(nFailed = it)) }
                    Toggle("Source connection problems", null, s.nSources) { onChange(s.copy(nSources = it)) }
                }
                Part("Quiet hours") {
                    Toggle("Do not disturb", null, s.quietOn) { onChange(s.copy(quietOn = it)) }
                    Sel("From", HALF_HOURS, s.quietFrom) { onChange(s.copy(quietFrom = it)) }
                    Sel("Until", HALF_HOURS, s.quietTo) { onChange(s.copy(quietTo = it)) }
                }
                Part("Morning summary") {
                    Toggle("Morning summary", null, s.nMorning) { onChange(s.copy(nMorning = it)) }
                    Sel("Send at", HALF_HOURS, s.morningAt) { onChange(s.copy(morningAt = it)) }
                    T("Alerts show inside HQ for now. Your choices are saved, and phone alerts will use them when they are built.", 12.5.sp, th.muted)
                }
            }


            Section("advanced", "About", split = true) {
                Part("Woozy HQ") {
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) { T("Version", 15.sp, th.fg, Modifier.weight(1f)); T(versionText.substringBefore(" ("), 15.sp, th.muted) }
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) { T("Last refresh", 15.sp, th.fg, Modifier.weight(1f)); T(if (snap.updated > 0) Fmt.clock(snap.updated) else "Not yet", 15.sp, th.muted) }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Btn("Check for updates") { actions.openReleases() }; Btn("Open GitHub repo") { actions.openRepo() } }
                    T("Created by Woozypictures", 12.sp, th.muted, Modifier.padding(top = 6.dp))
                    SOCIALS.forEach { url -> T(url.removePrefix("https://").trimEnd('/'), 14.sp, th.tab[0], Modifier.fillMaxWidth().tickable { actions.openUrl(url) }.padding(vertical = 6.dp), weight = FontWeight.Medium) }
                }
                Part("What\u2019s new") {
                    listOf(
                        "18 Dec" to "Settings rebuilt in Pebble\u2019s layout: Profile now holds region, units and currency, and Data holds export, trash and storage.",
                        "18 Dec" to "Quiet hours and Morning summary added to Notifications.",
                        "17 Dec" to "New top bar on tablet and desktop, with the Home tab and wider pages.",
                        "15 Dec" to "Notes sync through Google Drive, with Fit backups every night.",
                    ).forEach { (d, t) -> Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) { T(d, 14.sp, th.muted, Modifier.width(56.dp), weight = FontWeight.SemiBold); T(t, 14.sp, th.fg, Modifier.weight(1f)) } }
                }
                Part("Sources") {
                    SOURCES.forEach { n ->
                        val st = diag[n]
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            T(n, 14.sp, th.fg, Modifier.weight(1f))
                            T(when { st == null -> "No data"; st.ok -> "OK"; else -> "Failed" }, 13.sp, if (st == null) th.muted else if (st.ok) th.ok else th.warn)
                        }
                    }
                    if (errlog.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        T("Recent errors", 13.sp, th.muted, weight = FontWeight.Medium)
                        errlog.take(5).forEach { T(Fmt.clock(it.t) + " \u00b7 " + it.source + ": " + it.msg, 12.sp, th.muted) }
                    }
                }
                Part("Tools") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Btn(if (showLicence) "Hide font licence" else "Font licence") { showLicence = !showLicence } }
                    if (showLicence) {
                        Spacer(Modifier.height(8.dp))
                        T("Google Sans, SIL Open Font License 1.1", 13.sp, th.fg, weight = FontWeight.SemiBold)
                        T(actions.licenseText(), 12.sp, th.muted)
                    }
                }
            }
            // About: identical to Woozy Fit's.
            if (open.isEmpty()) Column(Modifier.fillMaxWidth().card(if (th.flat) 22.dp else 18.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                T("Woozy HQ", 16.sp, th.fg, weight = FontWeight.SemiBold)
                T("Created by Woozypictures", 14.sp, th.fg)
                T("App version: " + versionText.substringBefore(" ("), 14.sp, th.muted)
                SOCIALS.forEach { url ->
                    T(url, 14.sp, th.tab[0], Modifier.fillMaxWidth().tickable { actions.openUrl(url) }.padding(vertical = 6.dp), weight = FontWeight.Medium)
                }
                T("Source at github.com/Woozypictures/hq", 13.sp, th.muted, Modifier.fillMaxWidth().tickable { actions.openRepo() }.padding(vertical = 4.dp))
                T("Your data stays with you.", 13.sp, th.muted)
            }
        }
        }
    }
}

/** Settings pages for the list and search: group, key, title, caption and extra words that find settings inside. */
data class SettingPage(val group: String, val key: String, val icon: ImageVector, val title: String, val caption: String, val words: String)

val SETTING_PAGES = listOf(
    SettingPage("You", "profile", Icons.Rounded.Person, "Profile", "Name, picture, region, units, targets", "name picture avatar address how to address time zone timezone language week starts first day time format 12 24 hour date format units temperature celsius fahrenheit weight kg lb stone distance currency birthday life bar steps sleep calories protein carbs fat fibre water weigh-ins health cards targets goals"),
    SettingPage("You", "backup", Icons.Rounded.Cloud, "Account and sync", "Google Drive, notes, backups", "drive google notes sync backup account sign in"),
    SettingPage("Pages", "menu", Icons.Rounded.Menu, "Sections and menu", "What opens first, which pages show", "menu start page open first hide show pages tabs top bar sections"),
    SettingPage("Pages", "dashboard", Icons.Rounded.SwapVert, "Home", "Which cards show on Home, and their order", "home cards order rearrange hide show wide steps sleep heart rate glance reset preview"),
    SettingPage("Pages", "planning", Icons.Rounded.Flag, "Plans", "Habits, year goals, money day, day themes, hashtags", "habits plan plans year goals theme money day checklist monthly bills savings week day themes hashtags trending ideas"),
    SettingPage("App", "notifications", Icons.Rounded.Notifications, "Notifications", "Overdue tasks, countdowns, problems", "notify alerts overdue tasks countdowns failed refresh sources"),
    SettingPage("App", "general", Icons.Rounded.Palette, "Appearance", "Light or dark, colours, text size, effects", "display theme dark light colour color scheme effects reduce motion animation blur glass text size"),
    SettingPage("Data and help", "connections", Icons.Rounded.Link, "Data", "Export, trash, storage, refresh, Notion", "export import preferences clipboard trash bin recycle deleted notes restore recover storage cache clear notion token calendar health connect permissions refresh background interval launch errors"),
    SettingPage("Data and help", "advanced", Icons.Rounded.Info, "About", "Version, sources, export, licence", "about version sources errors export import preferences clipboard cache github releases licence font socials"),
)

/** A settings row, the same as Woozy Fit's ListRow: icon, title, caption, chevron. */
@Composable
internal fun SettingRow(icon: ImageVector, title: String, caption: String, onClick: () -> Unit) {
    val th = LocalTh.current
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).tickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (th.flat) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(th.tab[0].copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = th.tab[0], modifier = Modifier.size(22.dp))
            }
        } else Icon(icon, contentDescription = null, tint = if (th.glass) th.fg else th.tab[0], modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            T(title, 16.sp, th.fg)
            T(caption, 13.sp, th.muted)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = th.muted, modifier = Modifier.size(24.dp))
    }
}

val PAGE_TITLES = mapOf("backup" to "Account and sync", "menu" to "Sections and menu", "trash" to "Trash", "planning" to "Plans", "general" to "Appearance", "profile" to "Profile", "dashboard" to "Home", "connections" to "Data", "notifications" to "Notifications", "advanced" to "About")

/** Woozypictures socials, shown in About in every app. */
val SOCIALS = listOf(
    "https://www.instagram.com/woozypictures/",
    "https://www.youtube.com/@WoozyPictures",
    "https://x.com/WoozyPictures",
)

/** Cards in two columns: each card goes under whichever column is shorter. */
@Composable
internal fun TwoCols(gap: Dp = 16.dp, content: @Composable () -> Unit) {
    androidx.compose.ui.layout.Layout(content) { ms, c ->
        val g = gap.roundToPx(); val one = c.maxWidth < 700.dp.roundToPx()
        val w = (if (one) c.maxWidth else (c.maxWidth - g) / 2).coerceAtLeast(0)
        val hs = intArrayOf(0, 0)
        val placed = ms.map { m ->
            val k = if (one || hs[0] <= hs[1]) 0 else 1
            val p = m.measure(androidx.compose.ui.unit.Constraints.fixedWidth(w))
            val y = hs[k]; hs[k] += p.height + g
            Triple(p, k, y)
        }
        layout(c.maxWidth, (maxOf(hs[0], hs[1]) - g).coerceAtLeast(0)) { placed.forEach { (p, k, y) -> p.placeRelative(k * (w + g), y) } }
    }
}

/** Every page of a tab (1 Life, 2 Health, 3 Career, 4 Create), and the ones not hidden in Settings. [keep] is the page you are on, which stays. */
internal fun allPages(tab: Int): List<Pair<String, String>> = when (tab) { 1 -> Links.LIFE_PAGES; 2 -> Links.HEALTH_PAGES; 3 -> Links.CAREER_PAGES; 4 -> Links.CREATE_PAGES; else -> emptyList() }
internal fun pagesOf(tab: Int, hidden: Set<String>, keep: String = ""): List<Pair<String, String>> = allPages(tab).filter { "$tab/${it.first}" !in hidden || it.first == keep }
