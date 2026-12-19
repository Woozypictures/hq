package uk.woozy.hq
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.onPlaced

import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.role
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import android.os.Build
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import kotlin.math.roundToInt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import androidx.compose.ui.node.currentValueOf

/*
 * Woozy glass: the shared floating frosted-glass navigation, one spec used by both HQ and Woozy Fit.
 * This file is kept identical in both repos apart from the package line. Change both together.
 *
 * Real backdrop blur: the screen content is recorded into a GraphicsLayer ([GlassBackdrop]). Each glass
 * surface draws a copy of that layer, shifted so it lines up with the screen, through a blur render effect,
 * then lays a translucent tint and a hairline rim on top. Needs Android 12 (API 31) for the blur; older
 * phones get the same tint with no blur (a little more opaque so text stays readable).
 */

/** Space the floating nav occupies at the bottom of a screen, so scrolling content can leave room for it. */
val LocalGlassInset = staticCompositionLocalOf { 0.dp }

val GlassNavHeight = 64.dp
val GlassNavLift = 12.dp

@Immutable
class GlassStyle(
    val tint: Color,
    val tintNoBlur: Color,
    val rim: Color,
    val capsule: Color,
    val ink: Color,
    val muted: Color,
    val shadow: Color,
    val outline: Color,
)

fun glassStyle(dark: Boolean, ink: Color, muted: Color): GlassStyle = if (dark) {
    GlassStyle(
        tint = WoozyTokens.Glass.tintDark, tintNoBlur = WoozyTokens.Glass.fallbackDark,
        rim = Color.White.copy(alpha = 0.14f), capsule = Color.White.copy(alpha = 0.14f),
        ink = ink, muted = muted, shadow = Color.Black.copy(alpha = 0.50f), outline = Color.White.copy(alpha = 0.22f),
    )
} else {
    GlassStyle(
        tint = WoozyTokens.Glass.tintLight, tintNoBlur = WoozyTokens.Glass.fallbackLight,
        rim = Color.White.copy(alpha = 0.70f), capsule = Color(0xFF1D1D1F).copy(alpha = 0.075f),
        ink = ink, muted = muted, shadow = Color.Black.copy(alpha = 0.26f), outline = Color.Black.copy(alpha = 0.07f),
    )
}

/**
 * Pixel-snapped rim widths. An edge stroke is centred on the clip, so only its inner half shows: snap it to an even
 * pixel count so the visible half is a whole pixel (crisp at 1x, 2x, 3x and the S25's 3.5x, never a soft 1.75px).
 */
internal fun crispEdge(px: Float): Float = (kotlin.math.round(px / 2f) * 2f).coerceAtLeast(2f)
/** A free-standing line snapped to whole pixels, at least one. */
internal fun crispLine(px: Float): Float = kotlin.math.round(px).coerceAtLeast(1f)

/** What the glass looks at. Wrap the screen content in [glassSource]; surfaces then blur what is behind them. */
class GlassBackdrop internal constructor(internal val layer: GraphicsLayer) {
    internal var origin by mutableStateOf(Offset.Zero)
}

@Composable
fun rememberGlassBackdrop(): GlassBackdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { GlassBackdrop(layer) }
}

/** Mark the content that should show through the glass. Draws normally as well as recording itself. */
fun Modifier.glassSource(backdrop: GlassBackdrop): Modifier = this
    .onGloballyPositioned { backdrop.origin = it.positionInRoot() }
    .drawWithContent {
        val self = this
        backdrop.layer.record { self.drawContent() }
        drawLayer(backdrop.layer)
    }

/**
 * The app's own "Reduce effects" (Appearance), shared by HQ, Woozy Fit and the desktop like the colour scheme:
 * the background lines stay still, glass is drawn solid without blur, and pages fade instead of sliding.
 * Each app sets [on] from its settings at start and whenever it changes.
 */
object ReduceEffects { var on by mutableStateOf(false) }

/**
 * True when the phone's "Remove animations" is on, or Reduce effects is: glass drops its glow and springs and uses
 * a thicker tint, and the moving parts keep still.
 */
@Composable
fun rememberReduceMotion(): Boolean {
    val context = androidx.compose.ui.platform.LocalContext.current
    val system = remember {
        runCatching { android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
    }
    return system || ReduceEffects.on
}

/** Fine film grain, made once and tiled: the matte, misty feel of frosted glass (also hides blur banding on OLED). */
private val grainShader: androidx.compose.ui.graphics.ShaderBrush by lazy {
    val n = 128
    val rnd = java.util.Random(7)
    val px = IntArray(n * n) { val v = rnd.nextInt(256); android.graphics.Color.argb(255, v, v, v) }
    val bmp = android.graphics.Bitmap.createBitmap(px, n, n, android.graphics.Bitmap.Config.ARGB_8888)
    androidx.compose.ui.graphics.ShaderBrush(androidx.compose.ui.graphics.ImageShader(bmp.asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
}

/**
 * A frosted glass surface in [shape], built in layers: blurred and colour-boosted backdrop, translucent tint,
 * fine grain, a soft specular edge (bright on top, fading down the sides), and a two-layer shadow. [blur] is in dp.
 */
@Composable
fun Modifier.glass(backdrop: GlassBackdrop, style: GlassStyle, shape: Shape, blur: Float = 22f): Modifier {
    val blurLayer = rememberGraphicsLayer()
    var pos by remember { mutableStateOf(Offset.Zero) }
    val canBlur = Build.VERSION.SDK_INT >= 31
    val reduce = rememberReduceMotion()
    val dark = style.tint.red < 0.5f
    return this
        .onGloballyPositioned { pos = it.positionInRoot() }
        .shadow(WoozyTokens.Glass.ambientBlur, shape, ambientColor = style.shadow.copy(alpha = style.shadow.alpha * 0.45f), spotColor = style.shadow.copy(alpha = style.shadow.alpha * 0.4f))
        // Three-layer depth: ambient (above), a key shadow dropped 3dp (light from above) and a tight contact shadow
        // that seats the glass on the page.
        // Key and contact shadows are rasterised once per size into a bitmap and then just drawn: a blurred
        // shadow layer re-rendered every frame of a 120Hz scroll was wasted GPU work for a shape that never changes.
        .drawWithCache {
            val key = WoozyTokens.Glass.keyBlur.toPx()
            val off = WoozyTokens.Glass.keyOffset.toPx()
            val pad = (key * 2 + off).toInt() + 2
            val w = size.width.toInt() + pad * 2
            val h = size.height.toInt() + pad * 2
            val bmp = if (w > 0 && h > 0 && size.width > 0f) {
                val b = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
                val cv = android.graphics.Canvas(b)
                cv.translate(pad.toFloat(), pad.toFloat())
                val path = androidx.compose.ui.graphics.Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }.asAndroidPath()
                val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.TRANSPARENT }
                paint.setShadowLayer(key, 0f, off, style.shadow.copy(alpha = style.shadow.alpha * 0.7f).toArgb())
                cv.drawPath(path, paint)
                paint.setShadowLayer(1.5.dp.toPx(), 0f, 0.5.dp.toPx(), style.shadow.copy(alpha = style.shadow.alpha * 0.55f).toArgb())
                cv.drawPath(path, paint)
                b.asImageBitmap()
            } else null
            onDrawBehind { if (bmp != null) drawImage(bmp, Offset(-pad.toFloat(), -pad.toFloat())) }
        }
        .clip(shape)
        .drawBehind {
            // Reduce effects: no live blur at all, the solid tint instead (cheaper to draw on every frame).
            val solid = ReduceEffects.on
            if (canBlur && !solid && size.width > 0f && size.height > 0f) drawBlurredBackdrop(blurLayer, backdrop, pos, (if (dark) blur + 4f else blur).dp.toPx(), saturate = true)
            val tint = if (!canBlur || solid) style.tintNoBlur else if (reduce) style.tintNoBlur.copy(alpha = 0.8f) else style.tint
            drawRect(tint)
            drawRect(grainShader, alpha = if (dark) WoozyTokens.Glass.grainDark else WoozyTokens.Glass.grainLight, blendMode = androidx.compose.ui.graphics.BlendMode.Overlay)
            // Soft top sheen: light falling into the glass from above, gone by 40% of the height.
            drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(0f to Color.White.copy(alpha = if (dark) 0.06f else 0.16f), 0.4f to Color.Transparent))
            // Specular edge: light catches the top rim and fades down the sides; a faint darker rim at the bottom.
            val outline = shape.createOutline(size, layoutDirection, this)
            drawOutline(
                outline,
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    0f to Color.White.copy(alpha = if (dark) 0.32f else 0.75f), 0.45f to Color.White.copy(alpha = if (dark) 0.06f else 0.12f),
                    1f to Color.Black.copy(alpha = if (dark) 0.25f else 0.06f),
                ),
                style = androidx.compose.ui.graphics.drawscope.Stroke(crispEdge(1.dp.toPx())),
            )
            // Inner rim highlight: a second, finer line 1dp inside the top edge, like light on a bevel.
            val i = kotlin.math.round(1.dp.toPx())
            if (size.width > i * 4 && size.height > i * 4) {
                val inner = shape.createOutline(androidx.compose.ui.geometry.Size(size.width - i * 2, size.height - i * 2), layoutDirection, this)
                translate(i, i) {
                    drawOutline(
                        inner,
                        androidx.compose.ui.graphics.Brush.verticalGradient(0f to Color.White.copy(alpha = if (dark) 0.14f else 0.45f), 0.3f to Color.Transparent, endY = size.height),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(crispLine(0.75.dp.toPx())),
                    )
                }
            }
        }
        .drawWithContent {
            drawContent()
            // Hairline that only shows along the lower half, so the top keeps its bright specular edge.
            drawOutline(
                shape.createOutline(size, layoutDirection, this),
                androidx.compose.ui.graphics.Brush.verticalGradient(0f to Color.Transparent, 0.5f to Color.Transparent, 1f to style.outline),
                style = androidx.compose.ui.graphics.drawscope.Stroke(crispEdge(1.dp.toPx())),
            )
        }
}

