package uk.woozy.hq

import androidx.compose.ui.draw.blur
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import kotlinx.coroutines.launch
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Typography for the whole app: Google Sans (SIL Open Font License 1.1), bundled in res/font so it renders the same on any device.
 * Licence text: assets/licenses/GoogleSans-OFL.txt. Both themes use this one family.
 */
internal val GSans = FontFamily(
    Font(R.font.googlesans_regular, FontWeight.Normal),
    Font(R.font.googlesans_medium, FontWeight.Medium),
    Font(R.font.googlesans_semibold, FontWeight.SemiBold),
    Font(R.font.googlesans_bold, FontWeight.Bold),
)

/** App theme. "hq" follows the Lore Club HQ look; "frosted" matches the Frosted Glass widget pack. */
internal class Th(
    val dark: Boolean, val glass: Boolean,
    val bg: Color, val panel: Color, val fg: Color, val muted: Color, val hair: Color,
    val ok: Color, val warn: Color, val amber: Color,
    val tab: List<Color>, val onTab: Color,
    /** Flat surfaces: tonal panels with no outline or tint (the Woozy look). */
    val flat: Boolean = false,
)

internal val HQ = Th(
    dark = false, glass = false,
    bg = Color(0xFFFBF8F2), panel = Color(0xFFFFFFFF), fg = Color(0xFF1D1D1F), muted = Color(0xFF625E57),
    hair = Color(0x1A1D1D1F), ok = Color(0xFF3E7A4E), warn = Color(0xFFB3401A), amber = Color(0xFFA26A12),
    tab = listOf(Color(0xFF3F4250), Color(0xFFA63D6B), Color(0xFF2F5F8A), Color(0xFF4B4FA8), Color(0xFFA0522D)),
    onTab = Color.White,
)
internal val FROSTED = Th(
    dark = true, glass = true,
    bg = Color(0xFF2E2E2E), panel = Color(0x1FFFFFFF), fg = Color.White, muted = Color(0x8CFFFFFF), hair = Color(0x3AFFFFFF),
    ok = Color(0xFFB8E6C4), warn = Color(0xFFFFB4A0), amber = Color(0xFFFFD98A),
    tab = List(5) { Color.White }, onTab = Color(0xFF2E2E2E),
)
/** Woozy: the shared HQ and Fit look. Warm off-white or near-black, one green accent (deep green in light, lime in dark). */
internal val WOOZY = Th(
    dark = false, glass = false,
    bg = Color(0xFFF4F1EA), panel = Color(0xFFFFFFFF), fg = Color(0xFF141414), muted = Color(0xFF6B675F),
    hair = Color(0x1A141414), ok = Color(0xFF2D6A3A), warn = Color(0xFFB3401A), amber = Color(0xFFA26A12),
    tab = List(5) { Color(0xFF2D5A34) }, onTab = Color.White, flat = true,
)
internal val WOOZY_DARK = Th(
    dark = true, glass = false,
    bg = Color(0xFF0E0F0E), panel = Color(0xFF181A18), fg = Color(0xFFF2F1EC), muted = Color(0xFF9A9A92),
    hair = Color(0x1FFFFFFF), ok = Color(0xFF8FD18F), warn = Color(0xFFFF8A7A), amber = Color(0xFFE8C26A),
    tab = List(5) { Color(0xFFC8F25A) }, onTab = Color(0xFF10140A), flat = true,
)
/** Everfit's look, same values as Woozy Fit's Everfit scheme. */
internal val EVERFIT = Th(
    dark = false, glass = false,
    bg = Color(0xFFF6F7FC), panel = Color(0xFFFFFFFF), fg = Color(0xFF1C1D22), muted = Color(0xFF6B6F80),
    hair = Color(0x1A1C1D22), ok = Color(0xFF2E7D4F), warn = Color(0xFFB42318), amber = Color(0xFF9A6A14),
    tab = List(5) { Color(0xFF2355FB) }, onTab = Color.White,
)
internal val EVERFIT_DARK = Th(
    dark = true, glass = false,
    bg = Color(0xFF14151B), panel = Color(0xFF1F2129), fg = Color(0xFFF1F2F6), muted = Color(0xFFA0A4B5),
    hair = Color(0x24FFFFFF), ok = Color(0xFF6CC48D), warn = Color(0xFFFF8A7A), amber = Color(0xFFE8C26A),
    tab = List(5) { Color(0xFF6E8CFF) }, onTab = Color(0xFF0B1020),
)
internal val LocalTh = staticCompositionLocalOf { WOOZY }


