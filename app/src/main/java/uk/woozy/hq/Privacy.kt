package uk.woozy.hq

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.BlurredEdgeTreatment

/**
 * Privacy mode: for opening HQ in public. When on, everything that shows money (Flat, Money, Apartment, Portfolios,
 * Finances) is blurred and frosted over and cannot be tapped, until the eye in the Life header is pressed.
 * It is kept per device (the desktop has its own), so hiding it here never hides it somewhere you are reading it.
 */
object Privacy {
    var hidden by mutableStateOf(false)
}

/** True inside [Private]: text with figures in it is blurred while privacy mode is on (see T in Theme.kt). */
internal val LocalHideText = androidx.compose.runtime.compositionLocalOf { false }

/**
 * Wraps money content. Only the figures are blurred, like a banking app: labels, bars and charts stay. It starts hidden;
 * a tap on the card shows it (the tap is not passed on), and the eye hides everything again. The content stays in place
 * when toggled, so nothing reloads.
 */
@Composable
internal fun Private(content: @Composable () -> Unit) {
    val hide = Privacy.hidden
    var shown by androidx.compose.runtime.remember(hide) { mutableStateOf(false) }
    val active = hide && !shown
    androidx.compose.runtime.CompositionLocalProvider(LocalHideText provides active) {
        Box(Modifier.fillMaxWidth()) {
            // A Box stacks whatever it holds, and a page emits several cards in a row: lay them out as the page's own column does.
            androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth(), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(20.dp)) { content() }
            if (active) Box(
                Modifier.matchParentSize()
                    .pointerInput(Unit) { detectTapGestures { shown = true } }
                    .semantics { contentDescription = "Figures hidden. Tap to show." },
            )
        }
    }
}