/** Solid version of the glass for surfaces that sit on other glass (menus, sheets): crisp, with the same rim and shadow. */
fun Modifier.solidGlass(style: GlassStyle, shape: Shape): Modifier = this
    .shadow(20.dp, shape, ambientColor = style.shadow.copy(alpha = style.shadow.alpha * 0.5f), spotColor = style.shadow.copy(alpha = style.shadow.alpha * 0.5f))
    .clip(shape)
    .background(style.tintNoBlur.copy(alpha = 0.97f))
    .drawBehind {
        val dark = style.tint.red < 0.5f
        drawOutline(
            shape.createOutline(size, layoutDirection, this),
            androidx.compose.ui.graphics.Brush.verticalGradient(0f to Color.White.copy(alpha = if (dark) 0.25f else 0.8f), 1f to Color.Black.copy(alpha = if (dark) 0.2f else 0.06f)),
            style = androidx.compose.ui.graphics.drawscope.Stroke(crispEdge(1.dp.toPx())),
        )
    }

/**
 * Bottom scroll edge: content dissolves into the page colour as it slides under the nav pill, so cards never look
 * clipped by the gesture bar. Place it just before the pill in the screen's Box.
 */
@Composable
fun GlassBottomFade(bg: Color, modifier: Modifier = Modifier) {
    val nb = androidx.compose.foundation.layout.WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Box(
        modifier.fillMaxWidth().height(nb + GlassNavHeight + GlassNavLift + 24.dp).background(
            androidx.compose.ui.graphics.Brush.verticalGradient(0f to Color.Transparent, 0.25f to bg.copy(alpha = 0.22f), 0.5f to bg.copy(alpha = 0.6f), 0.75f to bg.copy(alpha = 0.84f), 1f to bg.copy(alpha = 0.94f)),
        ),
    )
}

private val effectCache = HashMap<Long, androidx.compose.ui.graphics.RenderEffect>()

/** One blur (plus optional saturation) RenderEffect per radius, shared by every glass surface. Main thread only. */
private fun glassEffect(radiusPx: Float, saturate: Boolean): androidx.compose.ui.graphics.RenderEffect {
    val key = (radiusPx * 10f).toLong() * 2 + (if (saturate) 1 else 0)
    return effectCache.getOrPut(key) {
        if (saturate && Build.VERSION.SDK_INT >= 31) {
            val cm = android.graphics.ColorMatrix().apply { setSaturation(WoozyTokens.Glass.saturate) }
            android.graphics.RenderEffect.createChainEffect(
                android.graphics.RenderEffect.createColorFilterEffect(android.graphics.ColorMatrixColorFilter(cm)),
                android.graphics.RenderEffect.createBlurEffect(radiusPx, radiusPx, android.graphics.Shader.TileMode.DECAL),
            ).asComposeRenderEffect()
        } else BlurEffect(radiusPx, radiusPx, TileMode.Decal)
    }
}

/**
 * Draws the backdrop behind this surface, blurred (and with colour lifted when [saturate], so it glows through
 * instead of going grey). The copy is taken with a margin round the surface so text half under an edge is
 * blurred exactly like text in the middle.
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawBlurredBackdrop(
    blurLayer: GraphicsLayer, backdrop: GlassBackdrop, pos: Offset, radiusPx: Float, saturate: Boolean = false,
) {
    val m = (radiusPx * 2f).coerceAtLeast(1f)
    // The effect is built once per radius and reused: allocating a colour matrix and two RenderEffects every frame
    // (and re-setting the layer's effect, which invalidates its GPU cache) was the main per-frame cost while scrolling.
    val eff = glassEffect(radiusPx, saturate)
    if (blurLayer.renderEffect !== eff) blurLayer.renderEffect = eff
    blurLayer.record(size = IntSize((size.width + m * 2).toInt(), (size.height + m * 2).toInt())) {
        translate(backdrop.origin.x - pos.x + m, backdrop.origin.y - pos.y + m) { drawLayer(backdrop.layer) }
    }
    translate(-m, -m) { drawLayer(blurLayer) }
}

/**
 * The wash that sits behind the + menu. Pair it with [frostedContent] on the screen content, which does the actual
 * blur (blurring the content itself is reliable at full-screen size, unlike copying it into a layer).
 */
@Composable
fun Modifier.frostScreen(backdrop: GlassBackdrop, style: GlassStyle): Modifier {
    val dark = style.tint.red < 0.5f
    val canBlur = Build.VERSION.SDK_INT >= 31
    return this.drawBehind {
        drawRect(if (dark) Color.Black.copy(alpha = if (canBlur) 0.30f else 0.6f) else Color.White.copy(alpha = if (canBlur) 0.30f else 0.7f))
    }
}

/** Blurs the whole screen content while [on] (eases in and out), for the frost behind menus. */
@Composable
fun Modifier.frostedContent(on: Boolean): Modifier {
    if (Build.VERSION.SDK_INT < 31) return this
    val r by androidx.compose.animation.core.animateFloatAsState(if (on) 22f else 0f, tween(200), label = "frost")
    val px = with(LocalDensity.current) { r.dp.toPx() }
    return this.graphicsLayer { renderEffect = if (px > 0.5f) BlurEffect(px, px, TileMode.Decal) else null }
}

/** GymMane's page background: a fine grid of dots (26 dp apart) under everything, fixed while the page scrolls. */
fun Modifier.dottedBackground(color: Color): Modifier = this.drawBehind {
    val gap = 26.dp.toPx()
    val r = 1.1.dp.toPx()
    val c = color
    var y = gap
    while (y < size.height) {
        var x = gap
        while (x < size.width) { drawCircle(c, r, Offset(x, y)); x += gap }
        y += gap
    }
}

/**
 * Topographic page background, the same as the Willpowered site: contour lines traced by marching squares (14 dp
 * cells) over three octaves of smooth value noise (scale 0.0028 per dp, seed 7), levels 0.22 to 0.8 every 0.034,
 * thin and faint, fixed while the page scrolls. Traced once per screen size and cached.
 */
private fun topoHash(x: Int, y: Int, s: Int): Float {
    var h = x * 374761393 + y * 668265263 + s * 1442695041
    h = (h xor (h ushr 13)) * 1274126177
    return ((h xor (h ushr 16)).toLong() and 0xffffffffL).toFloat() / 4294967295f
}
private fun topoNoise(x: Float, y: Float, s: Int): Float {
    val xi = kotlin.math.floor(x).toInt(); val yi = kotlin.math.floor(y).toInt()
    val xf = x - xi; val yf = y - yi
    val u = xf * xf * (3 - 2 * xf); val v = yf * yf * (3 - 2 * yf)
    val a = topoHash(xi, yi, s); val b = topoHash(xi + 1, yi, s); val c = topoHash(xi, yi + 1, s); val e = topoHash(xi + 1, yi + 1, s)
    return a + (b - a) * u + (c - a) * v + (a - b - c + e) * u * v
}
private fun topoField(x: Float, y: Float, s: Int) =
    0.56f * topoNoise(x, y, s) + 0.30f * topoNoise(x * 2.1f, y * 2.1f, s + 7) + 0.14f * topoNoise(x * 4.3f, y * 4.3f, s + 13)

/**
 * [reach] is how far down the screen the lines go (0 to 1); they cover the whole background by default and grow
 * fainter towards the bottom. One set of lines that slowly reshapes: the landscape under them is gently warped over
 * time and the contour heights creep upwards, so lines bend, swell, part and join instead of sliding as a picture.
 * The lines are worked out and drawn into a small alpha bitmap on a background thread about 15 times a second, so
 * the main thread only draws one image (page changes stay smooth). Still when reduce motion is on.
 */
