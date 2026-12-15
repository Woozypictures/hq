package uk.woozy.hq

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * Pomodoro for work and study (Career): 25 minutes of focus, then a 5 minute break, every fourth break 15.
 * The end time is saved, so the timer keeps going if HQ closes; a buzz when a block ends.
 */
internal object FocusStore {
    private fun p(c: Context) = c.getSharedPreferences("focus", Context.MODE_PRIVATE)
    fun end(c: Context) = p(c).getLong("end", 0L)
    fun left(c: Context) = p(c).getLong("left", 0L)
    fun mode(c: Context) = p(c).getString("mode", "focus") ?: "focus"
    fun done(c: Context) = if (p(c).getString("day", "") == java.time.LocalDate.now().toString()) p(c).getInt("done", 0) else 0
    fun save(c: Context, end: Long, left: Long, mode: String, done: Int) =
        p(c).edit().putLong("end", end).putLong("left", left).putString("mode", mode).putInt("done", done).putString("day", java.time.LocalDate.now().toString()).apply()
}

@Composable
internal fun FocusCard() {
    val th = LocalTh.current
    val ctx = LocalContext.current
    fun length(m: String, done: Int) = when (m) { "focus" -> 25; else -> if (done > 0 && done % 4 == 0) 15 else 5 } * 60_000L
    var mode by remember { mutableStateOf(FocusStore.mode(ctx)) }
    var done by remember { mutableStateOf(FocusStore.done(ctx)) }
    var end by remember { mutableLongStateOf(FocusStore.end(ctx)) }
    var paused by remember { mutableLongStateOf(FocusStore.left(ctx)) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val running = end > 0
    LaunchedEffect(running) { while (end > 0) { now = System.currentTimeMillis(); if (now >= end) break; delay(500) } }
    // A block finished: buzz, count it, and line up the next one (paused, so you choose when to start).
    if (running && now >= end) {
        LaunchedEffect(end) {
            uk.woozy.hq.HqBuzz.pulse(ctx)
            val nextDone = if (mode == "focus") done + 1 else done
            val next = if (mode == "focus") "break" else "focus"
            mode = next; done = nextDone; end = 0L; paused = 0L
            FocusStore.save(ctx, 0L, 0L, next, nextDone)
        }
    }
    val total = length(mode, done)
    val left = when { running -> (end - now).coerceAtLeast(0); paused > 0 -> paused; else -> total }
    val acc = th.tab[3]
    Section("Focus") {
        Column(Modifier.fillMaxWidth().card(22.dp).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            T(if (mode == "focus") "FOCUS" else "BREAK", 12.sp, th.muted, weight = FontWeight.SemiBold, tracking = 2.sp)
            T("%d:%02d".format(left / 60_000, (left / 1000) % 60), 56.sp, th.fg, weight = FontWeight.Bold, tracking = (-1.5).sp)
            Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)).background(lerp(th.panel, th.fg, 0.10f))) {
                Box(Modifier.fillMaxWidth((1f - left / total.toFloat()).coerceIn(0f, 1f)).height(6.dp).clip(RoundedCornerShape(50)).background(acc))
            }
            T(if (done == 1) "1 focus block done today" else "$done focus blocks done today", 13.sp, th.muted)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                @Composable fun btn(label: String, main: Boolean, mod: Modifier, go: () -> Unit) {
                    Box(
                        mod.height(44.dp).clip(RoundedCornerShape(50)).background(if (main) acc else lerp(th.panel, th.fg, 0.08f)).tickable(onClickLabel = label, onClick = go),
                        contentAlignment = Alignment.Center,
                    ) { T(label, 15.sp, if (main) th.onTab else th.fg, weight = FontWeight.SemiBold) }
                }
                btn(if (running) "Pause" else if (paused > 0) "Resume" else "Start", true, Modifier.weight(1f)) {
                    if (running) { paused = (end - System.currentTimeMillis()).coerceAtLeast(1000); end = 0L }
                    else { end = System.currentTimeMillis() + (if (paused > 0) paused else total); paused = 0L; now = System.currentTimeMillis() }
                    FocusStore.save(ctx, end, paused, mode, done)
                }
                btn(if (mode == "focus") "Skip to break" else "Skip break", false, Modifier.weight(1f)) {
                    val next = if (mode == "focus") "break" else "focus"
                    mode = next; end = 0L; paused = 0L
                    FocusStore.save(ctx, 0L, 0L, next, done)
                }
            }
            if (running || paused > 0 || done > 0) T("Reset", 13.sp, th.muted, Modifier.clip(RoundedCornerShape(50)).tickable { mode = "focus"; done = 0; end = 0L; paused = 0L; FocusStore.save(ctx, 0L, 0L, "focus", 0) }.padding(horizontal = 12.dp, vertical = 6.dp), weight = FontWeight.Medium)
        }
    }
}

/** Two short buzzes, the same feel as Woozy Fit's rest-over pulse. */
internal object HqBuzz {
    fun pulse(c: Context) {
        val v = if (android.os.Build.VERSION.SDK_INT >= 31) (c.getSystemService(android.os.VibratorManager::class.java))?.defaultVibrator
            else @Suppress("DEPRECATION") c.getSystemService(android.os.Vibrator::class.java)
        runCatching { v?.vibrate(android.os.VibrationEffect.createWaveform(longArrayOf(0, 120, 120, 120), -1)) }
    }
}
