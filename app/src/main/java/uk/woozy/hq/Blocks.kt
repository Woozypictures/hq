package uk.woozy.hq

import android.Manifest
import android.content.ClipboardManager
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.shape.CircleShape
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.CalendarContract
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.Icon
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.IntrinsicSize
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.zIndex
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

// Shared building blocks for HQ cards (section titles, panels, pills), used by MainActivity and the Create pages.

    @Composable
    internal fun Section(title: String, link: String? = null, onLink: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
        val th = LocalTh.current
        val inGrid = LocalInCardGrid.current
        Column((if (inGrid) Modifier else Modifier.riseIn("sec:$title").scrollAway()).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // The title itself is the link when there is somewhere to go. No side labels.
            // A chevron after the title shows it opens something; plain titles have none.
            Row(Modifier.fillMaxWidth().then(if (onLink != null) Modifier.tickable(onClickLabel = "Open $title") { onLink() } else Modifier).padding(vertical = if (onLink != null) 4.dp else 0.dp),
                verticalAlignment = Alignment.CenterVertically) {
                T(title, if (th.glass) 13.sp else if (th.flat) 20.sp else 18.sp, if (th.glass) th.muted else th.fg,
                    weight = if (th.flat) FontWeight.SemiBold else FontWeight.Bold, caps = true, tracking = if (th.flat) (-0.2).sp else TextUnit.Unspecified)
                if (onLink != null) Icon(Icons.Rounded.ChevronRight, null, tint = th.muted, modifier = Modifier.size(if (th.glass) 16.dp else 20.dp))
            }
            content()
        }
    }

    @Composable
    internal fun Panel(content: @Composable ColumnScope.() -> Unit) {
        Column(Modifier.fillMaxWidth().card(18.dp).padding(vertical = 4.dp), content = content)
    }

    @Composable
    internal fun Muted(t: String) {
        Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) { T(t, 14.sp, LocalTh.current.muted) }
    }

    /** An empty card that says what goes here and offers one way to fill it. */
    @Composable
    internal fun EmptyNote(title: String, hint: String, action: String? = null, onAction: (() -> Unit)? = null) {
        val th = LocalTh.current
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            T(title, 15.sp, th.fg, weight = FontWeight.SemiBold)
            T(hint, 13.sp, th.muted)
            if (action != null && onAction != null) Box(Modifier.padding(top = 8.dp)) { Pill(action, onAction) }
        }
    }

    @Composable
    internal fun Pill(label: String, onClick: () -> Unit) {
        val th = LocalTh.current
        Box(Modifier.clip(RoundedCornerShape(50)).background(if (th.glass) Color(0x1FFFFFFF) else lerp(th.panel, th.fg, 0.07f))
            .pressable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp)) {
            T(label, 12.sp, if (th.glass) th.muted else th.fg, weight = FontWeight.SemiBold, caps = true)
        }
    }

    @Composable
    internal fun Segments(pct: Float, tc: Color, height: Dp = 12.dp) {
        val th = LocalTh.current
        // KWGT-style squares, kept, but soft: rounded ends, the fill grows in smoothly and the edge square fills part way.
        val f by androidx.compose.animation.core.animateFloatAsState(pct.coerceIn(0f, 1f), androidx.compose.animation.core.tween(700, easing = androidx.compose.animation.core.FastOutSlowInEasing), label = "segments")
        Canvas(Modifier.fillMaxWidth().height(height)) {
            val n = 30
            val slot = size.width / n
            val w = slot * 0.55f
            val r = androidx.compose.ui.geometry.CornerRadius(minOf(w, size.height) / 2.5f)
            val on = if (th.glass) Color.White else tc
            val off = if (th.glass) Color(0x33FFFFFF) else tc.copy(alpha = 0.14f)
            for (i in 0 until n) {
                val x = i * slot + (slot - w) / 2
                drawRoundRect(off, Offset(x, 0f), Size(w, size.height), r)
                val k = (f * n - i).coerceIn(0f, 1f)
                if (k > 0f) drawRoundRect(on.copy(alpha = on.alpha * (0.45f + 0.55f * k)), Offset(x, 0f), Size(w, size.height), r)
            }
        }
    }