/**
 * One type scale for both Woozy apps (Apple-style steps): 11 micro, 13 caption, 15 body, 17 headline, 20, 24, 28, 34,
 * then display sizes as given. Every size passed in snaps to the nearest step, so both apps share the same rhythm.
 */
internal fun snapType(size: TextUnit): TextUnit {
    if (!size.isSp) return size
    val v = size.value
    val s = when {
        v <= 11.5f -> 11f; v <= 13.9f -> 13f; v <= 15.9f -> 15f; v <= 18.5f -> 17f
        v <= 21.9f -> 20f; v <= 25.9f -> 24f; v <= 30.9f -> 28f; v <= 36.9f -> 34f; else -> v
    }
    return s.sp
}


/** Three weights per screen, Apple-style: Regular, Semibold, Bold. Medium and lighter fold into Regular. */
internal fun snapWeight(w: FontWeight): FontWeight = when {
    w.weight >= 650 -> FontWeight.Bold
    w.weight >= 550 -> FontWeight.SemiBold
    else -> FontWeight.Normal
}

@Composable
internal fun T(
    text: String, size: TextUnit, color: Color, modifier: Modifier = Modifier,
    weight: FontWeight = FontWeight.Normal, maxLines: Int = Int.MAX_VALUE, center: Boolean = false, caps: Boolean = false,
    tracking: TextUnit = TextUnit.Unspecified, italic: Boolean = false,
) {
    val th = LocalTh.current
    // Privacy mode: inside Private { }, any text with a figure in it is blurred (dots below Android 12); labels and charts stay.
    val hideIt = LocalHideText.current && text.any { it.isDigit() }
    val blurOk = android.os.Build.VERSION.SDK_INT >= 31
    val shown = if (hideIt && !blurOk) text.map { if (it.isDigit()) '\u2022' else it }.joinToString("") else text
    Text(
        if (caps && th.glass) shown.uppercase() else shown, modifier = if (hideIt && blurOk) modifier.blur(9.dp, androidx.compose.ui.draw.BlurredEdgeTreatment.Unbounded) else modifier, maxLines = maxLines, overflow = TextOverflow.Ellipsis,
        style = TextStyle(
            fontFamily = GSans, fontSize = snapType(size), color = color, fontWeight = snapWeight(weight), letterSpacing = tracking,
            fontStyle = if (italic) androidx.compose.ui.text.font.FontStyle.Italic else androidx.compose.ui.text.font.FontStyle.Normal,
            textAlign = if (center) TextAlign.Center else TextAlign.Start,
            fontFeatureSettings = "tnum", // tabular numerals so figures and times line up
        ),
    )
}

/** Card surface: Frosted = glass gradient + rim; HQ = white panel with a hairline, or a soft tint of the tab colour. */
@Composable
internal fun Modifier.card(r: Dp, tint: Color? = null): Modifier {
    val th = LocalTh.current
    // Woozy look: every page card shares the token radius (22dp), the same as Woozy Fit's cards.
    val shape = RoundedCornerShape(if (th.flat && r >= 14.dp) WoozyTokens.Radius.card else r)
    return if (th.flat) {
        this.clip(shape).background(th.panel)
    } else if (th.glass) {
        // Frosted glass scheme: solid crisp cards; glass stays on the navigation layer only.
        this.clip(shape).background(Color(0xFF3A3A3A)).border(1.dp, Color(0x1AFFFFFF), shape)
    } else {
        val m = this.clip(shape).background(if (tint != null) lerp(th.panel, tint, 0.12f) else th.panel)
        if (tint == null) m.border(1.dp, th.hair, shape) else m
    }
}


