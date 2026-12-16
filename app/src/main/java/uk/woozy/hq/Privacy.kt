package uk.woozy.hq

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.matchParentSize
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

/** Wraps money content: the same content stays in place (so nothing reloads), blurred and covered while privacy mode is on. */
@Composable
internal fun Private(content: @Composable () -> Unit) {
    val hide = Privacy.hidden
    val th = LocalTh.current
    val blurOk = Build.VERSION.SDK_INT >= 31
    Box(Modifier.fillMaxWidth()) {
        Box(
            (if (hide && blurOk) Modifier.blur(22.dp, BlurredEdgeTreatment.Unbounded) else Modifier)
                .then(if (hide) Modifier.clearAndSetSemantics { } else Modifier),
        ) { content() }
        if (hide) Box(
            Modifier.matchParentSize().clip(RoundedCornerShape(22.dp))
                // Below Android 12 there is no blur, so the cover is solid instead.
                .background(if (blurOk) th.panel.copy(alpha = 0.28f) else th.panel)
                // Taps stop here, so nothing underneath opens; a drag still scrolls the page.
                .pointerInput(Unit) { detectTapGestures { } }
                .semantics { contentDescription = "Hidden. Press the eye to show." },
        )
    }
}