@Composable
fun Modifier.topoBackground(color: Color, alpha: () -> Float = { 1f }, seed: Int = 7, reach: Float = 1f): Modifier {
    val reduce = rememberReduceMotion()
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    var area by remember { androidx.compose.runtime.mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    val frame = remember { androidx.compose.runtime.mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    androidx.compose.runtime.LaunchedEffect(area, seed, reach, reduce) {
        if (area.width <= 0 || area.height <= 0) return@LaunchedEffect
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            val r = TopoRenderer(area.width, (area.height * reach).toInt().coerceAtLeast(1), density, seed)
            val t0 = System.nanoTime()
            while (true) {
                val img = r.render((System.nanoTime() - t0) / 1e9f)
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { frame.value = img }
                if (reduce) break
                kotlinx.coroutines.delay(66)
            }
        }
    }
    val tint = remember(color) { androidx.compose.ui.graphics.ColorFilter.tint(color.copy(alpha = 1f), androidx.compose.ui.graphics.BlendMode.SrcIn) }
    return this.onSizeChanged { area = it }.drawBehind {
        val shown = alpha()
        if (shown <= 0.001f) return@drawBehind
        frame.value?.let { drawImage(it, alpha = shown * color.alpha, colorFilter = tint) }
    }
}

/** Draws the reshaping contour lines into one of three alpha bitmaps in turn (so one is never written while shown). */
private class TopoRenderer(private val w: Int, private val h: Int, private val density: Float, private val seed: Int) {
    private val cell = 14f * density
    private val scale = 0.0028f / density
    private val cols = (w / cell).toInt() + 2
    private val rows = (h / cell).toInt() + 2
    private val g = Array(rows + 1) { FloatArray(cols + 1) }
    private val bitmaps = Array(3) { android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ALPHA_8) }
    private val images = bitmaps.map { it.asImageBitmap() }
    private var next = 0
    private val path = android.graphics.Path()
    private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        style = android.graphics.Paint.Style.STROKE; strokeWidth = 0.9f * density; strokeCap = android.graphics.Paint.Cap.ROUND
        shader = android.graphics.LinearGradient(0f, 0f, 0f, h.toFloat(), intArrayOf(0xFF000000.toInt(), 0x73000000, 0x1F000000), floatArrayOf(0f, 0.45f, 1f), android.graphics.Shader.TileMode.CLAMP)
    }

    fun render(t: Float): androidx.compose.ui.graphics.ImageBitmap {
        // Domain warp: each point samples the landscape a little to the side, by an amount that changes over the
        // screen and over time, so the shapes deform rather than move as one.
        for (r in 0..rows) for (c in 0..cols) {
            val x = c * cell * scale; val y = r * cell * scale
            val wx = 0.13f * kotlin.math.sin(1.9f * y + 0.23f * t) + 0.07f * kotlin.math.sin(3.1f * x - 0.17f * t)
            val wy = 0.13f * kotlin.math.cos(1.7f * x - 0.19f * t) + 0.07f * kotlin.math.cos(2.7f * y + 0.29f * t)
            g[r][c] = topoField(x + wx + 0.004f * t, y + wy, seed)
        }
        path.rewind()
        // The heights the lines are drawn at rise slowly, one gap every 16 s, so each line creeps across the slope.
        var l = 0.22f + (t / 16f * 0.034f) % 0.034f
        while (l < 0.8f) {
            for (r in 0 until rows) for (c in 0 until cols) {
                val tl = g[r][c]; val tr = g[r][c + 1]; val br = g[r + 1][c + 1]; val bl = g[r + 1][c]
                val idx = (if (tl > l) 8 else 0) or (if (tr > l) 4 else 0) or (if (br > l) 2 else 0) or (if (bl > l) 1 else 0)
                if (idx == 0 || idx == 15) continue
                val x0 = c * cell; val y0 = r * cell
                fun f(p: Float, q: Float) = if (q == p) 0.5f else ((l - p) / (q - p)).coerceIn(0f, 1f)
                val tx = x0 + cell * f(tl, tr); val ty = y0
                val rx = x0 + cell; val ry = y0 + cell * f(tr, br)
                val bx = x0 + cell * f(bl, br); val by = y0 + cell
                val lx = x0; val ly = y0 + cell * f(tl, bl)
                fun seg(ax: Float, ay: Float, qx: Float, qy: Float) { path.moveTo(ax, ay); path.lineTo(qx, qy) }
                when (idx) {
                    1, 14 -> seg(lx, ly, bx, by); 2, 13 -> seg(bx, by, rx, ry); 3, 12 -> seg(lx, ly, rx, ry)
                    4, 11 -> seg(tx, ty, rx, ry); 6, 9 -> seg(tx, ty, bx, by); 7, 8 -> seg(lx, ly, tx, ty)
                    5 -> { seg(lx, ly, tx, ty); seg(bx, by, rx, ry) }; 10 -> { seg(tx, ty, rx, ry); seg(lx, ly, bx, by) }
                }
            }
            l += 0.034f
        }
        val bmp = bitmaps[next]
        bmp.eraseColor(0)
        android.graphics.Canvas(bmp).drawPath(path, paint)
        val out = images[next]
        next = (next + 1) % bitmaps.size
        return out
    }
}

/**
 * GymMane's top edge: the page itself fades out as it nears the top of the screen (a mask on the content, not a band
 * painted over it), so the clock sits on the plain background and text melts away instead of fighting it.
 */
@Composable
fun Modifier.topEdgeFade(on: Boolean = true): Modifier {
    val sb = androidx.compose.foundation.layout.WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    // Eases in and out rather than snapping, so a back swipe between a page with a full-bleed header and one
    // without it never flashes the fade across the header.
    val amount by androidx.compose.animation.core.animateFloatAsState(if (on) 1f else 0f, tween(260), label = "edge")
    return this.graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            if (amount <= 0.001f) return@drawWithContent
            fun k(a: Float) = Color.Black.copy(alpha = 1f - amount * (1f - a))
            val end = sb.toPx() + 40.dp.toPx()
            val clear = (sb.toPx() * 0.55f) / end
            fun at(t: Float) = clear + (1f - clear) * t
            drawRect(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    0f to k(0f), clear to k(0f),
                    at(0.25f) to k(0.16f), at(0.5f) to k(0.5f),
                    at(0.75f) to k(0.84f), 1f to Color.Black,
                    startY = 0f, endY = end,
                ),
                size = androidx.compose.ui.geometry.Size(size.width, end),
                blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
            )
        }
}

/**
 * Frosted band under the status bar, made of the same glass as the nav pill: fully frosted behind the clock and icons,
 * then easing away over a short fade so content melts out instead of being cut off.
 */
@Composable
fun GlassTopFade(backdrop: GlassBackdrop, bg: Color, modifier: Modifier = Modifier) {
    val sb = androidx.compose.foundation.layout.WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    // Solid frosted glass under the clock so nothing fights the status bar, then a short eased fall-off.
    val fade = 28.dp
    val h = sb + fade
    val solid = (sb / h).coerceIn(0f, 1f)
    fun at(t: Float) = solid + (1f - solid) * t
    val canBlur = Build.VERSION.SDK_INT >= 31
    val blurLayer = rememberGraphicsLayer()
    var pos by remember { mutableStateOf(Offset.Zero) }
    Box(
        modifier.fillMaxWidth().height(h)
            .onGloballyPositioned { pos = it.positionInRoot() }
            .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(
                    androidx.compose.ui.graphics.Brush.verticalGradient(0f to Color.Black, solid to Color.Black, at(0.3f) to Color.Black.copy(alpha = 0.7f), at(0.6f) to Color.Black.copy(alpha = 0.3f), at(0.85f) to Color.Black.copy(alpha = 0.08f), 1f to Color.Transparent),
                    blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                )
            }
            .drawBehind {
                if (canBlur && size.width > 0f && size.height > 0f) drawBlurredBackdrop(blurLayer, backdrop, pos, 20.dp.toPx())
                drawRect(bg.copy(alpha = if (canBlur) 0.9f else 0.97f))
            },
    )
}

/** Small frosted pop-up that appears briefly (for example "Last refreshed 18:27") and fades away. */
@Composable
fun GlassToast(
    text: String, visible: Boolean, backdrop: GlassBackdrop, style: GlassStyle, modifier: Modifier = Modifier,
    action: String? = null, onAction: () -> Unit = {},
) {
    androidx.compose.animation.AnimatedVisibility(
        visible = visible, modifier = modifier,
        enter = androidx.compose.animation.fadeIn(tween(180)) + androidx.compose.animation.scaleIn(tween(180), initialScale = 0.92f),
        exit = androidx.compose.animation.fadeOut(tween(260)),
    ) {
        // The same solid panel as the menus and sheets (page-card colour, light rim, soft shadow), so a toast reads as
        // part of the app rather than a black system bar. One place for every toast: just above the bottom controls.
        val shape = RoundedCornerShape(22.dp)
        androidx.compose.foundation.layout.Row(
            Modifier.padding(horizontal = 24.dp).solidGlass(style, shape).heightIn(min = 48.dp).padding(start = 20.dp, end = if (action == null) 20.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text, style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, color = style.ink), maxLines = 2)
            if (action != null) {
                androidx.compose.foundation.layout.Spacer(Modifier.size(12.dp))
                Box(Modifier.size(width = 0.5.dp, height = 22.dp).background(style.outline))
                Text(
                    action, style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = style.ink),
                    modifier = Modifier.clip(RoundedCornerShape(16.dp))
                        .then(Modifier.tickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onAction))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                )
            }
        }
    }
}

data class GlassMenuItem(val label: String, val icon: ImageVector, val onClick: () -> Unit)

/**
 * Bubble menu that pops out of the nav's action button (like an iOS long-press menu). Cover the whole screen with it:
 * a tap outside closes it. [bottomInset] is the space to leave for the nav so the bubble sits just above the button.
 */