/** Colour schemes ported from the HQ artifact looks. Same font and layout, colours only. "hq" is the default (the artifact's Natural look). */
internal val EXTRA_THEMES: Map<String, Th> = mapOf(
    "colourful" to Th(dark = false, glass = false, bg = Color(0xFFFFF7EC), panel = Color(0xFFFFFFFF), fg = Color(0xFF1D1D1F), muted = Color(0xFF625E57), hair = Color(0x1F000000),
        ok = Color(0xFF1F8A57), warn = Color(0xFFC92A2A), amber = Color(0xFFB7791F),
        tab = listOf(Color(0xFF3F4250), Color(0xFFD6336C), Color(0xFF1C7ED6), Color(0xFF5C5FEF), Color(0xFFD9480F)), onTab = Color(0xFFFFFFFF)),
    "standard" to Th(dark = false, glass = false, bg = Color(0xFFF5F5F7), panel = Color(0xFFFFFFFF), fg = Color(0xFF1C1D22), muted = Color(0xFF5E616B), hair = Color(0x1F000000),
        ok = Color(0xFF2E7D4F), warn = Color(0xFFB42318), amber = Color(0xFF9A6A14),
        tab = listOf(Color(0xFF3F4250), Color(0xFF8A5470), Color(0xFF4A6A8A), Color(0xFF5A5E8C), Color(0xFF8E5C4B)), onTab = Color(0xFFFFFFFF)),
    "calm" to Th(dark = false, glass = false, bg = Color(0xFFF5F4F8), panel = Color(0xFFFFFFFF), fg = Color(0xFF2A2933), muted = Color(0xFF6B6978), hair = Color(0x1F000000),
        ok = Color(0xFF4F7A6A), warn = Color(0xFF9A4E4E), amber = Color(0xFF8A6F3A),
        tab = listOf(Color(0xFF5D5A7A), Color(0xFF8A6A80), Color(0xFF5F7790), Color(0xFF6A6894), Color(0xFF8A7070)), onTab = Color(0xFFFFFFFF)),
    "seventies" to Th(dark = false, glass = false, bg = Color(0xFFF2E6CC), panel = Color(0xFFFBF2DF), fg = Color(0xFF3A2718), muted = Color(0xFF6E5642), hair = Color(0x1F000000),
        ok = Color(0xFF5E6E2E), warn = Color(0xFFB4431F), amber = Color(0xFFA8741A),
        tab = listOf(Color(0xFF3A2718), Color(0xFFB23F35), Color(0xFF2F6B66), Color(0xFFB4511F), Color(0xFFD07A1F)), onTab = Color(0xFFFFFFFF)),
    "japandi" to Th(dark = false, glass = false, bg = Color(0xFFEEE7DA), panel = Color(0xFFF7F2E8), fg = Color(0xFF2A2521), muted = Color(0xFF6E655B), hair = Color(0x1F000000),
        ok = Color(0xFF6F7F5F), warn = Color(0xFFA8392F), amber = Color(0xFF8C6A3E),
        tab = listOf(Color(0xFF2A2521), Color(0xFFA0685E), Color(0xFF5E7280), Color(0xFF6F6A5E), Color(0xFFA9714F)), onTab = Color(0xFFFFFFFF)),
    "riviera" to Th(dark = false, glass = false, bg = Color(0xFFF3EDE1), panel = Color(0xFFFBF8F1), fg = Color(0xFF14233F), muted = Color(0xFF5A6273), hair = Color(0x1F000000),
        ok = Color(0xFF1F4A3A), warn = Color(0xFF8E2A2A), amber = Color(0xFF8A6A2E),
        tab = listOf(Color(0xFF14233F), Color(0xFF6E2E3E), Color(0xFF24476E), Color(0xFF14233F), Color(0xFF7A4A2A)), onTab = Color(0xFFFFFFFF)),
    "editorial" to Th(dark = false, glass = false, bg = Color(0xFFF3EFE6), panel = Color(0xFFFBF9F4), fg = Color(0xFF111111), muted = Color(0xFF57534C), hair = Color(0x1F000000),
        ok = Color(0xFF2F6B45), warn = Color(0xFFC8102E), amber = Color(0xFF9A6B12),
        tab = listOf(Color(0xFF111111), Color(0xFF111111), Color(0xFF111111), Color(0xFF111111), Color(0xFFC8102E)), onTab = Color(0xFFFFFFFF)),
    "notebook" to Th(dark = false, glass = false, bg = Color(0xFFF6F0E1), panel = Color(0xFFFFFDF6), fg = Color(0xFF2D3142), muted = Color(0xFF5F6274), hair = Color(0x1F000000),
        ok = Color(0xFF2E8A62), warn = Color(0xFFC2452E), amber = Color(0xFF8A6A12),
        tab = listOf(Color(0xFF2D3142), Color(0xFFC2457A), Color(0xFF2E7FB0), Color(0xFF3F63B0), Color(0xFFD0602A)), onTab = Color(0xFFFFFFFF)),
    "riso" to Th(dark = false, glass = false, bg = Color(0xFFF3EEE2), panel = Color(0xFFFFFBF2), fg = Color(0xFF1E1B3A), muted = Color(0xFF55506E), hair = Color(0x1F000000),
        ok = Color(0xFF00837F), warn = Color(0xFFD61F7A), amber = Color(0xFF8A6400),
        tab = listOf(Color(0xFF1E1B3A), Color(0xFFE0338E), Color(0xFF2D6FD6), Color(0xFF00837F), Color(0xFFE0338E)), onTab = Color(0xFFFFFFFF)),
    "solarpunk" to Th(dark = false, glass = false, bg = Color(0xFFEAF6E4), panel = Color(0xFFFFFFFF), fg = Color(0xFF1F3A24), muted = Color(0xFF557159), hair = Color(0x1F000000),
        ok = Color(0xFF2F8A3E), warn = Color(0xFFC2502E), amber = Color(0xFF9A7300),
        tab = listOf(Color(0xFF2F6B3A), Color(0xFFD06A7A), Color(0xFF2E86C1), Color(0xFF2F7A8A), Color(0xFFD98A1F)), onTab = Color(0xFFFFFFFF)),
    "bauhaus" to Th(dark = false, glass = false, bg = Color(0xFFF1EDE2), panel = Color(0xFFFBF9F3), fg = Color(0xFF111111), muted = Color(0xFF4A4740), hair = Color(0x1F000000),
        ok = Color(0xFF1F4FC1), warn = Color(0xFFD42A20), amber = Color(0xFF9A7400),
        tab = listOf(Color(0xFF111111), Color(0xFFD42A20), Color(0xFF1F4FC1), Color(0xFF1F4FC1), Color(0xFFD42A20)), onTab = Color(0xFFFFFFFF)),
    "chrome" to Th(dark = false, glass = false, bg = Color(0xFFE9E4FB), panel = Color(0xB3FFFFFF), fg = Color(0xFF262046), muted = Color(0xFF5E5884), hair = Color(0x1F000000),
        ok = Color(0xFF2E9C7A), warn = Color(0xFFC2366B), amber = Color(0xFF8A6A12),
        tab = listOf(Color(0xFF6A4CF5), Color(0xFFE0559A), Color(0xFF3A86E8), Color(0xFF6A4CF5), Color(0xFFE0559A)), onTab = Color(0xFFFFFFFF)),
    "digital" to Th(dark = true, glass = false, bg = Color(0xFF0F1320), panel = Color(0xFF171C2E), fg = Color(0xFFEEF1F8), muted = Color(0xFFA3ACC2), hair = Color(0x1FFFFFFF),
        ok = Color(0xFF5BE0A3), warn = Color(0xFFFF8A65), amber = Color(0xFFFFD166),
        tab = listOf(Color(0xFFC9D1E6), Color(0xFFFF8FBF), Color(0xFF6FB2FF), Color(0xFFA5A8FF), Color(0xFFFF9F6B)), onTab = Color(0xFF0F1320)),
    "noir" to Th(dark = true, glass = false, bg = Color(0xFF0C0B0A), panel = Color(0xFF151412), fg = Color(0xFFF2ECDF), muted = Color(0xFFA69E8F), hair = Color(0x1FFFFFFF),
        ok = Color(0xFFA9BE8F), warn = Color(0xFFE0927A), amber = Color(0xFFD4B06A),
        tab = listOf(Color(0xFFD4B06A), Color(0xFFD9A3A0), Color(0xFFA9BBC8), Color(0xFFD4B06A), Color(0xFFD9A77A)), onTab = Color(0xFF0C0B0A)),
    "athletic" to Th(dark = true, glass = false, bg = Color(0xFF141414), panel = Color(0xFF1E1E1E), fg = Color(0xFFF2F2EE), muted = Color(0xFFA6A6A0), hair = Color(0x1FFFFFFF),
        ok = Color(0xFFC9DB6A), warn = Color(0xFFF07A5A), amber = Color(0xFFE8C26A),
        tab = listOf(Color(0xFFC9DB6A), Color(0xFFE8A4A4), Color(0xFF9FC9E0), Color(0xFFC9DB6A), Color(0xFFE8A46A)), onTab = Color(0xFF141414)),
    "arcade" to Th(dark = true, glass = false, bg = Color(0xFF120A26), panel = Color(0xFF1C1238), fg = Color(0xFFF1ECFF), muted = Color(0xFFB4A8D8), hair = Color(0x1FFFFFFF),
        ok = Color(0xFFA8FF3E), warn = Color(0xFFFF5C8A), amber = Color(0xFFFFD23E),
        tab = listOf(Color(0xFF3EE6FF), Color(0xFFFF3EC8), Color(0xFF3EE6FF), Color(0xFF3EE6FF), Color(0xFFFF3EC8)), onTab = Color(0xFF120A26)),
)
internal val THEME_NAMES: List<Pair<String, String>> = listOf("woozy" to "Woozy", "everfit" to "Everfit", "hq" to "Natural (HQ)", "frosted" to "Frosted glass") + listOf(
    "colourful" to "Colourful", "standard" to "Standard", "calm" to "Calm", "seventies" to "Seventies", "japandi" to "Japandi", "riviera" to "Riviera", "editorial" to "Editorial", "notebook" to "Notebook", "riso" to "Riso", "solarpunk" to "Solarpunk", "bauhaus" to "Bauhaus", "chrome" to "Chrome", "digital" to "Digital", "noir" to "Noir", "athletic" to "Athletic", "arcade" to "Arcade"
)
internal fun themeFor(id: String): Th = when (id) { "woozy" -> WOOZY; "hq" -> HQ; "everfit" -> EVERFIT; "frosted" -> FROSTED; else -> EXTRA_THEMES[id] ?: WOOZY }

