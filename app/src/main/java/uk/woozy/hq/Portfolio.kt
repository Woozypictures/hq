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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Notion > Life > Finances > Portfolios: one row per account per month (Name, Amount, Date, Tags). */
object PortfolioSrc {
    private const val DS = "41d31dc9-6316-493f-af2b-8255a1413e3d"
    data class Row(val name: String, val amount: Double, val date: String)

    fun list(token: String): List<Row> = NotionSrc.rows(token, DS).mapNotNull { p ->
        val n = NotionSrc.prop(p, "Name").trim(); val a = NotionSrc.prop(p, "Amount").toDoubleOrNull(); val d = NotionSrc.prop(p, "Date").take(10)
        if (n.isEmpty() || a == null || d.isEmpty()) null else Row(n, a, d)
    }.sortedBy { it.date }

    /** A new value for one account, dated today. Freetrade and the ISA are Shares, Binance is Crypto. */
    fun add(token: String, name: String, amount: Double) {
        val tag = when { name.contains("binance", true) || name.contains("crypto", true) -> "Crypto"; name.contains("pension", true) -> null; else -> "Shares" }
        val props = org.json.JSONObject()
            .put("Name", org.json.JSONObject().put("title", org.json.JSONArray().put(org.json.JSONObject().put("type", "text").put("text", org.json.JSONObject().put("content", name)))))
            .put("Amount", org.json.JSONObject().put("number", amount))
            .put("Date", org.json.JSONObject().put("date", org.json.JSONObject().put("start", LocalDate.now(Cfg.zone).toString())))
        if (tag != null) props.put("Tags", org.json.JSONObject().put("multi_select", org.json.JSONArray().put(org.json.JSONObject().put("name", tag))))
        NotionSrc.call(token, "POST", "pages", org.json.JSONObject().put("parent", org.json.JSONObject().put("type", "data_source_id").put("data_source_id", DS)).put("properties", props))
    }
}

private val ACCOUNTS = listOf("Freetrade", "Binance", "ISA", "Pension")
private fun money(v: Double) = (if (v < 0) "-" else "") + "£" + "%,.0f".format(java.util.Locale.UK, kotlin.math.abs(v))

/** Life > Portfolios: the total, then a chart per account from its monthly values. Add a value here; it goes to Notion. */
@Composable
internal fun PortfolioPage(tc: Color) {
    val th = LocalTh.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var rows by remember { mutableStateOf<List<PortfolioSrc.Row>?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    var adding by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(tick) {
        val t = Store.token(ctx)
        if (t.isEmpty()) { err = "Add your Notion token in Settings > Data and connections"; return@LaunchedEffect }
        runCatching { withContext(Dispatchers.IO) { PortfolioSrc.list(t) } }.onSuccess { rows = it; err = null }.onFailure { err = friendly(it.message ?: "Couldn't load the portfolios") }
    }
    err?.let { Section("Portfolios") { Panel { Muted(it) } } }
    val r = rows ?: run { if (err == null) Section("Portfolios") { Panel { SkeletonBlock(th.fg.copy(alpha = 0.10f), lines = 3) } }; return }
    val by = r.groupBy { it.name }
    val names = (by.keys + ACCOUNTS).distinctBy { it.lowercase() }
    val total = by.values.sumOf { it.last().amount }
    Column(Modifier.fillMaxWidth().card(22.dp).padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        T("All portfolios", 13.sp, th.muted, weight = FontWeight.Medium)
        T(money(total), 40.sp, th.fg, weight = FontWeight.Bold, tracking = (-1).sp)
        val newest = r.maxOfOrNull { it.date }
        T(if (newest == null) "No values yet" else "Newest value " + runCatching { Fmt.date(LocalDate.parse(newest)) }.getOrDefault(newest), 13.sp, th.muted)
    }
    names.forEach { n ->
        val list = by[n].orEmpty()
        val last = list.lastOrNull()
        val prev = list.dropLast(1).lastOrNull()
        Column(Modifier.fillMaxWidth().card(22.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    T(n, 15.sp, th.fg, weight = FontWeight.SemiBold)
                    T(last?.let { money(it.amount) } ?: "No value yet", 24.sp, if (last == null) th.muted else th.fg, weight = FontWeight.Bold)
                    if (last != null && prev != null) {
                        val d = last.amount - prev.amount
                        T((if (d >= 0) "+" else "") + money(d) + " since " + runCatching { Fmt.dayMonth(LocalDate.parse(prev.date)) }.getOrDefault(prev.date), 13.sp, if (d >= 0) th.ok else th.warn, weight = FontWeight.Medium)
                    } else if (last != null) T("Last set " + runCatching { Fmt.date(LocalDate.parse(last.date)) }.getOrDefault(last.date), 13.sp, th.muted)
                }
                Box(Modifier.clip(RoundedCornerShape(50)).background(tc.copy(alpha = 0.16f)).tickable(onClickLabel = "Add a value for $n") { adding = n }.padding(horizontal = 14.dp, vertical = 8.dp)) {
                    T("Update", 13.sp, tc, weight = FontWeight.SemiBold)
                }
            }
            if (list.size >= 2) LineChart(list.map { it.amount }, tc)
            else if (list.size == 1) T("Add a value each month and the line builds up here.", 12.sp, th.muted)
        }
    }
    adding?.let { n ->
        PortfolioSheet(n, by[n]?.lastOrNull()?.amount, onDismiss = { adding = null }) { v ->
            adding = null
            val t = Store.token(ctx)
            rows = r + PortfolioSrc.Row(n, v, LocalDate.now(Cfg.zone).toString())
            scope.launch {
                runCatching { withContext(Dispatchers.IO) { PortfolioSrc.add(t, n, v) } }
                    .onFailure { err = "Couldn't save to Notion: " + friendly(it.message ?: "") }
                    .onSuccess { tick++ }
            }
        }
    }
}