@Composable
fun GlassPopupMenu(
    visible: Boolean, items: List<GlassMenuItem>, onDismiss: () -> Unit,
    backdrop: GlassBackdrop, style: GlassStyle, bottomInset: androidx.compose.ui.unit.Dp,
    /** Full width above the pill, growing out of a centred + (when the action sits in the middle of the pill). */
    centred: Boolean = false,
    /** A held tab's centre across the pill (0 to 1): the bubble sits over it and grows out of it. */
    anchor: Float? = null,
) {
    val haptic = LocalHapticFeedback.current
    val reduce = rememberReduceMotion()
    androidx.compose.animation.AnimatedVisibility(visible = visible, enter = androidx.compose.animation.fadeIn(tween(160)), exit = androidx.compose.animation.fadeOut(tween(140))) {
        Box(
            Modifier.fillMaxSize()
                .frostScreen(backdrop, style)
                .selectable(selected = false, role = Role.Button, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null, onClick = onDismiss),
        ) {
            // The bubble grows out of the + in the bottom-right corner, on a spring.
            val grow = remember { androidx.compose.animation.core.Animatable(if (reduce) 1f else 0.6f) }
            androidx.compose.runtime.LaunchedEffect(Unit) { grow.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.72f, stiffness = 520f)) }
            val bubbleW = 236.dp
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
            // Over a held tab: centred on it, kept 12 dp inside the screen, growing from the point nearest the tab.
            val ax = anchor?.let { a -> 16.dp + (maxWidth - 32.dp) * a }
            val left = ax?.let { (it - bubbleW / 2).coerceIn(12.dp, maxWidth - bubbleW - 12.dp) }
            val originX = if (ax != null && left != null) ((ax - left) / bubbleW).coerceIn(0f, 1f) else if (centred) 0.5f else 1f
            Column(
                Modifier.align(if (left != null) Alignment.BottomStart else if (centred) Alignment.BottomCenter else Alignment.BottomEnd)
                    .then(if (left != null) Modifier.offset(x = left) else Modifier)
                    .padding(start = if (centred && left == null) 16.dp else 0.dp, end = if (left != null) 0.dp else if (centred) 16.dp else 20.dp, bottom = bottomInset + 6.dp)
                    .graphicsLayer { scaleX = grow.value; scaleY = grow.value; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(originX, 1f) }
                    .then(if (centred && left == null) Modifier.fillMaxWidth() else Modifier.width(bubbleW))
                    .solidGlass(style, RoundedCornerShape(26.dp))
                    .selectable(selected = false, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null, onClick = {})
                    .padding(vertical = 6.dp),
            ) {
                items.forEachIndexed { i, item ->
                    if (i > 0) Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(0.5.dp).background(style.outline))
                    Row(
                        Modifier.fillMaxWidth().height(50.dp)
                            .selectable(selected = false, role = Role.Button, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); item.onClick()
                            }
                            .padding(horizontal = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(item.label, modifier = Modifier.weight(1f), style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, color = style.ink))
                        Icon(item.icon, contentDescription = null, tint = style.ink, modifier = Modifier.size(22.dp))
                    }
                }
            }
            }
        }
    }
}

/** Switch with a light tick when it flips. */
@Composable
fun HapticSwitch(
    checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier,
    colors: androidx.compose.material3.SwitchColors = androidx.compose.material3.SwitchDefaults.colors(),
) {
    val haptic = LocalHapticFeedback.current
    androidx.compose.material3.Switch(checked = checked, onCheckedChange = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onCheckedChange(it) }, modifier = modifier, colors = colors)
}

/**
 * Pull to refresh with a calmer feel: the spinner stays up for a moment after the data lands instead of
 * snapping away, it sits under the status bar, and there is a tick when the pull passes the point of no return.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun SmoothRefreshBox(
    isRefreshing: Boolean, onRefresh: () -> Unit, container: Color, accent: Color,
    modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit,
) {
    val state = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
    val haptic = LocalHapticFeedback.current
    var held by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(isRefreshing) {
        if (isRefreshing) held = true else if (held) { kotlinx.coroutines.delay(800); held = false }
    }
    androidx.compose.runtime.LaunchedEffect(state) {
        androidx.compose.runtime.snapshotFlow { state.distanceFraction >= 1f }.collect { if (it) haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
    }
    val top = androidx.compose.foundation.layout.WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    androidx.compose.material3.pulltorefresh.PullToRefreshBox(
        isRefreshing = held, onRefresh = onRefresh, state = state, modifier = modifier,
        // A small round glass button that slides down with the pull and fills a thin ring, then spins while it
        // refreshes: no Material disc, so it sits with the rest of the glass.
        indicator = {
            val f = state.distanceFraction
            Box(
                Modifier.align(Alignment.TopCenter).padding(top = top + 6.dp)
                    .graphicsLayer {
                        val k = if (held) 1f else f.coerceIn(0f, 1.2f)
                        translationY = (k - 1f) * 48.dp.toPx(); alpha = if (held) 1f else (f * 1.6f).coerceIn(0f, 1f)
                        val sc = 0.7f + 0.3f * k.coerceAtMost(1f); scaleX = sc; scaleY = sc
                    }
                    .size(36.dp).shadow(8.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.2f), spotColor = Color.Black.copy(alpha = 0.2f))
                    .clip(CircleShape).background(container).border(1.dp, accent.copy(alpha = 0.15f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (held) androidx.compose.material3.CircularProgressIndicator(color = accent, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                else androidx.compose.material3.CircularProgressIndicator(progress = { f.coerceIn(0f, 1f) }, color = accent, strokeWidth = 2.dp, trackColor = Color.Transparent, modifier = Modifier.size(18.dp))
            }
        },
        content = content,
    )
}

/** Loading placeholder in the shape of the content: soft bars that pulse, instead of the word "Loading". */
@Composable
fun SkeletonBlock(color: Color, modifier: Modifier = Modifier, lines: Int = 3) {
    // GymMane's shimmer: a soft band of light sweeps across the placeholder bars (1.3 s, eased), over and over.
    val reduce = rememberReduceMotion()
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "skeleton")
    val p by t.animateFloat(-1.6f, 1.6f, androidx.compose.animation.core.infiniteRepeatable(tween(1300, easing = androidx.compose.animation.core.CubicBezierEasing(0.37f, 0f, 0.63f, 1f))), label = "sweep")
    val base = color.copy(alpha = color.alpha * 0.55f)
    val shine = color.copy(alpha = (color.alpha * 1.25f).coerceAtMost(1f))
    Column(modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(lines) { i ->
            Box(
                Modifier.fillMaxWidth(if (i == lines - 1) 0.55f else if (i % 2 == 0) 0.9f else 0.75f).height(14.dp).clip(RoundedCornerShape(7.dp))
                    .drawBehind {
                        if (reduce) { drawRect(base); return@drawBehind }
                        // The band is placed against the screen-wide card width, so every bar shines in step.
                        val w = size.width / (if (i == lines - 1) 0.55f else if (i % 2 == 0) 0.9f else 0.75f)
                        val cx = w * (0.5f + p * 0.5f)
                        drawRect(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(base, shine, base), startX = cx - w * 0.35f, endX = cx + w * 0.35f))
                    },
            )
        }
    }
}

/**
 * One tab. [icon] shows when it is not picked (outlined), [iconOn] when it is (filled). [badge] draws a small dot,
 * read out as [badgeLabel]. [shortcuts] says whether holding the tab offers shortcuts (see GlassPillNav onHold).
 */
data class GlassItem(
    val label: String,
    val icon: ImageVector,
    val iconOn: ImageVector = icon,
    val badge: Boolean = false,
    val badgeLabel: String? = null,
    val shortcuts: Boolean = false,
)