/** Dark version of any light colour scheme: same accents (lightened), dark surfaces. */
internal fun darkOf(t: Th): Th {
    val bg = lerp(Color(0xFF0F1013), t.bg, 0.06f)
    return Th(
        dark = true, glass = false, bg = bg, panel = lerp(bg, Color.White, 0.08f), fg = Color(0xFFEDEDED), muted = Color(0xFFA9A9AF),
        hair = Color(0x1FFFFFFF), ok = lerp(t.ok, Color.White, 0.35f), warn = lerp(t.warn, Color.White, 0.3f), amber = lerp(t.amber, Color.White, 0.3f),
        tab = t.tab.map { lerp(it, Color.White, 0.4f) }, onTab = bg,
    )
}

internal fun resolveTheme(id: String, appearance: String, systemDark: Boolean): Th {
    val base = themeFor(id)
    if (id == "woozy") return if (appearance == "dark" || (appearance == "system" && systemDark)) WOOZY_DARK else WOOZY
    if (id == "everfit") return if (appearance == "dark" || (appearance == "system" && systemDark)) EVERFIT_DARK else EVERFIT
    return if (!base.dark && (appearance == "dark" || (appearance == "system" && systemDark))) darkOf(base) else base
}

private val risen = HashSet<String>()

/** True inside a card of the rearrangeable grid, which rises in and scrolls away as a whole (so a Section inside skips its own). */
internal val LocalInCardGrid = androidx.compose.runtime.staticCompositionLocalOf { false }

