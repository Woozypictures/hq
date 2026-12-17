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
import kotlin.math.roundToInt

/** Notion > Life > Apartment > HQ Apartment model: one JSON code block with the purchase and running figures. */
const val APARTMENT_MODEL_PAGE = "4374afc93b0081f99a44e906753f7c97"

/**
 * The flat's money, worked out the same way as Apartment_Dashboard_v21 (Inputs and Calculations tabs): mortgage by
 * PMT, council tax with the single-person discount, the lodger's bills share, housing ratio bands, a rate stress test
 * and a month-by-month bills forecast with seasonal heating and electricity.
 */
class AptModel(val o: JSONObject) {
    fun d(k: String) = o.optDouble(k, 0.0)
    private fun pairs(k: String): List<Pair<String, Double>> = o.optJSONArray(k)?.let { a -> (0 until a.length()).mapNotNull { i -> a.optJSONArray(i)?.let { it.optString(0) to it.optDouble(1, 0.0) } } }.orEmpty()
    val personal get() = pairs("personal")
    val upfront get() = pairs("upfront")
    val savings get() = pairs("savings")
    val lodger: JSONObject get() = o.optJSONObject("lodger") ?: JSONObject()
    val lodgerOn get() = lodger.optBoolean("on", true)
    val loan get() = d("price") - d("deposit")
    fun payment(rate: Double): Double {
        val r = rate / 12; val n = d("termYears") * 12
        return if (r == 0.0) loan / n else (loan * r / (1 - (1 + r).pow(-n))).roundToInt().toDouble()
    }
    val mortgage get() = payment(d("rate"))
    val service get() = (d("serviceChargeYear") / 12).roundToInt().toDouble()
    val ground get() = (d("groundRentYear") / 12).roundToInt().toDouble()
    val council get() = (d("councilYear") / 12).roundToInt() * (1 - d("singleDiscount"))
    val utilities get() = d("gas") + d("electric") + d("water")
    /** Mortgage, service charge, ground rent, parking, council tax, insurance, cleaner, maintenance, utilities, broadband. */
    val running get() = (mortgage + service + ground + d("parking") + council + d("insurance") + d("cleaner") + d("maintenance") + utilities + d("broadband")).roundToInt().toDouble()
    val other get() = personal.sumOf { it.second }.roundToInt().toDouble()
    val billsShare get() = ((utilities + d("broadband") + d("insurance")) * lodger.optDouble("utilShare", 0.5) + lodger.optDouble("parking", 0.0) + 0.5 * council).roundToInt().toDouble()
    val lodgerTotal get() = if (lodgerOn) lodger.optDouble("rent", 0.0) + billsShare + lodger.optDouble("parking", 0.0) else 0.0
    val takeHome get() = d("takeHome")
    val net get() = running + other - lodgerTotal
    val surplus get() = takeHome - net
    fun ratio(runningCost: Double = running) = if (takeHome > 0) (runningCost - lodgerTotal) / takeHome else 0.0
    fun status(ratio: Double, left: Double): String {
        val lim = o.optJSONObject("limits")
        return when {
            left <= 0 -> "Cash negative"
            ratio <= (lim?.optDouble("comfort", 0.3) ?: 0.3) -> "Comfortable"
            ratio <= (lim?.optDouble("stretch", 0.45) ?: 0.45) -> "Stretch"
            else -> "Risky"
        }
    }
    val upfrontTotal get() = d("deposit") + upfront.sumOf { it.second }
    val saved get() = savings.sumOf { it.second }

    /** Each month's bills: fixed housing costs, council tax over [councilMonths] (none in Feb and Mar when 10), seasonal energy. */
    fun months(): List<Double> {
        val elec = o.optJSONArray("seasonElec"); val heat = o.optJSONArray("seasonHeat")
        val cm = o.optInt("councilMonths", 10)
        val councilYear = d("councilYear") * (1 - d("singleDiscount"))
        return (0 until 12).map { m ->
            val ct = if (cm >= 12) councilYear / 12 else if (m == 1 || m == 2) 0.0 else councilYear / cm
            mortgage + service + d("insurance") + d("maintenance") + d("parking") + ground + ct +
                d("electric") * (elec?.optDouble(m, 1.0) ?: 1.0) + d("gas") * (heat?.optDouble(m, 1.0) ?: 1.0) + d("water") + d("broadband")
        }
    }

    fun with(k: String, v: Double) = AptModel(JSONObject(o.toString()).put(k, v))
    fun withPair(list: String, i: Int, v: Double) = AptModel(JSONObject(o.toString()).also { j -> j.optJSONArray(list)?.optJSONArray(i)?.put(1, v) })
    fun withLodger(k: String, v: Any) = AptModel(JSONObject(o.toString()).also { j -> (j.optJSONObject("lodger") ?: JSONObject().also { j.put("lodger", it) }).put(k, v) })
}

