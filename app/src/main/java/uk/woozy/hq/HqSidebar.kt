package uk.woozy.hq

import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MenuOpen
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * Tablet and desktop-width navigation for HQ (840 dp and wider). Phones keep the floating pill.
 * A glass sidebar on the left: a slim icon rail by default, the hamburger springs it open into a full menu
 * with labels and each tab's sub-pages (website style). The content beside it moves over as it opens.
 * HQ only: GlassNav.kt stays identical to Woozy Fit's.
 */

val SidebarRail = 84.dp
val SidebarOpen = 272.dp

/** Width the sidebar takes, animated, so the content can sit beside it. */
@Composable
fun sidebarWidth(open: Boolean): Dp {
    val reduce = rememberReduceMotion()
    val w by animateDpAsState(
        if (open) SidebarOpen else SidebarRail,
        if (reduce) tween(0) else spring(dampingRatio = 0.86f, stiffness = 380f), label = "sideW",
    )
    return w
}

@Composable
fun GlassSidebar(
    width: Dp,
    open: Boolean,
    onToggle: () -> Unit,
    items: List<GlassItem>,
    colours: List<Color>,
    selected: Int,
    onSelect: (Int) -> Unit,
    subPages: (Int) -> List<String>,
    selectedSub: String,
    onSub: (String) -> Unit,
    onSettings: () -> Unit,
    backdrop: GlassBackdrop,
    style: GlassStyle,
    modifier: Modifier = Modifier,
    /** Count beside a tab (index) or one of its pages ("index/Page"); 0 hides it. */
    badge: (String) -> Int = { 0 },
) {
    val haptic = LocalHapticFeedback.current
    val reduce = rememberReduceMotion()
    val density = LocalDensity.current
    // 0 when a rail, 1 when open: labels fade and slide in after the panel starts to widen.
    val k by animateFloatAsState(if (open) 1f else 0f, if (reduce) tween(0) else tween(if (open) 260 else 120, delayMillis = if (open) 70 else 0), label = "sideK")
    // Tabs whose pages are folded away (tap the open tab again to fold or unfold).
    var folded by remember { mutableStateOf(setOf<Int>()) }
    val rowTops = remember { mutableStateMapOf<Int, Float>() }
    val rowHeights = remember { mutableStateMapOf<Int, Float>() }
    val capY = remember { Animatable(0f) }
    val capH = remember { Animatable(0f) }
    val top = rowTops[selected]; val h = rowHeights[selected]
    LaunchedEffect(top, h) {
        if (top == null || h == null) return@LaunchedEffect
        if (capH.value == 0f || reduce) { capY.snapTo(top); capH.snapTo(h) }
        else { kotlinx.coroutines.coroutineScope {
            launch { capY.animateTo(top, spring(dampingRatio = 0.8f, stiffness = 520f)) }
            launch { capH.animateTo(h, spring(dampingRatio = 0.8f, stiffness = 520f)) }
        } }
    }
    val panel = RoundedCornerShape(28.dp)
    // A compact floating panel: only as tall as its contents (scrolls if the screen is shorter), not the whole height.
    Box(
        modifier.fillMaxHeight().width(width).windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(start = 12.dp, top = 12.dp, bottom = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
    Box(Modifier.fillMaxWidth().glass(backdrop, style, panel)) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 12.dp)) {
            // Hamburger: icon morphs between Menu and MenuOpen with a small turn.
            val turn by animateFloatAsState(if (open) 180f else 0f, if (reduce) tween(0) else spring(dampingRatio = 0.7f, stiffness = 420f), label = "burger")
            Row(
                Modifier.height(52.dp).clickable(MutableInteractionSource(), null) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onToggle() },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(width = 54.dp, height = 52.dp), contentAlignment = Alignment.Center) {
                    Icon(if (turn > 90f) Icons.Rounded.MenuOpen else Icons.Rounded.Menu, contentDescription = if (open) "Close menu" else "Open menu",
                        tint = style.ink, modifier = Modifier.size(26.dp).graphicsLayer { rotationY = if (turn > 90f) turn - 180f else turn })
                }
                if (k > 0f) Row(Modifier.graphicsLayer { alpha = k; translationX = (1f - k) * -24f }, verticalAlignment = Alignment.CenterVertically) {
                    Text("WOOZY HQ", maxLines = 1, style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, color = style.ink))
                    // Beta tag in the nav's own colour (the picked tab's accent).
                    val tagBg = colours.getOrElse(selected) { style.ink }
                    Box(Modifier.padding(start = 8.dp).background(tagBg, RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 3.dp)) {
                        Text("beta", maxLines = 1, style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (tagBg.luminance() > 0.55f) Color.Black else Color.White))
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Box(Modifier.weight(1f, fill = false).fillMaxWidth()) {
                // Selected capsule slides between rows on a spring (same lens look as the phone pill).
                if (capH.value > 0f) Box(
                    Modifier.offset { androidx.compose.ui.unit.IntOffset(0, capY.value.toInt()) }
                        .fillMaxWidth().height(with(density) { capH.value.toDp() })
                        .background(style.capsule, RoundedCornerShape(18.dp)),
                )
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items.forEachIndexed { i, item ->
                        val on = i == selected
                        val tint by animateColorAsState(if (on) style.ink else style.muted, tween(160), label = "sideTint")
                        val pop = remember { Animatable(1f) }
                        LaunchedEffect(on) { if (on && !reduce) { pop.snapTo(0.86f); pop.animateTo(1f, WoozyTokens.Motion.pop) } }
                        // Measure against the scrolling list (the wrapper's position), not the wrapper itself, or every
                        // row reports 0 and the highlight never leaves the first tab.
                        Column(Modifier.onGloballyPositioned { rowTops[i] = it.positionInParent().y }) {
                            Row(
                                Modifier.fillMaxWidth().height(56.dp)
                                    .onGloballyPositioned { rowHeights[i] = it.size.height.toFloat() }
                                    .clickable(MutableInteractionSource(), null) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        if (on && open && subPages(i).isNotEmpty()) folded = if (i in folded) folded - i else folded + i
                                        else { folded = folded - i; onSelect(i) }
                                    }
                                    .semantics { if (open && subPages(i).isNotEmpty() && on) stateDescription = if (i in folded) "Pages hidden" else "Pages shown" },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                // A tab's count includes its pages' counts while those pages are not on show.
                                val subsShown = open && on && subPages(i).isNotEmpty() && i !in folded
                                val n = badge("$i") + (if (subsShown) 0 else subPages(i).sumOf { badge("$i/$it") })
                                Box(Modifier.width(54.dp), contentAlignment = Alignment.Center) {
                                    // Filled when picked, outlined when not; a dot for news (same as the pill).
                                    Icon(if (on) item.iconOn else item.icon, contentDescription = item.label + (if (n > 0) ", $n" else "") + (item.badgeLabel?.takeIf { item.badge }?.let { ", $it" } ?: ""), tint = tint, modifier = Modifier.size(26.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value })
                                    if (item.badge && n == 0) Box(Modifier.align(Alignment.TopEnd).padding(top = 12.dp, end = 12.dp).size(8.dp).background(style.ink, RoundedCornerShape(50)))
                                    if (n > 0 && k < 1f) NavCount(n, style, Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 6.dp).graphicsLayer { alpha = 1f - k })
                                }
                                if (k > 0f) Text(item.label, maxLines = 1, overflow = TextOverflow.Clip,
                                    style = TextStyle(fontSize = 16.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, color = tint),
                                    modifier = Modifier.graphicsLayer { alpha = k; translationX = (1f - k) * -24f })
                                if (k > 0f && (on || n > 0)) {
                                    Spacer(Modifier.weight(1f))
                                    if (n > 0) NavCount(n, style, Modifier.padding(end = if (on) 10.dp else 14.dp).graphicsLayer { alpha = k })
                                    if (on) Box(Modifier.padding(end = 14.dp).size(8.dp).graphicsLayer { alpha = k }.background(colours.getOrElse(i) { style.ink }, RoundedCornerShape(50)))
                                }
                            }
                            // Sub-pages unfold under the selected tab when the menu is open.
                            val subs = subPages(i)
                            AnimatedVisibility(
                                visible = open && on && subs.isNotEmpty() && i !in folded,
                                enter = expandVertically(spring(dampingRatio = 0.86f, stiffness = 420f)) + fadeIn(tween(200, 60)),
                                exit = shrinkVertically(spring(dampingRatio = 0.9f, stiffness = 600f)) + fadeOut(tween(90)),
                            ) {
                                Column(Modifier.padding(start = 54.dp, top = 6.dp, bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    (listOf("" to "Overview") + subs.map { it to it }).forEach { (key, label) ->
                                        val subOn = selectedSub == key
                                        Row(
                                            Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(14.dp))
                                                .background(if (subOn) style.capsule else Color.Transparent)
                                                .clickable(MutableInteractionSource(), null) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onSub(key) }
                                                .padding(horizontal = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                                                style = TextStyle(fontSize = 14.sp, fontWeight = if (subOn) FontWeight.SemiBold else FontWeight.Medium, color = if (subOn) style.ink else style.muted))
                                            val sn = if (key.isEmpty()) 0 else badge("$i/$key")
                                            if (sn > 0) NavCount(sn, style)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().height(52.dp).clickable(MutableInteractionSource(), null) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onSettings() },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.width(54.dp), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = style.muted, modifier = Modifier.size(24.dp)) }
                if (k > 0f) Text("Settings", maxLines = 1, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, color = style.muted),
                    modifier = Modifier.graphicsLayer { alpha = k; translationX = (1f - k) * -24f })
            }
        }
    }
    }
}

/** A small count pill for the menu. */
@Composable
private fun NavCount(n: Int, style: GlassStyle, modifier: Modifier = Modifier) {
    Box(modifier.height(18.dp).widthIn(min = 18.dp).background(style.ink.copy(alpha = 0.1f), RoundedCornerShape(50)).padding(horizontal = 5.dp), contentAlignment = Alignment.Center) {
        Text(if (n > 99) "99+" else "$n", maxLines = 1, style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = style.ink, fontFeatureSettings = "tnum"))
    }
}
