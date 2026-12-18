package com.adab.arabic

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.lifecycleScope
import androidx.compose.ui.platform.LocalLifecycleOwner
import android.app.SearchManager
import com.adab.arabic.ui.UpdateDialog
import com.adab.arabic.update.AppUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.adab.arabic.audio.AdabMediaLibraryService
import com.adab.arabic.data.*
import com.adab.arabic.reader.PdfReaderActivity
import com.adab.arabic.ui.AdabThemeSpec
import com.adab.arabic.ui.AdabThemes
import com.adab.arabic.ui.LocalAdabTheme
import com.adab.arabic.ui.SeriesArtwork
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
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

        val initialThemeId = AdabThemes.loadSavedThemeId(this)
        readVoiceQuery(intent)
        lifecycleScope.launch(Dispatchers.IO) {
            delay(3_000)
            AppUpdater.check(applicationContext)
        }

        setContent {
            var activeThemeId by remember { mutableStateOf(initialThemeId) }
            val theme = remember(activeThemeId) { AdabThemes.byId(activeThemeId) }

            DisposableEffect(theme) {
                if (theme.isLight) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(theme.statusBarArgb, theme.statusBarArgb),
                        navigationBarStyle = SystemBarStyle.light(theme.navBarArgb, theme.navBarArgb)
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(theme.statusBarArgb),
                        navigationBarStyle = SystemBarStyle.dark(theme.navBarArgb)
                    )
                }
                onDispose { }
            }

            val colorScheme = if (theme.isLight) {
                lightColorScheme(
                    primary = theme.primary,
                    secondary = theme.playerSurface,
                    background = theme.background,
                    surface = theme.cardSurface,
                    surfaceVariant = theme.activeCardSurface,
                    onPrimary = theme.onPrimary,
                    onBackground = theme.textPrimary,
                    onSurface = theme.textPrimary,
                    onSurfaceVariant = theme.textMuted
                )
            } else {
                darkColorScheme(
                    primary = theme.primary,
                    secondary = theme.playerSurface,
                    background = theme.background,
                    surface = theme.cardSurface,
                    surfaceVariant = theme.activeCardSurface,
                    onPrimary = theme.onPrimary,
                    onBackground = theme.textPrimary,
                    onSurface = theme.textPrimary,
                    onSurfaceVariant = theme.textMuted
                )
            }

            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalAdabTheme provides theme
            ) {
                MaterialTheme(colorScheme = colorScheme) {
                    AdabRootContainer(
                        mediaController = controllerState.value,
                        voiceQuery = voiceQuery.value,
                        onVoiceQueryHandled = { voiceQuery.value = null },
                        onSelectTheme = { newId ->
                            activeThemeId = newId
                            AdabThemes.saveThemeId(this@MainActivity, newId)
                        }
                    )
                    val update by AppUpdater.state.collectAsState()
                    UpdateDialog(
                        state = update,
                        onUpdate = {
                            val info = when (val u = update) {
                                is com.adab.arabic.update.UpdateState.Available -> u.info
                                is com.adab.arabic.update.UpdateState.Failed -> u.info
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
    onSelectTheme: (String) -> Unit
) {
    val context = LocalContext.current
    val theme = LocalAdabTheme.current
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

    when {
        loadError != null -> Box(
            modifier = Modifier.fillMaxSize().background(theme.background).padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(loadError!!, color = Color(0xFFFF5252), fontSize = 15.sp, textAlign = TextAlign.Center)
        }
        catalog == null -> Box(
            modifier = Modifier.fillMaxSize().background(theme.background),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(theme.playerSurface)
                        .border(1.5.dp, theme.primary, RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("أ", color = theme.onPlayer, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(18.dp))
                CircularProgressIndicator(color = theme.primary, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
                Spacer(Modifier.height(12.dp))
                Text("جاري تجهيز مكتبة أدب...", color = theme.textMuted, fontSize = 14.sp)
            }
        }
        else -> AdabHomeScreen(
            catalog = catalog!!,
            mediaController = mediaController,
            voiceQuery = voiceQuery,
            onVoiceQueryHandled = onVoiceQueryHandled,
            onSelectTheme = onSelectTheme
        )
    }
}

/** بحث سريع بمفاتيح مطبّعة مسبقًا؛ كل كلمة يجب أن تظهر في العنوان أو السلسلة أو المؤلف. */
private fun filterAudios(catalog: IndexedCatalog, list: List<AudioItem>, query: String): List<AudioItem> {
    val words = CatalogRepository.normalizeArabic(query.trim()).split(' ').filter { it.isNotBlank() }
    if (words.isEmpty()) return list
    return list.filter { a -> val key = catalog.audioSearchKey[a.id].orEmpty(); words.all { key.contains(it) } }
}

private fun filterBooks(catalog: IndexedCatalog, list: List<BookItem>, query: String): List<BookItem> {
    val words = CatalogRepository.normalizeArabic(query.trim()).split(' ').filter { it.isNotBlank() }
    if (words.isEmpty()) return list
    return list.filter { b -> val key = catalog.bookSearchKey[b.id].orEmpty(); words.all { key.contains(it) } }
}

private fun formatMillis(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdabHomeScreen(
    catalog: IndexedCatalog,
    mediaController: MediaController?,
    voiceQuery: String? = null,
    onVoiceQueryHandled: () -> Unit = {},
    onSelectTheme: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val theme = LocalAdabTheme.current

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabQueries = remember { mutableStateMapOf(0 to "", 1 to "", 2 to "") }
    val rawQuery = tabQueries[selectedTab] ?: ""
    var debouncedQuery by remember { mutableStateOf("") }

    LaunchedEffect(rawQuery) {
        if (rawQuery.isBlank()) {
            debouncedQuery = ""
        } else {
            delay(150L)
            debouncedQuery = rawQuery.trim()
        }
    }

    var selectedAudioSeries by remember { mutableStateOf("all") }
    var selectedBookSeries by remember { mutableStateOf("all") }
    var selectedHistorySection by remember { mutableStateOf("audio") }
    var selectedHistorySeries by remember { mutableStateOf("all") }

    val audioListState = rememberLazyListState()
    val bookListState = rememberLazyListState()
    val historyAudioListState = rememberLazyListState()
    val historyBookListState = rememberLazyListState()

    var downloadedIds by remember { mutableStateOf(CatalogRepository.listOfflineAudioIds(context)) }
    var downloadedBookIds by remember { mutableStateOf(CatalogRepository.listOfflineBookIds(context)) }
    val downloadingProgress = remember { mutableStateMapOf<String, Float>() }

    // تحديث حالة المحمّلات عند العودة إلى الشاشة (مثل كتاب حُمّل أو حُذف من القارئ)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                scope.launch {
                    val (audio, books) = withContext(Dispatchers.IO) {
                        CatalogRepository.listOfflineAudioIds(context) to CatalogRepository.listOfflineBookIds(context)
                    }
                    downloadedIds = audio
                    downloadedBookIds = books
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val snackbarHostState = remember { SnackbarHostState() }

    var showThemePicker by remember { mutableStateOf(false) }
    var showFullPlayer by remember { mutableStateOf(false) }

    var activeMediaId by remember { mutableStateOf<String?>(null) }
    var activeTitle by remember { mutableStateOf<String?>(null) }
    var activeSubtitle by remember { mutableStateOf<String?>(null) }
    var activeSeriesId by remember { mutableStateOf("") }
    var isPlaying by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var playbackSpeed by remember { mutableFloatStateOf(1f) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubMs by remember { mutableFloatStateOf(0f) }

    DisposableEffect(mediaController) {
        if (mediaController == null) {
            onDispose { }
        } else {
            fun syncFromPlayer() {
                val item = mediaController.currentMediaItem
                val id = item?.mediaId
                activeMediaId = id
                val audio = id?.let { catalog.audioById[it] }
                activeTitle = item?.mediaMetadata?.title?.toString() ?: audio?.title
                activeSubtitle = item?.mediaMetadata?.albumTitle?.toString() ?: audio?.seriesTitle
                activeSeriesId = audio?.seriesId ?: ""
                isPlaying = mediaController.isPlaying
                if (!isScrubbing) {
                    positionMs = mediaController.currentPosition.coerceAtLeast(0L)
                }
                durationMs = mediaController.duration.coerceAtLeast(0L)
                playbackSpeed = mediaController.playbackParameters.speed
            }
            syncFromPlayer()
            val listener = object : Player.Listener {
                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = syncFromPlayer()
                override fun onIsPlayingChanged(playing: Boolean) = syncFromPlayer()
                override fun onPlaybackStateChanged(playbackState: Int) = syncFromPlayer()
                override fun onPlaybackParametersChanged(playbackParameters: androidx.media3.common.PlaybackParameters) = syncFromPlayer()
            }
            mediaController.addListener(listener)
            onDispose { mediaController.removeListener(listener) }
        }
    }

    LaunchedEffect(mediaController, isPlaying) {
        while (mediaController != null && isPlaying) {
            if (!isScrubbing) {
                positionMs = mediaController.currentPosition.coerceAtLeast(0L)
            }
            durationMs = mediaController.duration.coerceAtLeast(0L)
            delay(500L)
        }
    }

    fun playAudio(item: AudioItem, queue: List<AudioItem>) {
        val mc = mediaController ?: return
        if (activeMediaId == item.id && mc.currentMediaItem?.mediaId == item.id) {
            if (mc.isPlaying) mc.pause() else mc.play()
            return
        }
        activeMediaId = item.id
        activeTitle = item.title
        activeSubtitle = item.seriesTitle
        activeSeriesId = item.seriesId
        val startIdx = queue.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
        val endIdx = minOf(startIdx + 50, queue.size)
        val slice = if (queue.isNotEmpty()) queue.subList(startIdx, endIdx) else listOf(item)
        val mediaItems = slice.map { MediaItem.Builder().setMediaId(it.id).build() }
        val savedPos = CatalogRepository.getPosition(context, "audio_${item.id}")
        val startPos = if (savedPos > 3_000L) savedPos else 0L
        mc.setMediaItems(mediaItems, 0, startPos)
        mc.setPlaybackSpeed(playbackSpeed)
        mc.prepare()
        mc.play()
    }

    LaunchedEffect(voiceQuery, mediaController) {
        val q = voiceQuery ?: return@LaunchedEffect
        val mc = mediaController ?: return@LaunchedEffect
        val norm = CatalogRepository.normalizeArabic(q.trim())
        val words = norm.split(' ').filter { it.isNotBlank() }
        val hit = withContext(Dispatchers.Default) {
            if (words.isEmpty()) catalog.audioById[CatalogRepository.getLastAudioId(context)] ?: catalog.adabAudios.firstOrNull()
            else catalog.raw.audios.firstOrNull { a -> words.all { catalog.audioSearchKey[a.id].orEmpty().contains(it) } }
        }
        if (hit != null) {
            val series = catalog.adabAudioBySeries[hit.seriesId] ?: catalog.historyAudioBySeries[hit.seriesId] ?: listOf(hit)
            if (mc.currentMediaItem?.mediaId != hit.id) playAudio(hit, series) else mc.play()
        }
        onVoiceQueryHandled()
    }

    fun toggleDownload(item: AudioItem) {
        if (downloadingProgress.containsKey(item.id)) return
        if (item.id in downloadedIds) {
            CatalogRepository.deleteOfflineAudio(context, item.id)
            downloadedIds = CatalogRepository.listOfflineAudioIds(context)
            scope.launch { snackbarHostState.showSnackbar("تم حذف التنزيل المحلي: ${item.title}") }
            return
        }
        downloadingProgress[item.id] = 0f
        scope.launch {
            runCatching {
                val target = CatalogRepository.offlineAudioFile(context, item)
                CatalogRepository.downloadFileAtomically(item.url, target, CatalogRepository.DownloadKind.AUDIO) { dl, total ->
                    if (total > 0L) downloadingProgress[item.id] = (dl.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                }
            }.onSuccess {
                downloadedIds = CatalogRepository.listOfflineAudioIds(context)
                snackbarHostState.showSnackbar("تم التحميل — جاهز في Android Auto دون إنترنت")
            }.onFailure { err ->
                snackbarHostState.showSnackbar("تعذّر التحميل: ${err.localizedMessage ?: "خطأ في الشبكة"}")
            }
            downloadingProgress.remove(item.id)
        }
    }

    Scaffold(
        containerColor = theme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(theme.playerSurface)
                                .border(1.dp, theme.primary, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("أ", color = theme.onPlayer, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("أدب", color = theme.primary, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                            Text("موسوعة الأدب والشعر والتاريخ العربي", color = theme.textMuted, fontSize = 11.sp)
                        }
                    }
                },
                actions = {
                    if (downloadedIds.isNotEmpty()) {
                        Surface(
                            color = theme.chipSelectedBg,
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(0.5.dp, theme.primary.copy(alpha = 0.6f)),
                            modifier = Modifier.clickable {
                                selectedTab = 0
                                selectedAudioSeries = "downloaded"
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.DownloadDone, contentDescription = null, tint = theme.chipSelectedText, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("${downloadedIds.size}", color = theme.chipSelectedText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    IconButton(onClick = { showThemePicker = true }) {
                        Icon(Icons.Default.Palette, contentDescription = "اختيار الثيم والألوان", tint = theme.primary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = theme.background)
            )
        },
        bottomBar = {
            Column(modifier = Modifier.background(theme.navBackground).navigationBarsPadding()) {
                AnimatedVisibility(
                    visible = activeTitle != null && mediaController != null,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut()
                ) {
                    val progress = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                    val artRes = SeriesArtwork.resForSeries(activeSeriesId)
                    val artThumb = remember(artRes) { SeriesArtwork.thumbnailFor(context, artRes) }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.horizontalGradient(listOf(theme.playerSecondarySurface, theme.playerSurface)))
                            .clickable { showFullPlayer = true }
                    ) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(3.dp),
                            color = theme.playerAccent,
                            trackColor = theme.onPlayer.copy(alpha = 0.18f)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                bitmap = artThumb,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, theme.playerAccent.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    activeTitle ?: "",
                                    color = theme.onPlayer,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val timeLabel = if (durationMs > 0L) "${formatMillis(positionMs)} / ${formatMillis(durationMs)}" else (activeSubtitle ?: "")
                                Text(timeLabel, color = theme.onPlayerMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(
                                onClick = {
                                    mediaController?.let {
                                        val next = (it.currentPosition - 10_000L).coerceAtLeast(0L)
                                        it.seekTo(next)
                                        positionMs = next
                                    }
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.Default.Replay10, contentDescription = "ترجيع 10 ثوانٍ", tint = theme.onPlayer, modifier = Modifier.size(20.dp))
                            }
                            IconButton(
                                onClick = {
                                    mediaController?.let { if (it.isPlaying) it.pause() else it.play() }
                                },
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(theme.playerAccent)
                            ) {
                                Icon(
                                    if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (isPlaying) "إيقاف مؤقت" else "تشغيل",
                                    tint = theme.onPlayerAccent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    mediaController?.let {
                                        val maxPos = if (durationMs > 0L) durationMs else Long.MAX_VALUE
                                        val next = (it.currentPosition + 10_000L).coerceAtMost(maxPos)
                                        it.seekTo(next)
                                        positionMs = next
                                    }
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.Default.Forward10, contentDescription = "تقديم 10 ثوانٍ", tint = theme.onPlayer, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
                HorizontalDivider(color = theme.border.copy(alpha = 0.6f), thickness = 0.5.dp)
                NavigationBar(containerColor = theme.navBackground, tonalElevation = 0.dp) {
                    val navColors = NavigationBarItemDefaults.colors(
                        selectedIconColor = theme.chipSelectedText,
                        selectedTextColor = theme.primary,
                        indicatorColor = theme.chipSelectedBg,
                        unselectedIconColor = theme.textMuted,
                        unselectedTextColor = theme.textMuted
                    )
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        colors = navColors,
                        icon = { Icon(Icons.Default.Headphones, contentDescription = "الصوتيات") },
                        label = { Text("الصوتيات") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        colors = navColors,
                        icon = { Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = "الكتب") },
                        label = { Text("الكتب") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        colors = navColors,
                        icon = { Icon(Icons.Default.AccountBalance, contentDescription = "التاريخ") },
                        label = { Text("التاريخ") }
                    )
                }
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 14.dp)) {
            OutlinedTextField(
                value = rawQuery,
                onValueChange = { tabQueries[selectedTab] = it },
                placeholder = { Text("ابحث في الحلقات والسلاسل والكتب...", color = theme.textMuted, fontSize = 14.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = theme.primary) },
                trailingIcon = if (rawQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { tabQueries[selectedTab] = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "مسح", tint = theme.textMuted)
                        }
                    }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = theme.textPrimary,
                    unfocusedTextColor = theme.textPrimary,
                    focusedBorderColor = theme.primary,
                    unfocusedBorderColor = theme.border,
                    focusedContainerColor = theme.cardSurface,
                    unfocusedContainerColor = theme.cardSurface,
                    cursorColor = theme.primary
                ),
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
            )

            when (selectedTab) {
                0 -> {
                    val seriesChips = remember(catalog, downloadedIds) {
                        buildList {
                            add("all" to "الكل (${catalog.adabAudios.size})")
                            if (downloadedIds.isNotEmpty()) {
                                add("downloaded" to "المحمّلة (${downloadedIds.size})")
                            }
                            catalog.adabAudioBySeries.forEach { (sid, list) ->
                                add(sid to "${list.first().seriesTitle} (${list.size})")
                            }
                        }
                    }
                    LaunchedEffect(downloadedIds.isEmpty()) {
                        if (downloadedIds.isEmpty() && selectedAudioSeries == "downloaded") selectedAudioSeries = "all"
                    }
                    SeriesFilterRow(seriesChips, selectedAudioSeries) { selectedAudioSeries = it }
                    val sourceList = remember(selectedAudioSeries, catalog, downloadedIds) {
                        when (selectedAudioSeries) {
                            "all" -> catalog.adabAudios
                            "downloaded" -> catalog.raw.audios.filter { it.id in downloadedIds }
                            else -> catalog.adabAudioBySeries[selectedAudioSeries].orEmpty()
                        }
                    }
                    val filtered = remember(debouncedQuery, sourceList) {
                        filterAudios(catalog, sourceList, debouncedQuery)
                    }
                    if (filtered.isEmpty()) {
                        EmptyStateView("لا توجد حلقات مطابقة لبحثك")
                    } else {
                        LazyColumn(
                            state = audioListState,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 14.dp)
                        ) {
                            items(filtered, key = { it.id }, contentType = { "audio_card" }) { item ->
                                AudioMediaCard(
                                    item = item,
                                    isPlayingThis = activeMediaId == item.id && isPlaying,
                                    isSelectedThis = activeMediaId == item.id,
                                    isDownloaded = item.id in downloadedIds,
                                    downloadProgress = downloadingProgress[item.id],
                                    onPlay = { playAudio(item, filtered) },
                                    onToggleDownload = { toggleDownload(item) }
                                )
                            }
                        }
                    }
                }
                1 -> {
                    val bookChips = remember(catalog) {
                        buildList {
                            add("all" to "الكل (${catalog.adabBooks.size})")
                            catalog.adabBookBySeries.forEach { (sid, list) ->
                                val label = when (sid) {
                                    "classical_lit_books" -> "أمهات التراث"
                                    "qawl_books" -> "موسوعة قول على قول"
                                    else -> list.first().seriesTitle
                                }
                                add(sid to "$label (${list.size})")
                            }
                        }
                    }
                    SeriesFilterRow(bookChips, selectedBookSeries) { selectedBookSeries = it }
                    val sourceList = remember(selectedBookSeries, catalog) {
                        if (selectedBookSeries == "all") catalog.adabBooks
                        else catalog.adabBookBySeries[selectedBookSeries].orEmpty()
                    }
                    val filtered = remember(debouncedQuery, sourceList) {
                        filterBooks(catalog, sourceList, debouncedQuery)
                    }
                    if (filtered.isEmpty()) {
                        EmptyStateView("لا توجد كتب مطابقة لبحثك")
                    } else {
                        LazyColumn(
                            state = bookListState,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 14.dp)
                        ) {
                            items(filtered, key = { it.id }, contentType = { "book_card" }) { item ->
                                val mb = "%.1f MB".format(item.sizeBytes / (1024.0 * 1024.0))
                                val bookSaved = item.id in downloadedBookIds
                                MediaCard(
                                    title = item.title,
                                    subtitle = if (bookSaved) "${item.author} • PDF محمّل ($mb)" else "${item.author} • PDF ($mb)",
                                    icon = Icons.AutoMirrored.Filled.MenuBook,
                                    isCached = bookSaved,
                                    onDeleteCached = {
                                        CatalogRepository.deleteOfflineBook(context, item.id)
                                        downloadedBookIds = CatalogRepository.listOfflineBookIds(context)
                                        scope.launch { snackbarHostState.showSnackbar("تم حذف نسخة الكتاب المحلية") }
                                    }
                                ) {
                                    context.startActivity(Intent(context, PdfReaderActivity::class.java).apply {
                                        putExtra("id", item.id)
                                        putExtra("title", item.title)
                                        putExtra("url", item.url)
                                    })
                                }
                            }
                        }
                    }
                }
                2 -> {
                    val sectionChips = listOf(
                        "audio" to "مسموعة (${catalog.historyAudios.size})",
                        "books" to "كتب PDF (${catalog.historyBooks.size})"
                    )
                    SeriesFilterRow(sectionChips, selectedHistorySection) {
                        selectedHistorySection = it
                        selectedHistorySeries = "all"
                    }

                    when (selectedHistorySection) {
                        "audio" -> {
                            val seriesChips = remember(catalog) {
                                buildList {
                                    add("all" to "الكل (${catalog.historyAudios.size})")
                                    catalog.historyAudioBySeries.forEach { (sid, list) ->
                                        add(sid to "${list.first().seriesTitle} (${list.size})")
                                    }
                                }
                            }
                            SeriesFilterRow(seriesChips, selectedHistorySeries) { selectedHistorySeries = it }
                            val sourceList = remember(selectedHistorySeries, catalog) {
                                if (selectedHistorySeries == "all") catalog.historyAudios
                                else catalog.historyAudioBySeries[selectedHistorySeries].orEmpty()
                            }
                            val filtered = remember(debouncedQuery, sourceList) {
                                filterAudios(catalog, sourceList, debouncedQuery)
                            }
                            if (filtered.isEmpty()) {
                                EmptyStateView("لا توجد مواد تاريخية مسموعة مطابقة")
                            } else {
                                LazyColumn(
                                    state = historyAudioListState,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(bottom = 14.dp)
                                ) {
                                    items(filtered, key = { it.id }, contentType = { "audio_card" }) { item ->
                                        AudioMediaCard(
                                            item = item,
                                            isPlayingThis = activeMediaId == item.id && isPlaying,
                                            isSelectedThis = activeMediaId == item.id,
                                            isDownloaded = item.id in downloadedIds,
                                            downloadProgress = downloadingProgress[item.id],
                                            onPlay = { playAudio(item, filtered) },
                                            onToggleDownload = { toggleDownload(item) }
                                        )
                                    }
                                }
                            }
                        }
                        else -> {
                            val seriesChips = remember(catalog) {
                                buildList {
                                    add("all" to "الكل (${catalog.historyBooks.size})")
                                    catalog.historyBookBySeries.forEach { (sid, list) ->
                                        add(sid to "${list.first().seriesTitle} (${list.size})")
                                    }
                                }
                            }
                            SeriesFilterRow(seriesChips, selectedHistorySeries) { selectedHistorySeries = it }
                            val sourceList = remember(selectedHistorySeries, catalog) {
                                if (selectedHistorySeries == "all") catalog.historyBooks
                                else catalog.historyBookBySeries[selectedHistorySeries].orEmpty()
                            }
                            val filtered = remember(debouncedQuery, sourceList) {
                                filterBooks(catalog, sourceList, debouncedQuery)
                            }
                            if (filtered.isEmpty()) {
                                EmptyStateView("لا توجد كتب تاريخية مطابقة")
                            } else {
                                LazyColumn(
                                    state = historyBookListState,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(bottom = 14.dp)
                                ) {
                                    items(filtered, key = { it.id }, contentType = { "book_card" }) { item ->
                                        val mb = "%.1f MB".format(item.sizeBytes / (1024.0 * 1024.0))
                                        val bookSaved = item.id in downloadedBookIds
                                        MediaCard(
                                            title = item.title,
                                            subtitle = if (bookSaved) "${item.author} • PDF محمّل ($mb)" else "${item.author} • PDF ($mb)",
                                            icon = Icons.AutoMirrored.Filled.MenuBook,
                                            isCached = bookSaved,
                                            onDeleteCached = {
                                                CatalogRepository.deleteOfflineBook(context, item.id)
                                                downloadedBookIds = CatalogRepository.listOfflineBookIds(context)
                                                scope.launch { snackbarHostState.showSnackbar("تم حذف نسخة الكتاب المحلية") }
                                            }
                                        ) {
                                            context.startActivity(Intent(context, PdfReaderActivity::class.java).apply {
                                                putExtra("id", item.id)
                                                putExtra("title", item.title)
                                                putExtra("url", item.url)
                                            })
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Theme Picker ModalBottomSheet (All 9 Classic + Royal + Bold themes)
    if (showThemePicker) {
        val pickerState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showThemePicker = false },
            sheetState = pickerState,
            containerColor = theme.cardSurface,
            dragHandle = { BottomSheetDefaults.DragHandle(color = theme.primary.copy(alpha = 0.6f)) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 28.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("هوية وألوان الواجهة", color = theme.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("اختر الثيم المناسب لذوقك (${AdabThemes.all.size} ثيمات)", color = theme.textMuted, fontSize = 12.sp)
                    }
                    Icon(Icons.Default.Palette, contentDescription = null, tint = theme.primary)
                }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.heightIn(max = 460.dp)
                ) {
                    items(AdabThemes.all, key = { it.id }) { spec ->
                        val isSelected = spec.id == theme.id
                        ThemeOptionRow(
                            spec = spec,
                            isSelected = isSelected,
                            onSelect = {
                                onSelectTheme(spec.id)
                                showThemePicker = false
                            }
                        )
                    }
                }
            }
        }
    }

    // Expanded Now Playing Sheet
    if (showFullPlayer && activeMediaId != null && mediaController != null) {
        val currentAudio = catalog.audioById[activeMediaId]
        val artRes = SeriesArtwork.resForSeries(activeSeriesId)
        val largeArt = remember(artRes) { SeriesArtwork.largeFor(context, artRes) }
        val isDownloaded = activeMediaId in downloadedIds
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

        ModalBottomSheet(
            onDismissRequest = { showFullPlayer = false },
            sheetState = sheetState,
            containerColor = theme.cardSurface,
            dragHandle = { BottomSheetDefaults.DragHandle(color = theme.primary.copy(alpha = 0.6f)) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    bitmap = largeArt,
                    contentDescription = activeTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(230.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .border(1.5.dp, theme.primary.copy(alpha = 0.7f), RoundedCornerShape(22.dp))
                )
                Spacer(Modifier.height(20.dp))
                Text(
                    activeTitle ?: "",
                    color = theme.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    activeSubtitle ?: "",
                    color = theme.primary,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(18.dp))

                val maxDur = durationMs.coerceAtLeast(1L).toFloat()
                val sliderVal = if (isScrubbing) scrubMs else positionMs.toFloat().coerceIn(0f, maxDur)
                Slider(
                    value = sliderVal,
                    onValueChange = {
                        isScrubbing = true
                        scrubMs = it
                    },
                    onValueChangeFinished = {
                        val target = scrubMs.toLong()
                        mediaController.seekTo(target)
                        positionMs = target
                        isScrubbing = false
                    },
                    valueRange = 0f..maxDur,
                    colors = SliderDefaults.colors(
                        thumbColor = theme.primary,
                        activeTrackColor = theme.primary,
                        inactiveTrackColor = theme.border
                    )
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(formatMillis(sliderVal.toLong()), color = theme.textMuted, fontSize = 12.sp)
                    Text(formatMillis(durationMs), color = theme.textMuted, fontSize = 12.sp)
                }

                Spacer(Modifier.height(14.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    IconButton(
                        onClick = {
                            val next = (mediaController.currentPosition - 10_000L).coerceAtLeast(0L)
                            mediaController.seekTo(next)
                            positionMs = next
                        },
                        modifier = Modifier.size(52.dp).clip(CircleShape).background(theme.activeCardSurface)
                    ) {
                        Icon(Icons.Default.Replay10, contentDescription = "ترجيع", tint = theme.textPrimary, modifier = Modifier.size(28.dp))
                    }
                    IconButton(
                        onClick = { if (mediaController.isPlaying) mediaController.pause() else mediaController.play() },
                        modifier = Modifier.size(72.dp).clip(CircleShape).background(theme.primary)
                    ) {
                        Icon(
                            if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "تشغيل/إيقاف",
                            tint = theme.onPrimary,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            val maxPos = if (durationMs > 0L) durationMs else Long.MAX_VALUE
                            val next = (mediaController.currentPosition + 10_000L).coerceAtMost(maxPos)
                            mediaController.seekTo(next)
                            positionMs = next
                        },
                        modifier = Modifier.size(52.dp).clip(CircleShape).background(theme.activeCardSurface)
                    ) {
                        Icon(Icons.Default.Forward10, contentDescription = "تقديم", tint = theme.textPrimary, modifier = Modifier.size(28.dp))
                    }
                }

                Spacer(Modifier.height(22.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val speeds = listOf(0.75f, 1f, 1.25f, 1.5f, 2f)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        speeds.forEach { sp ->
                            val label = if (sp == 1f) "1x" else "${sp}x"
                            Surface(
                                color = if (playbackSpeed == sp) theme.primary else theme.activeCardSurface,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.clickable {
                                    playbackSpeed = sp
                                    mediaController.setPlaybackSpeed(sp)
                                }
                            ) {
                                Text(
                                    label,
                                    color = if (playbackSpeed == sp) theme.onPrimary else theme.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                    if (currentAudio != null) {
                        IconButton(onClick = { toggleDownload(currentAudio) }) {
                            Icon(
                                if (isDownloaded) Icons.Default.DownloadDone else Icons.Default.Download,
                                contentDescription = if (isDownloaded) "حذف التنزيل" else "تحميل",
                                tint = if (isDownloaded) theme.primary else theme.textMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeOptionRow(
    spec: AdabThemeSpec,
    isSelected: Boolean,
    onSelect: () -> Unit
) {
    val activeTheme = LocalAdabTheme.current
    Surface(
        color = if (isSelected) activeTheme.activeCardSurface else activeTheme.background,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            if (isSelected) 1.5.dp else 0.75.dp,
            if (isSelected) activeTheme.primary else activeTheme.border
        ),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onSelect)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    modifier = Modifier.size(22.dp).clip(CircleShape).background(spec.background)
                        .border(0.75.dp, Color.Gray.copy(alpha = 0.45f), CircleShape)
                )
                Box(
                    modifier = Modifier.size(22.dp).clip(CircleShape).background(spec.playerSurface)
                )
                Box(
                    modifier = Modifier.size(22.dp).clip(CircleShape).background(spec.primary)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    spec.name,
                    color = activeTheme.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val modeText = if (spec.isLight) "نهاري" else "ليلي"
                Text(
                    "${spec.group} • $modeText",
                    color = activeTheme.textMuted,
                    fontSize = 11.sp
                )
            }
            if (isSelected) {
                Icon(Icons.Default.CheckCircle, contentDescription = "مختار", tint = activeTheme.primary)
            }
        }
    }
}

@Composable
private fun EmptyStateView(message: String) {
    val theme = LocalAdabTheme.current
    Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.SearchOff, contentDescription = null, tint = theme.textMuted, modifier = Modifier.size(44.dp))
            Spacer(Modifier.height(10.dp))
            Text(message, color = theme.textMuted, fontSize = 14.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun SeriesFilterRow(chips: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    val theme = LocalAdabTheme.current
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 10.dp)) {
        items(chips, key = { it.first }) { (id, label) ->
            FilterChip(
                selected = selected == id,
                onClick = { onSelect(id) },
                label = { Text(label, fontSize = 12.sp) },
                shape = RoundedCornerShape(20.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = theme.chipSelectedBg,
                    selectedLabelColor = theme.chipSelectedText,
                    containerColor = theme.cardSurface,
                    labelColor = theme.textMuted
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selected == id,
                    borderColor = theme.border,
                    selectedBorderColor = theme.primary
                )
            )
        }
    }
}

@Composable
private fun AudioMediaCard(
    item: AudioItem,
    isPlayingThis: Boolean,
    isSelectedThis: Boolean,
    isDownloaded: Boolean,
    downloadProgress: Float?,
    onPlay: () -> Unit,
    onToggleDownload: () -> Unit
) {
    val context = LocalContext.current
    val theme = LocalAdabTheme.current
    val artRes = remember(item.seriesId) { SeriesArtwork.resForSeries(item.seriesId) }
    val thumb = remember(artRes) { SeriesArtwork.thumbnailFor(context, artRes) }
    val badge = if (isDownloaded) "محمّل • Android Auto" else "عبر الإنترنت • Android Auto"

    Surface(
        color = if (isSelectedThis) theme.activeCardSurface else theme.cardSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            if (isSelectedThis) 1.dp else 0.75.dp,
            if (isSelectedThis) theme.primary else theme.border
        ),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onPlay)
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(48.dp)) {
                Image(
                    bitmap = thumb,
                    contentDescription = item.seriesTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp))
                )
                if (isPlayingThis) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.GraphicEq, contentDescription = null, tint = theme.primary, modifier = Modifier.size(22.dp))
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    item.title,
                    color = if (isSelectedThis) theme.primary else theme.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "${item.seriesTitle} • $badge",
                    color = theme.textMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(6.dp))
            if (downloadProgress != null) {
                Box(modifier = Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                    if (downloadProgress > 0f) {
                        CircularProgressIndicator(
                            progress = { downloadProgress },
                            modifier = Modifier.size(24.dp),
                            color = theme.primary,
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = theme.primary,
                            strokeWidth = 2.5.dp
                        )
                    }
                }
            } else {
                IconButton(onClick = onToggleDownload, modifier = Modifier.size(36.dp)) {
                    Icon(
                        if (isDownloaded) Icons.Default.DownloadDone else Icons.Default.Download,
                        contentDescription = if (isDownloaded) "حذف التنزيل" else "تحميل للاستماع دون إنترنت",
                        tint = if (isDownloaded) theme.primary else theme.textMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MediaCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isCached: Boolean = false,
    onDeleteCached: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val theme = LocalAdabTheme.current
    Surface(
        color = theme.cardSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.75.dp, if (isCached) theme.primary.copy(alpha = 0.55f) else theme.border),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(46.dp).background(theme.playerSurface, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = theme.onPlayer, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = theme.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Text(subtitle, color = theme.textMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (isCached && onDeleteCached != null) {
                IconButton(onClick = onDeleteCached, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "حذف النسخة المحمّلة", tint = theme.primary, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}