/**
 * The floating pill. Sits [GlassNavLift] above the gesture area, centred, with a separate inset capsule that
 * slides behind the selected item. Call it as an overlay at the bottom of a Box that holds the screen.
 * [trailing] is an optional extra glass control placed to the right of the pill (Fit's quick add).
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun GlassPillNav(
    items: List<GlassItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    backdrop: GlassBackdrop,
    style: GlassStyle,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    actionIcon: ImageVector? = null,
    actionLabel: String = "",
    onAction: () -> Unit = {},
    /** Where the action sits among the tabs (-1 = last). In the middle it is drawn as a round accent button. */
    actionAt: Int = -1,
    actionColor: Color? = null,
    actionInk: Color = Color.White,
    /** The picked tab tapped again (scroll to the top, or back to the tab's main page). */
    onReselect: (Int) -> Unit = {},
    /** A tab held: its index and where its centre sits across the pill (0 to 1), for the shortcut bubble. */
    onHold: ((Int, Float) -> Unit)? = null,
    /** True while a shortcut bubble is open, so a drag along the pill does nothing until it closes. */
    holdOpen: Boolean = false,
    /** True while the action's menu is open: the + turns into an x. */
    actionOpen: Boolean = false,
) {
    val haptic = LocalHapticFeedback.current
    val curHoldOpen by androidx.compose.runtime.rememberUpdatedState(holdOpen)
    Row(
        modifier = modifier.fillMaxWidth().windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.navigationBars)
            .padding(start = 16.dp, end = 16.dp, bottom = GlassNavLift),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
    ) {
        val pill = RoundedCornerShape(WoozyTokens.Radius.pill)
        BoxWithConstraints(Modifier.weight(1f, fill = true).height(GlassNavHeight).glass(backdrop, style, pill)) {
            val pad = 6.dp
            val slots = items.size + (if (actionIcon != null) 1 else 0)
            val itemW = (maxWidth - pad * 2) / slots
            val actSlot = if (actionIcon == null) -1 else if (actionAt in 0..items.size) actionAt else items.size
            // Tab index to slot (the action takes a slot) and back.
            fun slotOf(i: Int) = if (actSlot in 0..i) i + 1 else i
            fun tabAt(slot: Int): Int? = if (slot == actSlot) null else if (actSlot in 0 until slot) slot - 1 else slot
            val reduce = rememberReduceMotion()
            // Drag across the pill: the capsule follows the finger, ticks on each tab, and picks where you let go.
            var dragX by remember { mutableStateOf<androidx.compose.ui.unit.Dp?>(null) }
            var dragSlot by remember { mutableStateOf(-1) }
            val density = androidx.compose.ui.platform.LocalDensity.current
            // GymMane's liquid capsule: the leading edge shoots ahead with a little overshoot while the trailing edge
            // eases after it, so the capsule stretches toward the new tab, pinches thinner mid-move and settles
            // (460 ms). Picked up by a drag it grows, brightens and casts a shadow, and follows the finger.
            val dragging = dragX != null
            val restL = pad + itemW * slotOf(selected)
            val move = remember { androidx.compose.animation.core.Animatable(1f) }
            val liftA = remember { androidx.compose.animation.core.Animatable(0f) }
            val shown = remember { floatArrayOf(Float.NaN) }
            var fromL by remember { mutableStateOf(restL) }
            androidx.compose.runtime.LaunchedEffect(restL, dragging) {
                if (dragging) return@LaunchedEffect
                val now = shown[0]
                fromL = if (now.isNaN()) restL else now.dp
                move.snapTo(0f)
                move.animateTo(1f, tween(if (reduce) 0 else 460, easing = androidx.compose.animation.core.LinearEasing))
            }
            androidx.compose.runtime.LaunchedEffect(dragging) {
                liftA.animateTo(if (dragging && !reduce) 1f else 0f, tween(if (dragging) 260 else 380, easing = androidx.compose.animation.core.CubicBezierEasing(0.3f, 1.25f, 0.5f, 1f)))
            }
            val leadE = androidx.compose.animation.core.CubicBezierEasing(0.2f, 1.35f, 0.35f, 1f)
            val trailE = androidx.compose.animation.core.CubicBezierEasing(0.45f, 0f, 0.2f, 1f)
            val left: androidx.compose.ui.unit.Dp
            val right: androidx.compose.ui.unit.Dp
            var squash = 1f
            val dx = dragX
            if (dx != null) {
                left = (dx - itemW / 2).coerceIn(pad, pad + itemW * (slots - 1)); right = left + itemW
            } else {
                val t = move.value
                val toRight = restL >= fromL
                val lead = leadE.transform(t); val trail = trailE.transform(t)
                fun lerpDp(a: androidx.compose.ui.unit.Dp, b: androidx.compose.ui.unit.Dp, f: Float) = a + (b - a) * f
                left = lerpDp(fromL, restL, if (toRight) trail else lead)
                right = lerpDp(fromL + itemW, restL + itemW, if (toRight) lead else trail)
                if (restL != fromL) squash = 1f - 0.14f * (1f - kotlin.math.abs(2 * t - 1))
            }
            shown[0] = left.value
            val lift = liftA.value
            val grow = 6.dp * lift
            val pinch = 8.dp * (1f - squash) - 3.dp * lift
            val x = left - grow
            // Press glow: a soft light that blooms from the touched slot across the glass.
            var glowAt by remember { mutableStateOf(-1) }
            var glowTick by remember { mutableStateOf(0) }
            val glow = remember { androidx.compose.animation.core.Animatable(0f) }
            androidx.compose.runtime.LaunchedEffect(glowTick) {
                if (glowAt >= 0 && !reduce) { glow.snapTo(0.9f); glow.animateTo(0f, tween(520, easing = FastOutSlowInEasing)) }
            }
            val glowCol = style.ink
            Box(Modifier.fillMaxSize().drawBehind {
                if (glow.value > 0f && glowAt >= 0) {
                    val cx = (pad + itemW * (glowAt + 0.5f)).toPx()
                    val r = size.height * (1.2f + (1f - glow.value) * 1.4f)
                    drawCircle(
                        androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color.White.copy(alpha = 0.22f * glow.value), Color.Transparent), center = Offset(cx, size.height / 2), radius = r),
                        radius = r, center = Offset(cx, size.height / 2),
                    )
                }
            })
            Box(
                Modifier.offset(x = x, y = pad + pinch).width((right - left + grow * 2).coerceAtLeast(itemW * 0.6f)).height(GlassNavHeight - (pad + pinch) * 2)
                    // Held: the lens grows and catches more light (a white sheen and rim), with no shadow or darker
                    // fill, since a shadow under a see-through capsule shows through it as grey blocks.
                    .clip(RoundedCornerShape(WoozyTokens.Radius.capsule))
                    .background(style.capsule)
                    .drawBehind {
                        if (lift > 0.01f) {
                            drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f * lift), Color.White.copy(alpha = 0.06f * lift))))
                            drawRoundRect(
                                Color.White.copy(alpha = 0.55f * lift),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(crispLine(1.dp.toPx())),
                            )
                        }
                    }
                    .drawBehind {
                        // Capsule catches the same top light as the pill, so it reads as a pressed-in lens.
                        drawRoundRect(
                            androidx.compose.ui.graphics.Brush.verticalGradient(0f to Color.White.copy(alpha = if (style.tint.red < 0.5f) 0.10f else 0.35f), 0.5f to Color.Transparent),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(WoozyTokens.Radius.capsule.toPx()),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(crispLine(0.75.dp.toPx())),
                        )
                    },
            )
            // The drag handler outlives recompositions, so it reads the current tab and callback through these.
            val curSelected by androidx.compose.runtime.rememberUpdatedState(selected)
            val curOnSelect by androidx.compose.runtime.rememberUpdatedState(onSelect)
            Row(
                Modifier.fillMaxWidth().fillMaxHeight().padding(horizontal = pad).pointerInput(items.size, actSlot, itemW) {
                    detectHorizontalDragGestures(
                        onDragStart = { o -> if (!curHoldOpen) { dragX = with(density) { o.x.toDp() } + pad; dragSlot = ((o.x / (itemW + 0.001.dp).toPx()).toInt()).coerceIn(0, slots - 1) } },
                        onDragEnd = {
                            val t = tabAt(dragSlot); dragX = null
                            if (t != null && t != curSelected) { glowAt = dragSlot; glowTick++; curOnSelect(t) }
                        },
                        onDragCancel = { dragX = null },
                    ) { change, dx ->
                        if (dragX == null) return@detectHorizontalDragGestures
                        change.consume()
                        val nx = ((dragX ?: pad) + with(density) { dx.toDp() }).coerceIn(pad, pad + itemW * slots)
                        dragX = nx
                        val sl = (((nx - pad) / itemW).toInt()).coerceIn(0, slots - 1)
                        if (sl != dragSlot) { dragSlot = sl; haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                    }
                },
            ) {
                for (slot in 0 until slots) {
                    if (slot == actSlot) {
                        val centre = actionColor != null
                        Box(
                            Modifier.weight(1f).fillMaxHeight().selectable(selected = false, role = Role.Button, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); glowAt = slot; glowTick++; onAction()
                            }.semantics { contentDescription = if (actionOpen) "Close" else actionLabel },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (centre) {
                                // Round accent button (GymMane's play button), with a small bounce on press.
                                val bounce = remember { androidx.compose.animation.core.Animatable(1f) }
                                androidx.compose.runtime.LaunchedEffect(glowTick) { if (glowAt == slot && !reduce) { bounce.snapTo(0.86f); bounce.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 420f)) } }
                                // While its menu is open the + turns a quarter-and-a-half into an x (GymMane's grow-into-menu).
                                val turn by androidx.compose.animation.core.animateFloatAsState(
                                    if (actionOpen) 45f else 0f,
                                    if (reduce) androidx.compose.animation.core.snap() else androidx.compose.animation.core.spring(dampingRatio = 0.7f, stiffness = 500f),
                                    label = "turn",
                                )
                                Box(Modifier.size(GlassNavHeight - 18.dp).graphicsLayer { scaleX = bounce.value; scaleY = bounce.value }.clip(CircleShape).background(actionColor!!), contentAlignment = Alignment.Center) {
                                    Icon(actionIcon!!, contentDescription = null, tint = actionInk, modifier = Modifier.size(26.dp).graphicsLayer { rotationZ = turn })
                                }
                            } else Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                Icon(actionIcon!!, contentDescription = null, tint = style.muted, modifier = Modifier.size(24.dp))
                                Spacer(Modifier.height(3.dp))
                                Text(actionLabel, maxLines = 1, overflow = TextOverflow.Clip, style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, color = style.muted, textAlign = TextAlign.Center))
                            }
                        }
                        continue
                    }
                    val i = tabAt(slot) ?: continue
                    val item = items[i]
                    val on = if (dragging) slot == dragSlot else i == selected
                    val tap = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        glowAt = slot; glowTick++
                        if (i == selected) onReselect(i) else onSelect(i)
                    }
                    val hold = onHold?.takeIf { item.shortcuts }
                    Column(
                        Modifier.weight(1f).fillMaxHeight()
                            .semantics {
                                role = Role.Tab
                                this.selected = i == selected
                                contentDescription = item.label + (item.badgeLabel?.takeIf { item.badge }?.let { ", $it" } ?: "")
                            }
                            .then(
                                // Hold (without moving) for the tab's shortcuts; a quick tap switches tab; moving first
                                // is the drag along the pill.
                                if (hold != null) Modifier.combinedClickable(
                                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null,
                                    onLongClickLabel = "Shortcuts",
                                    onLongClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); hold(i, (slot + 0.5f) / slots) },
                                    onClick = tap,
                                ) else Modifier.selectable(selected = i == selected, role = Role.Tab, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null, onClick = tap),
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                    ) {
                        val pop = remember { androidx.compose.animation.core.Animatable(1f) }
                        androidx.compose.runtime.LaunchedEffect(on) {
                            if (on && !reduce) { pop.snapTo(0.82f); pop.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.42f, stiffness = 420f)) }
                        }
                        val iconTint by androidx.compose.animation.animateColorAsState(if (on) style.ink else style.muted, tween(160), label = "tint")
                        // Outlined when not picked, filled when picked, cross-faded as it pops; a dot when there is news.
                        val fill by androidx.compose.animation.core.animateFloatAsState(if (on) 1f else 0f, tween(if (reduce) 0 else 180), label = "fill")
                        Box(Modifier.size(24.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value }) {
                            Icon(item.icon, contentDescription = null, tint = iconTint, modifier = Modifier.fillMaxSize().graphicsLayer { alpha = 1f - fill })
                            Icon(item.iconOn, contentDescription = null, tint = iconTint, modifier = Modifier.fillMaxSize().graphicsLayer { alpha = fill })
                            if (item.badge) Box(
                                Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-2).dp).size(9.dp).clip(CircleShape)
                                    .background(style.tint.copy(alpha = 1f)).padding(1.5.dp).clip(CircleShape).background(actionColor ?: style.ink),
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            item.label, maxLines = 1, overflow = TextOverflow.Clip,
                            style = TextStyle(
                                fontSize = 11.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (on) style.ink else style.muted, textAlign = TextAlign.Center,
                            ),
                        )
                    }
                }
            }
        }
        if (trailing != null) trailing()
    }
}