private fun gbp0(v: Double) = (if (v < 0) "-" else "") + "£" + "%,.0f".format(java.util.Locale.UK, kotlin.math.abs(v))
private fun pct(v: Double) = "%.1f%%".format(java.util.Locale.UK, v * 100)

/** One editable figure: the field to change in the model, its label and value. */
private data class Edit(val label: String, val value: Double, val apply: (AptModel, Double) -> AptModel)

/** Life > Apartment: the whole dashboard, every figure tappable to change, saved to Notion in the background. */
@Composable
internal fun ApartmentPage(model: AptModel?, err: String?, tc: Color, onSave: (AptModel) -> Unit, actuals: @Composable () -> Unit) {
    val th = LocalTh.current
    var edit by remember { mutableStateOf<Edit?>(null) }
    err?.let { Section("Apartment") { Panel { Muted(it) } } }
    if (model == null) { if (err == null) Section("Apartment") { Panel { SkeletonBlock(th.fg.copy(alpha = 0.10f), lines = 3) } }; return }
    val m = model
    val ratio = m.ratio()
    val status = m.status(ratio, m.surplus)
    val statusCol = when (status) { "Comfortable" -> th.ok; "Stretch" -> th.tab[1]; else -> th.warn }

    // 1. The answer first: what is left each month, and how stretched the flat makes you.
    Column(Modifier.fillMaxWidth().card(22.dp).padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        T("Left each month", 13.sp, th.muted, weight = FontWeight.Medium)
        T(gbp0(m.surplus), 44.sp, th.fg, weight = FontWeight.Bold, tracking = (-1).sp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.clip(RoundedCornerShape(50)).background(statusCol.copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 4.dp)) { T(status, 13.sp, statusCol, weight = FontWeight.SemiBold) }
            T("Housing ratio ${pct(ratio)}", 13.sp, th.muted)
        }
        // The ratio on a scale with the comfortable and stretch limits marked.
        val lim = m.o.optJSONObject("limits")
        val comfort = lim?.optDouble("comfort", 0.3) ?: 0.3; val stretch = lim?.optDouble("stretch", 0.45) ?: 0.45
        Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)).background(lerp(th.panel, th.fg, 0.08f))) {
            Box(Modifier.fillMaxWidth((ratio / 0.6).toFloat().coerceIn(0f, 1f)).fillMaxHeight().clip(RoundedCornerShape(50)).background(statusCol))
        }
        Row(Modifier.fillMaxWidth()) {
            T("0%", 11.sp, th.muted, Modifier.weight(1f))
            T("Comfortable to ${(comfort * 100).roundToInt()}%, stretch to ${(stretch * 100).roundToInt()}%", 11.sp, th.muted)
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AptTile("Take-home", gbp0(m.takeHome), "a month", Modifier.weight(1f)) { edit = Edit("Take-home pay", m.takeHome) { a, v -> a.with("takeHome", v) } }
        AptTile("Flat costs", gbp0(m.running), "running a month", Modifier.weight(1f), null)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AptTile("Lodger pays", gbp0(m.lodgerTotal), if (m.lodgerOn) "rent and bills" else "no lodger", Modifier.weight(1f), null)
        AptTile("Your cost", gbp0(m.net), "after the lodger", Modifier.weight(1f), null)
    }

    // 2. Where the money goes: every line as a bar of take-home pay. Tap a line to change it.
    Section("Monthly costs") {
        Column(Modifier.fillMaxWidth().card(18.dp).padding(vertical = 6.dp)) {
            val lines = listOf(
                Triple("Mortgage", m.mortgage, null),
                Triple("Service charge", m.service, Edit("Service charge a year", m.d("serviceChargeYear")) { a, v -> a.with("serviceChargeYear", v) }),
                Triple("Council tax", m.council, Edit("Council tax a year (band)", m.d("councilYear")) { a, v -> a.with("councilYear", v) }),
                Triple("Insurance", m.d("insurance"), Edit("Insurance a month", m.d("insurance")) { a, v -> a.with("insurance", v) }),
                Triple("Gas and heating", m.d("gas"), Edit("Gas a month", m.d("gas")) { a, v -> a.with("gas", v) }),
                Triple("Electricity", m.d("electric"), Edit("Electricity a month", m.d("electric")) { a, v -> a.with("electric", v) }),
                Triple("Water", m.d("water"), Edit("Water a month", m.d("water")) { a, v -> a.with("water", v) }),
                Triple("Broadband", m.d("broadband"), Edit("Broadband a month", m.d("broadband")) { a, v -> a.with("broadband", v) }),
                Triple("Maintenance", m.d("maintenance"), Edit("Maintenance reserve a month", m.d("maintenance")) { a, v -> a.with("maintenance", v) }),
            ) + m.personal.mapIndexed { i, (n, v) -> Triple(n, v, Edit(n, v) { a, x -> a.withPair("personal", i, x) }) }
            val top = lines.maxOf { it.second }.coerceAtLeast(1.0)
            lines.filter { it.second > 0 || it.third != null }.forEach { (label, v, e) ->
                Column(
                    Modifier.fillMaxWidth().then(if (e != null) Modifier.tickable(onClickLabel = "Change $label") { edit = e } else Modifier).padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Row(Modifier.fillMaxWidth()) {
                        T(label, 14.sp, th.fg, Modifier.weight(1f), weight = FontWeight.Medium)
                        T(gbp0(v), 14.sp, th.fg, weight = FontWeight.SemiBold)
                        T(if (m.takeHome > 0) "  " + "%.0f%%".format(v / m.takeHome * 100) else "", 12.sp, th.muted, Modifier.width(44.dp), center = false)
                    }
                    SquareBar((v / top).toFloat(), tc)
                }
            }
        }
    }

    // 3. Lodger: what they pay and how it compares with rooms nearby.
    Section("Lodger") {
        Column(Modifier.fillMaxWidth().card(18.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                T("Lodger in Bedroom 2", 15.sp, th.fg, Modifier.weight(1f), weight = FontWeight.Medium)
                HapticSwitch(checked = m.lodgerOn, onCheckedChange = { onSave(m.withLodger("on", it)) })
            }
            if (m.lodgerOn) {
                val rent = m.lodger.optDouble("rent", 0.0)
                AptLine("Room rent", gbp0(rent)) { edit = Edit("Room rent a month", rent) { a, v -> a.withLodger("rent", v) } }
                AptLine("Share of bills", gbp0(m.billsShare), null)
                AptLine("Total each month", gbp0(m.lodgerTotal), null)
                val med = m.d("benchMedian")
                if (med > 0) {
                    val where = if (rent < med * 0.9) "below" else if (rent <= med * 1.1) "in line with" else "above"
                    T("Rent is $where the local median of ${gbp0(med)} for a room in Maidenhead.", 12.sp, th.muted)
                }
            }
        }
    }

    // 4. Bills through the year: heating and electricity rise in winter; council tax skips February and March.
    Section("Bills by month") {
        val months = m.months()
        val hi = months.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
        Column(Modifier.fillMaxWidth().card(18.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
                val now = java.time.LocalDate.now().monthValue - 1
                months.forEachIndexed { i, v ->
                    Box(Modifier.weight(1f).fillMaxHeight((v / hi).toFloat().coerceIn(0.05f, 1f)).clip(RoundedCornerShape(4.dp)).background(if (i == now) tc else tc.copy(alpha = 0.35f)))
                }
            }
            Row(Modifier.fillMaxWidth()) { "JFMAMJJASOND".forEach { T(it.toString(), 11.sp, th.muted, Modifier.weight(1f), center = true) } }
            T("Year ${gbp0(months.sum())}, highest ${gbp0(months.max())} in ${listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")[months.indexOf(months.max())]}", 12.sp, th.muted)
        }
    }

    // 5. If rates rise.
    Section("If rates rise") {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(0.0, 0.01, 0.02).forEach { up ->
                val pay = m.payment(m.d("rate") + up)
                val run = m.running - m.mortgage + pay
                val left = m.takeHome - (run + m.other - m.lodgerTotal)
                val r = m.ratio(run)
                AptTile(if (up == 0.0) "Now ${"%.2f".format(m.d("rate") * 100)}%" else "+${(up * 100).toInt()}%", gbp0(pay), "${gbp0(left)} left · ${m.status(r, left)}", Modifier.weight(1f), null)
            }
        }
    }

    // 6. The purchase: cash needed and saved.
    Section("Buying") {
        Column(Modifier.fillMaxWidth().card(18.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AptLine("Price", gbp0(m.d("price"))) { edit = Edit("Price", m.d("price")) { a, v -> a.with("price", v) } }
            AptLine("Deposit", gbp0(m.d("deposit")) + "  (" + "%.0f".format(m.d("deposit") / m.d("price").coerceAtLeast(1.0) * 100) + "%)") { edit = Edit("Deposit", m.d("deposit")) { a, v -> a.with("deposit", v) } }
            AptLine("Mortgage", gbp0(m.loan) + " at ${"%.2f".format(m.d("rate") * 100)}%, ${m.d("termYears").toInt()} years") { edit = Edit("Interest rate (%)", m.d("rate") * 100) { a, v -> a.with("rate", v / 100) } }
            m.upfront.forEachIndexed { i, (n, v) -> AptLine(n, gbp0(v)) { edit = Edit(n, v) { a, x -> a.withPair("upfront", i, x) } } }
            AptLine("Cash needed", gbp0(m.upfrontTotal), null)
            AptLine("Saved", gbp0(m.saved), null)
            val gap = m.upfrontTotal - m.saved
            T(if (gap > 0) "${gbp0(gap)} still to save." else "${gbp0(-gap)} ahead of what is needed.", 13.sp, if (gap > 0) th.warn else th.ok, weight = FontWeight.Medium)
        }
    }

    actuals()

    edit?.let { e -> AptEditSheet(e, onDismiss = { edit = null }) { v -> edit = null; onSave(e.apply(m, v)) } }
}

