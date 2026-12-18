package com.adab.arabic

import android.Manifest
import android.app.SearchManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.lifecycleScope
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.adab.arabic.audio.AdabMediaLibraryService
import com.adab.arabic.data.CatalogRepository
import com.adab.arabic.data.IndexedCatalog
import com.adab.arabic.ui.*
import com.adab.arabic.update.AppUpdater
import com.adab.arabic.update.UpdateState
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private var controller: MediaController? = null
    /** طلب تشغيل صوتي من المساعد («شغّل … على أدب»). */
    private val voiceQuery = mutableStateOf<String?>(null)

    private fun readVoiceQuery(intent: Intent?) {
        if (intent?.action == android.provider.MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH) {
            voiceQuery.value = intent.getStringExtra(SearchManager.QUERY).orEmpty()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readVoiceQuery(intent)
    }

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            if (!granted) notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        val token = SessionToken(this, ComponentName(this, AdabMediaLibraryService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        val controllerState = mutableStateOf<MediaController?>(null)
        future.addListener({
            runCatching { future.get() }.onSuccess {
                controller = it
                controllerState.value = it
            }
        }, MoreExecutors.directExecutor())

        val initialMode = AdabThemes.loadMode(this)
        readVoiceQuery(intent)
        lifecycleScope.launch(Dispatchers.IO) {
            delay(3_000)
            AppUpdater.check(applicationContext)
        }

        setContent {
            var mode by remember { mutableStateOf(initialMode) }
            val ms = AdabThemes.resolve(mode, isSystemInDarkTheme())

            DisposableEffect(ms.dark) {
                val style = if (ms.dark) SystemBarStyle.dark(AColor.TRANSPARENT)
                else SystemBarStyle.light(AColor.TRANSPARENT, AColor.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }

            val colorScheme = if (ms.dark) {
                darkColorScheme(
                    primary = ms.rubric, onPrimary = ms.onSolid,
                    background = ms.paper, onBackground = ms.ink,
                    surface = ms.paper, onSurface = ms.ink, onSurfaceVariant = ms.muted,
                    surfaceContainer = ms.paperDeep, surfaceContainerHigh = ms.paperDeep,
                    outline = ms.rule
                )
            } else {
                lightColorScheme(
                    primary = ms.rubric, onPrimary = ms.onSolid,
                    background = ms.paper, onBackground = ms.ink,
                    surface = ms.paper, onSurface = ms.ink, onSurfaceVariant = ms.muted,
                    surfaceContainer = ms.paper, surfaceContainerHigh = ms.paper,
                    outline = ms.rule
                )
            }
            val typography = remember { naskhTypography() }

            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalMs provides ms,
                LocalAdabTheme provides ms.toSpec()
            ) {
                MaterialTheme(colorScheme = colorScheme, typography = typography) {
                    AdabRootContainer(
                        mediaController = controllerState.value,
                        voiceQuery = voiceQuery.value,
                        onVoiceQueryHandled = { voiceQuery.value = null },
                        mode = mode,
                        onMode = { m ->
                            mode = m
                            AdabThemes.saveMode(this@MainActivity, m)
                        }
                    )
                    val update by AppUpdater.state.collectAsState()
                    UpdateDialog(
                        state = update,
                        onUpdate = {
                            val info = when (val u = update) {
                                is UpdateState.Available -> u.info
                                is UpdateState.Failed -> u.info
                                else -> null
                            }
                            if (info != null && !AppUpdater.needsInstallPermission(this@MainActivity)) {
                                lifecycleScope.launch(Dispatchers.IO) { AppUpdater.downloadAndInstall(applicationContext, info) }
                            }
                        },
                        onLater = { AppUpdater.later(applicationContext) }
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        controller?.release()
        super.onDestroy()
    }
}

@Composable
private fun AdabRootContainer(
    mediaController: MediaController?,
    voiceQuery: String?,
    onVoiceQueryHandled: () -> Unit,
    mode: String,
    onMode: (String) -> Unit
) {
    val context = LocalContext.current
    val ms = LocalMs.current
    var catalog by remember { mutableStateOf<IndexedCatalog?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        runCatching {
            withContext(Dispatchers.IO) { CatalogRepository.migrateLegacyDownloads(context) }
            CatalogRepository.loadIndexedCatalog(context)
        }
            .onSuccess { catalog = it }
            .onFailure { loadError = it.localizedMessage ?: "تعذّر تحميل المكتبة" }
    }

    val c = catalog
    if (c != null) {
        AdabApp(c, mediaController, voiceQuery, onVoiceQueryHandled, mode, onMode)
        return
    }
    Box(
        modifier = Modifier.fillMaxSize().background(ms.paper).padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("أدب", fontFamily = MsFonts.ruqaa, fontWeight = FontWeight.Bold, fontSize = 56.sp, lineHeight = 76.sp, color = ms.ink)
            Ornament()
            Spacer(Modifier.height(16.dp))
            if (loadError != null) {
                Text(loadError!!, color = ms.rubric, fontSize = 15.sp, textAlign = TextAlign.Center)
            } else {
                CircularProgressIndicator(color = ms.rubric, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
            }
        }
    }
}

@Composable
private fun AdabApp(
    catalog: IndexedCatalog,
    mediaController: MediaController?,
    voiceQuery: String?,
    onVoiceQueryHandled: () -> Unit,
    mode: String,
    onMode: (String) -> Unit
) {
    val context = LocalContext.current
    val ms = LocalMs.current
    val scope = rememberCoroutineScope()
    val model = remember(catalog) { AppModel(context, catalog, scope) }

    // ربط المشغّل
    DisposableEffect(mediaController) {
        model.controller = mediaController
        if (mediaController == null) {
            onDispose { }
        } else {
            model.syncFromPlayer()
            mediaController.addListener(model.playerListener)
            onDispose { mediaController.removeListener(model.playerListener) }
        }
    }

    // تقدّم الحلقة أثناء التشغيل
    LaunchedEffect(mediaController, model.isPlaying) {
        while (mediaController != null && model.isPlaying) {
            model.positionMs = mediaController.currentPosition.coerceAtLeast(0L)
            model.durationMs = mediaController.duration.coerceAtLeast(0L)
            delay(500L)
        }
    }

    // تحديث المحفوظات عند العودة إلى التطبيق (كتاب حُفظ أو حُذف من القارئ مثلًا)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                model.refreshOffline()
                model.syncFromPlayer()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // «شغّل … على أدب» من المساعد الصوتي
    LaunchedEffect(voiceQuery, mediaController) {
        val q = voiceQuery ?: return@LaunchedEffect
        mediaController ?: return@LaunchedEffect
        val words = CatalogRepository.normalizeArabic(q.trim()).split(' ').filter { it.isNotBlank() }
        val hit = withContext(Dispatchers.Default) {
            if (words.isEmpty()) model.lastAudio ?: catalog.adabAudios.firstOrNull()
            else catalog.raw.audios.firstOrNull { a -> words.all { catalog.audioSearchKey[a.id].orEmpty().contains(it) } }
        }
        if (hit != null) {
            if (mediaController.currentMediaItem?.mediaId != hit.id) model.play(hit) else mediaController.play()
        }
        onVoiceQueryHandled()
    }

    BackHandler(enabled = model.playerOpen || model.stack.size > 1) { model.back() }

    val holder = rememberSaveableStateHolder()
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(ms.paper, ms.paperDeep)))
    ) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Box(Modifier.weight(1f)) {
                Crossfade(targetState = model.stack.last(), animationSpec = tween(180), label = "route") { route ->
                    holder.SaveableStateProvider(route.key) {
                        when (route) {
                            Route.Home -> HomeScreen(model, mode, onMode)
                            is Route.Section -> SectionScreen(model, route.kind)
                            is Route.Series -> SeriesScreen(model, route.seriesId)
                            Route.Library -> LibraryScreen(model)
                            is Route.Shelf -> ShelfScreen(model, route.seriesId)
                            Route.Search -> SearchScreen(model)
                            Route.Saved -> SavedScreen(model)
                        }
                    }
                }
            }
            Box(Modifier.navigationBarsPadding()) { MiniPlayer(model) }
        }

        SnackbarHost(
            hostState = model.snackbar,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 84.dp)
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = ms.solid,
                contentColor = ms.onSolid,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
            )
        }

        AnimatedVisibility(
            visible = model.playerOpen && model.activeAudio != null,
            enter = slideInVertically(tween(260)) { it },
            exit = slideOutVertically(tween(220)) { it }
        ) {
            PlayerScreen(model)
        }
    }
}
