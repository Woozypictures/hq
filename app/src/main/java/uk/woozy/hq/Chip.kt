package uk.woozy.hq

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * HQ's one chip: the same size as Woozy Fit's HqChip (40 dp tall, 14 dp sides, 13 sp semibold), a haptic tick,
 * no ripple, and announced as a selected or unselected choice. [tint] is the tab colour; Home uses the first one.
 */
@Composable
internal fun HqChip(text: String, selected: Boolean, tint: Color? = null, caps: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val th = LocalTh.current
    val tc = tint ?: th.tab[0]
    val view = androidx.compose.ui.platform.LocalView.current
    Box(
        modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(50))
            .background(if (selected) (if (th.glass) Color(0x55FFFFFF) else tc) else if (th.glass) Color(0x1FFFFFFF) else lerp(th.panel, tc, 0.12f))
            .selectable(selected = selected, role = Role.RadioButton, interactionSource = remember { MutableInteractionSource() }, indication = null, enabled = true, onClick = { crispTick(view); onClick() })
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        T(text, 13.sp, if (selected && !th.glass) th.onTab else if (th.glass) th.fg else lerp(th.fg, tc, 0.75f), weight = FontWeight.SemiBold, caps = caps, maxLines = 1)
    }
}