/** Same entrance as Woozy Fit's cards: the first time a card shows in a session it rises into place on a spring. */
@Composable
internal fun Modifier.riseIn(id: String, index: Int = 0): Modifier {
    val reduce = rememberReduceMotion()
    val first = androidx.compose.runtime.remember(id) { !reduce && risen.add(id) }
    if (!first) return this
    val p = androidx.compose.runtime.remember(id) { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(id) {
        kotlinx.coroutines.delay(45L * index.coerceAtMost(8))
        p.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.78f, stiffness = 260f))
    }
    val dy = with(androidx.compose.ui.platform.LocalDensity.current) { 28.dp.toPx() }
    return this.graphicsLayer {
        val v = p.value
        alpha = v.coerceIn(0f, 1f); translationY = (1f - v) * dy
        val sc = 0.97f + 0.03f * v; scaleX = sc; scaleY = sc
    }
}

/** Woozy Fit's RollingNumber in HQ's text style: changed digits roll up (number grew) or down (shrank) on a spring. */
@Composable
internal fun RollingT(text: String, size: TextUnit, color: Color, modifier: Modifier = Modifier, weight: FontWeight = FontWeight.Normal) {
    if (rememberReduceMotion()) { T(text, size, color, modifier, weight = weight); return }
    // Roll up from zero the first time this number shows in a session, as in Woozy Fit.
    val site = androidx.compose.runtime.currentCompositeKeyHash
    var intro by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(text.any { it in '1'..'9' } && rolledIn.add(site)) }
    androidx.compose.runtime.LaunchedEffect(Unit) { if (intro) { kotlinx.coroutines.delay(160); intro = false } }
    val text = if (intro) text.map { if (it.isDigit()) '0' else it }.joinToString("") else text
    var last by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(text) }
    val up = (text.filter { it.isDigit() }.toLongOrNull() ?: 0L) >= (last.filter { it.isDigit() }.toLongOrNull() ?: 0L)
    androidx.compose.runtime.SideEffect { last = text }
    androidx.compose.foundation.layout.Row(modifier) {
        val width = text.length
        text.forEachIndexed { i, ch ->
            androidx.compose.runtime.key(width - i) {
                androidx.compose.animation.AnimatedContent(
                    targetState = ch,
                    transitionSpec = {
                        val s = androidx.compose.animation.core.spring<androidx.compose.ui.unit.IntOffset>(dampingRatio = 0.72f, stiffness = 420f)
                        if (!initialState.isDigit() || !targetState.isDigit()) androidx.compose.animation.fadeIn() togetherWith androidx.compose.animation.fadeOut()
                        else (androidx.compose.animation.slideInVertically(s) { h -> if (up) h else -h } + androidx.compose.animation.fadeIn())
                            .togetherWith(androidx.compose.animation.slideOutVertically(s) { h -> if (up) -h else h } + androidx.compose.animation.fadeOut())
                    },
                    label = "digit",
                ) { c -> T(c.toString(), size, color, weight = weight) }
            }
        }
    }
}