/** Round glass control (quick add and the like), same material as the pill. */
@Composable
fun GlassRoundButton(backdrop: GlassBackdrop, style: GlassStyle, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier.size(GlassNavHeight).glass(backdrop, style, CircleShape)
            .selectable(selected = false, role = Role.Button, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** No press ripple or grey flash anywhere: a touch gets a light haptic tick and a small spring press (scales to 98% and back). */
object NoIndication : androidx.compose.foundation.IndicationNodeFactory {
    override fun create(interactionSource: androidx.compose.foundation.interaction.InteractionSource): androidx.compose.ui.node.DelegatableNode =
        object : Modifier.Node(), androidx.compose.ui.node.DrawModifierNode, androidx.compose.ui.node.CompositionLocalConsumerModifierNode {
            val press = androidx.compose.animation.core.Animatable(1f)
            override fun androidx.compose.ui.graphics.drawscope.ContentDrawScope.draw() {
                val k = press.value
                if (k == 1f) drawContent() else scale(k, k) { this@draw.drawContent() }
            }
            override fun onAttach() {
                coroutineScope.launch {
                    interactionSource.interactions.collect {
                        when (it) {
                            is androidx.compose.foundation.interaction.PressInteraction.Press -> {
                                currentValueOf(LocalHapticFeedback).performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                launch { press.animateTo(0.98f, androidx.compose.animation.core.spring(stiffness = 900f)) }
                            }
                            is androidx.compose.foundation.interaction.PressInteraction.Release,
                            is androidx.compose.foundation.interaction.PressInteraction.Cancel ->
                                launch { press.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.55f, stiffness = 500f)) }
                        }
                    }
                }
            }
        }
    override fun equals(other: Any?) = other === this
    override fun hashCode() = -1
}

/** Woozy design tokens (Prompt 3). One source of truth shared by Woozy HQ and Woozy Fit. */
object WoozyTokens {
    object Light {
        val base = Color(0xFFF4F1EA); val surface = Color(0xFFFFFFFF); val elevated = Color(0xFFFFFFFF)
        val inset = Color(0xFFECE8DF); val hairline = Color(0x1A141414); val ink = Color(0xFF141414)
        val inkMuted = Color(0xFF6B675F); val accent = Color(0xFF2D5A34); val onAccent = Color(0xFFFFFFFF)
        val ok = Color(0xFF2D6A3A); val warn = Color(0xFFB3401A)
    }
    object Dark {
        val base = Color(0xFF0E0F0E); val surface = Color(0xFF181A18); val elevated = Color(0xFF222522)
        val inset = Color(0xFF232623); val hairline = Color(0x1FFFFFFF); val ink = Color(0xFFF2F1EC)
        val inkMuted = Color(0xFF9A9A92); val accent = Color(0xFFC8F25A); val onAccent = Color(0xFF10140A)
        val ok = Color(0xFF8FD18F); val warn = Color(0xFFFF8A7A)
    }
    object Glass {
        val blurLight = 22.dp; val blurDark = 26.dp; const val saturate = 1.2f
        val tintLight = Color(0xFFF8F9FB).copy(alpha = 0.62f); val tintDark = Color(0xFF1C1D1F).copy(alpha = 0.52f)
        val fallbackLight = Color.White.copy(alpha = 0.94f); val fallbackDark = Color(0xFF202124).copy(alpha = 0.92f)
        const val grainLight = 0.02f; const val grainDark = 0.03f
        val ambientBlur = 24.dp; val keyBlur = 7.dp; val keyOffset = 3.dp
    }
    object Radius {
        val card = 22.dp; val sheet = 28.dp; val tile = 14.dp; val thumb = 12.dp; val chip = 8.dp
        val pill = 32.dp; val capsule = 26.dp
    }
    object Space {
        val s1 = 4.dp; val s2 = 8.dp; val s3 = 12.dp; val s4 = 16.dp; val s5 = 20.dp; val s6 = 24.dp
        val s8 = 32.dp; val s10 = 40.dp; val gutter = 16.dp; val cardPad = 16.dp; val heroPad = 20.dp
        val navPill = 64.dp; val navLift = 12.dp
    }
    object Type {
        const val display = 48; const val largeTitle = 34; const val title1 = 28; const val title2 = 24
        const val title3 = 20; const val headline = 17; const val body = 15; const val caption = 13; const val micro = 11
    }
    object Motion {
        val press = androidx.compose.animation.core.spring<Float>(dampingRatio = 0.55f, stiffness = 500f)
        val pill = androidx.compose.animation.core.spring<Float>(dampingRatio = 0.8f, stiffness = 420f)
        val pop = androidx.compose.animation.core.spring<Float>(dampingRatio = 0.72f, stiffness = 520f)
        val sheet = androidx.compose.animation.core.spring<Float>(dampingRatio = 0.9f, stiffness = 380f)
        val fill = androidx.compose.animation.core.spring<Float>(dampingRatio = 0.85f, stiffness = 120f)
        const val countMs = 700; const val fadeInMs = 150; const val fadeOutMs = 90
    }
}

/**
 * Floating rest timer pill (same frosted material as the nav): time left in tabular figures, a progress line that
 * drains along the bottom edge, +15s and Skip. [solid] uses the crisp solid glass when it sits over the keypad.
 */
@Composable
fun GlassRestPill(
    leftMs: Long,
    totalMs: Long,
    backdrop: GlassBackdrop,
    style: GlassStyle,
    accent: Color,
    onAdd: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
    solid: Boolean = false,
    onTapTime: (() -> Unit)? = null,
) {
    val shape = CircleShape
    val frac = if (totalMs > 0) (leftMs.toFloat() / totalMs).coerceIn(0f, 1f) else 0f
    val shown by androidx.compose.animation.core.animateFloatAsState(frac, tween(300), label = "rest")
    val sec = ((leftMs + 999) / 1000).toInt()
    // Swipe the pill sideways to skip the rest (GymMane), as well as the Skip button. Transform-only, springs back.
    val drag = remember { androidx.compose.animation.core.Animatable(0f) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val skipPx = with(androidx.compose.ui.platform.LocalDensity.current) { 96.dp.toPx() }
    val haptic = LocalHapticFeedback.current
    Row(
        modifier
            .graphicsLayer { translationX = drag.value; alpha = 1f - (kotlin.math.abs(drag.value) / (skipPx * 2.2f)).coerceIn(0f, 0.6f) }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (kotlin.math.abs(drag.value) > skipPx) { onSkip(); scope.launch { drag.snapTo(0f) } }
                        else scope.launch { drag.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.7f, stiffness = 500f)) }
                    },
                    onDragCancel = { scope.launch { drag.animateTo(0f) } },
                    onHorizontalDrag = { _, dx ->
                        // A tick as the swipe crosses the point where letting go skips the rest, and again if it comes back.
                        val was = kotlin.math.abs(drag.value) > skipPx
                        val now = kotlin.math.abs(drag.value + dx) > skipPx
                        if (was != now) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        scope.launch { drag.snapTo(drag.value + dx) }
                    },
                )
            }
            .height(56.dp)
            .then(if (solid) Modifier.solidGlass(style, shape) else Modifier.glass(backdrop, style, shape))
            .drawWithContent {
                drawContent()
                val h = 2.dp.toPx()
                val inset = size.height / 2
                val w = (size.width - inset * 2) * shown
                if (w > 0f) drawLine(accent, Offset(inset, size.height - h * 1.5f), Offset(inset + w, size.height - h * 1.5f), h, androidx.compose.ui.graphics.StrokeCap.Round)
            }
            .padding(start = 20.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            (if (onTapTime != null) Modifier.clip(CircleShape).selectable(selected = false, role = Role.Button, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = NoIndication, onClick = onTapTime) else Modifier),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Rest", style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal, color = style.muted))
            Spacer(Modifier.width(10.dp))
            Text(
                "%d:%02d".format(sec / 60, sec % 60),
                style = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, color = style.ink, letterSpacing = (-0.4).sp, fontFeatureSettings = "tnum"),
            )
        }
        Spacer(Modifier.width(14.dp))
        Box(
            Modifier.clip(CircleShape).selectable(selected = false, role = Role.Button, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = NoIndication, onClick = onAdd)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) { Text("+15s", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = style.ink, fontFeatureSettings = "tnum")) }
        Box(
            Modifier.clip(CircleShape).background(style.capsule)
                .selectable(selected = false, role = Role.Button, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = NoIndication, onClick = onSkip)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) { Text("Skip", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = style.ink)) }
    }
}

/** Places a menu under its anchor, right edges lined up, flipping above when there is no room below. */
private class BelowAnchorPosition(private val gapPx: Int, private val padPx: Int = 0) : androidx.compose.ui.window.PopupPositionProvider {
    // The popup carries [padPx] of clear space round the panel so its shadow is never cut off at the popup's edge;
    // the panel itself still lines up with the anchor.
    override fun calculatePosition(
        anchorBounds: androidx.compose.ui.unit.IntRect, windowSize: androidx.compose.ui.unit.IntSize,
        layoutDirection: androidx.compose.ui.unit.LayoutDirection, popupContentSize: androidx.compose.ui.unit.IntSize,
    ): androidx.compose.ui.unit.IntOffset {
        val x = (anchorBounds.right - popupContentSize.width + padPx).coerceIn(-padPx, (windowSize.width - popupContentSize.width + padPx).coerceAtLeast(-padPx))
        var y = anchorBounds.bottom + gapPx - padPx
        if (y + popupContentSize.height - padPx > windowSize.height) y = (anchorBounds.top - gapPx - popupContentSize.height + padPx).coerceAtLeast(-padPx)
        return androidx.compose.ui.unit.IntOffset(x, y)
    }
}

