package uk.woozy.hq

import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.animation.togetherWith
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
import androidx.compose.ui.semantics.customActions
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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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

private val UK = Locale.UK
private fun icon(d: String): ImageVector = ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
    .addPath(pathData = addPathNodes(d), fill = SolidColor(Color.Black)).build()
private val TAB_ICONS = listOf(
    icon("M3,13h8L11,3L3,3v10zM3,21h8v-6L3,15v6zM13,21h8L21,11h-8v10zM13,3v6h8L21,3h-8z"),
    icon("M12,12c2.21,0 4,-1.79 4,-4s-1.79,-4 -4,-4 -4,1.79 -4,4 1.79,4 4,4zM12,14c-2.67,0 -8,1.34 -8,4v2h16v-2c0,-2.66 -5.33,-4 -8,-4z"),
    icon("M12,21.35l-1.45,-1.32C5.4,15.36 2,12.28 2,8.5 2,5.42 4.42,3 7.5,3c1.74,0 3.41,0.81 4.5,2.09C13.09,3.81 14.76,3 16.5,3 19.58,3 22,5.42 22,8.5c0,3.78 -3.4,6.86 -8.55,11.54L12,21.35z"),
    icon("M20,6h-4L16,4c0,-1.11 -0.89,-2 -2,-2h-4c-1.11,0 -2,0.89 -2,2v2L4,6c-1.11,0 -1.99,0.89 -1.99,2L2,19c0,1.11 0.89,2 2,2h16c1.11,0 2,-0.89 2,-2L22,8c0,-1.11 -0.89,-2 -2,-2zM10,4h4v2h-4L10,4z"),
    icon("M7,14c-1.66,0 -3,1.34 -3,3 0,1.31 -1.16,2 -2,2 0.92,1.22 2.49,2 4,2 2.21,0 4,-1.79 4,-4 0,-1.66 -1.34,-3 -3,-3zM20.71,4.63l-1.34,-1.34c-0.39,-0.39 -1.02,-0.39 -1.41,0L9,12.25 11.75,15l8.96,-8.96c0.39,-0.39 0.39,-1.02 0,-1.41z"),
)
internal val TAB_NAMES = listOf("Home", "Life", "Health", "Career", "Create")
// Outlined when not picked, filled when picked (as in Woozy Fit).
private val TAB_OUTLINES = listOf(
    androidx.compose.material.icons.Icons.Outlined.Dashboard,
    androidx.compose.material.icons.Icons.Outlined.Person,
    androidx.compose.material.icons.Icons.Outlined.FavoriteBorder,
    androidx.compose.material.icons.Icons.Outlined.Work,
    androidx.compose.material.icons.Icons.Outlined.Brush,
)
private const val REPO_URL = "https://github.com/Woozypictures/hq"

class MainActivity : ComponentActivity() {
    private var snap by mutableStateOf(Snapshot())
    private var cfg by mutableStateOf(Settings())
    private var diag by mutableStateOf<Map<String, SourceState>>(emptyMap())
    private var errlog by mutableStateOf<List<ErrEntry>>(emptyList())
    private var loading by mutableStateOf(false)
    /** A quiet on-device read (Health Connect, watch, Woozy Fit) is running: shown as a small pulsing dot in the header. */
    private var syncing by mutableStateOf(false)
    private var toastTick by mutableStateOf(0L)
    /** What the refresh toast says: the time when everything worked, or which sources failed. */
    private var toastMsg by mutableStateOf("")
    private var settingsOpen by mutableStateOf(false)
    private var settingsStart by mutableStateOf("")
    private var tokenSaved by mutableStateOf(false)
    private var homeEditing by mutableStateOf(false)
    private var ringsShown = false
    /** Opens a sub-page of the current tab (set where the tab's sub-page state lives). */
    private var subGo: (String) -> Unit = {}