/** A soft line with a fill beneath it, drawn in once, the last point marked. */
@Composable
private fun LineChart(values: List<Double>, col: Color) {
    val k by androidx.compose.animation.core.animateFloatAsState(1f, androidx.compose.animation.core.tween(700), label = "line")
    Canvas(Modifier.fillMaxWidth().height(96.dp)) {
        val lo = values.min(); val hi = values.max(); val span = (hi - lo).takeIf { it > 0 } ?: 1.0
        val pad = 6.dp.toPx()
        fun pt(i: Int) = Offset(i * (size.width - 2 * pad) / (values.size - 1) + pad, (size.height - pad - ((values[i] - lo) / span).toFloat() * (size.height - 2 * pad)))
        val line = Path().apply { values.indices.forEach { i -> val p = pt(i); if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } }
        val fill = Path().apply { addPath(line); lineTo(pt(values.lastIndex).x, size.height); lineTo(pt(0).x, size.height); close() }
        drawPath(fill, Brush.verticalGradient(listOf(col.copy(alpha = 0.22f * k), Color.Transparent)))
        drawPath(line, col.copy(alpha = k), style = Stroke(2.5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        drawCircle(col, 4.dp.toPx(), pt(values.lastIndex))
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun PortfolioSheet(name: String, last: Double?, onDismiss: () -> Unit, onSave: (Double) -> Unit) {
    val th = LocalTh.current
    var txt by remember(name) { mutableStateOf(last?.let { "%.2f".format(java.util.Locale.UK, it) } ?: "") }
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss, containerColor = th.panel) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            T("$name today", 19.sp, th.fg, weight = FontWeight.SemiBold, center = true)
            BasicTextField(
                value = txt, onValueChange = { v -> txt = v.replace(',', '.').filter { it.isDigit() || it == '.' }.take(12) }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                textStyle = TextStyle(fontFamily = GSans, fontSize = 32.sp, fontWeight = FontWeight.Bold, color = th.fg, textAlign = androidx.compose.ui.text.style.TextAlign.Center),
                cursorBrush = SolidColor(th.fg),
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(lerp(th.panel, th.fg, 0.06f)).padding(14.dp),
            )
            T("Adds a row dated today in Notion.", 12.sp, th.muted)
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(th.tab[1]).tickable { txt.toDoubleOrNull()?.let(onSave) }.padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                T("Save", 16.sp, th.onTab, weight = FontWeight.SemiBold)
            }
            T("Cancel", 15.sp, th.muted, Modifier.clip(RoundedCornerShape(50)).tickable(onClick = onDismiss).padding(horizontal = 16.dp, vertical = 10.dp), weight = FontWeight.Medium)
        }
    }
}