/**
 * The pill-style menu used everywhere a ⋮ or long-press menu opens (iOS-like, matching the + menu): a frosted
 * rounded panel that springs out of its anchor, items with hairlines between them and a light tick on tap.
 * Drop-in for Material's DropdownMenu: put it next to the button inside the same Box.
 */
@Composable
fun GlassDropdownMenu(expanded: Boolean, onDismissRequest: () -> Unit, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    if (!expanded) return
    val c = LocalTh.current
    val style = remember(c) { glassStyle(c.dark, c.fg, c.muted) }
    val reduce = rememberReduceMotion()
    val gap = with(androidx.compose.ui.platform.LocalDensity.current) { 6.dp.roundToPx() }
    val pad = with(androidx.compose.ui.platform.LocalDensity.current) { 24.dp.roundToPx() }
    val shown = remember { androidx.compose.animation.core.MutableTransitionState(false) }.apply { targetState = true }
    androidx.compose.ui.window.Popup(
        popupPositionProvider = remember(gap, pad) { BelowAnchorPosition(gap, pad) },
        onDismissRequest = onDismissRequest,
        properties = androidx.compose.ui.window.PopupProperties(focusable = true),
    ) {
        androidx.compose.animation.AnimatedVisibility(
            visibleState = shown,
            enter = androidx.compose.animation.fadeIn(tween(140)) + androidx.compose.animation.scaleIn(
                androidx.compose.animation.core.spring(dampingRatio = 0.75f, stiffness = 600f),
                initialScale = if (reduce) 1f else 0.85f, transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0f),
            ),
        ) {
            Column(
                Modifier.padding(24.dp).padding(horizontal = 8.dp).widthIn(min = 220.dp, max = 300.dp)
                    .solidGlass(style, RoundedCornerShape(24.dp))
                    .padding(vertical = 6.dp),
            ) {
                val counter = remember { IntArray(1) }
                counter[0] = 0
                androidx.compose.runtime.CompositionLocalProvider(LocalGlassMenuStyle provides style, LocalGlassMenuCount provides counter) { content() }
            }
        }
    }
}

internal val LocalGlassMenuStyle = androidx.compose.runtime.staticCompositionLocalOf<GlassStyle?> { null }
internal val LocalGlassMenuCount = androidx.compose.runtime.staticCompositionLocalOf<IntArray?> { null }

/** One row in a [GlassDropdownMenu]. [text] is usually an HqText; [danger] colours it as a warning. */
@Composable
fun GlassDropdownItem(text: @Composable () -> Unit, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val style = LocalGlassMenuStyle.current
    val counter = LocalGlassMenuCount.current
    val first = remember { counter?.let { it[0]++ == 0 } ?: true }
    Column {
        if (!first && style != null) Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(0.5.dp).background(style.outline))
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .selectable(selected = false, role = Role.Button, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onClick()
                }
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) { text() }
    }
}

/**
 * Sub-pages of a tab as one long glass pill (HQ's Overview, Apartment, Money...). It moves exactly like the nav pill:
 * the capsule stretches toward the picked label and settles (460 ms, leading edge first), a finger on the pill lifts it
 * (it grows, catches the light and follows the finger with a tick on each label) and picks where you let go, and a
 * touch blooms a soft glow. When the labels overflow, holding near either end scrolls the pill along. All the motion
 * is drawn, not recomposed, so a drag costs one redraw per frame.
 */
@Composable
fun GlassSubTabs(
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    style: GlassStyle,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val scroll = androidx.compose.foundation.rememberScrollState()
    val lefts = remember(labels) { androidx.compose.runtime.mutableStateListOf<Float>().apply { repeat(labels.size) { add(0f) } } }
    val widths = remember(labels) { androidx.compose.runtime.mutableStateListOf<Float>().apply { repeat(labels.size) { add(0f) } } }
    var dragIdx by remember { mutableStateOf(-1) }
    var fingerX by remember { mutableStateOf(0f) }
    val sel = selected.coerceIn(0, (labels.size - 1).coerceAtLeast(0))
    val shownIdx = if (dragIdx >= 0) dragIdx else sel
    val reduce = rememberReduceMotion()
    val ready = widths.isNotEmpty() && widths.all { it > 0f }
    val dragging = dragIdx >= 0
    // The capsule: where it sits and how it stretches, as in GlassPillNav.
    val move = remember { androidx.compose.animation.core.Animatable(1f) }
    val liftA = remember { androidx.compose.animation.core.Animatable(0f) }
    val shown = remember { floatArrayOf(Float.NaN, Float.NaN) }
    var fromL by remember { mutableStateOf(0f) }
    var fromR by remember { mutableStateOf(0f) }
    val targetL = lefts.getOrElse(sel) { 0f }; val targetW = widths.getOrElse(sel) { 0f }
    androidx.compose.runtime.LaunchedEffect(sel, ready, dragging, targetL, targetW) {
        if (dragging || !ready) return@LaunchedEffect
        if (shown[0].isNaN()) { fromL = targetL; fromR = targetL + targetW } else { fromL = shown[0]; fromR = shown[1] }
        move.snapTo(0f)
        move.animateTo(1f, tween(if (reduce) 0 else 460, easing = androidx.compose.animation.core.LinearEasing))
    }
    androidx.compose.runtime.LaunchedEffect(dragging) {
        liftA.animateTo(if (dragging && !reduce) 1f else 0f, tween(if (dragging) 260 else 380, easing = androidx.compose.animation.core.CubicBezierEasing(0.3f, 1.25f, 0.5f, 1f)))
    }
    var glowAt by remember { mutableStateOf(-1) }
    var glowTick by remember { mutableStateOf(0) }
    val glow = remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(glowTick) {
        if (glowAt >= 0 && !reduce) { glow.snapTo(0.9f); glow.animateTo(0f, tween(520, easing = FastOutSlowInEasing)) }
    }
    // Keep the picked label in view.
    androidx.compose.runtime.LaunchedEffect(sel, targetL, targetW) {
        if (targetW > 0f && !dragging) {
            val pad = with(density) { 24.dp.toPx() }
            if (targetL - pad < scroll.value) scroll.animateScrollTo((targetL - pad).toInt().coerceAtLeast(0))
            else if (targetL + targetW + pad > scroll.value + scroll.viewportSize) scroll.animateScrollTo((targetL + targetW + pad - scroll.viewportSize).toInt())
        }
    }
    val shape = RoundedCornerShape(WoozyTokens.Radius.pill)
    fun idxAt(viewX: Float): Int? { val x = viewX + scroll.value; return lefts.indices.firstOrNull { x >= lefts[it] && x < lefts[it] + widths[it] } }
    fun move(viewX: Float) { fingerX = viewX; val i = idxAt(viewX); if (i != null && i != dragIdx) { dragIdx = i; haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } }
    fun end() { val i = dragIdx; dragIdx = -1; if (i >= 0 && i != selected) { glowAt = i; glowTick++; onSelect(i) } }
    androidx.compose.runtime.LaunchedEffect(dragging) {
        if (!dragging) return@LaunchedEffect
        val edge = with(density) { 40.dp.toPx() }
        while (true) {
            val v = scroll.viewportSize.toFloat()
            val d = when { fingerX < edge -> -(edge - fingerX) / 3f; fingerX > v - edge -> (fingerX - (v - edge)) / 3f; else -> 0f }
            if (d != 0f) { scroll.dispatchRawDelta(d); move(fingerX) }
            kotlinx.coroutines.delay(16)
        }
    }
    val leadE = remember { androidx.compose.animation.core.CubicBezierEasing(0.2f, 1.35f, 0.35f, 1f) }
    val trailE = remember { androidx.compose.animation.core.CubicBezierEasing(0.45f, 0f, 0.2f, 1f) }
    Box(
        modifier.fillMaxWidth().height(48.dp).solidGlass(style, shape)
            .pointerInput(labels) {
                detectHorizontalDragGestures(
                    onDragStart = { o -> dragIdx = idxAt(o.x) ?: selected; fingerX = o.x },
                    onHorizontalDrag = { change, _ -> change.consume(); move(change.position.x) },
                    onDragEnd = { end() }, onDragCancel = { dragIdx = -1 },
                )
            },
    ) {
        Box(
            Modifier.fillMaxSize().horizontalScroll(scroll, enabled = false).drawBehind {
                if (!ready) return@drawBehind
                val pad = 5.dp.toPx()
                val lift = liftA.value
                var left: Float; var right: Float; var squash = 1f
                val di = dragIdx
                if (di >= 0) {
                    // Held: the capsule follows the finger, its width easing between the labels it passes over.
                    val c = fingerX + scroll.value
                    val ci = lefts[di] + widths[di] / 2f
                    val j = if (c >= ci) di + 1 else di - 1
                    val w = if (j !in lefts.indices) widths[di] else {
                        val cj = lefts[j] + widths[j] / 2f
                        val f = (kotlin.math.abs(c - ci) / kotlin.math.abs(cj - ci).coerceAtLeast(1f)).coerceIn(0f, 1f)
                        widths[di] + (widths[j] - widths[di]) * f
                    }
                    left = (c - w / 2f).coerceIn(lefts.first(), (lefts.last() + widths.last() - w).coerceAtLeast(lefts.first())); right = left + w
                } else {
                    val tl = lefts[sel]; val tr = tl + widths[sel]
                    if (shown[0].isNaN()) { left = tl; right = tr } else {
                        val t = move.value
                        val toRight = tl >= fromL
                        val lead = leadE.transform(t); val trail = trailE.transform(t)
                        left = fromL + (tl - fromL) * (if (toRight) trail else lead)
                        right = fromR + (tr - fromR) * (if (toRight) lead else trail)
                        if (tl != fromL) squash = 1f - 0.14f * (1f - kotlin.math.abs(2 * t - 1))
                    }
                }
                shown[0] = left; shown[1] = right
                val grow = 6.dp.toPx() * lift
                val pinch = 8.dp.toPx() * (1f - squash) - 3.dp.toPx() * lift
                val x = left - grow; val y = pad + pinch
                val cw = (right - left + grow * 2f).coerceAtLeast(1f); val ch = (size.height - y * 2f).coerceAtLeast(1f)
                // Press glow, blooming from the touched label.
                val ga = glowAt
                if (glow.value > 0f && ga in lefts.indices) {
                    val cx = lefts[ga] + widths[ga] / 2f
                    val r = size.height * (1.2f + (1f - glow.value) * 1.4f)
                    drawCircle(androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color.White.copy(alpha = 0.22f * glow.value), Color.Transparent), center = Offset(cx, size.height / 2f), radius = r), radius = r, center = Offset(cx, size.height / 2f))
                }
                val cr = androidx.compose.ui.geometry.CornerRadius(ch / 2f)
                drawRoundRect(style.capsule, Offset(x, y), androidx.compose.ui.geometry.Size(cw, ch), cr)
                if (lift > 0.01f) {
                    drawRoundRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f * lift), Color.White.copy(alpha = 0.06f * lift)), startY = y, endY = y + ch), Offset(x, y), androidx.compose.ui.geometry.Size(cw, ch), cr)
                    drawRoundRect(Color.White.copy(alpha = 0.55f * lift), Offset(x, y), androidx.compose.ui.geometry.Size(cw, ch), cr, style = androidx.compose.ui.graphics.drawscope.Stroke(crispLine(1.dp.toPx())))
                }
                // The same top light as the pill, so it reads as a pressed-in lens.
                drawRoundRect(
                    androidx.compose.ui.graphics.Brush.verticalGradient(0f to Color.White.copy(alpha = if (style.tint.red < 0.5f) 0.10f else 0.35f), 0.5f to Color.Transparent, startY = y, endY = y + ch),
                    Offset(x, y), androidx.compose.ui.geometry.Size(cw, ch), cr, style = androidx.compose.ui.graphics.drawscope.Stroke(crispLine(0.75.dp.toPx())),
                )
            },
        ) {
            Row(Modifier.fillMaxHeight().padding(horizontal = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                labels.forEachIndexed { i, label ->
                    val on = i == shownIdx
                    val ink by androidx.compose.animation.animateColorAsState(if (on) style.ink else style.muted, tween(160), label = "subInk")
                    Box(
                        Modifier.fillMaxHeight()
                            .onSizeChanged { widths[i] = it.width.toFloat() }
                            .onPlaced { c -> lefts[i] = c.positionInParent().x + with(density) { 5.dp.toPx() } }
                            .clip(shape)
                            .tickable(onClickLabel = label) { if (i != selected) { glowAt = i; glowTick++; onSelect(i) } }
                            .semantics { this.selected = i == sel }
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        // One weight for every label, so the row never reflows while the capsule is on its way.
                        androidx.compose.material3.Text(label, maxLines = 1, style = androidx.compose.ui.text.TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = ink))
                    }
                }
            }
        }
    }
}