private val rolledIn = HashSet<Int>()

/** Same as Woozy Fit: a card leaving the top of the screen shrinks a touch, drifts with the scroll and fades. */
@Composable
internal fun Modifier.scrollAway(depth: Float = 0.08f): Modifier {
    if (rememberReduceMotion()) return this
    val top = with(androidx.compose.ui.platform.LocalDensity.current) {
        androidx.compose.foundation.layout.WindowInsets.statusBars.getTop(this).toFloat() + 8.dp.toPx()
    }
    val p = androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    return this
        .onGloballyPositioned { lc -> p.floatValue = ((top - lc.positionInWindow().y) / lc.size.height.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f) }
        .graphicsLayer {
            val v = p.floatValue
            if (v > 0f) {
                val sc = 1f - depth * v
                scaleX = sc; scaleY = sc
                // Shrinks towards its top edge and fades as it leaves, without moving down into the card below.
                alpha = 1f - (v / 0.8f).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)
            }
        }
}


/** Woozy Fit's TabTopBar in HQ's style: a small centred title slides down once the page has scrolled past its header. */
@Composable
internal fun TabTopBar(title: String, scroll: androidx.compose.foundation.ScrollState, modifier: Modifier = Modifier) {
    val th = LocalTh.current
    val px = with(androidx.compose.ui.platform.LocalDensity.current) { 56.dp.toPx() }
    androidx.compose.animation.AnimatedVisibility(
        visible = scroll.value > px, modifier = modifier,
        enter = androidx.compose.animation.slideInVertically(androidx.compose.animation.core.spring(dampingRatio = 0.85f, stiffness = 500f)) { -it / 2 } + androidx.compose.animation.fadeIn(),
        exit = androidx.compose.animation.slideOutVertically(androidx.compose.animation.core.tween(160)) { -it / 2 } + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(140)),
    ) {
        // Solid page colour behind the clock and title so nothing scrolls through it, then a short soft fade.
        androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth()) {
            androidx.compose.foundation.layout.Box(
                Modifier.fillMaxWidth().background(th.bg).statusBarsPadding().padding(top = 6.dp, bottom = 10.dp),
                contentAlignment = androidx.compose.ui.Alignment.Center,
            ) { T(title, 16.sp, th.fg, weight = FontWeight.SemiBold, maxLines = 1) }
            androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().height(20.dp).background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(th.bg, th.bg.copy(alpha = 0f)))))
        }
    }
}


/**
 * Woozy Fit's DragSegments: a row of segments with one thumb, worked like the nav pill. Tap a segment, or hold the
 * thumb and slide it; it follows the finger, ticks as it crosses each segment and springs into place on release.
 */