/** KWGT-style square bar, filled smoothly: small squares with the filled part in the tab colour. */
@Composable
internal fun SquareBar(frac: Float, color: Color, modifier: Modifier = Modifier) {
    val th = LocalTh.current
    val f by androidx.compose.animation.core.animateFloatAsState(frac.coerceIn(0f, 1f), androidx.compose.animation.core.tween(700, easing = androidx.compose.animation.core.FastOutSlowInEasing), label = "bar")
    androidx.compose.foundation.Canvas(modifier.fillMaxWidth().height(8.dp)) {
        val gap = 2.dp.toPx(); val w = 4.dp.toPx()
        val n = ((size.width + gap) / (w + gap)).toInt().coerceAtLeast(1)
        val step = size.width / n
        for (i in 0 until n) {
            val x = i * step
            val fill = ((f * n) - i).coerceIn(0f, 1f)
            val r = androidx.compose.ui.geometry.CornerRadius(1.5.dp.toPx())
            drawRoundRect(th.fg.copy(alpha = 0.10f), androidx.compose.ui.geometry.Offset(x, 0f), androidx.compose.ui.geometry.Size(step - gap, size.height), r)
            if (fill > 0f) drawRoundRect(color.copy(alpha = 0.35f + 0.65f * fill), androidx.compose.ui.geometry.Offset(x, 0f), androidx.compose.ui.geometry.Size(step - gap, size.height), r)
        }
    }
}

