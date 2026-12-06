package uk.woozy.hq

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp

/**
 * Cards in [columns] columns, each placed in the column that is shortest so far, in order. A card that draws
 * nothing (no heads up today, no brief yet) takes no slot, so a column never sits empty while another is long.
 */
@Composable
internal fun Masonry(columns: Int, gapX: Dp, gapY: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, cs ->
        val n = columns.coerceAtLeast(1)
        val gx = gapX.roundToPx(); val gy = gapY.roundToPx()
        val colW = ((cs.maxWidth - gx * (n - 1)) / n).coerceAtLeast(0)
        val heights = IntArray(n)
        val placed = measurables.map { m ->
            val p = m.measure(Constraints.fixedWidth(colW))
            if (p.height == 0) Triple(p, -1, 0) else {
                val col = heights.indices.minBy { heights[it] }
                val y = heights[col] + if (heights[col] > 0) gy else 0
                heights[col] = y + p.height
                Triple(p, col, y)
            }
        }
        layout(cs.maxWidth, heights.maxOrNull() ?: 0) {
            placed.forEach { (p, col, y) -> if (col >= 0) p.place(col * (colW + gx), y) }
        }
    }
}