@Composable
internal fun DragSegments(
    count: Int,
    selected: Int,
    onSelect: (Int) -> Unit,
    track: Color,
    thumb: Color,
    modifier: Modifier = Modifier,
    label: @Composable (index: Int, on: Boolean) -> Unit,
) {
    val view = androidx.compose.ui.platform.LocalView.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val pos = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(selected.toFloat()) }
    var dragging by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val curSelected by androidx.compose.runtime.rememberUpdatedState(selected)
    val curOnSelect by androidx.compose.runtime.rememberUpdatedState(onSelect)
    val spec = androidx.compose.animation.core.spring<Float>(dampingRatio = 0.8f, stiffness = 520f)
    androidx.compose.runtime.LaunchedEffect(selected) { if (!dragging) pos.animateTo(selected.toFloat(), spec) }
    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(50)).background(track).padding(4.dp),
    ) {
        val seg = maxWidth / count
        val segPx = with(androidx.compose.ui.platform.LocalDensity.current) { seg.toPx() }
        val shown = kotlin.math.round(pos.value).toInt().coerceIn(0, count - 1)
        androidx.compose.foundation.layout.Box(
            Modifier.offset(x = seg * pos.value).width(seg).fillMaxHeight().clip(RoundedCornerShape(50)).background(thumb),
        )
        androidx.compose.foundation.layout.Row(
            Modifier.fillMaxSize().pointerInput(count, segPx) {
                var last = -1
                detectHorizontalDragGestures(
                    onDragStart = { dragging = true; last = kotlin.math.round(pos.value).toInt() },
                    onDragEnd = {
                        val to = kotlin.math.round(pos.value).toInt().coerceIn(0, count - 1)
                        dragging = false
                        scope.launch { pos.animateTo(to.toFloat(), spec) }
                        if (to != curSelected) curOnSelect(to)
                    },
                    onDragCancel = { dragging = false; scope.launch { pos.animateTo(curSelected.toFloat(), spec) } },
                ) { change, dx ->
                    change.consume()
                    val next = (pos.value + dx / segPx).coerceIn(0f, (count - 1).toFloat())
                    scope.launch { pos.snapTo(next) }
                    val idx = kotlin.math.round(next).toInt()
                    if (idx != last) { last = idx; crispTick(view) }
                }
            },
        ) {
            for (i in 0 until count) {
                androidx.compose.foundation.layout.Box(
                    Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(50))
                        .tickable(role = androidx.compose.ui.semantics.Role.RadioButton) { if (i != selected) onSelect(i) }
                        .semantics { this.selected = i == selected },
                    contentAlignment = androidx.compose.ui.Alignment.Center,
                ) { label(i, i == shown) }
            }
        }
    }
}


// GymMane's page change, the same numbers as Woozy Fit's HqFitRoot: the old page fades out first (about 110 ms) while
// shrinking a touch, then the new one fades in from a small shift and a 3% zoom. Between tabs the shift is sideways
// towards the tab you picked; opening or closing a page it is a short rise or drop.
private val gmEase = androidx.compose.animation.core.CubicBezierEasing(0.215f, 0.61f, 0.355f, 1f)
internal fun pageEnter(dir: Int, side: Boolean = true): androidx.compose.animation.EnterTransition {
    val spec = androidx.compose.animation.core.tween<androidx.compose.ui.unit.IntOffset>(240, delayMillis = 40, easing = gmEase)
    val move = if (side) androidx.compose.animation.slideInHorizontally(spec) { w -> dir * w / 15 }
    else androidx.compose.animation.slideInVertically(spec) { h -> dir * h / 40 }
    // Move and fade only: scaling a whole page re-draws every card (and its glass) each frame, which is what made
    // page changes stutter. Same in Woozy Fit and on the desktop.
    val fade = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220, delayMillis = 40, easing = gmEase))
    // Reduce effects: pages fade only.
    return if (ReduceEffects.on) fade else move + fade
}
internal fun pageExit(dir: Int, side: Boolean = true): androidx.compose.animation.ExitTransition {
    val spec = androidx.compose.animation.core.tween<androidx.compose.ui.unit.IntOffset>(140, easing = androidx.compose.animation.core.FastOutLinearInEasing)
    val move = if (side) androidx.compose.animation.slideOutHorizontally(spec) { w -> -dir * w / 22 }
    else androidx.compose.animation.slideOutVertically(spec) { h -> -dir * h / 110 }
    val fade = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(100))
    return if (ReduceEffects.on) fade else move + fade
}