    private val calPerm = registerForActivityResult(ActivityResultContracts.RequestPermission()) { askHealth() }
    private val healthPerm = registerForActivityResult(PermissionController.createRequestPermissionResultContract()) { refresh(true) }
    private val notifPerm = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
    /** Google's one-off consent screen for Drive. */
    private val driveAuth = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r -> DriveAuth.finish(this, r.data) }
    init { DriveAuth.launch = { sender -> driveAuth.launch(androidx.activity.result.IntentSenderRequest.Builder(sender).build()) } }
    private var avatarTick by mutableStateOf(0)
    /** Profile picture chosen here: kept, then sent to Notion and the desktop; Woozy Fit copies it from HQ. */
    private val photoPick = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@registerForActivityResult
        val app = applicationContext
        lifecycleScope.launch(Dispatchers.IO) {
            val bytes = runCatching { contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull() ?: return@launch
            runCatching { Avatar.adopt(app, bytes, System.currentTimeMillis()) }
            withContext(Dispatchers.Main) { avatarTick++ }
            val t = Store.token(app)
            if (t.isNotEmpty()) {
                runCatching { Avatar.syncWithNotion(app, t) }.onFailure { e -> Diag.record(app, "Profile picture", friendly(e.message ?: "upload failed").take(200), false) }
                runCatching { HealthShare.push(app, t, Store.load(app), false) }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Phones stay upright; tablets turn freely.
        requestedOrientation = if (resources.configuration.smallestScreenWidthDp < 600) android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            else android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        Demo.apply(this, intent)
        cfg = Cfg.get(this)
        ReduceEffects.on = cfg.reduceEffects
        Privacy.hidden = cfg.hideMoney
        snap = Store.load(this)
        sideOpen = uiPrefs.getBoolean("side_open", false)
        loadDiag()
        tokenSaved = Store.token(this).isNotEmpty()
        RefreshWorker.ensure(this)
        setContent {
            val th = resolveTheme(cfg.theme, cfg.appearance, isSystemInDarkTheme())
            // Follows the setting, including a change adopted from Woozy Fit or the desktop on refresh.
            SideEffect { ReduceEffects.on = cfg.reduceEffects; Privacy.hidden = cfg.hideMoney }
            val view = LocalView.current
            SideEffect {
                val c = WindowCompat.getInsetsController(window, view)
                c.isAppearanceLightStatusBars = !th.dark
                c.isAppearanceLightNavigationBars = !th.dark
            }
            val scheme = if (th.dark) darkColorScheme(background = th.bg, surface = Color(0xFF383838))
            else lightColorScheme(background = th.bg, surface = Color.White)
            MaterialTheme(colorScheme = scheme) {
                val dens = androidx.compose.ui.platform.LocalDensity.current
                CompositionLocalProvider(LocalTh provides th, androidx.compose.foundation.LocalIndication provides NoIndication,
                    androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(dens.density, dens.fontScale * (if (cfg.textSize == "large") 1.12f else 1f))) {
                    // Predictive back: Settings shrinks and slides a touch with the swipe, then closes; let go early and it
                    // settles back.
                    var peek by remember { mutableFloatStateOf(0f) }
                    LaunchedEffect(settingsOpen) { if (settingsOpen) peek = 0f }
                    androidx.activity.compose.PredictiveBackHandler(settingsOpen) { progress ->
                        try {
                            progress.collect { e -> peek = e.progress }
                            settingsOpen = false
                        } catch (e: kotlin.coroutines.cancellation.CancellationException) {
                            peek = 0f
                        }
                    }
                    // Cold start: the same short name screen as Woozy Fit, then it fades into the app.
                    var splash by remember { mutableStateOf(savedInstanceState == null) }
                    LaunchedEffect(Unit) { if (splash) { kotlinx.coroutines.delay(450); splash = false } }
                    // The page colour behind everything: during the Settings slide and predictive back the window used to show
                    // through as black.
                    Box(Modifier.fillMaxSize().background(th.bg)) {
                    // Same as Woozy Fit: Settings pushes in from the right over the tabs (the pill goes with them) and
                    // drops back on the way out.
                    androidx.compose.animation.AnimatedContent(
                        targetState = settingsOpen,
                        // Fit opens and closes a page with GymMane's rise and drop; Settings does the same here.
                        transitionSpec = { val dir = if (targetState) 1 else -1; pageEnter(dir, side = false).togetherWith(pageExit(dir, side = false)) },
                        label = "settings",
                    ) { open ->
                        if (open) Box(Modifier.graphicsLayer {
                            val k = peek.coerceIn(0f, 1f)
                            scaleX = 1f - 0.06f * k; scaleY = 1f - 0.06f * k
                            translationX = 24.dp.toPx() * k; alpha = 1f - 0.2f * k
                        }) {
                            SettingsScreen(
                                s = cfg, onChange = ::update, tokenSaved = tokenSaved, dob = Store.dob(this@MainActivity),
                                snap = snap, diag = diag, errlog = errlog, start = settingsStart,
                                versionText = versionText(), actions = actions(), onBack = { settingsOpen = false },
                            )
                        } else Screen()
                    }
                    // A Notion page opened from a card or a link: drawn here with Back, edits saved to Notion.
                    viewer?.let { vid ->
                        androidx.activity.compose.BackHandler { viewer = null }
                        Box(Modifier.fillMaxSize().background(th.bg).statusBarsPadding()) {
                            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(Modifier.padding(top = 8.dp).clip(RoundedCornerShape(50)).tickable(onClickLabel = "Back") { viewer = null }.padding(horizontal = 6.dp, vertical = 8.dp)) {
                                    T("< Back", 16.sp, th.fg, weight = FontWeight.SemiBold)
                                }
                                TreePage(vid, th.tab[1])
                            }
                        }
                    }
                    // Once: ask Android to let HQ's refresh job, widget and Health Connect reads run on time.
                    var batteryAsk by remember { mutableStateOf(false) }
                    LaunchedEffect(Unit) {
                        val pm = getSystemService(android.os.PowerManager::class.java)
                        val seen = getSharedPreferences("battery", MODE_PRIVATE).getBoolean("asked", false)
                        if (!seen && pm != null && !pm.isIgnoringBatteryOptimizations(packageName)) batteryAsk = true
                    }
                    if (batteryAsk) {
                        val done = { batteryAsk = false; getSharedPreferences("battery", MODE_PRIVATE).edit().putBoolean("asked", true).apply() }
                        // A sheet from the bottom, like every question in the apps (not a pop-up in the middle).
                        @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
                        androidx.compose.material3.ModalBottomSheet(onDismissRequest = done, containerColor = th.panel) {
                            Column(
                                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                T("Keep HQ up to date", 19.sp, th.fg, weight = FontWeight.SemiBold, center = true)
                                T("Let Woozy HQ run without battery limits, so the widget and your health numbers refresh on time in the background.", 14.sp, th.muted, center = true)
                                Box(
                                    Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(50)).background(th.tab[0])
                                        .tickable {
                                            done()
                                            runCatching { startActivity(Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))) }
                                        }.padding(vertical = 14.dp),
                                    contentAlignment = Alignment.Center,
                                ) { T("Allow", 16.sp, th.onTab, weight = FontWeight.SemiBold) }
                                T("Not now", 15.sp, th.muted, Modifier.clip(RoundedCornerShape(50)).tickable { done() }.padding(horizontal = 16.dp, vertical = 10.dp), weight = FontWeight.Medium)
                            }
                        }
                    }
                    androidx.compose.animation.AnimatedVisibility(splash, exit = androidx.compose.animation.fadeOut(tween(220))) {
                        Box(Modifier.fillMaxSize().background(th.bg), contentAlignment = Alignment.Center) {
                            T("Woozy HQ", 20.sp, th.muted, weight = FontWeight.SemiBold)
                        }
                    }
                    }
                }
            }
        }
        if (!Store.asked(this)) { if (Store.token(this).isEmpty()) openSettings("connections") else askPermissions() }
        else if (cfg.refreshOnLaunch) refresh(false)
        // While HQ is on screen, re-read the on-device sources every two minutes (Notion stays on its own schedule).
        lifecycleScope.launch {
            repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
                while (true) { kotlinx.coroutines.delay(120_000); refreshLocal() }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra("refresh", false)) refresh(false)
    }

    override fun onResume() {
        super.onResume()
        cfg = Cfg.get(this) // the look may have changed in Woozy Fit or on the desktop
        val now = System.currentTimeMillis()
        // Opening HQ pulls everything, so changes made on the desktop show straight away (not more than every 20 s).
        if (cfg.refreshOnLaunch && Store.token(this).isNotEmpty() && now - snap.updated > 20_000) refresh(false)
        // Health Connect is on the phone and cheap to read: anything older than a minute is re-read straight away.
        else if (now - Store.localAt(this) > 60_000) refreshLocal()
    }

    private var localJob: kotlinx.coroutines.Job? = null
    private fun refreshLocal() {
        if (loading || localJob?.isActive == true) return
        localJob = lifecycleScope.launch {
            syncing = true
            try { snap = Repo.refreshLocal(this@MainActivity) } catch (_: Exception) { }
            cfg = Cfg.get(this@MainActivity)
            syncing = false
        }
    }

    private fun openSettings(section: String = "") { settingsStart = section; settingsOpen = true }

    private fun loadDiag() { diag = Diag.states(this); errlog = Diag.log(this) }

    private var pushJob: kotlinx.coroutines.Job? = null

    /** Saves settings and applies side effects (schedule, notification permission). */
    private fun update(n: Settings) {
        val old = cfg
        cfg = n
        Cfg.set(this, n)
        // Other settings: newest change wins between HQ and the desktop.
        if (old.copy(theme = n.theme, appearance = n.appearance, reduceEffects = n.reduceEffects) != n) {
            Mirror.changedHere(this)
            // Send it to the desktop now (after a short pause, so dragging a card sends once), not at the next refresh.
            val app = applicationContext
            pushJob?.cancel()
            pushJob = lifecycleScope.launch(Dispatchers.IO) {
                kotlinx.coroutines.delay(1500)
                runCatching { val t = Store.token(app); if (t.isNotEmpty()) HealthShare.push(app, t, Store.load(app), true) }
            }
        }
        // Same look everywhere: tell Woozy Fit now; the desktop follows from the next snapshot.
        if (old.theme != n.theme || old.appearance != n.appearance || old.reduceEffects != n.reduceEffects) {
            val app = applicationContext
            lifecycleScope.launch(Dispatchers.IO) { UiSync.changedHere(app); runCatching { val t = Store.token(app); if (t.isNotEmpty()) HealthShare.push(app, t, Store.load(app), false) } }
        }
        if (old.autoRefresh != n.autoRefresh || old.intervalMin != n.intervalMin) RefreshWorker.reschedule(this)
        val wantsNotif = (n.nOverdue && !old.nOverdue) || (n.nCountdowns && !old.nCountdowns) ||
            (n.nFailed && !old.nFailed) || (n.nSources && !old.nSources)
        if (wantsNotif && !Notifier.allowed(this) && Build.VERSION.SDK_INT >= 33) notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
        val todayK = java.time.LocalDate.now().toString()
        if (old.timezone != n.timezone || PlanCfg.habitsDone(old, todayK) != PlanCfg.habitsDone(n, todayK) || PlanCfg.habits(old) != PlanCfg.habits(n)) HqWidget.updateAll(this)
    }

    private fun refresh(manual: Boolean) {
        if (loading) return
        loading = true
        lifecycleScope.launch {
            val started = System.currentTimeMillis()
            val crashed = try { snap = Repo.refresh(this@MainActivity, manual); false } catch (_: Exception) { true }
            cfg = Cfg.get(this@MainActivity)
            loadDiag()
            loading = false
            if (manual) {
                // Only claim "refreshed" when it worked; otherwise say which sources didn't.
                val failed = diag.values.filter { !it.ok && it.lastAttempt >= started }.map { it.name }
                toastMsg = when {
                    crashed -> "Refresh didn't finish. Showing saved data."
                    failed.isEmpty() -> "Refreshed " + Fmt.clock(System.currentTimeMillis())
                    failed.size == 1 -> failed[0] + " didn't refresh. Showing saved data."
                    else -> failed.size.toString() + " sources didn't refresh. Showing saved data."
                }
                toastTick = System.currentTimeMillis()
            }
        }
    }

    private fun askPermissions() {
        Store.setAsked(this)
        if (!CalendarSrc.granted(this)) calPerm.launch(Manifest.permission.READ_CALENDAR) else askHealth()
    }

    private fun askHealth() {
        if (HealthSrc.available(this)) {
            try { healthPerm.launch(HealthSrc.PERMS + HealthSrc.BACKGROUND) } catch (_: Exception) { refresh(true) }
        } else refresh(true)
    }

    private fun versionText(): String = try {
        val pi = packageManager.getPackageInfo(packageName, 0)
        "${pi.versionName} (build ${pi.longVersionCode})"
    } catch (_: Exception) { "unknown" }

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_LONG).show()

    private fun actions() = SettingsActions(
        saveToken = { Store.setToken(this, it); tokenSaved = Store.token(this).isNotEmpty() },
        saveDob = { Store.setDob(this, it); Mirror.changedHere(this) },
        allowAccess = { askPermissions() },
        refreshNow = { refresh(true) },
        manageHealth = {
            try { startActivity(HealthConnectClient.getHealthConnectManageDataIntent(this)) }
            catch (_: Exception) { try { startActivity(Intent("androidx.health.ACTION_HEALTH_CONNECT_SETTINGS")) } catch (_: Exception) { toast("Open Health Connect from your phone settings") } }
        },
        exportPrefs = {
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, Cfg.s.toJson().toString(2))
            startActivity(Intent.createChooser(send, "Export HQ preferences"))
        },
        importPrefs = {
            val cb = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val txt = cb.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()
            try {
                if (txt.isNullOrBlank()) error("Clipboard is empty")
                update(Settings.fromJson(JSONObject(txt), Settings()))
                toast("Preferences imported")
            } catch (e: Exception) { toast("Couldn't import: copy exported preferences first") }
        },
        clearCache = { Diag.clear(this); snap = Snapshot(); loadDiag(); toast("Cached data cleared. Settings and token kept.") },
        openRepo = { open(REPO_URL) },
        openUrl = { open(it) },
        name = { Store.name(this) },
        saveName = { Store.setName(this, it); Mirror.changedHere(this) },
        height = { Store.heightCm(this) },
        saveHeight = { Store.setHeightCm(this, it) },
        openReleases = { open("$REPO_URL/releases") },
        licenseText = { try { assets.open("licenses/GoogleSans-OFL.txt").bufferedReader().use { it.readText() } } catch (_: Exception) { "Licence file missing" } },
        pickPhoto = { photoPick.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
    )

    /** A Notion page shown inside HQ (over the tabs), so a Notion link never leaves the app. */
    private var viewer by mutableStateOf<String?>(null)

    /** Opens a link: Notion pages inside HQ; anything else in its own app when installed (Gmail), otherwise the browser. */
    private fun open(url: String) {
        if (url.isBlank()) return
        var uri = Uri.parse(url)
        val host = uri.host ?: ""
        if (host.endsWith("notion.so") || host.endsWith("notion.com")) {
            Regex("[0-9a-fA-F]{32}").findAll((uri.path ?: "").replace("-", "")).lastOrNull()?.let { viewer = it.value.lowercase(); return }
        }
        // Notion pages: use the canonical share link (page id only), which the app resolves in any workspace
        if (host.endsWith("notion.so") || host.endsWith("notion.com")) {
            Regex("[0-9a-fA-F]{32}").findAll((uri.path ?: "").replace("-", "")).lastOrNull()?.let { uri = Uri.parse("https://app.notion.com/p/" + it.value.lowercase()) }
        }
        val pkg = when {
            host.endsWith("notion.so") || host.endsWith("notion.com") || host.endsWith("notion.site") -> "notion.id"
            host == "mail.google.com" -> "com.google.android.gm"
            else -> null
        }
        fun tryStart(i: Intent): Boolean = try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true } catch (_: Exception) { false }
        if (pkg != null) {
            // 1. let Android pick the app that owns the link (never the browser)
            if (Build.VERSION.SDK_INT >= 30 &&
                tryStart(Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE).addFlags(Intent.FLAG_ACTIVITY_REQUIRE_NON_BROWSER))) return
            // 2. ask the app directly
            if (tryStart(Intent(Intent.ACTION_VIEW, uri).setPackage(pkg))) return
            // 3. Notion's own scheme
            if (pkg == "notion.id" && tryStart(Intent(Intent.ACTION_VIEW, Uri.parse("notion://www.notion.so" + (uri.path ?: "").removePrefix("/p"))).setPackage(pkg))) return
            // 4. at least open the app
            if (host == "mail.google.com") packageManager.getLaunchIntentForPackage(pkg)?.let { if (tryStart(it)) return }
        }
        tryStart(Intent(Intent.ACTION_VIEW, uri))
    }

    /** Opens a link in a specific app when installed, otherwise in the browser. */
    private fun openApp(pkg: String, url: String) {
        fun go(i: Intent): Boolean = try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true } catch (_: Exception) { false }
        if (!go(Intent(Intent.ACTION_VIEW, Uri.parse(url)).setPackage(pkg))) go(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    private fun openFit() {
        packageManager.getLaunchIntentForPackage("uk.woozy.fit")?.let { try { startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {} }
    }

    /** Samsung Health tracker pages (steps, sleep, heart rate, weight). Falls back to opening the app. */
    private fun openShealth(kind: String) {
        val pkg = "com.sec.android.app.shealth"
        fun go(i: Intent): Boolean = try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true } catch (_: Exception) { false }
        if (go(Intent(Intent.ACTION_VIEW, Uri.parse("shealth://tracker.$kind")).setPackage(pkg))) return
        packageManager.getLaunchIntentForPackage(pkg)?.let { if (go(it)) return }
        toast("Samsung Health isn't installed")
    }

    /** Opens the matching Google Calendar event for a countdown, or the calendar on that date. */
    private fun openCountdown(c: Countdown) {
        // Calendar countdowns carry their event's address, so open that event directly.
        if (c.url.startsWith("content://com.android.calendar/events/")) {
            c.url.substringAfterLast('/').toLongOrNull()?.let { openEvent(it); return }
        }
        val day = try { LocalDate.parse(c.date) } catch (_: Exception) { null }
        if (day != null && CalendarSrc.granted(this)) {
            try {
                val z = java.time.ZoneId.systemDefault()
                val b = day.minusDays(1).atStartOfDay(z).toInstant().toEpochMilli()
                val e = day.plusDays(2).atStartOfDay(z).toInstant().toEpochMilli()
                val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also { ContentUris.appendId(it, b); ContentUris.appendId(it, e) }.build()
                val name = c.name.filter { it.isLetterOrDigit() || it.isWhitespace() }.trim().lowercase()
                val words = name.split(" ").filter { it.length > 3 }
                contentResolver.query(uri, arrayOf(CalendarContract.Instances.EVENT_ID, CalendarContract.Instances.TITLE), null, null, null)?.use { cur ->
                    while (cur.moveToNext()) {
                        val t = (cur.getString(1) ?: "").lowercase()
                        if (t.isNotEmpty() && (t.contains(name) || (name.contains(t) && t.length > 3) || words.any { t.contains(it) })) { openEvent(cur.getLong(0)); return }
                    }
                }
            } catch (_: Exception) { }
        }
        val millis = (day ?: LocalDate.now()).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val uri = CalendarContract.CONTENT_URI.buildUpon().appendPath("time").also { ContentUris.appendId(it, millis) }.build()
        try { startActivity(Intent(Intent.ACTION_VIEW, uri)) } catch (_: Exception) { }
    }

    private fun openEvent(id: Long) {
        CalendarOpen.event(this, id)
    }

    private fun openCalendar() {
        val uri = CalendarContract.CONTENT_URI.buildUpon().appendPath("time").also { ContentUris.appendId(it, System.currentTimeMillis()) }.build()
        try { startActivity(Intent(Intent.ACTION_VIEW, uri)) } catch (_: Exception) { }
    }

    // ---------- screen ----------

    @Composable
    private fun Screen() {
        val th = LocalTh.current
        var tab by rememberSaveable { mutableIntStateOf(listOf("home", "life", "health", "career", "create").indexOf(cfg.startPage).let { if (it >= 0) it else if (cfg.startPage == "last") uiPrefs.getInt("last_tab", 0) else 0 }) }
        LaunchedEffect(tab) { uiPrefs.edit().putInt("last_tab", tab).apply() }
        var sub by rememberSaveable { mutableStateOf("") }
        subGo = { sub = it }
        // Same as Woozy Fit: each tab keeps its own place, so coming back to a tab lands where you left it.
        val scrolls = remember { HashMap<Int, androidx.compose.foundation.ScrollState>() }
        val scrollOf: (Int) -> androidx.compose.foundation.ScrollState = { t -> scrolls.getOrPut(t) { androidx.compose.foundation.ScrollState(0) } }
        val scroll = scrollOf(tab)
        // A section opens at its top, as a new page does in Fit.
        var lastSub by remember { mutableStateOf(sub) }
        LaunchedEffect(sub) { if (sub != lastSub) { lastSub = sub; scroll.scrollTo(0) } }
        val s = snap
        val backdrop = rememberGlassBackdrop()
        val isWide = wide()
        val navBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        // Tablet: no bottom pill, so content only clears the system bar.
        val navInset = if (isWide) navBar else navBar + GlassNavHeight + GlassNavLift
        val gsTop = remember(th) { glassStyle(th.dark, th.fg, th.muted) }
        var topDialog by remember { mutableStateOf("") }
        Box(Modifier.fillMaxSize().background(th.bg)) {
        Column(Modifier.fillMaxSize().glassSource(backdrop).topoBackground(th.tab[0].copy(alpha = 0.12f))) {
            val pages = pagesOf(tab, cfg.hiddenPages, sub)
            // Tablet: Pebble's layout. The name, the tabs as a pill and the actions on one line; the pages underlined below.
            if (isWide) GlassTopBar(
                brand = "Woozy HQ", accent = th.tab[0],
                items = TAB_NAMES.mapIndexed { i, n -> val k = navBadges(s)["$i"] ?: 0; GlassItem(n, TAB_OUTLINES[i], TAB_ICONS[i], badge = k > 0, badgeLabel = "$k new") },
                selected = tab, onSelect = { i -> if (i == tab) { sub = "" } else { tab = i; sub = "" } },
                onBrand = { tab = 0; sub = "" },
                subPages = pages.map { it.first }, selectedSub = sub, onSub = { sub = it }, subColour = th.tab[tab],
                actions = listOf(
                    GlassAction("Search", androidx.compose.material.icons.Icons.Rounded.Search, { topDialog = "search" }),
                    GlassAction("Quick add", androidx.compose.material.icons.Icons.Rounded.Add, { topDialog = "add" }),
                    GlassAction("Notifications", androidx.compose.material.icons.Icons.Rounded.Notifications, { topDialog = "needs" }, dot = needsYou(s).isNotEmpty()),
                    GlassAction("Refresh", androidx.compose.material.icons.Icons.Rounded.Refresh, { refresh(true) }),
                    GlassAction(if (th.dark) "Switch to light" else "Switch to dark", if (th.dark) androidx.compose.material.icons.Icons.Rounded.LightMode else androidx.compose.material.icons.Icons.Rounded.DarkMode,
                        { update(cfg.copy(appearance = if (th.dark) "light" else "dark")) }),
                    GlassAction("Settings and profile", null, { topDialog = "me" }, content = { AvatarFace(44.dp) }),
                ),
                backdrop = backdrop, style = gsTop,
            )
            @OptIn(ExperimentalMaterial3Api::class)
            SmoothRefreshBox(isRefreshing = loading, onRefresh = { refresh(true) }, container = th.panel, accent = th.tab[0], modifier = Modifier.weight(1f).fillMaxWidth().topEdgeFade()) {
            // Same as Woozy Fit (GymMane's page change): the old tab fades out first, shrinking a touch, then the new
            // one fades in from a small sideways shift and a 3% zoom.
            androidx.compose.animation.AnimatedContent(
                targetState = tab,
                transitionSpec = { pageEnter(if (targetState > initialState) 1 else -1).togetherWith(pageExit(if (targetState > initialState) 1 else -1)) },
                label = "tab",
            ) { t ->
                Column(
                    Modifier.fillMaxSize().verticalScroll(scrollOf(t))
                        // Use the whole width beside the sidebar, up to 1600 dp, then centred (same as the desktop).
                        .wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = 1600.dp)
                        .then(if (isWide) Modifier else Modifier.statusBarsPadding())
                        .padding(start = if (isWide) 24.dp else 16.dp, end = if (isWide) 24.dp else 16.dp, top = 12.dp, bottom = 24.dp + navInset),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Header(s, t, if (isWide) sub.ifEmpty { null } else null, isWide)
                    val pg = pagesOf(t, cfg.hiddenPages, sub)
                    // With the tablet menu open the sub-pages live in it, so the chips step aside.
                    if (pg.isNotEmpty() && !isWide) SubNav(th.tab[t], pg, sub) { sub = it }
                    // A section change is a page change in Fit, so it rises in the same way (no sideways shift).
                    // The page on its way out keeps the section it had, so only the new page changes.
                    val shownSub = remember { mutableStateOf(sub) }
                    if (t == tab && shownSub.value != sub) shownSub.value = sub
                    androidx.compose.animation.AnimatedContent(
                        targetState = shownSub.value,
                        transitionSpec = { pageEnter(1, side = false).togetherWith(pageExit(1, side = false)) },
                        label = "sub",
                    ) { sb ->
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                            when (t) {
                                0 -> HomeTab(s) { tab = it }
                                1 -> LifeTab(s, sb)
                                2 -> HealthTab(s, sb)
                                3 -> CareerTab(s, sb)
                                else -> CreateTab(s, sb, isWide) { sub = it }
                            }
                        }
                    }
                }
            }
            }
        }
        // Same as Woozy Fit: once the big header has scrolled off, a small centred title slides in at the top.
        if (!isWide) TabTopBar(if (tab == 0) LocalDate.now(Cfg.zone).format(DateTimeFormatter.ofPattern("EEEE d MMMM", UK)) else sub.ifEmpty { TAB_NAMES[tab] }, scroll, Modifier.align(Alignment.TopCenter))
        when (topDialog) {
            "search" -> SearchDialog(s, { topDialog = "" }, onPage = { i, p -> tab = i; sub = p }, onOpen = ::open, onSettings = { openSettings(it) })
            "add" -> QuickAddDialog(mapOf(1 to "Life admin", 2 to "Health", 3 to "Work", 4 to "Content")[tab] ?: "", "", { topDialog = "" }, onNote = { t -> val now = System.currentTimeMillis(); NotesStore.add(this@MainActivity, Note(java.util.UUID.randomUUID().toString(), t.lineSequence().first().take(80), t.lineSequence().drop(1).joinToString("\n"), now, now)); Toast.makeText(this@MainActivity, "Note saved", Toast.LENGTH_SHORT).show() }) { ti, ar, du, pr -> addTask(ti, ar, du, pr) }
            "me" -> TopDialog(Store.name(this@MainActivity).ifBlank { "Mahesh" }, { topDialog = "" }) {
                SettingRow(androidx.compose.material.icons.Icons.Rounded.Settings, "Settings", "Look, targets, pages") { topDialog = ""; openSettings() }
                SettingRow(androidx.compose.material.icons.Icons.Rounded.Cloud, "Account and sync", "Drive, notes, backups") { topDialog = ""; openSettings("backup") }
            }
            "needs" -> NeedsYouDialog(s, { topDialog = "" }, onOpen = ::open, onTab = { tab = it; sub = "" })
        }
        GlassBottomFade(th.bg, Modifier.align(Alignment.BottomCenter))
        var showToast by remember { mutableStateOf(false) }
        LaunchedEffect(toastTick) { if (toastTick > 0) { showToast = true; kotlinx.coroutines.delay(if (toastMsg.startsWith("Refreshed")) 2200 else 4000); showToast = false } }
        val gs = remember(th) { glassStyle(th.dark, th.fg, th.muted) }
        GlassToast(toastMsg, showToast, backdrop, gs, Modifier.align(Alignment.BottomCenter).padding(bottom = navInset + 12.dp))
        // Ideas load once in the background so the Develop and Film counts show before Create is opened.
        LaunchedEffect(Unit) { Planner.load(PlanCtx(th.tab[4], isWide, Store.token(this@MainActivity), lifecycleScope, { }, { }, { })) }
        var pillTab by remember { mutableStateOf(tab) }
        LaunchedEffect(tab) { pillTab = tab }
        val navScope = rememberCoroutineScope()
        val reduceNav = rememberReduceMotion()
        val counts = navBadges(snap)
        val tabPages: (Int) -> List<String> = { i -> pagesOf(i, cfg.hiddenPages).map { it.first } }
        val navItems = TAB_NAMES.mapIndexed { i, n ->
            val k = counts["$i"] ?: 0
            GlassItem(n, TAB_OUTLINES[i], TAB_ICONS[i], badge = k > 0, badgeLabel = "$k new", shortcuts = true)
        }
        // The tab you are on, tapped again: out of a section back to the whole tab, else back to the top.
        val reselect: (Int) -> Unit = { _ ->
            if (sub.isNotEmpty()) sub = ""
            else navScope.launch { if (reduceNav) scroll.scrollTo(0) else scroll.animateScrollTo(0, androidx.compose.animation.core.tween(360, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
        }
        var holdTab by remember { mutableStateOf<Pair<Int, Float>?>(null) }
        if (!isWide) GlassPillNav(
            items = navItems,
            // As in Fit: the capsule glides the moment you tap and the page follows a beat later.
            selected = pillTab, onSelect = { i -> pillTab = i; navScope.launch { kotlinx.coroutines.delay(60); tab = i; sub = "" } },
            backdrop = backdrop, style = gs,
            modifier = Modifier.align(Alignment.BottomCenter),
            onReselect = reselect,
            onHold = { i, at -> holdTab = i to at },
            holdOpen = holdTab != null,
        )
        // Hold a tab: straight to one of its sections (Home: refresh and Settings).
        if (!isWide) GlassPopupMenu(
            visible = holdTab != null, onDismiss = { holdTab = null }, backdrop = backdrop, style = gs, bottomInset = navInset,
            anchor = holdTab?.second,
            items = holdTab?.first?.let { i ->
                val pages = tabPages(i)
                if (pages.isEmpty()) listOf(
                    GlassMenuItem("Refresh", androidx.compose.material.icons.Icons.Rounded.Refresh) { holdTab = null; refresh(true) },
                    GlassMenuItem("Settings", androidx.compose.material.icons.Icons.Rounded.Settings) { holdTab = null; openSettings() },
                ) else pages.take(4).map { p -> GlassMenuItem(p, TAB_ICONS[i]) { holdTab = null; tab = i; sub = p } }
            }.orEmpty(),
        )
        }
    }

    /** Counts beside menu items (same rules as the desktop's navBadges): what needs you, with no input from you.
     *  Keys are the tab index, or "index/Page". */
    private fun navBadges(s: Snapshot): Map<String, Int> {
        val b = mutableMapOf<String, Int>(); val today = LocalDate.now(Cfg.zone).toString()
        fun add(k: String, n: Int) { if (n > 0) b[k] = (b[k] ?: 0) + n }
        add("0", s.tasks.orEmpty().count { it.due.isNotBlank() && it.due.take(10) <= today })
        val feed = s.feed
        val ren = feed?.optJSONObject("money")?.optJSONArray("renewals")
        add("1/Apartment", if (ren == null) 0 else (0 until ren.length()).count { i -> ren.optJSONObject(i)?.let { !it.isNull("days_left") && it.optInt("days_left") in 0..30 } == true })
        val fit = s.fit; add("2", if (fit?.workoutToday != null && !fit.workoutDone) 1 else 0)
        val cima = feed?.optJSONArray("cima")
        add("3/CIMA", if (cima == null) 0 else (0 until cima.length()).count { i -> cima.optJSONObject(i)?.let { it.optInt("days_to_start", 1) <= 0 && it.optString("date") >= today } == true })
        val ideas = Planner.ideas.orEmpty()
        add("4/Develop", ideas.count { it.stage == "Scripting" }); add("4/Film", ideas.count { it.stage == "Filming" })
        return b
    }

    /** Same header as Woozy Fit's Home: weekday, big date, then the greeting (Home only) with a one-line note under it. */
    @Composable
    private fun Header(s: Snapshot, tab: Int, page: String? = null, wide: Boolean = false) {
        val th = LocalTh.current
        val now = LocalDate.now(Cfg.zone)
        val hour = java.time.LocalTime.now(Cfg.zone).hour
        val greet = if (hour < 12) "Good morning" else if (hour < 18) "Good afternoon" else "Good evening"
        val hero = wide && tab == 0
        Row(Modifier.fillMaxWidth().then(if (hero) Modifier.card(28.dp).padding(horizontal = 30.dp, vertical = 26.dp) else Modifier), verticalAlignment = if (hero) Alignment.CenterVertically else Alignment.Top) {
            Column(Modifier.weight(1f)) {
                if (tab == 0) {
                    if (hero) T(now.format(DateTimeFormatter.ofPattern("EEEE d MMMM", UK)), 14.sp, th.muted, weight = FontWeight.Medium)
                    // Three lines at most, same as Woozy Fit: date, greeting.
                    // Freshness: when the data is over 30 minutes old, say when Notion and Health last refreshed.
                    val age = if (s.updated > 0) (System.currentTimeMillis() - s.updated) / 60_000 else 0
                    // On tablets the date is in the top bar; only the freshness line stays here.
                    if (!wide) Row(verticalAlignment = Alignment.CenterVertically) {
                        T(now.format(DateTimeFormatter.ofPattern("EEEE d MMMM", UK)) + (if (s.updated > 0 && age > 30) " \u00B7 updated " + Fmt.clock(s.updated) else ""), 13.sp, if (age > 120) th.warn else th.muted, weight = FontWeight.Medium)
                        SyncDot(loading || syncing)
                    } else if (!hero && s.updated > 0 && age > 30) Row(verticalAlignment = Alignment.CenterVertically) {
                        T("Updated " + Fmt.clock(s.updated), 13.sp, if (age > 120) th.warn else th.muted, weight = FontWeight.Medium)
                        SyncDot(loading || syncing)
                    }
                    T("$greet, ${Store.name(this@MainActivity).trim().substringBefore(' ')}.", if (hero) 40.sp else if (th.flat) 28.sp else 24.sp, th.fg, weight = FontWeight.Bold, maxLines = 2, tracking = if (hero) (-1).sp else if (th.flat) (-0.6).sp else TextUnit.Unspecified)
                } else {
                    // Other tabs: the date on the small line, then the page's name. With the tablet menu open the tab's name is
                    // already in it, so the title is the page (Overview, Fitness, Food...); with the chips instead, the tab.
                    if (!wide) T(now.format(DateTimeFormatter.ofPattern("EEEE d MMMM", UK)), 13.sp, th.muted, weight = FontWeight.Medium, caps = true)
                    T(page ?: TAB_NAMES.getOrElse(tab) { "" }, if (th.flat) 40.sp else 32.sp, th.fg, weight = FontWeight.Bold, caps = true, tracking = if (th.flat) (-1).sp else TextUnit.Unspecified)
                }
            }
            if (hero) {
                val open = s.tasks.orEmpty().count { !it.done }
                val habitsN = PlanCfg.habits(cfg).size; val habitsD = PlanCfg.habitsDone(cfg, now.toString()).size
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    listOf(
                        open.toString() to (if (open == 1) "task open" else "tasks open"),
                        (s.health?.steps?.let { String.format(java.util.Locale.UK, "%,d", it) } ?: "-") to "steps today",
                        (if (habitsN > 0) "$habitsD of $habitsN" else "-") to "habits done",
                    ).forEach { (big, small) ->
                        Column(Modifier.widthIn(min = 118.dp).clip(RoundedCornerShape(20.dp)).background(th.fg.copy(alpha = 0.05f)).padding(horizontal = 18.dp, vertical = 14.dp)) {
                            T(big, 26.sp, th.fg, weight = FontWeight.ExtraBold)
                            T(small, 12.5.sp, th.muted)
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                // While rearranging, Done sits up here in the header, in view straight away with one tap (the
                // floating pill at the bottom stays too).
                if (homeEditing) Box(
                    Modifier.clip(RoundedCornerShape(50)).background(th.tab[0]).pressable { homeEditing = false }.padding(horizontal = 20.dp, vertical = 10.dp),
                ) { T("Done", 15.sp, th.onTab, weight = FontWeight.SemiBold) }
                else {
                    if (tab == 1) PrivacyEye()
                    if (!wide) AvatarButton()
                }
            }
        }
    }

    /** The eye beside the avatar on Life: shows or hides money everywhere (blur and frost). */
    @Composable
    private fun PrivacyEye() {
        val th = LocalTh.current
        val hide = Privacy.hidden
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(if (th.glass) Color(0x1FFFFFFF) else lerp(th.panel, th.fg, 0.12f))
                .tickable(onClickLabel = if (hide) "Show money" else "Hide money") { update(cfg.copy(hideMoney = !hide)) }
                .semantics { contentDescription = if (hide) "Money hidden. Show" else "Money shown. Hide" },
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.material3.Icon(if (hide) androidx.compose.material.icons.Icons.Rounded.VisibilityOff else androidx.compose.material.icons.Icons.Rounded.Visibility, null, tint = th.fg, modifier = Modifier.size(22.dp))
        }
    }

    /** Subtle live-sync cue: a 6dp dot that fades in and pulses beside the date while a refresh runs, then fades away. */
    @Composable
    private fun SyncDot(on: Boolean) {
        val th = LocalTh.current
        val vis by androidx.compose.animation.core.animateFloatAsState(if (on) 1f else 0f, androidx.compose.animation.core.tween(250), label = "syncVis")
        if (vis == 0f) return
        val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "sync")
        val a by t.animateFloat(1f, 0.3f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(700), androidx.compose.animation.core.RepeatMode.Reverse), label = "pulse")
        Box(Modifier.padding(start = 8.dp).size(6.dp).graphicsLayer { alpha = vis * a }.clip(CircleShape).background(th.tab[2]))
    }

    /** Tap to open Settings, same as Woozy Fit. The picture is the Notion DASHBOARD page icon, refreshed with everything else. Shows an M on a plain circle until there is one. */
    /** The profile picture (or initial) at [size], for the tablet top bar. */
    @Composable
    private fun AvatarFace(size: Dp) {
        val th = LocalTh.current
        val bitmap = remember(snap.updated, avatarTick) { Avatar.load(this@MainActivity) }
        if (bitmap != null) androidx.compose.foundation.Image(bitmap.asImageBitmap(), null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.size(size).clip(CircleShape))
        else T(Store.name(this@MainActivity).take(1).uppercase().ifEmpty { "M" }, 17.sp, th.fg, weight = FontWeight.Bold)
    }

    // ---------- Notion task changes (quick add and the Work page) ----------
    /** Runs a change to the Tasks database, then refreshes. [local] shows it straight away. */
    private fun taskOp(done: String, local: ((Snapshot) -> Snapshot)? = null, op: (String) -> Unit) {
        val tok = Store.token(this)
        if (tok.isEmpty()) { toast("Add your Notion token in Settings > Data and connections"); return }
        val before = snap
        if (local != null) snap = local(snap)
        lifecycleScope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { op(tok) } }
            if (r.isSuccess) { say(done); refresh(false) } else { if (local != null) snap = before; say("Could not save to Notion. Try again.") }
        }
    }
    private fun say(t: String) { toastMsg = t; toastTick = System.currentTimeMillis() }
    private fun addTask(title: String, area: String, due: String, priority: String) =
        taskOp("Added: $title", { it.copy(tasks = it.tasks.orEmpty() + Task(title, area, "", 0.0, due, "", "", priority)) }) { NotionSrc.createTask(it, title, area, due, priority) }
    private fun tickTask(t: Task) = taskOp(if (t.done) "Back to do: ${t.title}" else "Done: ${t.title}", { sn ->
        if (t.done) sn.copy(doneTasks = sn.doneTasks.orEmpty() - t, tasks = sn.tasks.orEmpty() + t.copy(done = false))
        else sn.copy(tasks = sn.tasks.orEmpty() - t, doneTasks = sn.doneTasks.orEmpty() + t.copy(done = true))
    }) { NotionSrc.setTaskDone(it, t.id, !t.done) }
    private fun moveTasks(list: List<Task>, day: String) = taskOp(if (list.size == 1) "Moved to ${Fmt.date(LocalDate.parse(day))}" else "Moved ${list.size} tasks", { sn ->
        sn.copy(tasks = sn.tasks.orEmpty().map { x -> if (list.any { it.id == x.id }) x.copy(due = day) else x })
    }) { tok -> list.filter { it.id.isNotEmpty() }.forEach { NotionSrc.setTaskDue(tok, it.id, day) } }

    @Composable
    private fun AvatarButton() {
        val th = LocalTh.current
        val bitmap = remember(snap.updated, avatarTick) { Avatar.load(this@MainActivity) }
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(if (th.glass) Color(0x1FFFFFFF) else lerp(th.panel, th.fg, 0.12f))
                .tickable(onClickLabel = "Open settings") { openSettings() }
                .semantics { contentDescription = "Settings" },
            contentAlignment = Alignment.Center,
        ) {
            if (bitmap != null) androidx.compose.foundation.Image(bitmap.asImageBitmap(), "Settings", contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.size(44.dp))
            else T(Store.name(this@MainActivity).take(1).uppercase().ifEmpty { "M" }, 17.sp, th.fg, weight = FontWeight.Bold)
        }
    }

    // ---------- rearranging ----------

    /** Step goal: Woozy Fit's when it has one (so both apps agree), otherwise the one in Settings. */
    private val stepsGoal: Int get() = snap.fit?.stepsTarget?.toInt()?.takeIf { it > 0 } ?: cfg.stepsTarget

    private val grid = GridDrag()

    /** Drop: the card springs back into its slot, then lands. */
    private fun settleDrag() {
        // The spring back needs a frame clock. lifecycleScope has none, so the animation threw and the app
        // crashed on every drop; AndroidUiDispatcher.Main comes with one.
        lifecycleScope.launch(androidx.compose.ui.platform.AndroidUiDispatcher.Main) {
            grid.settle()
            window.decorView.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_PRESS)
        }
    }

    /** Long press anywhere on a card (even over its buttons) to start rearranging. */
    private fun Modifier.onLongPress(onLong: () -> Unit): Modifier = pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val r = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                var result = true
                while (true) {
                    val e = awaitPointerEvent(PointerEventPass.Initial)
                    if (e.changes.all { !it.pressed }) break
                    if (e.changes.any { (it.position - down.position).getDistance() > viewConfiguration.touchSlop }) { result = false; break }
                }
                result
            }
            if (r == null) {
                onLong()
                // Swallow the rest of this press, so lifting the finger does not also tap the button under it.
                do {
                    val e = awaitPointerEvent(PointerEventPass.Initial)
                    e.changes.forEach { it.consume() }
                } while (e.changes.any { it.pressed })
            }
        }
    }

    @Composable
    private fun Draggable(tab: String, def: List<String>, key: String, visible: List<String>, content: @Composable () -> Unit) {
        val editing = homeEditing
        val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
        // The drag handler outlives recompositions, so it reads the tab's current cards through these.
        val curDef by androidx.compose.runtime.rememberUpdatedState(def)
        val curVisible by androidx.compose.runtime.rememberUpdatedState(visible)
        // Cards on different tabs can share a name (tasks), so the drag works on tab:key.
        val gk = "$tab:$key"
        val dragging = grid.key == gk
        // No wiggle: cards stay still, the one you pick up lifts and tilts and follows the finger anywhere, across
        // columns too, and the others glide aside on springs.
        // Same as Woozy Fit's card grid: each card rises in once, a beat after the one before, and shrinks and fades
        // as it scrolls off the top. The card's own Section skips its copy of these (LocalInCardGrid).
        Box(
            Modifier.riseIn("cards:$gk", visible.indexOf(key).coerceAtLeast(0))
                .then(if (editing) Modifier else Modifier.scrollAway())
                .gridSlot(grid, gk)
                .animatePlacement(editing && !dragging)
                .liftWhileDragging(dragging) { if (grid.key == gk) grid.offset else androidx.compose.ui.geometry.Offset.Zero }
                .zIndex(if (dragging) 1f else 0f)
                .then(if (!editing) Modifier.onLongPress { homeEditing = true; haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress) } else Modifier)
                // TalkBack (and tests) can do the same without a long press or a drag.
                .semantics {
                    customActions = if (!editing) listOf(androidx.compose.ui.semantics.CustomAccessibilityAction("Rearrange cards") { homeEditing = true; true })
                    else listOf(
                        androidx.compose.ui.semantics.CustomAccessibilityAction("Move up") { moveBy(tab, def, key, -1); true },
                        androidx.compose.ui.semantics.CustomAccessibilityAction("Move down") { moveBy(tab, def, key, 1); true },
                    )
                },
        ) {
            androidx.compose.runtime.CompositionLocalProvider(LocalInCardGrid provides true) { content() }
            if (editing) Box(
                Modifier.align(Alignment.TopEnd).padding(8.dp).size(44.dp).clip(RoundedCornerShape(50)).background(LocalTh.current.panel.copy(alpha = 0.92f)).pointerInput(key) {
                    detectDragGestures(
                        onDragStart = { grid.start(gk); haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress) },
                        onDragEnd = { settleDrag() },
                        onDragCancel = { settleDrag() },
                    ) { change, drag ->
                        change.consume()
                        if (grid.key != gk) return@detectDragGestures
                        grid.offset += drag
                        val order = orderOf(tab, curDef).toMutableList()
                        val other = grid.target(order.filter { it in curVisible }.map { "$tab:$it" })?.removePrefix("$tab:") ?: return@detectDragGestures
                        val a = order.indexOf(key); val b = order.indexOf(other)
                        if (a < 0 || b < 0 || a == b) return@detectDragGestures
                        order.removeAt(a); order.add(b, key)
                        setOrder(tab, order)
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                    }
                },
                contentAlignment = Alignment.Center,
            ) { Icon(HANDLE, contentDescription = "Drag to move", tint = LocalTh.current.fg, modifier = Modifier.size(22.dp)) }
        }
    }

    // ---------- tabs ----------

    private fun tasksIn(s: Snapshot, vararg areas: String): List<Task>? = s.tasks?.filter { it.area in areas && !isBuildNote(it.title) }

    /** Notes about building HQ and Fit, and parked items, that ended up in the task list: not life admin. */
    private fun isBuildNote(t: String): Boolean {
        val l = t.trim().lowercase()
        return l.startsWith("hq") || l.startsWith("desktop") || l.startsWith("woozy fit") || l.contains("parked")
    }

    private fun orderOf(tab: String, def: List<String>): List<String> {
        val saved = if (tab == "home") cfg.homeOrder else cfg.tabOrder[tab] ?: emptyList()
        // New Create cards that lead the page (weekly headline, biggest changes) go first, not at the end.
        val lead = if (tab == "create") listOf("headline", "changes") else if (tab == "home") listOf("schedule", "trackers", "habits") else if (tab == "career") listOf("focus") else emptyList()
        return saved.filter { it in def }.distinct().let { o -> lead.filter { it !in o && saved.isNotEmpty() } + o + def.filter { d -> d !in o && (d !in lead || saved.isEmpty()) } }
    }

    /** Moves [key] one place up (-1) or down (+1) in the tab's saved order. */
    private fun moveBy(tab: String, def: List<String>, key: String, by: Int) {
        val order = orderOf(tab, def).toMutableList()
        val a = order.indexOf(key)
        val b = a + by
        if (a < 0 || b !in order.indices) return
        order.removeAt(a); order.add(b, key)
        setOrder(tab, order)
    }

    private fun setOrder(tab: String, order: List<String>) {
        update(if (tab == "home") cfg.copy(homeOrder = order) else cfg.copy(tabOrder = cfg.tabOrder + (tab to order)))
    }

    /** Draws a tab's blocks in the saved order; long-press to rearrange on every tab. */
    @Composable
    private fun Rearrange(tab: String, def: List<String>, hidden: Set<String> = emptySet(), extra: @Composable (String) -> Unit = {}, render: @Composable (String) -> Unit) {
        val th = LocalTh.current
        val vis = orderOf(tab, def).filter { it !in hidden }
        if (homeEditing) T("Drag the handle on a card to move it. Scroll as normal. Tap Done when finished.", 12.sp, th.muted)
        FloatingDonePill(homeEditing, th.dark, GlassNavHeight + GlassNavLift) { homeEditing = false }
        // Tablet or unfolded phone: two columns (three when there is room beside the menu), kept while rearranging,
        // so a card can be dragged into the other column. Each card goes in the shortest column, in order, and an
        // empty card takes no slot.
        val card: @Composable (String) -> Unit = { k ->
            Draggable(tab, def, k, vis) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { render(k); if (homeEditing) extra(k) }
            }
        }
        if (wide() && vis.size > 1) {
            Masonry(cardCols().coerceAtMost(vis.size), 16.dp, 20.dp, Modifier.fillMaxWidth(), stable = true) {
                vis.forEach { k -> androidx.compose.runtime.key(k) { card(k) } }
            }
        } else vis.forEach { k -> androidx.compose.runtime.key(k) { card(k) } }
    }

    @Composable
    private fun wide(): Boolean = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 840

    /** Card columns on a wide screen: three when the space beside the menu is 1,100 dp or more, otherwise two. */
    @Composable
    private fun cardCols(): Int {
        val w = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp - 48
        return if (w >= 1100) 3 else 2
    }

    // Tablet menu open or rail, remembered between launches.
    private val uiPrefs by lazy { getSharedPreferences("hq_ui", MODE_PRIVATE) }
    private var sideOpen by mutableStateOf(false)
    private fun toggleSide(v: Boolean) { sideOpen = v; uiPrefs.edit().putBoolean("side_open", v).apply() }

    private val SUB_AREAS = mapOf("Apartment" to listOf("Flat"), "Finances" to listOf("Money"), "Travel" to listOf("Travel"),
        "CIMA" to listOf("CIMA"), "Content" to listOf("Content"), "Music" to listOf("Music"))

    private fun pageId(url: String): String = Regex("[0-9a-fA-F]{32}").findAll(url.replace("-", "")).lastOrNull()?.value?.lowercase() ?: ""

    private val pageBlocks = mutableStateMapOf<String, List<Block>>()
    private val pageErr = mutableStateMapOf<String, String>()

    private fun loadPage(id: String) {
        if (id.isEmpty()) return
        if (pageBlocks[id] == null) Store.pageCache(this, id)?.let { pageBlocks[id] = it }
        val token = Store.token(this)
        if (token.isEmpty()) { pageErr[id] = "Add your Notion token in Settings > Data and connections"; return }
        lifecycleScope.launch {
            try {
                val b = withContext(Dispatchers.IO) { NotionSrc.page(token, id) }
                pageBlocks[id] = b; pageErr.remove(id); Store.savePage(this@MainActivity, id, b)
            } catch (e: Exception) { pageErr[id] = friendly(e.message ?: "Couldn't load this page") }
        }
    }

    /** Row of sub-page chips under a main tab. */
    @Composable
    private fun SubNav(tc: Color, pages: List<Pair<String, String>>, sel: String, pick: (String) -> Unit) {
        val th = LocalTh.current
        // One long glass pill, like the nav: the capsule slides to the picked page.
        val keys = listOf("") + pages.map { it.first }
        val gs = remember(th) { glassStyle(th.dark, th.fg, th.muted) }
        GlassSubTabs(listOf("Overview") + pages.map { it.first }, keys.indexOf(sel).coerceAtLeast(0), { pick(keys[it]) }, gs)
    }

    @Composable
    private fun SubPageView(tc: Color, name: String, url: String, s: Snapshot) {
        val id = pageId(url)
        val areas = SUB_AREAS[name]
        // This page's own cards and tasks, then the Notion page itself, drawn and edited here (nothing opens Notion).
        val main: @Composable () -> Unit = {
            if (name == "Apartment") Private { FlatCard(tc) }
            if (name == "Portfolios") Private { PortfolioPage(tc) }
            if (name == "Reading") ReadingPage(tc)
            if (areas != null) Section("Tasks") { TasksPanel(s, tasksIn(s, *areas.toTypedArray()), "No tasks here", "lane") }
        }
        val custom = name == "Apartment" || name == "Portfolios" || name == "Reading"
        val hasMain = custom || areas != null
        if (wide() && hasMain) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(20.dp)) { main() }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(20.dp)) { if (!custom) { if (name == "Finances") Private { TreePage(id, tc) } else TreePage(id, tc) } }
        } else {
            main()
            if (!custom) { if (name == "Finances") Private { TreePage(id, tc) } else TreePage(id, tc) }
        }
    }

    /** The day Home shows below the hero (today unless another day is picked in the strip). */
    private var homeDay by mutableStateOf(java.time.LocalDate.now())

    @Composable
    private fun HomeTab(s: Snapshot, go: (Int) -> Unit) {
        val th = LocalTh.current
        val problems = diag.values.filter { !it.ok }
        if (cfg.showErrors && problems.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                .background(if (th.glass) Color(0x14FFFFFF) else lerp(th.panel, th.warn, 0.12f))
                .tickable { openSettings("advanced") }.padding(horizontal = 14.dp, vertical = 10.dp)) {
                T(problems.joinToString(", ") { it.name } + (if (problems.size == 1) " has a problem" else " have problems"), 13.sp, th.fg, weight = FontWeight.SemiBold)
                T(problems.first().lastError + if (problems.first().cached) " Showing saved data." else "", 12.sp, th.muted, maxLines = 2)
                T("Tap for details", 12.sp, th.muted, caps = true)
            }
        }
        val three = listOf("steps", "sleep", "rhr")
        val small = three.filter { it !in cfg.homeWide && it !in cfg.homeHidden }
        val hidden = cfg.homeHidden + (if (small.isEmpty()) setOf("vitals") else emptySet()) +
            three.filter { it !in cfg.homeWide }.toSet() + (if (s.countdowns.isNullOrEmpty()) setOf("countdowns") else emptySet())
        val names = mapOf("steps" to "Steps", "sleep" to "Sleep", "rhr" to "Heart rate")
        // The day at the top (her planner's layout): how much is done, then a week strip to pick a day.
        DayHero(homeDay, s, cfg, wide())
        Spacer(Modifier.height(14.dp))
        DayStrip(homeDay, s, cfg) { homeDay = it }
        Spacer(Modifier.height(14.dp))
        AreasCard(s, cfg, homeDay, wide(), go)
        Spacer(Modifier.height(18.dp))
        Rearrange("home", HOME_CARDS, hidden, extra = { k ->
            if (k == "vitals") Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                small.forEach { Pill("${names[it]} wide") { update(cfg.copy(homeWide = cfg.homeWide + it)) } }
            }
            if (k in three) Pill("Make ${names[k]} small") { update(cfg.copy(homeWide = cfg.homeWide - k)) }
        }) { key ->
            when (key) {
                "schedule" -> ScheduleCard(homeDay, s) { openCalendar() }
                "trackers" -> TrackersCard(s, stepsGoal, homeDay != java.time.LocalDate.now(), homeDay, cfg, { update(it) }) { openFit() }
                "habits" -> HabitsCard(homeDay, cfg, { h -> update(PlanCfg.toggleHabit(cfg, homeDay.toString(), h)) }) { openSettings("planning") }
                "tasks" -> Section("Priorities", "All tasks", { open(Links.TASKS) }) { TasksPanel(s, s.tasks?.take(6), "Nothing to do. Nice.", "lane") }
                "one" -> OneThingCard(s)
                "week" -> WeekCard(s)
                "slipping" -> SlippingCard(s)
                "checklist" -> ChecklistCard()
                "vitals" -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    small.forEach { k ->
                        when (k) {
                            "steps" -> MiniStat("Steps", s.health?.steps?.let { nf.format(it) } ?: "-", if (stepsGoal > 0) "of ${nf.format(stepsGoal)}" else null,
                                s.health?.steps?.let { if (stepsGoal > 0) (it.toFloat() / stepsGoal).coerceIn(0f, 1f) else null }, Modifier.weight(1f)) { openShealth("pedometer") }
                            "sleep" -> MiniStat("Sleep", s.health?.sleepMin?.takeIf { it > 0 }?.let { Fmt.duration(it) } ?: "-", if (s.health?.sleepMin?.takeIf { it > 0 } == null) "none recorded" else if (cfg.sleepTargetMin > 0) "of ${Fmt.duration(cfg.sleepTargetMin.toLong())}" else null,
                                s.health?.sleepMin?.takeIf { it > 0 }?.let { if (cfg.sleepTargetMin > 0) (it.toFloat() / cfg.sleepTargetMin).coerceIn(0f, 1f) else null }, Modifier.weight(1f)) { openShealth("sleep") }
                            else -> MiniStat("Heart rate", s.health?.restingHr?.let { "$it" } ?: "-", "resting bpm", null, Modifier.weight(1f)) { openShealth("heartrate") }
                        }
                    }
                    repeat(3 - small.size) { Spacer(Modifier.weight(1f)) }
                }
                "calories" -> EnergyCard(s, false)
                "steps" -> StepsCard(s) { openShealth("pedometer") }
                "sleep" -> SleepCard(s) { openShealth("sleep") }
                "rhr" -> RhrCard(s) { openShealth("heartrate") }
                "events" -> Section("Events", "Open", { openCalendar() }) { EventsPanel(s) }
                "countdowns" -> CountdownRow(s)
                "feed" -> FeedSection(s)
                "brief" -> BriefCard(s)
                "headsup" -> HeadsUpCard(s)
                "since" -> SinceCard(s)
                "waiting" -> WaitingCard(s)
                "hints" -> HintsCard(s)
            }
        }
    }

    @Composable
    private fun LifeTab(s: Snapshot, sub: String) {
        val tc = LocalTh.current.tab[1]
        if (sub == "Apartment") {
            LaunchedEffect(Unit) { loadApt() }
            Private { ApartmentPage(apt, aptErr, tc, onSave = ::saveApt) { FlatCard(tc) } }
            return
        }
        if (sub.isNotEmpty()) { Links.LIFE_PAGES.firstOrNull { it.first == sub }?.let { SubPageView(tc, it.first, it.second, s) }; return }
        Glance(tc, listOf(
            Triple("Flat", tasksIn(s, "Flat").orEmpty().size.toString(), if (tasksIn(s, "Flat").orEmpty().size == 1) "task open" else "tasks open"),
            Triple("Money", tasksIn(s, "Money").orEmpty().size.toString(), if (tasksIn(s, "Money").orEmpty().size == 1) "task open" else "tasks open"),
            Triple("Travel", tasksIn(s, "Travel").orEmpty().size.toString(), if (tasksIn(s, "Travel").orEmpty().size == 1) "task open" else "tasks open"),
            Triple("Admin", tasksIn(s, "Life admin").orEmpty().size.toString(), if (tasksIn(s, "Life admin").orEmpty().size == 1) "task open" else "tasks open"),
        )) { mapOf("Flat" to "Apartment", "Money" to "Finances", "Travel" to "Travel")[it] }
        Rearrange("life", listOf("progress", "checklist", "flat", "money", "inspired", "prod", "admin")) { k ->
            when (k) {
                "checklist" -> ChecklistCard()
                "money" -> Private { MoneyCard(s, tc) }
                "inspired" -> InspiredCard(s)
                "prod" -> ProdCard(s)
                "progress" -> Section("Progress") { Panel { LifeBars(tc) } }
                "flat" -> Private { FlatCard(tc) }
                else -> Section("Admin", "Open", { open(Links.LIFE) }) {
                    TasksPanel(s, tasksIn(s, "Flat", "Money", "Life admin"), "Nothing on for flat, money or admin", "area")
                }
            }
        }
    }

    /** Each tab's overview opens with a short summary, like Home: one number per page, a tap opens that page. */
    @Composable
    private fun Glance(tc: Color, tiles: List<Triple<String, String, String>>, pageOf: (String) -> String?) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            tiles.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { (label, value, unit) -> Tile(label, value, unit, tc, Modifier.weight(1f), pageOf(label)?.let { pg -> { subGo(pg) } }) }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }

    @Composable
    private fun HealthTab(s: Snapshot, sub: String) {
        val tc = LocalTh.current.tab[2]
        if (sub.isNotEmpty()) { Links.HEALTH_PAGES.firstOrNull { it.first == sub }?.let { SubPageView(tc, it.first, it.second, s) }; return }
        run {
            val f = s.fit; val h = s.health
            val habitsN = PlanCfg.habits(cfg).size; val habitsD = PlanCfg.habitsDone(cfg, java.time.LocalDate.now().toString()).size
            Glance(tc, listOf(
                Triple("Workouts", if (f?.doneWeek != null) "${f.doneWeek}" else "-", if (f?.plannedWeek != null) "of ${f.plannedWeek} this week" else "this week"),
                Triple("Food", f?.kcal?.let { nf.format(it.toLong()) } ?: "-", f?.kcalTarget?.let { "of ${nf.format(it.toLong())} kcal" } ?: "kcal"),
                Triple("Steps", h?.steps?.let { nf.format(it) } ?: "-", "today"),
                Triple("Habits", "$habitsD", if (habitsN > 0) "of $habitsN today" else "today"),
            )) { mapOf("Workouts" to "Fitness", "Habits" to "Habits")[it] }
        }
        Rearrange("health", HEALTH_CARDS + listOf("tasks"), cfg.healthHidden) { key ->
            when (key) {
                "plan" -> PlanCard(s)
                "sport" -> SportCard(s)
                "recovery" -> RecoveryCard(s)
                "muscles" -> {
                    // Read live from Woozy Fit each time the card shows (cheap, on-device).
                    val rows by androidx.compose.runtime.produceState<List<MuscleRow>?>(null, s.fit?.readAt) {
                        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { FitMuscles.read(this@MainActivity) }
                    }
                    HCard("Muscles", { openFit() }) { MuscleMapContent(rows, tc) }
                }
                "photos" -> {
                    val ph by androidx.compose.runtime.produceState<List<FitPhoto>?>(null, s.fit?.readAt) {
                        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { FitPhotos.read(this@MainActivity) }
                    }
                    HCard("Progress photos", { openFit() }) { PhotosContent(ph) }
                }
                "steps" -> StepsCard(s) { openShealth("pedometer") }
                "sleep" -> SleepCard(s) { openShealth("sleep") }
                "rhr" -> RhrCard(s) { openShealth("heartrate") }
                "weight" -> WeightCard(s)
                "nutrition" -> EnergyCard(s, true)
                "fitness" -> FitCard(s)
                "activity" -> ActivityTiles(s)
                "weekly" -> WeeklyCard(s)
                else -> Section("Tasks") { TasksPanel(s, tasksIn(s, "Health"), "No health tasks") }
            }
        }
    }

    @Composable
    private fun CareerTab(s: Snapshot, sub: String) {
        val tc = LocalTh.current.tab[3]
        if (sub == "Work") { WorkPage(s, tc, wide(), ::tickTask, ::moveTasks, ::addTask, ::open); return }
        if (sub == "Goals") { GoalsPage(cfg, tc, wide(), { update(it) }) { open(Links.CAREER_PAGES.first { it.first == "Goals" }.second) }; return }
        if (sub.isNotEmpty()) { Links.CAREER_PAGES.firstOrNull { it.first == sub }?.let { SubPageView(tc, it.first, it.second, s) }; return }
        run {
            val cima = s.countdowns?.firstOrNull { it.name.contains("CIMA", true) || it.name.contains("E2", true) }
            val study = tasksIn(s, "CIMA", "Work").orEmpty().size
            Glance(tc, listOf(
                Triple("CIMA", cima?.days?.toString() ?: "-", if (cima != null) "days to the exam" else "no date yet"),
                Triple("Tasks", "$study", if (study == 1) "CIMA or work task" else "CIMA and work tasks"),
                Triple("Focus", "${FocusStore.done(this@MainActivity)}", "sessions today"),
                PlanCfg.goals(cfg).count { !it.done }.let { n -> Triple("Goals", "$n", if (n == 1) "goal on the go" else "goals on the go") },
            )) { mapOf("CIMA" to "CIMA", "Tasks" to "Work", "Goals" to "Goals")[it] }
        }
        Rearrange("career", listOf("focus", "year", "cima", "exams", "study")) { k ->
            when (k) {
                "focus" -> FocusCard()
                "year" -> YearCard(s)
                "exams" -> ExamsCard(s, tc)
                "cima" -> Section("CIMA") {
                    val cima = s.countdowns?.filter { it.name.contains("CIMA", true) || it.name.contains("E2", true) }
                    if (cima.isNullOrEmpty()) Panel { Muted("No CIMA date in Countdowns yet") }
                    else if (LocalTh.current.flat) {
                        val th2 = LocalTh.current
                        cima.take(2).forEach { c ->
                            Column(Modifier.fillMaxWidth().card(22.dp).pressable { openCountdown(c) }.padding(20.dp)) {
                                T(c.name, 14.sp, th2.muted, weight = FontWeight.Medium)
                                T(c.days.toString(), 64.sp, th2.fg, weight = FontWeight.Bold, tracking = (-2).sp)
                                T("days to go", 14.sp, th2.muted)
                            }
                        }
                    } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        cima.take(2).forEach { c -> Tile(c.name, c.days.toString(), "days to go", tc, Modifier.weight(1f)) { openCountdown(c) } }
                        if (cima.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                else -> Section("Study") { TasksPanel(s, tasksIn(s, "CIMA", "Work"), "No CIMA or work tasks", "area") }
            }
        }
    }

    @Composable
    private fun CreateTab(s: Snapshot, sub: String, isWide: Boolean, go: (String) -> Unit) {
        val th = LocalTh.current
        val tc = th.tab[4]
        if (sub == "Notes") { NotesPage(tc); return }
        if (sub in PLANNER_PAGES) { PlannerPage(PlanCtx(tc, isWide, Store.token(this), lifecycleScope, ::toast, ::open, go), sub, s.feed); return }
        if (sub.isNotEmpty()) { Links.CREATE_PAGES.firstOrNull { it.first == sub }?.let { SubPageView(tc, it.first, it.second, s) }; return }
        val f = s.feed
        val yt = f?.optJSONObject("youtube")
        val ig = f?.optJSONObject("instagram")
        val ytHandle = yt?.optString("handle")?.takeIf { it.isNotEmpty() } ?: "@woozypictures"
        val igHandle = ig?.optString("handle")?.takeIf { it.isNotEmpty() } ?: "woozypictures"
        Rearrange("create", listOf("headline", "changes", "youtube", "instagram", "working", "views", "bestday", "perf", "stats", "trending", "pipeline", "content")) { k ->
            when (k) {
                "headline" -> HeadlineCard(s.feed, tc)
                "changes" -> ChangesCard(s.feed)
                "working" -> WorkingCard(s.feed) { go("Posts") }
                "views" -> ViewsCard(s.feed, tc)
                "bestday" -> BestDayCard(s.feed, tc)
                "perf" -> PerformanceCard(s, tc)
                "trending" -> TrendingCard(s, tc)
                "stats" -> StatsCard(s, tc)
                "pipeline" -> PipelineCard(s, tc, go)
                "youtube" -> Section("YouTube") {
                    if (yt == null) Panel { Muted("Stats arrive with the morning refresh") }
                    else if (th.flat) {
                        val go = { openApp("com.google.android.youtube", "https://www.youtube.com/$ytHandle") }
                        PlatformHero(
                            "Subscribers", nf.format(yt.optLong("subs")), if (yt.optLong("subs30") != 0L) "${yt.optLong("subs30")} in 30 days" else null,
                            listOf("Views" to nf.format(yt.optLong("views")), "Videos" to nf.format(yt.optLong("videos"))), go,
                        )
                    } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val go = { openApp("com.google.android.youtube", "https://www.youtube.com/$ytHandle") }
                        Tile("Subscribers", nf.format(yt.optLong("subs")), if (yt.optLong("subs30") != 0L) "${yt.optLong("subs30")} in 30d" else null, tc, Modifier.weight(1f), go)
                        Tile("Views", nf.format(yt.optLong("views")), "+${nf.format(yt.optLong("views30"))} in 30d", tc, Modifier.weight(1f), go)
                        Tile("Videos", nf.format(yt.optLong("videos")), null, tc, Modifier.weight(1f), go)
                    }
                }
                "instagram" -> Section("Instagram") {
                    if (ig == null) Panel { Muted("Instagram stats arrive with the morning refresh") }
                    else if (th.flat) {
                        val go = { openApp("com.instagram.android", "https://www.instagram.com/$igHandle") }
                        PlatformHero(
                            "Followers", nf.format(ig.optLong("followers")), null,
                            listOf("Reach, 30 days" to (if (ig.has("reach30")) nf.format(ig.optLong("reach30")) else "-"), "Posts" to (if (ig.has("posts")) nf.format(ig.optLong("posts")) else "-")), go,
                        )
                    } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val go = { openApp("com.instagram.android", "https://www.instagram.com/$igHandle") }
                        Tile("Followers", nf.format(ig.optLong("followers")), null, tc, Modifier.weight(1f), go)
                        Tile("Reach", if (ig.has("reach30")) nf.format(ig.optLong("reach30")) else "-", "30 days", tc, Modifier.weight(1f), go)
                        Tile("Posts", if (ig.has("posts")) nf.format(ig.optLong("posts")) else "-", null, tc, Modifier.weight(1f), go)
                    }
                }
                else -> Section("Content") { TasksPanel(s, tasksIn(s, "Content", "Music"), "No content tasks", "area") }
            }
        }
    }

    /** Create page: one platform as a display number with its other stats underneath (Woozy look). */
    @Composable
    private fun PlatformHero(label: String, big: String, bigNote: String?, others: List<Pair<String, String>>, onClick: () -> Unit) {
        val th = LocalTh.current
        Column(Modifier.fillMaxWidth().card(22.dp).pressable(onClick = onClick).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Column {
                T(label, 14.sp, th.muted, weight = FontWeight.Medium)
                T(big, 56.sp, th.fg, weight = FontWeight.Bold, tracking = (-2).sp)
                if (bigNote != null) T(bigNote, 13.sp, th.muted)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                others.forEach { (k, v) -> Column(Modifier.weight(1f)) { T(k, 12.sp, th.muted, weight = FontWeight.Medium); T(v, 20.sp, th.fg, weight = FontWeight.SemiBold) } }
            }
        }
    }

    // ---------- home cards ----------

    @Composable
    private fun CountdownRow(s: Snapshot) {
        val tc = LocalTh.current.tab[0]
        val cds = s.countdowns
        if (cds.isNullOrEmpty()) return
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            cds.take(3).forEach { c -> Tile(c.name, c.days.toString(), if (c.days == 1L) "day" else "days", tc, Modifier.weight(1f)) { openCountdown(c) } }
            repeat(3 - minOf(3, cds.size)) { Spacer(Modifier.weight(1f)) }
        }
    }

    @Composable
    private fun EventsPanel(s: Snapshot) {
        val th = LocalTh.current
        var range by rememberSaveable { mutableIntStateOf(0) }
        val z = Cfg.zone
        val today = LocalDate.now(z)
        val firstDay = if (cfg.weekStart == "SUN") DayOfWeek.SUNDAY else DayOfWeek.MONDAY
        val weekEnd = today.with(TemporalAdjusters.nextOrSame(firstDay.minus(1)))
        val monthEnd = today.withDayOfMonth(today.lengthOfMonth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Today", "This week", "This month").forEachIndexed { i, label ->
                HqChip(label, range == i) { range = i }
            }
        }
        val ev = s.events
        val list = ev?.filter { e ->
            val d = Instant.ofEpochMilli(e.start).atZone(z).toLocalDate()
            when (range) {
                0 -> d == today || (e.allDay && d.isBefore(today))
                1 -> e.allDay && !d.isAfter(weekEnd)
                else -> e.allDay && !d.isAfter(monthEnd)
            }
        }
        Panel {
            when {
                ev == null -> if (CalendarSrc.granted(this@MainActivity)) SkeletonBlock(th.fg.copy(alpha = 0.10f), lines = 2) else Muted("Allow calendar access in Settings > Data and connections")
                list.isNullOrEmpty() -> Muted(when (range) { 0 -> "Nothing else today"; 1 -> "No all-day events this week"; else -> "No all-day events this month" })
                else -> list.take(12).forEach { EventRow(it, range > 0) }
            }
        }
        if (range > 0) T("Week and month show all-day events only.", 12.sp, th.muted)
    }

    @Composable
    private fun FeedSection(s: Snapshot) {
        val th = LocalTh.current
        val f = s.feed
        Section("HQ Feed", "Gmail", { open("https://mail.google.com/") }) {
            if (f == null) { Panel { Muted("Waiting for the morning refresh") }; return@Section }
            val notes = f.optJSONArray("notes")
            if (notes != null) for (i in 0 until notes.length()) Flag(notes.getString(i))
            val mail = f.optJSONArray("emails")
            Panel {
                val yt = f.optJSONObject("youtube")
                if (yt != null) Column(Modifier.tickable { openApp("com.google.android.youtube", "https://www.youtube.com/" + (yt.optString("handle").ifEmpty { "@woozypictures" })) }.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    T("YouTube · ${nf.format(yt.optLong("subs"))} subs · +${nf.format(yt.optLong("views30"))} views in 30d", 14.sp, th.fg, weight = FontWeight.Medium)
                }
                if (mail != null) for (i in 0 until minOf(mail.length(), 4)) {
                    val m = mail.getJSONObject(i)
                    Column(Modifier.fillMaxWidth().pressable { open(m.optString("url", "https://mail.google.com/")) }.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        T(m.optString("subject"), 14.sp, th.fg, weight = FontWeight.Medium, maxLines = 1)
                        T("Needs a reply · " + m.optString("from"), 12.sp, th.muted, maxLines = 1)
                    }
                }
                val upd = f.optString("updated")
                if (upd.isNotEmpty()) Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) { T("Feed written " + feedTime(upd), 12.sp, th.muted) }
            }
        }
    }

    private fun feedTime(iso: String): String = try {
        val d = LocalDateTime.parse(iso)
        (if (d.toLocalDate() == LocalDate.now(Cfg.zone)) "" else Fmt.dayMonth(d.toLocalDate()) + " ") + Fmt.time(d)
    } catch (_: Exception) { iso }

    // ---------- feed extras (additive keys from the morning task; each card hides itself when its key is missing) ----------

    private fun org.json.JSONArray?.objs(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
    private fun org.json.JSONArray?.strs(): List<String> = if (this == null) emptyList() else (0 until length()).map { optString(it) }.filter { it.isNotEmpty() }

    @Composable
    private fun Line(title: String, sub: String? = null, onClick: (() -> Unit)? = null) {
        val th = LocalTh.current
        // A chevron marks rows that open something, so they can be told apart from rows that only inform.
        Row(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.pressable(onClick = onClick) else Modifier).padding(horizontal = 16.dp, vertical = if (th.flat) 10.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                T(title, 15.sp, th.fg, weight = FontWeight.Medium, maxLines = 2)
                if (sub != null) T(sub, 12.sp, th.muted, maxLines = 2)
            }
            if (onClick != null) Icon(Icons.Rounded.ChevronRight, null, tint = th.muted.copy(alpha = 0.7f), modifier = Modifier.padding(start = 8.dp).size(18.dp))
        }
    }

    @Composable
    private fun BriefCard(s: Snapshot) {
        val th = LocalTh.current
        val f = s.feed ?: return
        val brief = f.optString("brief")
        val q = f.optJSONObject("quote")
        if (brief.isEmpty() && q == null) return
        Section("Morning brief") {
            Panel {
                if (brief.isNotEmpty()) Box(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) { T(brief, 14.sp, th.fg) }
                if (q != null && q.optString("text").isNotEmpty()) Column(Modifier.tickable { open("https://www.brainyquote.com/quote_of_the_day") }.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    T("\u201C" + q.optString("text") + "\u201D", 14.sp, th.fg, weight = FontWeight.Medium, italic = true)
                    if (q.optString("by").isNotEmpty()) T(q.optString("by"), 12.sp, th.muted, caps = true)
                }
            }
        }
    }

    @Composable
    private fun HeadsUpCard(s: Snapshot) {
        val th = LocalTh.current
        val list = s.feed?.optJSONArray("heads_up").objs()
        if (list.isEmpty()) return
        Section("Heads up") {
            list.forEach { o ->
                val tint = when (o.optString("level")) { "bad" -> th.warn; "ok" -> th.ok; else -> th.amber }
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(if (th.glass) Color(0x14FFFFFF) else lerp(th.panel, tint, 0.16f)).padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    // An icon as well as the colour, so the level reads in every scheme, glass included.
                    val (icon, said) = when (o.optString("level")) {
                        "bad" -> Icons.Rounded.Warning to "Problem"
                        "ok" -> Icons.Rounded.CheckCircle to "Good"
                        else -> Icons.Rounded.Info to "Note"
                    }
                    Icon(icon, contentDescription = said, tint = tint, modifier = Modifier.size(18.dp).padding(top = 1.dp))
                    T(o.optString("text"), 14.sp, th.fg, Modifier.weight(1f))
                }
            }
        }
    }

    @Composable
    private fun SinceCard(s: Snapshot) {
        val tc = LocalTh.current.tab[0]
        val list = s.feed?.optJSONArray("since").objs()
        if (list.isEmpty()) return
        Section("Since yesterday") {
            list.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { o -> Tile(o.optString("label"), o.optString("value"), o.optString("sub").takeIf { it.isNotEmpty() }, tc, Modifier.weight(1f)) }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }

    @Composable
    private fun WaitingCard(s: Snapshot) {
        val list = s.feed?.optJSONArray("waiting_on_others").objs()
        if (list.isEmpty()) return
        Section("Waiting") {
            Panel {
                list.take(5).forEach { o ->
                    Line(o.optString("subject"), "To " + o.optString("to") + " \u00B7 " + o.optInt("days") + " days") { open(o.optString("url").ifEmpty { "https://mail.google.com/" }) }
                }
            }
        }
    }

    @Composable
    private fun HintsCard(s: Snapshot) {
        val list = s.feed?.optJSONArray("connect_hints").strs().filter { !(s.health != null && it.contains("Health Connect", true)) && !it.contains("strava", true) && !it.contains("bank", true) && !it.contains("moneyhub", true) }
        if (list.isEmpty()) return
        Section("Connect to unlock") { Panel { list.forEach { Line(it) } } }
    }

    @Composable
    private fun SportCard(s: Snapshot) {
        val tc = LocalTh.current.tab[2]
        val d = s.sport
        Section("Workouts") {
            if (d == null) { Panel { Muted("Allow workouts and recovery to see them here"); Box(Modifier.padding(start = 16.dp, bottom = 12.dp)) { Pill("Allow") { askHealth() } } }; return@Section }
            val total = d.sessions.sumOf { it.min }
            val top = d.sessions.groupBy { it.type }.maxByOrNull { e -> e.value.sumOf { it.min } }?.key
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Tile("Sessions", d.sessions.size.toString(), "7 days", tc, Modifier.weight(1f))
                Tile("Active time", Fmt.duration(total), null, tc, Modifier.weight(1f))
                Tile("Most", top ?: "-", null, tc, Modifier.weight(1f))
            }
            if (d.sessions.isNotEmpty()) Panel {
                d.sessions.take(5).forEach { x ->
                    val day = Instant.ofEpochMilli(x.start).atZone(Cfg.zone).toLocalDate()
                    Line(x.type, Fmt.dayMonth(day) + " \u00B7 " + x.min + " min")
                }
            }
        }
    }

    @Composable
    private fun RecoveryCard(s: Snapshot) {
        val tc = LocalTh.current.tab[2]
        val d = s.sport
        val sleep = s.health?.sleepMin?.takeIf { it > 0 }
        val rhr = s.health?.restingHr
        if (d?.hrvLatest == null && sleep == null && rhr == null) return
        val th = LocalTh.current
        val est = estimateRecovery(s, cfg.sleepTargetMin)
        if (th.flat) {
            // Woozy layout (same as Woozy Fit): one card, score in a spring-filled ring, readings on inset tiles
            // (14dp corners, 8dp inside the 22dp card, so the corners nest).
            Section("Recovery") {
                Panel {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        if (est != null) Row(verticalAlignment = Alignment.CenterVertically) {
                            val col = when (est.label) { "Good" -> th.ok; "Okay" -> th.amber; else -> th.warn }
                            SpringRing(est.score / 100f, col, 92.dp, 8.dp) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    T("${est.score}", 28.sp, th.fg, weight = FontWeight.Bold, tracking = (-0.6).sp)
                                    T("of 100", 12.sp, th.muted)
                                }
                            }
                            Column(Modifier.padding(start = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                T(est.label, 20.sp, th.fg, weight = FontWeight.SemiBold)
                                T(est.parts.joinToString(" \u00B7 ") { "${it.first} ${it.second}" }, 13.sp, th.muted)
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            InsetTile("HRV", d?.hrvLatest?.let { "${it.toInt()}" } ?: "-", d?.hrvLatest?.let { "ms" }, d?.hrvAvg7?.let { "7 day ${it.toInt()}" }, Modifier.weight(1f))
                            InsetTile("Resting HR", rhr?.let { "$it" } ?: "-", rhr?.let { "bpm" }, null, Modifier.weight(1f))
                            InsetTile("Sleep", sleep?.let { Fmt.duration(it) } ?: "-", null, "last night", Modifier.weight(1f))
                        }
                        T("HQ's own estimate from HRV, resting heart rate and sleep. Not Samsung's score." + (s.sport?.at?.takeIf { it > 0 }?.let { " Watch data read " + Fmt.clock(it) + "." } ?: ""), 12.sp, th.muted)
                    }
                }
            }
            return
        }
        Section("Recovery") {
            if (est != null) Panel {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    T("${est.score}", 44.sp, th.fg, weight = FontWeight.Bold, tracking = (-1).sp)
                    Column(Modifier.padding(start = 14.dp)) {
                        T(est.label, 16.sp, th.fg, weight = FontWeight.SemiBold)
                        T(est.parts.joinToString(" \u00B7 ") { "${it.first} ${it.second}" }, 12.sp, th.muted)
                    }
                }
                Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp)) { T("HQ's own estimate from HRV, resting heart rate and sleep. Not Samsung's score." + (s.sport?.at?.takeIf { it > 0 }?.let { " Watch data read " + Fmt.clock(it) + "." } ?: ""), 12.sp, th.muted) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Tile("HRV", d?.hrvLatest?.let { "${it.toInt()} ms" } ?: "-", d?.hrvAvg7?.let { "7 day avg ${it.toInt()}" }, tc, Modifier.weight(1f))
                Tile("Resting HR", rhr?.let { "$it" } ?: "-", "bpm", tc, Modifier.weight(1f))
                Tile("Sleep", sleep?.let { Fmt.duration(it) } ?: "-", "last night", tc, Modifier.weight(1f))
            }
        }
    }

    @Composable
    private fun PlanCard(s: Snapshot) {
        val h = s.feed?.optJSONObject("health")
        val plan = s.fit?.workoutToday?.takeIf { it.isNotBlank() && !it.equals("null", true) } ?: h?.optString("plan")?.takeIf { it.isNotEmpty() && it != "null" }
        val hint = h?.takeIf { !it.isNull("hint") }?.optString("hint")?.takeIf { it.isNotBlank() && !it.equals("null", true) && !it.contains("strava", true) && !(s.health != null && it.contains("Health Connect", true)) }
        // Same states as Woozy Fit's Today card: today's workout, workout complete, or rest day (nothing assigned).
        val rest = plan == null && s.fit?.date == LocalDate.now(Cfg.zone).toString()
        if (plan == null && !rest && hint == null) return
        val week = s.fit?.let { f -> if (f.doneWeek != null && f.plannedWeek != null) "${f.doneWeek} of ${f.plannedWeek} done this week" else null }
        val done = plan != null && s.fit?.workoutDone == true
        Section("Training plan", "Woozy Fit", { openFit() }) {
            Panel {
                if (rest) Line("Rest day", week) { openFit() }
                if (plan != null) Line(if (done) "Workout complete: $plan" else "Today: $plan", week) { openFit() }
                if (hint != null) Line(hint)
            }
        }
    }

    /** ISO dates from the feed, shown in the format chosen in Settings. */
    private fun fd(x: String): String = runCatching { Fmt.date(java.time.LocalDate.parse(x)) }.getOrDefault(x)

    @Composable
    private fun ExamsCard(s: Snapshot, tc: Color) {
        val f = s.feed ?: return
        val exams = f.optJSONArray("cima").objs()
        val m = f.optJSONObject("cima_modules")
        if (exams.isEmpty() && m == null) return
        Section("Exams") {
            if (exams.isNotEmpty()) Panel {
                exams.forEach { o ->
                    val d = o.optInt("days_to_start")
                    val title = if (d <= 0) "Start revising now" else "Start revising in $d " + if (d == 1) "day" else "days"
                    Line((if (exams.size > 1) o.optString("event") + ": " else "") + title, "Start date " + fd(o.optString("start_by")) + " \u00B7 exam " + fd(o.optString("date")))
                }
            }
            if (m != null) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Tile("Not started", m.optInt("not_started").toString(), null, tc, Modifier.weight(1f))
                Tile("Tricky", m.optInt("tricky").toString(), null, tc, Modifier.weight(1f))
                Tile("Getting there", m.optInt("getting_there").toString(), null, tc, Modifier.weight(1f))
                Tile("Confident", m.optInt("confident").toString(), null, tc, Modifier.weight(1f))
            }
            val re = m?.optJSONArray("retest").strs()
            if (re.isNotEmpty()) Panel { Line("Re-test today", re.joinToString(", ")) }
        }
    }

    @Composable
    private fun PipelineCard(s: Snapshot, tc: Color, go: (String) -> Unit) {
        val c = s.feed?.optJSONObject("content") ?: return
        val prog = c.optJSONArray("in_progress").objs()
        val queue = c.optJSONArray("queue").objs()
        if (prog.isEmpty() && queue.isEmpty()) return
        Section("Pipeline", null, { go("Film") }) {
            // Stage counts first, so a video stuck in one stage stands out.
            val stages = listOf("Research/Planning" to "Planning", "Scripting" to "Scripting", "Filming" to "Filming", "Editing" to "Editing")
            val counts = stages.map { (k, n) -> n to prog.count { it.optString("status").equals(k, true) || (k.startsWith("Research") && it.optString("status").startsWith("Research", true)) } } + ("Queued" to queue.size)
            counts.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { (n, v) -> Tile(n, v.toString(), null, tc, Modifier.weight(1f)) }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            if (prog.isNotEmpty()) Panel {
                prog.forEach { o -> Line(o.optString("title"), o.optString("status") + (o.optString("publish").takeIf { it.isNotEmpty() && it != "null" }?.let { " \u00B7 publish ${fd(it)}" } ?: "")) }
            }
            if (queue.isNotEmpty()) Panel {
                queue.forEach { o -> Line(o.optString("title"), "Posting " + fd(o.optString("publish"))) }
            }
        }
    }

    @Composable
    private fun StatsCard(s: Snapshot, tc: Color) {
        val th = LocalTh.current
        val c = s.feed?.optJSONObject("content_stats") ?: return
        val fol = c.optJSONObject("followers")
        val views = c.optJSONObject("views")
        val top = c.optJSONArray("top_posts").objs()
        val bt = c.optJSONObject("best_time")
        if (fol == null && views == null && top.isEmpty() && bt == null) return
        Section("Last week") {
            val tiles = mutableListOf<Triple<String, String, String?>>()
            listOf("instagram" to "Instagram", "youtube" to "YouTube").forEach { (k, n) ->
                fol?.optJSONObject(k)?.let { o -> tiles.add(Triple("$n followers", if (o.isNull("gained") && o.isNull("lost")) "-" else "+" + o.optInt("gained") + " / -" + o.optInt("lost"), "gained / lost")) }
                views?.optJSONObject(k)?.let { o -> tiles.add(Triple("$n views", if (o.isNull("this")) "-" else nf.format(o.optLong("this")), if (o.isNull("prev")) null else "last week was " + nf.format(o.optLong("prev")))) }
            }
            tiles.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { t -> Tile(t.first, t.second, t.third, tc, Modifier.weight(1f)) }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            if (top.isNotEmpty()) Panel {
                top.take(3).forEach { o -> Line(o.optString("title"), nf.format(o.optLong("views")) + " views \u00B7 " + o.optString("why")) { o.optString("url").takeIf { it.startsWith("http") }?.let { u -> open(u) } } }
            }
            if (bt != null) Panel {
                listOf("instagram" to "Instagram", "youtube" to "YouTube").forEach { (k, n) ->
                    val l = bt.optJSONArray(k).strs()
                    if (l.isNotEmpty()) Line("Best time to post \u00B7 $n", l.joinToString(", "))
                }
            }
        }
    }

    @Composable
    private fun MoneyCard(s: Snapshot, tc: Color) {
        val m = s.feed?.optJSONObject("money") ?: return
        val goals = m.optJSONArray("goals").objs()
        val ren = m.optJSONArray("renewals").objs()
        if (goals.isEmpty() && ren.isEmpty()) return
        Section("Money", "Page", { open(Links.LIFE_PAGES[1].second) }) {
            if (goals.isNotEmpty() && LocalTh.current.flat) {
                val th2 = LocalTh.current
                Column(Modifier.fillMaxWidth().card(22.dp).padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    goals.forEach { o ->
                        val t = o.optDouble("target"); val sv = o.optDouble("saved")
                        val frac = if (t > 0) (sv / t).toFloat().coerceIn(0f, 1f) else 0f
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                                T(o.optString("goal"), 15.sp, th2.fg, Modifier.weight(1f), weight = FontWeight.Medium)
                                T("\u00A3" + nf.format(sv.toLong()), 22.sp, th2.fg, weight = FontWeight.Bold, tracking = (-0.5).sp)
                            }
                            Segments(frac, th2.tab[1], 8.dp)
                            T("of \u00A3" + nf.format(t.toLong()) + " \u00B7 \u00A3" + nf.format(o.optLong("per_month")) + " a month", 12.sp, th2.muted)
                        }
                    }
                }
            } else if (goals.isNotEmpty()) Panel {
                goals.forEach { o ->
                    val t = o.optDouble("target"); val sv = o.optDouble("saved")
                    val pct = if (t > 0) (sv / t * 100).toInt() else 0
                    Line(o.optString("goal"), "\u00A3" + nf.format(sv.toLong()) + " of \u00A3" + nf.format(t.toLong()) + " (" + pct + "%) \u00B7 \u00A3" + nf.format(o.optLong("per_month")) + " a month")
                }
            }
            if (ren.isNotEmpty()) Panel {
                ren.forEach { o -> Line(o.optString("item"), "Due " + fd(o.optString("due")) + " \u00B7 " + o.optInt("days_left") + " days \u00B7 " + o.optString("status")) }
            }
        }
    }

    @Composable
    private fun InspiredCard(s: Snapshot) {
        val l = s.feed?.optJSONObject("life")?.optJSONArray("inspired").objs()
        if (l.isEmpty()) return
        Section("Inspiration") { Panel { l.forEach { Line(it.optString("idea"), it.optString("kind").takeIf { k -> k.isNotEmpty() }) } } }
    }

    @Composable
    private fun ProdCard(s: Snapshot) {
        val p = s.feed?.optJSONObject("productivity") ?: return
        val tc = LocalTh.current.tab[1]
        val wins = p.optJSONArray("wins").objs()
        val docs = p.optJSONArray("docs").objs()
        val tb = p.optInt("time_back_min")
        // Parked build notes are left out: they are backlog for the apps, not life admin.
        if (tb == 0 && wins.isEmpty() && docs.isEmpty()) return
        Section("Productivity") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Tile("Time back", Fmt.duration(tb.toLong()), "this week", tc, Modifier.weight(1f))
                Tile("Wins", wins.size.toString(), "this week", tc, Modifier.weight(1f))
            }
            if (wins.isNotEmpty()) Panel { wins.forEach { Line(it.optString("what")) } }
            if (docs.isNotEmpty()) Panel {
                docs.forEach { o -> Line(o.optString("name"), o.optString("group")) { o.optString("link").takeIf { it.startsWith("http") }?.let { u -> open(u) } } }
            }
        }
    }

    // ---------- health cards ----------

    private val nf: NumberFormat get() = NumberFormat.getIntegerInstance(UK)
    private val C_ENERGY = Color(0xFFF2A488)
    private val C_PROTEIN = Color(0xFF7BC99A)
    private val C_CARBS = Color(0xFF62C4D1)
    private val C_FAT = Color(0xFFBE98E6)

    /** Inset tone for tiles and tracks inside a card (bg-inset token). */
    @Composable
    private fun insetColor(): Color { val th = LocalTh.current; return lerp(th.panel, th.fg, if (th.dark) 0.08f else 0.05f) }

    /** A reading on an inset tile inside a card: label, figure (with a small unit) and a note. */
    @Composable
    private fun InsetTile(label: String, value: String, unit: String?, sub: String?, modifier: Modifier) {
        val th = LocalTh.current
        Column(modifier.clip(RoundedCornerShape(WoozyTokens.Radius.tile)).background(insetColor()).padding(horizontal = 12.dp, vertical = 10.dp)) {
            T(label, 13.sp, th.muted, maxLines = 1)
            Row(verticalAlignment = Alignment.Bottom) {
                T(value, 20.sp, th.fg, weight = FontWeight.Bold, maxLines = 1, tracking = (-0.3).sp)
                if (unit != null) T(" $unit", 12.sp, th.muted, modifier = Modifier.padding(bottom = 2.dp))
            }
            if (sub != null) T(sub, 12.sp, th.muted, maxLines = 1)
        }
    }

    /** Ring that springs from empty to its value on first show (spring-fill token), like Woozy Fit's rings. */
    @Composable
    private fun SpringRing(pct: Float, color: Color, diameter: Dp, stroke: Dp, content: @Composable () -> Unit) {
        val track = insetColor()
        // Fills from empty only the first time rings show after HQ opens. Cards that are rebuilt later (rearranging,
        // switching tabs) start at their value, so the counters no longer reload while you edit.
        val a = remember { androidx.compose.animation.core.Animatable(if (ringsShown) pct.coerceIn(0f, 1f) else 0f) }
        LaunchedEffect(pct) { a.animateTo(pct.coerceIn(0f, 1f), WoozyTokens.Motion.fill); ringsShown = true }
        Box(Modifier.size(diameter), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val sw = stroke.toPx()
                val tl = Offset(sw / 2, sw / 2)
                val sz = Size(size.width - sw, size.height - sw)
                drawArc(track, 0f, 360f, false, topLeft = tl, size = sz, style = Stroke(sw))
                if (a.value > 0f) drawArc(color, -90f, 360f * a.value, false, topLeft = tl, size = sz, style = Stroke(sw, cap = StrokeCap.Round))
            }
            content()
        }
    }

    @Composable
    private fun HCard(title: String, onClick: (() -> Unit)?, content: @Composable ColumnScope.() -> Unit) {
        val th = LocalTh.current
        Column(Modifier.riseIn("hcard:$title").scrollAway().fillMaxWidth().card(18.dp).then(if (onClick != null) Modifier.pressable(onClick = onClick) else Modifier).padding(16.dp)) {
            // Same hierarchy as Woozy Fit's cards: a quiet label, then the figure.
            if (th.flat) T(title, 14.sp, th.muted) else T(title, 12.sp, th.muted, weight = FontWeight.SemiBold, caps = true)
            Spacer(Modifier.height(if (th.flat) 6.dp else 4.dp))
            content()
        }
    }

    /** Three clocks: when HQ last refreshed (header), when Health Connect was last read, and when the measurement was recorded. */
    @Composable
    private fun Fresh(recorded: Long?) {
        val th = LocalTh.current
        val st = diag["Health"]
        val parts = mutableListOf<String>()
        parts += if (recorded != null) "Recorded " + Fmt.clock(recorded) else "Nothing recorded yet today"
        if (st != null && st.lastSuccess > 0) parts += "read " + Fmt.clock(st.lastSuccess)
        if (st != null && !st.ok) parts += "showing saved data"
        val old = recorded != null && System.currentTimeMillis() - recorded > 36 * 3_600_000L
        T(parts.joinToString(" · ") + if (old) " · older reading" else "", 12.sp, if (old) th.amber else th.muted)
    }

    @Composable
    private fun MiniStat(title: String, value: String, sub: String?, pct: Float?, modifier: Modifier, onClick: () -> Unit) {
        val th = LocalTh.current
        Column(modifier.heightIn(min = 96.dp).card(16.dp).pressable(onClick = onClick).padding(if (th.flat) 16.dp else 12.dp), verticalArrangement = Arrangement.SpaceBetween) {
            if (th.flat) T(title, 13.sp, th.muted) else T(title, 12.sp, th.muted, weight = FontWeight.SemiBold, caps = true)
            Column {
                T(value, if (th.flat) 28.sp else 22.sp, th.fg, weight = FontWeight.Bold, maxLines = 1, tracking = if (th.flat) (-0.5).sp else TextUnit.Unspecified)
                if (sub != null) T(sub, 12.sp, th.muted, maxLines = 1)
                if (pct != null) { Spacer(Modifier.height(6.dp)); Segments(pct, th.tab[2], 6.dp) }
            }
        }
    }

    @Composable
    private fun StepsCard(s: Snapshot, go: (() -> Unit)?) {
        val th = LocalTh.current
        val h = s.health
        val steps = h?.steps
        val target = stepsGoal
        HCard("Steps", go) {
            if (h == null) { T(healthMissing(), 14.sp, th.muted); return@HCard }
            Row(verticalAlignment = Alignment.Bottom) {
                T(steps?.let { nf.format(it) } ?: "-", if (th.flat) 44.sp else 30.sp, th.fg, weight = FontWeight.Bold, tracking = if (th.flat) (-1).sp else TextUnit.Unspecified)
                if (target > 0) T(" / ${nf.format(target)}", 14.sp, th.muted, modifier = Modifier.padding(bottom = 4.dp))
            }
            if (target > 0 && steps != null) { Spacer(Modifier.height(8.dp)); Segments((steps.toFloat() / target).coerceIn(0f, 1f), th.tab[2], 12.dp) }
            Spacer(Modifier.height(6.dp))
            Fresh(s.healthX?.stepsAt)
        }
    }

    @Composable
    private fun SleepCard(s: Snapshot, go: (() -> Unit)?) {
        val th = LocalTh.current
        val h = s.health
        val min = h?.sleepMin?.takeIf { it > 0 }
        val target = cfg.sleepTargetMin
        HCard("Sleep", go) {
            if (h == null) { T(healthMissing(), 14.sp, th.muted); return@HCard }
            Row(verticalAlignment = Alignment.Bottom) {
                T(min?.let { Fmt.duration(it) } ?: "-", 30.sp, th.fg, weight = FontWeight.Bold)
                if (target > 0) T(" / ${Fmt.duration(target.toLong())}", 14.sp, th.muted, modifier = Modifier.padding(bottom = 4.dp))
            }
            if (target > 0 && min != null) { Spacer(Modifier.height(8.dp)); Segments((min.toFloat() / target).coerceIn(0f, 1f), th.tab[2], 12.dp) }
            Spacer(Modifier.height(6.dp))
            Fresh(s.healthX?.sleepEnd)
        }
    }

    @Composable
    private fun RhrCard(s: Snapshot, go: (() -> Unit)?) {
        val th = LocalTh.current
        val h = s.health
        HCard("Resting heart rate", go) {
            if (h == null) { T(healthMissing(), 14.sp, th.muted); return@HCard }
            Row(verticalAlignment = Alignment.Bottom) {
                T(h.restingHr?.let { "$it" } ?: "-", 30.sp, th.fg, weight = FontWeight.Bold)
                if (h.restingHr != null) T(" bpm", 14.sp, th.muted, modifier = Modifier.padding(bottom = 4.dp))
            }
            Spacer(Modifier.height(6.dp))
            Fresh(s.healthX?.rhrAt)
        }
    }

    @Composable
    private fun WeightCard(s: Snapshot) {
        val th = LocalTh.current
        val h = s.health
        val x = s.healthX
        HCard("Weight", { openShealth("weight") }) {
            if (h == null) { T(healthMissing(), 14.sp, th.muted); return@HCard }
            T(h.weightKg?.let { Fmt.weight(it) } ?: "-", 30.sp, th.fg, weight = FontWeight.Bold)
            if (cfg.weighInsPerWeek > 0 && x != null) T("Weigh-ins this week: ${x.weighIns7} of ${cfg.weighInsPerWeek}", 12.sp, th.muted)
            Spacer(Modifier.height(6.dp))
            Fresh(x?.weightAt)
        }
    }

    /** Workout and weekly check-in from Woozy Fit. Read-only: tick the check-in boxes in Woozy Fit itself. */
    @Composable
    private fun FitCard(s: Snapshot) {
        val th = LocalTh.current
        val f = s.fit
        HCard("Woozy Fit", { openFit() }) {
            if (f == null) {
                T(if (FitSrc.installed(this@MainActivity)) "Waiting for Woozy Fit data. Pull to refresh" else "Woozy Fit is not installed", 14.sp, th.muted)
                return@HCard
            }
            if (th.flat) {
                // Same hierarchy as Woozy Fit's Home: what today is, the workout in 20sp, the week as dots, check-in chips.
                val accent = th.tab[2]
                T(when { f.workoutToday == null -> "Rest day"; f.workoutDone -> "Done today"; else -> "Today's workout" }, 13.sp, th.muted)
                T(f.workoutToday ?: "Nothing to lift today", 20.sp, th.fg, weight = FontWeight.SemiBold, maxLines = 2)
                if (f.doneWeek != null && f.plannedWeek != null && f.plannedWeek > 0) {
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        repeat(f.plannedWeek.coerceAtMost(7)) { i ->
                            Box(Modifier.padding(end = 6.dp).size(10.dp).clip(CircleShape).background(if (i < f.doneWeek) accent else insetColor()))
                        }
                        T("  ${f.doneWeek} of ${f.plannedWeek} this week", 13.sp, th.muted)
                    }
                }
                f.waterMl?.takeIf { it > 0 }?.let { Spacer(Modifier.height(6.dp)); T("Water today ${nf.format(it.toLong())} ml", 13.sp, th.muted) }
                Spacer(Modifier.height(12.dp))
                if (f.checkinDate != null) {
                    val ticks = listOf("Mood" to f.checkinMood, "Metrics" to f.checkinMetrics, "Photo" to f.checkinPhoto)
                    T("Sunday check-in " + (runCatching { LocalDate.parse(f.checkinDate).format(DateTimeFormatter.ofPattern("d MMM", UK)) }.getOrNull() ?: f.checkinDate), 13.sp, th.muted)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ticks.forEach { (n, done) ->
                            Box(Modifier.clip(RoundedCornerShape(50)).background(if (done) accent.copy(alpha = 0.16f) else insetColor()).padding(horizontal = 12.dp, vertical = 6.dp)) {
                                T((if (done) "\u2713 " else "") + n, 13.sp, if (done) th.fg else th.muted, weight = FontWeight.SemiBold)
                            }
                        }
                    }
                } else T("No check-in yet", 13.sp, th.muted)
                return@HCard
            }
            T(f.workoutToday?.let { if (f.workoutDone) "$it - done" else it } ?: "No workout planned today", 16.sp, th.fg, weight = FontWeight.SemiBold)
            if (f.doneWeek != null && f.plannedWeek != null) T("This week: ${f.doneWeek} of ${f.plannedWeek} workouts", 12.sp, th.muted)
            f.waterMl?.takeIf { it > 0 }?.let { T("Water today: ${nf.format(it.toLong())} ml", 12.sp, th.muted) }
            Spacer(Modifier.height(6.dp))
            if (f.checkinDate != null) {
                val ticks = listOf("Mood" to f.checkinMood, "Body metrics" to f.checkinMetrics, "Progress photo" to f.checkinPhoto)
                T("Sunday check-in " + (runCatching { LocalDate.parse(f.checkinDate).format(DateTimeFormatter.ofPattern("d MMM", UK)) }.getOrNull() ?: f.checkinDate) + ": ${ticks.count { it.second }} of 3", 12.sp, th.muted, weight = FontWeight.SemiBold)
                ticks.forEach { (n, done) -> T((if (done) "\u2713 " else "\u25CB ") + n, 13.sp, if (done) th.fg else th.muted) }
            } else T("No check-in yet", 12.sp, th.muted)
        }
    }

    @Composable
    private fun Donut(pct: Float, color: Color, value: String, label: String) {
        val th = LocalTh.current
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(84.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val sw = size.minDimension * 0.13f
                    val tl = Offset(sw / 2, sw / 2)
                    val sz = Size(size.width - sw, size.height - sw)
                    drawArc(color.copy(alpha = 0.25f), 0f, 360f, false, topLeft = tl, size = sz, style = Stroke(sw))
                    if (pct > 0f) drawArc(color, -90f, 360f * pct.coerceIn(0f, 1f), false, topLeft = tl, size = sz, style = Stroke(sw, cap = StrokeCap.Round))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    T(value, 16.sp, th.fg, weight = FontWeight.Bold, maxLines = 1)
                    T("kcal", 12.sp, th.muted)
                }
            }
            T(label, 12.sp, th.muted, weight = FontWeight.Medium)
        }
    }

    @Composable
    private fun MacroBar(label: String, value: Double?, target: Int, unit: String, color: Color) {
        val th = LocalTh.current
        val has = value != null && value > 0
        Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
            Row(Modifier.fillMaxWidth()) {
                T(label, 13.sp, th.fg, Modifier.weight(1f), weight = FontWeight.SemiBold)
                // Nothing logged reads as 0 of the target (like Woozy Fit), not a dash.
                T((if (has) nf.format(value!!.toLong()) else "0") + (if (target > 0) " / ${nf.format(target)}" else "") + " $unit", 13.sp, th.muted)
            }
            Spacer(Modifier.height(4.dp))
            Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.28f))) {
                if (has && target > 0) Box(Modifier.fillMaxWidth((value!! / target).toFloat().coerceIn(0.02f, 1f)).fillMaxHeight().clip(RoundedCornerShape(50)).background(color))
            }
        }
    }

    /** Cronometer-style energy summary and macro targets. Cronometer writes these totals to Health Connect. */
    @Composable
    private fun EnergyCard(s: Snapshot, full: Boolean) {
        val th = LocalTh.current
        val h = s.health
        val x = s.healthX
        HCard(if (full) "Nutrition today" else "Health", { if (s.fit != null) openFit() else openApp("com.cronometer.android", "https://cronometer.com") }) {
            if (h == null) { T(healthMissing(), 14.sp, th.muted); return@HCard }
            val eaten = h.eatenKcal?.takeIf { it > 0 }
            val burned = (h.totalKcal ?: h.activeKcal)?.takeIf { it > 0 }
            val ft = s.fit
            val target = ft?.kcalTarget?.toInt()?.takeIf { it > 0 } ?: cfg.caloriesTarget
            val proteinT = ft?.proteinTarget?.toInt()?.takeIf { it > 0 } ?: cfg.proteinTarget
            val carbsT = ft?.netCarbsTarget?.toInt()?.takeIf { it > 0 } ?: cfg.carbsTarget
            val fatT = ft?.fatTarget?.toInt()?.takeIf { it > 0 } ?: cfg.fatTarget
            val left = if (target > 0 && eaten != null) target - eaten else if (target > 0) target.toDouble() else null
            if (full) {
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Donut(if (target > 0 && eaten != null) (eaten / target).toFloat() else 0f, C_ENERGY, eaten?.let { nf.format(it.toLong()) } ?: "0", "Consumed")
                    Donut(if (burned != null) 1f else 0f, C_FAT, burned?.let { nf.format(it.toLong()) } ?: "-", "Expenditure")
                    Donut(if (left != null && target > 0) (left / target).toFloat().coerceIn(0f, 1f) else 0f, C_CARBS, left?.let { nf.format(it.toLong()) } ?: "-", "Remaining")
                }
                Spacer(Modifier.height(10.dp))
            } else {
                Row(verticalAlignment = Alignment.Bottom) {
                    T(eaten?.let { nf.format(it.toLong()) } ?: "0", 30.sp, th.fg, weight = FontWeight.Bold)
                    if (target > 0) T(" / ${nf.format(target)} kcal", 14.sp, th.muted, modifier = Modifier.padding(bottom = 4.dp))
                }
                if (left != null && eaten != null) T((if (left >= 0) nf.format(left.toLong()) + " left" else nf.format((-left).toLong()) + " over"), 12.sp, th.muted)
                Spacer(Modifier.height(6.dp))
            }
            MacroBar("Energy", eaten, target, "kcal", C_ENERGY)
            MacroBar("Protein", x?.proteinG, proteinT, "g", C_PROTEIN)
            val net = if (x?.carbsG != null) (x.carbsG - (x.fibreG ?: 0.0)).coerceAtLeast(0.0) else null
            MacroBar("Net carbs", net, carbsT, "g", C_CARBS)
            MacroBar("Fat", x?.fatG, fatT, "g", C_FAT)
            if (full && cfg.fibreTarget > 0) MacroBar("Fibre", x?.fibreG, cfg.fibreTarget, "g", C_PROTEIN)
            // On Home this is the one health card: food as above, then steps, sleep and resting heart rate.
            if (!full) {
                Spacer(Modifier.height(10.dp))
                val stepsT = ft?.stepsTarget?.toInt()?.takeIf { it > 0 } ?: cfg.stepsTarget
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniStat("Steps", h.steps?.let { nf.format(it) } ?: "-", if (stepsT > 0) "of ${nf.format(stepsT)}" else "", Modifier.weight(1f)) { openShealth("pedometer") }
                    MiniStat("Sleep", h.sleepMin?.takeIf { it > 0 }?.let { "${it / 60}h ${it % 60}m" } ?: "-", "last night", Modifier.weight(1f)) { openShealth("sleep") }
                    MiniStat("Heart", h.restingHr?.takeIf { it > 0 }?.toString() ?: "-", "bpm resting", Modifier.weight(1f)) { openShealth("heartrate") }
                }
                if (stepsT > 0 && h.steps != null) { Spacer(Modifier.height(8.dp)); Segments((h.steps.toFloat() / stepsT).coerceIn(0f, 1f), th.tab[2], 8.dp) }
            }
            Spacer(Modifier.height(4.dp))
            Fresh(x?.nutritionAt)
        }
    }

    @Composable
    private fun MiniStat(label: String, value: String, sub: String, modifier: Modifier, onTap: () -> Unit) {
        val th = LocalTh.current
        Column(modifier.clip(RoundedCornerShape(14.dp)).background(lerp(th.panel, th.fg, 0.05f)).tickable(onClickLabel = label) { onTap() }.padding(horizontal = 10.dp, vertical = 10.dp)) {
            T(label, 12.sp, th.muted, weight = FontWeight.Medium)
            T(value, 17.sp, th.fg, weight = FontWeight.Bold, maxLines = 1)
            if (sub.isNotBlank()) T(sub, 11.sp, th.muted, maxLines = 1)
        }
    }

    @Composable
    private fun ActivityTiles(s: Snapshot) {
        val tc = LocalTh.current.tab[2]
        val h = s.health ?: return
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tile("Burned", (h.totalKcal ?: h.activeKcal)?.takeIf { it > 0 }?.let { nf.format(it.toLong()) } ?: "-", "kcal", tc, Modifier.weight(1f))
            Tile("Active", h.activeKcal?.takeIf { it > 0 }?.let { nf.format(it.toLong()) } ?: "-", "kcal", tc, Modifier.weight(1f))
        }
    }

    @Composable
    private fun StepsBars(values: List<Long?>, target: Int, color: Color, dates: List<String> = emptyList()) {
        val th = LocalTh.current
        val days = dates.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }
        val said = values.filterNotNull()
        val desc = if (said.isEmpty()) "No steps recorded" else
            "Steps over ${values.size} days, average ${nf.format(said.average().toLong())}, best ${nf.format(said.max())}" +
                (if (target > 0) ", ${said.count { it >= target }} days at target" else "")
        Canvas(Modifier.fillMaxWidth().height(110.dp).semantics { contentDescription = desc }) {
            val maxV = maxOf((values.filterNotNull().maxOrNull() ?: 0L).toFloat(), target.toFloat(), 1f)
            val n = values.size.coerceAtLeast(1)
            val slot = size.width / n
            val bw = slot * 0.62f
            values.forEachIndexed { i, v ->
                if (v != null && v > 0) {
                    val bh = size.height * (v / maxV)
                    drawRoundRect(if (target > 0 && v >= target) color else color.copy(alpha = 0.45f), Offset(i * slot + (slot - bw) / 2, size.height - bh), Size(bw, bh), androidx.compose.ui.geometry.CornerRadius(bw / 4))
                }
            }
            if (target > 0) {
                val y = size.height * (1f - target / maxV)
                drawLine(th.muted, Offset(0f, y), Offset(size.width, y), strokeWidth = 2f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(12f, 10f)))
            }
        }
        // Day letters under a week; under a month, the date at the start of each week.
        if (days.size == values.size && days.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(top = 4.dp).clearAndSetSemantics { }) {
            days.forEachIndexed { i, d ->
                val label = if (days.size <= 7) d.dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW, java.util.Locale.UK)
                    else if (i % 7 == 0) d.dayOfMonth.toString() else ""
                T(label, 12.sp, th.muted, Modifier.weight(1f), center = true, maxLines = 1)
            }
        }
    }

    @Composable
    private fun WeeklyCard(s: Snapshot) {
        val th = LocalTh.current
        var span by rememberSaveable { mutableIntStateOf(7) }
        val hist = s.history
        HCard(if (span == 7) "Weekly overview" else "Monthly overview", null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(7 to "7 days", 30 to "30 days").forEach { (n, label) ->
                    HqChip(label, span == n, tint = th.tab[2]) { span = n }
                }
            }
            Spacer(Modifier.height(8.dp))
            if (hist == null || hist.days.isEmpty()) { T("History appears after the first successful health refresh.", 13.sp, th.muted); return@HCard }
            val todayStr = LocalDate.now(Cfg.zone).toString()
            val all = hist.days.filter { it.date != todayStr }
            val win = all.takeLast(span)
            val prev = if (span == 7) all.dropLast(span).takeLast(span) else emptyList()
            T("Steps per day" + if (stepsGoal > 0) " (dashed line = target)" else "", 12.sp, th.muted)
            StepsBars(win.map { it.steps }, stepsGoal, th.tab[2], win.map { it.date })
            Spacer(Modifier.height(6.dp))
            @Composable fun row(label: String, f: (DayStat) -> Double?, fmt: (Double) -> String, dfmt: (Double) -> String) {
                val v = win.mapNotNull(f)
                val pv = prev.mapNotNull(f)
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                    Column(Modifier.weight(1f)) {
                        T(label, 13.sp, th.muted)
                        if (v.isNotEmpty() && v.size < span) T("based on ${v.size} of $span days", 12.sp, th.amber)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        T(if (v.isEmpty()) "-" else fmt(v.average()), 15.sp, th.fg, weight = FontWeight.Medium)
                        if (v.isNotEmpty() && pv.size >= 3) T(dfmt(v.average() - pv.average()) + " vs last week", 12.sp, th.muted)
                    }
                }
            }
            fun sg(d: Double) = if (d >= 0) "+" else "-"
            row("Average steps", { it.steps?.toDouble() }, { nf.format(it.toLong()) }, { sg(it) + nf.format(kotlin.math.abs(it).toLong()) })
            row("Average sleep", { it.sleepMin?.toDouble() }, { Fmt.duration(it.toLong()) }, { sg(it) + kotlin.math.abs(it).toLong() + " min" })
            row("Average resting HR", { it.rhr?.toDouble() }, { "${it.toInt()} bpm" }, { sg(it) + kotlin.math.abs(it).toInt() + " bpm" })
            row("Average calories", { it.kcal }, { nf.format(it.toLong()) + " kcal" }, { sg(it) + nf.format(kotlin.math.abs(it).toLong()) })
            row("Average protein", { it.protein }, { nf.format(it.toLong()) + " g" }, { sg(it) + kotlin.math.abs(it).toLong() + " g" })
            val cutoff = System.currentTimeMillis() - span * 86_400_000L
            val pts = hist.weights.filter { it.t >= cutoff }
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                Column(Modifier.weight(1f)) {
                    T("Weight", 13.sp, th.muted)
                    if (pts.size == 1) T("1 reading, no trend yet", 12.sp, th.amber)
                    if (pts.size >= 2) T("${pts.size} readings", 12.sp, th.muted)
                }
                T(if (pts.isEmpty()) "-" else Fmt.weight(pts.last().kg) + if (pts.size >= 2) "  " + Fmt.weightDelta(pts.last().kg - pts.first().kg) else "", 15.sp, th.fg, weight = FontWeight.Medium)
            }
            Spacer(Modifier.height(4.dp))
            T("Completed days only. Missing days are left out, not counted as zero.", 12.sp, th.muted)
        }
    }

    private fun healthMissing() = if (diag["Health"]?.lastError?.isNotEmpty() == true) diag["Health"]!!.lastError else "Allow Health Connect in Settings > Data and connections"

    private var flat by mutableStateOf<FlatMoney?>(null)
    private var flatErr by mutableStateOf<String?>(null)
    private var flatAt = 0L

    private fun loadFlat(force: Boolean = false) {
        val token = Store.token(this)
        if (token.isEmpty()) { flatErr = "Add your Notion token in Settings > Data and connections"; return }
        if (!force && System.currentTimeMillis() - flatAt < 5 * 60_000) return
        flatAt = System.currentTimeMillis()
        lifecycleScope.launch {
            try { flat = withContext(Dispatchers.IO) { NotionSrc.flat(token) }; flatErr = null }
            catch (e: Exception) { flatErr = friendly(e.message ?: "Couldn't load the flat databases") }
        }
    }

    // Life > Apartment: the model from Notion (HQ Apartment model), edited here and written back in the background.
    private var apt by mutableStateOf<AptModel?>(null)
    private var aptErr by mutableStateOf<String?>(null)
    private fun loadApt() {
        val token = Store.token(this)
        if (token.isEmpty()) { aptErr = "Add your Notion token in Settings > Data and connections"; return }
        lifecycleScope.launch {
            try { apt = withContext(Dispatchers.IO) { NotionSrc.readCode(token, APARTMENT_MODEL_PAGE)?.let { AptModel(org.json.JSONObject(it)) } }; aptErr = if (apt == null) "The HQ Apartment model page has no figures yet" else null }
            catch (e: Exception) { aptErr = friendly(e.message ?: "Couldn't load the apartment figures") }
        }
    }
    private fun saveApt(m: AptModel) {
        apt = m
        val token = Store.token(this)
        lifecycleScope.launch {
            runCatching { withContext(Dispatchers.IO) { NotionSrc.writeCode(token, APARTMENT_MODEL_PAGE, m.o.toString()) } }
                .onSuccess { toastMsg = "Saved"; toastTick++ }
                .onFailure { toastMsg = "Couldn't save to Notion: " + friendly(it.message ?: ""); toastTick++ }
        }
    }

    private fun gbp(v: Double): String = "\u00a3" + "%,.0f".format(UK, v)

    /** This month at Flat 53, from Notion > Life > Apartment (Flat Accounts, Flat Expenses, Flat Income). */
    @Composable
    private fun FlatCard(tc: Color) {
        val th = LocalTh.current
        LaunchedEffect(Unit) { loadFlat() }
        val f = flat
        val month = LocalDate.now(Cfg.zone).format(DateTimeFormatter.ofPattern("MMMM", UK))
        Section("Flat", "Page", { open(Links.n("31d4afc93b0080d09181e30de2acf638")) }) {
            flatErr?.let { Flag(it) }
            if (f == null && flatErr == null) Panel { SkeletonBlock(LocalTh.current.fg.copy(alpha = 0.10f)) }
            if (f != null) {
                val due = if (f.expected > 0) f.expected else f.lodgerBudget
                val lodgerIn = if (f.received > 0) f.received else due
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Tile("Spent", gbp(f.spent), "of ${gbp(f.budget)} budget", tc, Modifier.weight(1f))
                    Tile("Lodger", gbp(f.received), if (due > 0) "of ${gbp(due)} due" else "none logged", tc, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Tile("Your cost", gbp((if (f.spent > 0) f.spent else f.budget) - lodgerIn), if (f.spent > 0) "after lodger" else "budget, after lodger", tc, Modifier.weight(1f))
                    Tile("Next renewal", if (f.renewalDate.isEmpty()) "None set" else LocalDate.parse(f.renewalDate).format(DateTimeFormatter.ofPattern("d MMM", UK)),
                        f.renewalName.ifEmpty { "add contract end dates" }, tc, Modifier.weight(1f))
                }
                T(if (f.bills == 0) "No bills logged for $month yet. Add them in Flat Expenses." else "${f.bills} bill${if (f.bills == 1) "" else "s"} logged for $month. Lodger share of bills budget ${gbp(f.lodgerBudget)}.",
                    12.sp, th.muted)
            }
        }
    }


    // ---------- planning (adapted from the creator dashboards) ----------

    /** Today's one thing: the morning task's pick (feed.one_thing), else the top Do now task. */
    @Composable
    private fun OneThingCard(s: Snapshot) {
        val th = LocalTh.current
        val today = LocalDate.now(Cfg.zone).toString()
        val o = s.feed?.optJSONObject("one_thing")?.takeIf { it.optString("date", today) == today && it.optString("text").isNotBlank() }
        val top = s.tasks?.firstOrNull { it.lane == "Do now" } ?: s.tasks?.firstOrNull()
        val text = o?.optString("text") ?: top?.title ?: return
        val why = o?.optString("why")?.takeIf { it.isNotBlank() } ?: if (o == null) "Everything else can wait until this is done." else null
        val url = o?.optString("url")?.takeIf { it.startsWith("http") } ?: if (o == null) top?.url else null
        val tc = th.tab[0]
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(if (th.glass) Color(0x26FFFFFF) else tc)
                .then(if (url != null) Modifier.tickable(onClickLabel = "Open") { open(url) } else Modifier).padding(20.dp)
                .semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val on = if (th.glass) th.fg else th.onTab
            T("Today's one thing", 13.sp, on.copy(alpha = 0.8f), weight = FontWeight.SemiBold)
            T(text, 22.sp, on, weight = FontWeight.Bold, tracking = (-0.3).sp, maxLines = 3)
            if (why != null) T(why, 14.sp, on.copy(alpha = 0.85f), maxLines = 3)
        }
    }

    /** This week: a priorities column and one card per day (theme, workout, dinner, events, tasks due). */
    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun WeekCard(s: Snapshot) {
        val th = LocalTh.current
        val today = LocalDate.now(Cfg.zone)
        // Swipe the card (or use the arrows) for other weeks, as on Woozy Fit's calendar.
        var wk by rememberSaveable { mutableIntStateOf(0) }
        val monday = today.with(java.time.DayOfWeek.MONDAY).plusWeeks(wk.toLong())
        val fit = s.plan?.optJSONObject("fit")
        val work = fit?.optJSONObject("workouts")
        val dinners = fit?.optJSONObject("dinners")
        val routine = setOf("morning routine", "breakfast", "lunch", "gym", "dinner", "social time", "next day preparation", "unwind time", "bed time")
        val tasks = s.tasks.orEmpty()
        val prios = tasks.filter { it.lane == "Do now" && it.due.isEmpty() }.take(4).ifEmpty { tasks.filter { it.lane == "Do now" }.take(4) }
        val dayFmt = java.time.format.DateTimeFormatter.ofPattern("EEEE", UK)
        @Composable fun cell(title: String, sub: String?, highlight: Boolean, mod: Modifier, body: @Composable ColumnScope.() -> Unit) {
            Column(mod.card(18.dp, if (highlight) th.tab[0] else null).padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    T(title, 15.sp, th.fg, Modifier.weight(1f), weight = FontWeight.SemiBold)
                    if (sub != null) T(sub, 12.sp, th.muted)
                }
                body()
            }
        }
        @Composable fun item(text: String, muted: Boolean = false, onClick: (() -> Unit)? = null) {
            T(text, 13.sp, if (muted) th.muted else th.fg, Modifier.fillMaxWidth().then(if (onClick != null) Modifier.tickable(onClick = onClick) else Modifier).padding(vertical = 2.dp), maxLines = 2)
        }
        @Composable fun day(d: LocalDate, mod: Modifier) {
            val k = d.toString()
            val theme = PlanCfg.dayTheme(cfg, d)
            val wos = work?.optJSONArray(k)?.let { a -> (0 until a.length()).mapNotNull { a.optJSONArray(it) } }.orEmpty()
            val dinner = dinners?.optJSONObject(k)?.optString("n")
            val evs = s.events.orEmpty().filter { e -> java.time.Instant.ofEpochMilli(e.start).atZone(Cfg.zone).toLocalDate() == d && e.title.trim().lowercase() !in routine }
            val due = tasks.filter { it.due.take(10) == k }
            cell(d.format(dayFmt), Fmt.dayMonth(d), d == today, mod) {
                if (theme.isNotBlank()) T(theme, 12.sp, th.muted, weight = FontWeight.SemiBold, caps = true)
                wos.forEach { w -> item((if (w.optString(1) == "done") "✓ " else "") + w.optString(0), w.optString(1) == "done") { openFit() } }
                evs.take(3).forEach { e -> item((if (e.allDay) "" else Fmt.time(java.time.Instant.ofEpochMilli(e.start).atZone(Cfg.zone)) + " ") + e.title) }
                due.take(4).forEach { t -> item(t.title) { open(t.url) } }
                if (theme.isBlank() && wos.isEmpty() && evs.isEmpty() && due.isEmpty()) T("Free", 13.sp, th.muted)
            }
        }
        val weekTitle = when (wk) { 0 -> "This week"; 1 -> "Next week"; -1 -> "Last week"; else -> Fmt.dayMonth(monday) + " - " + Fmt.dayMonth(monday.plusDays(6)) }
        Section(weekTitle, null, { open(Links.TASKS) }) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                T(Fmt.dayMonth(monday) + " - " + Fmt.dayMonth(monday.plusDays(6)), 13.sp, th.muted, Modifier.weight(1f), weight = FontWeight.Medium)
                if (wk != 0) T("Today", 13.sp, th.tab[0], Modifier.clip(RoundedCornerShape(50)).tickable { wk = 0 }.padding(horizontal = 12.dp, vertical = 8.dp), weight = FontWeight.SemiBold)
                listOf(-1 to "Previous week", 1 to "Next week").forEach { (d, label) ->
                    Box(Modifier.size(40.dp).clip(CircleShape).tickable(onClickLabel = label) { wk += d }, contentAlignment = Alignment.Center) {
                        T(if (d < 0) "\u2039" else "\u203A", 22.sp, th.fg, weight = FontWeight.SemiBold)
                    }
                }
            }
            val swipe = Modifier.pointerInput(Unit) {
                var total = 0f
                detectHorizontalDragGestures(onDragStart = { total = 0f }, onDragEnd = { if (total < -120f) wk += 1 else if (total > 120f) wk -= 1 }) { _, dx -> total += dx }
            }
            Column(swipe, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (wide()) {
                val cols = 4
                // Cell -1 is Priorities, 0 to 6 are Monday to Sunday.
                (-1..6).toList().chunked(cols).forEach { row ->
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { i ->
                            val m = Modifier.weight(1f).fillMaxHeight()
                            if (i < 0) cell("Priorities", "this week", false, m) {
                                if (prios.isEmpty()) T("Nothing in Do now", 13.sp, th.muted)
                                prios.forEach { t -> item(t.title) { open(t.url) } }
                            } else day(monday.plusDays(i.toLong()), m)
                        }
                        repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            } else {
                if (prios.isNotEmpty()) cell("Priorities", "this week", false, Modifier.fillMaxWidth()) { prios.forEach { t -> item(t.title) { open(t.url) } } }
                // Phone: today and the days left this week (other weeks: all seven days).
                (0L..6L).map { monday.plusDays(it) }.filter { wk != 0 || !it.isBefore(today) }.forEach { d -> day(d, Modifier.fillMaxWidth()) }
            }
            }
        }
    }

    /** Improving or slipping: the last 3 whole months against the 3 before. */
    @Composable
    private fun SlippingCard(s: Snapshot) {
        val th = LocalTh.current
        val rows = Trends.of(s.plan, s.feed)
        Section("Trends") {
            Panel {
                if (rows.isEmpty()) Muted("Needs about four months of history in Woozy Fit and Health Connect. It fills in by itself.")
                rows.forEachIndexed { i, t ->
                    val col = when (t.verdict) { "improving" -> th.ok; "slipping" -> th.warn; else -> th.muted }
                    val v = when (t.unit) {
                        "min" -> Fmt.duration(t.last3.roundToLong())
                        "kg" -> Fmt.weight(t.last3)
                        "g" -> "${t.last3.roundToLong()} g"
                        else -> if (t.name.startsWith("Workouts")) String.format(UK, "%.1f", t.last3) else nf.format(t.last3.roundToLong())
                    }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
                        .semantics(mergeDescendants = true) { contentDescription = "${t.name}: $v, ${t.verdict}, ${String.format(UK, "%+.0f", t.change)} percent" },
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            T(t.name, 15.sp, th.fg, weight = FontWeight.Medium)
                            T("$v on average", 12.sp, th.muted)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            T(t.verdict.replaceFirstChar { it.uppercase() }, 13.sp, col, weight = FontWeight.SemiBold)
                            T(String.format(UK, "%+.1f%%", t.change), 12.sp, th.muted)
                        }
                    }
                }
                if (rows.isNotEmpty()) T("Last 3 months against the 3 before. Within 2% counts as steady.", 12.sp, th.muted, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            }
        }
    }

    /** The monthly money-day list: ticks reset each month and sync to the tablet and desktop. */
    @Composable
    private fun ChecklistCard() {
        val th = LocalTh.current
        val (items, done) = PlanCfg.checklist(cfg)
        if (items.isEmpty()) return
        val dayN = PlanCfg.of(cfg).optJSONObject("checklist")?.optInt("day", 1) ?: 1
        val today = LocalDate.now(Cfg.zone)
        val n = items.count { it in done }
        Section("Checklist", null, { openSettings("planning") }) {
            Column(Modifier.fillMaxWidth().card(22.dp).padding(vertical = 12.dp)) {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    T("Money day: " + Fmt.dayMonth(today.withDayOfMonth(dayN.coerceIn(1, today.lengthOfMonth()))), 13.sp, th.muted)
                    Segments(if (items.isEmpty()) 0f else n.toFloat() / items.size, th.tab[1], 8.dp)
                    T("$n of ${items.size} done this month", 12.sp, th.muted)
                }
                items.forEach { it ->
                    val on = it in done
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).tickable(role = Role.Checkbox, onClickLabel = if (on) "Untick" else "Tick") { update(PlanCfg.toggle(cfg, it)) }
                        .semantics { selected = on }.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Checkbox(checked = on, onCheckedChange = null)
                        T(it, 15.sp, if (on) th.muted else th.fg, Modifier.weight(1f).padding(start = 4.dp))
                    }
                }
            }
        }
    }

    /** Year plan: a theme for the year and goals with progress. Weight, followers and subscribers fill in by themselves. */
    @Composable
    private fun YearCard(s: Snapshot) {
        val th = LocalTh.current
        val y = PlanCfg.of(cfg).optJSONObject("year") ?: JSONObject()
        val theme = y.optString("theme")
        val goals = y.optJSONArray("goals").objs()
        Section("Year " + LocalDate.now(Cfg.zone).year, null, { openSettings("planning") }) {
            Column(Modifier.fillMaxWidth().card(22.dp).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (theme.isNotBlank()) T(theme, 20.sp, th.fg, weight = FontWeight.SemiBold, tracking = (-0.2).sp)
                if (goals.isEmpty()) T("Add a theme and goals in Settings > Plans.", 14.sp, th.muted)
                goals.forEach { g ->
                    val auto = when (g.optString("auto")) {
                        "weight" -> s.fit?.weightKg ?: s.health?.weightKg
                        "instagram" -> s.feed?.optJSONObject("instagram")?.optDouble("followers")?.takeIf { !it.isNaN() }
                        "youtube" -> s.feed?.optJSONObject("youtube")?.optDouble("subs")?.takeIf { !it.isNaN() }
                        else -> null
                    }
                    val start = g.optDouble("start", 0.0); val target = g.optDouble("target", 0.0)
                    val cur = auto ?: g.optDouble("current", start)
                    val frac = if (target == start) 0f else ((cur - start) / (target - start)).toFloat().coerceIn(0f, 1f)
                    val unit = g.optString("unit")
                    fun num(v: Double) = if (v % 1.0 == 0.0) nf.format(v.toLong()) else String.format(UK, "%.1f", v)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                            T(g.optString("name"), 15.sp, th.fg, Modifier.weight(1f), weight = FontWeight.Medium)
                            T(num(cur) + (if (unit.isNotBlank()) " $unit" else ""), 18.sp, th.fg, weight = FontWeight.Bold)
                        }
                        Segments(frac, th.tab[3], 8.dp)
                        T("${(frac * 100).roundToInt()}% of the way to ${num(target)}${if (unit.isNotBlank()) " $unit" else ""}", 12.sp, th.muted)
                    }
                }
            }
        }
    }

    /** How posts did against your typical post, plus best day, posting consistency and one fix (Metricool task). */
    @Composable
    private fun PerformanceCard(s: Snapshot, tc: Color) {
        val th = LocalTh.current
        val c = s.feed?.optJSONObject("content_stats") ?: return
        val posts = c.optJSONArray("posts").objs()
        val cons = c.optJSONObject("consistency")
        val best = c.optJSONObject("best_day")
        val fix = c.optJSONObject("top_fix")
        if (posts.isEmpty() && cons == null && best == null && fix == null) return
        Section("Performance") {
            if (fix != null && fix.optString("text").isNotBlank()) Column(Modifier.fillMaxWidth().card(22.dp, tc).padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                T("Top fix" + (if (fix.optBoolean("backed")) ", backed by your data" else ", worth testing"), 13.sp, th.muted, weight = FontWeight.SemiBold)
                T(fix.optString("text"), 16.sp, th.fg, weight = FontWeight.Medium)
                fix.optString("detail").takeIf { it.isNotBlank() }?.let { T(it, 13.sp, th.muted) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (cons != null) {
                    val p = cons.optInt("posted"); val pl = cons.optInt("planned")
                    Tile("Posting consistency", if (pl > 0) "${(p * 100 / pl)}%" else "$p", "$p of $pl posts, ${cons.optInt("weeks", 4)} weeks", tc, Modifier.weight(1f))
                }
                if (best != null && c.optJSONObject("by_weekday") == null) {
                    val l = listOf("instagram" to "Instagram", "youtube" to "YouTube").mapNotNull { (k, n) -> best.optString(k).takeIf { it.isNotBlank() }?.let { "$n $it" } }
                    Tile("Best day to post", l.firstOrNull()?.substringAfter(' ') ?: "-", l.joinToString(", "), tc, Modifier.weight(1f))
                }
            }
            if (posts.isNotEmpty()) Panel {
                posts.take(6).forEach { o ->
                    val v = o.optDouble("views", 0.0); val ty = o.optDouble("typical", 0.0)
                    val pct = if (ty > 0) ((v - ty) / ty * 100).roundToInt() else null
                    Column(Modifier.fillMaxWidth().then(o.optString("url").takeIf { it.startsWith("http") }?.let { u -> Modifier.pressable { open(u) } } ?: Modifier).padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            T(o.optString("title"), 15.sp, th.fg, Modifier.weight(1f), weight = FontWeight.Medium, maxLines = 2)
                            if (pct != null) T((if (pct >= 0) "+" else "") + pct + "% vs typical", 12.sp, if (pct >= 0) th.ok else th.warn, weight = FontWeight.SemiBold)
                        }
                        // A full bar is twice your typical post; the halfway point is typical.
                        Segments(if (ty > 0) (v / (2 * ty)).toFloat().coerceIn(0f, 1f) else 0f, tc, 6.dp)
                        T(listOfNotNull(mapOf("youtube" to "YouTube", "instagram" to "Instagram", "tiktok" to "TikTok")[o.optString("network").lowercase()] ?: o.optString("network"), fd(o.optString("date")).takeIf { o.optString("date").isNotBlank() }, nf.format(v.toLong()) + " views").joinToString(" · "), 12.sp, th.muted)
                    }
                }
                T("Typical is your median post on that platform over the last 90 days.", 12.sp, th.muted, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            }
        }
    }

    /** Which window the hashtag figures show on the Trending card (7, 30 or 90 days). */
    private var trendWin by mutableStateOf("w30")

    /** What's taking off in your niche (morning task, vidIQ), and the hashtags you track. Save as idea goes to Notion Ideas. */
    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun TrendingCard(s: Snapshot, tc: Color) {
        val th = LocalTh.current
        val tr = s.feed?.optJSONObject("trending")
        val topics = tr?.optJSONArray("topics").objs()
        val tags = PlanCfg.of(cfg).optJSONArray("hashtags").strs()
        val saved = PlanCfg.of(cfg).optJSONArray("ideas").objs().map { it.optString("t") }.toSet()
        Section("Trending", null, { openSettings("planning") }) {
            Panel {
                if (topics.isEmpty()) Muted(if (tr == null) "Arrives with the morning refresh." else "Nothing new taking off today.")
                topics.take(6).forEach { o ->
                    val t = o.optString("topic")
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            T(t, 15.sp, th.fg, Modifier.weight(1f), weight = FontWeight.Medium, maxLines = 2)
                            if (t in saved) T("Saved", 12.sp, th.ok, weight = FontWeight.SemiBold)
                            else Pill("Save as idea") { update(PlanCfg.edit(cfg) { p ->
                                val a = p.optJSONArray("ideas") ?: org.json.JSONArray().also { p.put("ideas", it) }
                                a.put(JSONObject().put("t", t).put("note", o.optString("angle")).put("at", System.currentTimeMillis()))
                            }) }
                        }
                        o.optString("why").takeIf { it.isNotBlank() }?.let { T("Why it fits: $it", 13.sp, th.muted) }
                        o.optString("angle").takeIf { it.isNotBlank() }?.let { T("Angle: $it", 13.sp, th.fg) }
                        listOfNotNull(o.optString("growth").takeIf { it.isNotBlank() }, o.optString("platform").takeIf { it.isNotBlank() }).joinToString(" · ").takeIf { it.isNotBlank() }?.let { T(it, 12.sp, th.muted) }
                    }
                }
            }
            val tagStats = tr?.optJSONArray("hashtags").objs().associateBy { it.optString("tag").removePrefix("#").lowercase() }
            val paused = PlanCfg.of(cfg).optJSONArray("paused").strs().map { it.lowercase() }
            val hasW = tagStats.values.any { o -> listOf("w7", "w30", "w90").any { o.optString(it).isNotBlank() && o.optString(it) != "null" } }
            if (tags.isNotEmpty() && hasW) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("w7" to "7 days", "w30" to "30 days", "w90" to "90 days").forEach { (k, n) -> HqChip(n, trendWin == k, tc) { trendWin = k } }
            }
            // Tap a hashtag to pause or resume tracking it (Settings > Plans has the same switch).
            if (tags.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                tags.forEach { tag ->
                    val tg = tag.removePrefix("#"); val st = tagStats[tg.lowercase()]; val off = tg.lowercase() in paused
                    val v = (if (hasW) st?.optString(trendWin)?.takeIf { it.isNotBlank() && it != "null" } else null) ?: st?.optString("views")?.takeIf { it.isNotBlank() && it != "null" }
                    Box(Modifier.clip(RoundedCornerShape(50)).background(lerp(th.panel, tc, 0.14f)).alpha(if (off) 0.55f else 1f)
                        .tickable(onClickLabel = if (off) "Track #$tg again" else "Pause #$tg") { update(PlanCfg.edit(cfg) { p -> togglePaused(p, tg) }) }.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        T("#$tg" + (if (off) "  Paused" else v?.let { "  $it" } ?: ""), 13.sp, th.fg, weight = FontWeight.Medium)
                    }
                }
            }
            val creators = tr?.optJSONArray("creators").objs()
            if (creators.isNotEmpty()) {
                T("Creators to watch", 13.sp, th.muted, weight = FontWeight.SemiBold)
                Panel {
                    creators.take(5).forEach { o ->
                        val u = o.optString("url").takeIf { it.startsWith("http") }
                        Column(Modifier.fillMaxWidth().then(if (u != null) Modifier.tickable(onClickLabel = "Open ${o.optString("name")}") { open(u) } else Modifier).padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            T(o.optString("name") + (o.optString("handle").takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""), 15.sp, th.fg, weight = FontWeight.Medium, maxLines = 1)
                            T(listOfNotNull(o.optString("platform").takeIf { it.isNotBlank() }, o.optString("followers").takeIf { it.isNotBlank() && it != "null" }?.let { "$it followers" }, o.optString("why").takeIf { it.isNotBlank() }).joinToString(" · "), 13.sp, th.muted, maxLines = 2)
                        }
                    }
                }
            }
        }
    }

    // ---------- building blocks ----------




    @Composable
    private fun Flag(text: String) {
        val th = LocalTh.current
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(if (th.glass) Color(0x14FFFFFF) else lerp(th.panel, th.amber, 0.14f)).padding(horizontal = 14.dp, vertical = 10.dp)) {
            T(text, 14.sp, th.fg)
        }
    }

    @Composable
    private fun Tile(label: String, value: String, sub: String?, tc: Color, modifier: Modifier, onClick: (() -> Unit)? = null) {
        val th = LocalTh.current
        Column(
            modifier.heightIn(min = 92.dp).card(16.dp, tc).then(if (onClick != null) Modifier.pressable(onClick = onClick) else Modifier).padding(if (th.flat) 16.dp else 12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            if (th.flat) T(label, 13.sp, th.muted, maxLines = 2)
            else T(label, 12.sp, if (th.glass) th.muted else lerp(th.fg, tc, 0.75f), weight = FontWeight.SemiBold, maxLines = 2, caps = true)
            Column {
                T(value, if (th.flat) 24.sp else 26.sp, th.fg, weight = FontWeight.Bold, maxLines = 1, tracking = if (th.flat) (-0.4).sp else TextUnit.Unspecified)
                if (sub != null) T(sub, if (th.flat) 13.sp else 12.sp, th.muted, maxLines = 1, caps = true)
            }
        }
    }


    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun NotionLinks(title: String, pages: List<Pair<String, String>>, tc: Color) {
        val th = LocalTh.current
        Section(title) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                pages.forEach { (n, u) ->
                    Box(Modifier.clip(RoundedCornerShape(WoozyTokens.Radius.tile)).background(if (th.glass) Color(0x1FFFFFFF) else if (th.flat) th.panel else lerp(th.panel, tc, 0.12f))
                        .tickable { open(u) }.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        T(n, 15.sp, if (th.glass || th.flat) th.fg else lerp(th.fg, tc, 0.75f), weight = FontWeight.SemiBold, caps = true)
                    }
                }
            }
        }
    }

    @Composable
    private fun TasksPanel(s: Snapshot, list: List<Task>?, empty: String = "Nothing to do. Nice.", groupBy: String? = null) {
        val th = LocalTh.current
        @Composable fun item(t: Task, index: Int) {
            // Woozy rows: 1px hairline between rows (inset to the text), 15sp title, 13sp muted meta.
            val divide = th.flat && index > 0
            Column(
                Modifier.fillMaxWidth().pressable { open(t.url) }
                    .then(if (divide) Modifier.drawBehind { drawLine(th.fg.copy(alpha = if (th.dark) 0.12f else 0.08f), Offset(16.dp.toPx(), 0f), Offset(size.width - 16.dp.toPx(), 0f), 1f) } else Modifier)
                    .padding(horizontal = 16.dp, vertical = if (th.flat) 12.dp else 10.dp),
            ) {
                T(t.title, 15.sp, th.fg, weight = FontWeight.Medium, maxLines = 2)
                val meta = listOf(if (groupBy == "area") null else t.area, if (groupBy == "lane") null else t.lane, t.due.take(10).takeIf { it.isNotEmpty() }?.let { "due " + fmtDate(it) })
                    .filter { !it.isNullOrBlank() }.joinToString(" · ")
                if (meta.isNotEmpty()) T(meta, if (th.flat) 13.sp else 12.sp, th.muted, caps = true)
            }
        }
        Panel {
            when {
                list == null -> {
                    val st = diag["Notion tasks"]
                    (when {
                        Store.token(this@MainActivity).isEmpty() -> "Add your Notion token in Settings > Data and connections"
                        st != null && !st.ok -> st.lastError
                        else -> null
                    }?.let { Muted(it) } ?: SkeletonBlock(th.fg.copy(alpha = 0.10f), lines = 3))
                }
                list.isEmpty() -> Muted(empty)
                groupBy != null -> {
                    val groups = list.groupBy { (if (groupBy == "area") it.area else it.lane).ifBlank { "Other" } }
                    groups.entries.forEach { (g, items) ->
                        Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp)) { T(g, 12.sp, th.muted, weight = FontWeight.Bold, caps = true) }
                        items.take(6).forEachIndexed { i, t -> item(t, i) }
                    }
                }
                else -> list.take(8).forEachIndexed { i, t -> item(t, i) }
            }
        }
    }

    @Composable
    private fun EventRow(e: Event, withDate: Boolean = false) {
        val th = LocalTh.current
        val z = Cfg.zone
        val start = Instant.ofEpochMilli(e.start).atZone(z)
        val today = LocalDate.now(z)
        val day = when (start.toLocalDate()) {
            today -> ""
            today.plusDays(1) -> "Tmrw "
            else -> start.format(DateTimeFormatter.ofPattern("EEE ", UK))
        }
        val time = if (withDate) Fmt.dayMonth(start.toLocalDate()) + " · " + start.format(DateTimeFormatter.ofPattern("EEE", UK))
            else if (e.allDay) day.ifEmpty { "Today " } + "all day" else day + Fmt.time(start)
        Row(Modifier.fillMaxWidth().pressable { openEvent(e.id) }.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            T(time.trim(), 12.sp, th.muted, modifier = Modifier.width(if (withDate) 110.dp else 96.dp), maxLines = 1, weight = FontWeight.Medium, caps = true)
            T(e.title, 15.sp, th.fg, modifier = Modifier.weight(1f), maxLines = 1, weight = FontWeight.Medium)
        }
    }

    private fun fmtDate(iso: String): String = try { Fmt.dayMonth(LocalDate.parse(iso)) } catch (_: Exception) { iso }


    @Composable
    private fun LifeBars(tc: Color) {
        val th = LocalTh.current
        val now = LocalDateTime.now(Cfg.zone)
        val d = now.toLocalDate()
        fun frac(a: LocalDateTime, b: LocalDateTime) =
            (ChronoUnit.SECONDS.between(a, now).toFloat() / ChronoUnit.SECONDS.between(a, b)).coerceIn(0f, 1f)
        val y0 = d.withDayOfYear(1).atStartOfDay()
        val q0 = d.withMonth(((d.monthValue - 1) / 3) * 3 + 1).withDayOfMonth(1).atStartOfDay()
        val m0 = d.withDayOfMonth(1).atStartOfDay()
        val first = if (cfg.weekStart == "SUN") DayOfWeek.SUNDAY else DayOfWeek.MONDAY
        val w0 = d.with(TemporalAdjusters.previousOrSame(first)).atStartOfDay()
        val rows = mutableListOf<Pair<String, Float>>()
        Store.dob(this).takeIf { it.length == 10 }?.let {
            try {
                val dob = LocalDate.parse(it).atStartOfDay()
                rows += "Life" to frac(dob, dob.plusYears(80))
            } catch (_: Exception) { }
        }
        rows += "Year" to frac(y0, y0.plusYears(1))
        rows += "Quarter" to frac(q0, q0.plusMonths(3))
        rows += "Month" to frac(m0, m0.plusMonths(1))
        rows += "Week" to frac(w0, w0.plusWeeks(1))
        rows += "Day" to frac(d.atStartOfDay(), d.plusDays(1).atStartOfDay())
        rows.forEach { (name, p) ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                T(name, 12.sp, th.muted, modifier = Modifier.width(64.dp), weight = FontWeight.Medium, caps = true)
                Box(Modifier.weight(1f)) { Segments(p, tc, 11.dp) }
                T("${(p * 100).toInt()}%", 12.sp, th.muted, modifier = Modifier.width(44.dp), center = true, weight = FontWeight.Medium)
            }
        }
    }
}