/** The highlighted capsule in the top pills: it slides and stretches to the chosen item with a soft spring, like the phone's pill. */
@Composable
private fun SlidingCapsule(pos: Pair<Int, Int>?, height: androidx.compose.ui.unit.Dp, colour: Color) {
    if (pos == null) return
    var ready by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) { ready = true }
    val spec = if (ready) androidx.compose.animation.core.spring<Int>(dampingRatio = 0.72f, stiffness = 380f) else androidx.compose.animation.core.snap()
    val x by androidx.compose.animation.core.animateIntAsState(pos.first, spec, label = "capX")
    val w by androidx.compose.animation.core.animateIntAsState(pos.second, spec, label = "capW")
    Box(Modifier.offset { androidx.compose.ui.unit.IntOffset(x, 0) }.width(with(androidx.compose.ui.platform.LocalDensity.current) { w.toDp() }).height(height).clip(RoundedCornerShape(50)).background(colour))
}

/** One round button on the right of [GlassTopBar]. [dot] marks something new; [content] replaces the icon (the profile picture). */
data class GlassAction(val label: String, val icon: ImageVector?, val onClick: () -> Unit, val dot: Boolean = false, val content: (@Composable () -> Unit)? = null)

/**
 * Tablet and desktop navigation (840 dp and wider), laid out like Pebble Planner: the name on the
 * left, the tabs as one glass pill beside it, round actions on the right (search, quick add, notifications,
 * day or night, profile). Under it, the tab's pages as a second glass pill you can slide. The name is a button
 * that goes home.
 * Phones keep [GlassPillNav].
 */
@Composable
fun GlassTopBar(
    brand: String,
    accent: Color,
    items: List<GlassItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    subPages: List<String>,
    selectedSub: String,
    onSub: (String) -> Unit,
    subColour: Color,
    onBrand: () -> Unit = {},
    actions: List<GlassAction>,
    backdrop: GlassBackdrop,
    style: GlassStyle,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val onInk = if (style.ink.luminance() > 0.5f) Color(0xFF141414) else Color.White
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(start = 24.dp, end = 24.dp, top = 12.dp)) {
    // Narrow tablets: tabs show their names only when picked, so the actions always fit.
    val compact = maxWidth < 1000.dp
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.clip(RoundedCornerShape(50))
                    .selectable(selected = false, role = Role.Button, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onBrand()
                    }
                    .semantics { contentDescription = "$brand, go to the first page" },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(brand, maxLines = 1, style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, color = style.ink))
            }
            Spacer(Modifier.width(18.dp))
            val tabPos = remember { androidx.compose.runtime.mutableStateMapOf<Int, Pair<Int, Int>>() }
            Box(Modifier.glass(backdrop, style, RoundedCornerShape(50)).padding(5.dp).horizontalScroll(androidx.compose.foundation.rememberScrollState())) {
                SlidingCapsule(tabPos[selected], 40.dp, style.ink)
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEachIndexed { i, it ->
                    val on = i == selected
                    Row(
                        Modifier.height(40.dp).clip(RoundedCornerShape(50))
                            .onGloballyPositioned { c -> tabPos[i] = c.positionInParent().x.roundToInt() to c.size.width }
                            .selectable(selected = on, role = Role.Tab, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onSelect(i)
                            }
                            .semantics { contentDescription = it.label + if (it.badge) ", " + (it.badgeLabel ?: "new") else "" }
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        androidx.compose.material3.Icon(if (on) it.iconOn else it.icon, null, tint = if (on) onInk else style.muted, modifier = Modifier.size(18.dp))
                        if (on || !compact) Text(it.label, maxLines = 1, style = TextStyle(fontSize = 15.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, color = if (on) onInk else style.muted))
                        if (it.badge) Box(Modifier.size(6.dp).clip(CircleShape).background(if (on) onInk else style.ink))
                    }
                }
            }
            }
            Spacer(Modifier.weight(1f).widthIn(min = 16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                actions.forEach { a ->
                    Box(
                        Modifier.size(44.dp).glass(backdrop, style, CircleShape).clip(CircleShape)
                            .selectable(selected = false, role = Role.Button, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); a.onClick()
                            }
                            .semantics { contentDescription = a.label + if (a.dot) ", something new" else "" },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (a.content != null) a.content.invoke()
                        else if (a.icon != null) androidx.compose.material3.Icon(a.icon, null, tint = style.ink, modifier = Modifier.size(20.dp))
                        if (a.dot) Box(Modifier.align(Alignment.TopEnd).padding(top = 9.dp, end = 10.dp).size(8.dp).clip(CircleShape).background(Color(0xFFD14B2A)))
                    }
                }
            }
        }
        // The page pill fades to the new tab's pages; picking a page inside a tab slides the capsule.
        androidx.compose.animation.AnimatedContent(
            targetState = subPages,
            transitionSpec = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220)).togetherWith(androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120))) },
            label = "subPill",
        ) { subList ->
        val subPos = remember { androidx.compose.runtime.mutableStateMapOf<Int, Pair<Int, Int>>() }
        if (subList.isNotEmpty()) Box(
            Modifier.padding(top = 6.dp).glass(backdrop, style, RoundedCornerShape(50)).padding(5.dp).horizontalScroll(androidx.compose.foundation.rememberScrollState()),
        ) {
            SlidingCapsule(subPos[listOf("").plus(subList).indexOf(selectedSub)], 36.dp, subColour)
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
            val onSubInk = if (subColour.luminance() > 0.5f) Color(0xFF141414) else Color.White
            listOf("") .plus(subList).forEachIndexed { pi, p ->
                val on = p == selectedSub
                Box(
                    Modifier.height(36.dp).clip(RoundedCornerShape(50))
                        .onGloballyPositioned { c -> subPos[pi] = c.positionInParent().x.roundToInt() to c.size.width }
                        .selectable(selected = on, role = Role.Tab, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onSub(p)
                        }.padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(p.ifEmpty { "Overview" }, maxLines = 1, style = TextStyle(fontSize = 14.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, color = if (on) onSubInk else style.muted))
                }
            }
            }
        }
        }
    }
    }
}