@Composable
private fun AptTile(label: String, value: String, sub: String, modifier: Modifier, onClick: (() -> Unit)?) {
    val th = LocalTh.current
    Column(modifier.card(16.dp).then(if (onClick != null) Modifier.pressable(onClick = onClick).semantics { onClick(label = "Change $label", action = null) } else Modifier).padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        T(label, 13.sp, th.muted, maxLines = 1)
        T(value, 22.sp, th.fg, weight = FontWeight.Bold, maxLines = 1)
        T(sub, 12.sp, th.muted, maxLines = 2)
    }
}

@Composable
private fun AptLine(label: String, value: String, onClick: (() -> Unit)?) {
    val th = LocalTh.current
    Row(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clip(RoundedCornerShape(8.dp)).tickable(onClickLabel = "Change $label", onClick = onClick) else Modifier).padding(vertical = 2.dp)) {
        T(label, 14.sp, th.muted, Modifier.weight(1f))
        T(value, 14.sp, th.fg, weight = FontWeight.SemiBold)
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun AptEditSheet(e: Edit, onDismiss: () -> Unit, onSave: (Double) -> Unit) {
    val th = LocalTh.current
    var txt by remember(e) { mutableStateOf(if (e.value % 1.0 == 0.0) e.value.toInt().toString() else "%.2f".format(e.value)) }
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss, containerColor = th.panel) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            T(e.label, 19.sp, th.fg, weight = FontWeight.SemiBold, center = true)
            BasicTextField(
                value = txt, onValueChange = { n -> txt = n.replace(',', '.').filter { it.isDigit() || it == '.' }.take(10) }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                textStyle = TextStyle(fontFamily = GSans, fontSize = 32.sp, fontWeight = FontWeight.Bold, color = th.fg, textAlign = androidx.compose.ui.text.style.TextAlign.Center),
                cursorBrush = SolidColor(th.fg),
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(lerp(th.panel, th.fg, 0.06f)).padding(14.dp),
            )
            T("Saved to Notion in the background.", 12.sp, th.muted)
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(th.tab[1]).tickable { txt.toDoubleOrNull()?.let(onSave) }.padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                T("Save", 16.sp, th.onTab, weight = FontWeight.SemiBold)
            }
            T("Cancel", 15.sp, th.muted, Modifier.clip(RoundedCornerShape(50)).tickable(onClick = onDismiss).padding(horizontal = 16.dp, vertical = 10.dp), weight = FontWeight.Medium)
        }
    }
}
