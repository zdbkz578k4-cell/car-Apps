package com.adab.arabic.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adab.arabic.data.*

class HomeActions(
    val onPlayAudio: (AudioItem) -> Unit = {},
    val onTogglePlay: () -> Unit = {},
    val onOpenPlayer: () -> Unit = {},
    val onDownload: (String) -> Unit = {},
    val onOpenBook: (BookItem) -> Unit = {},
    val onOpenVideo: (VideoItem) -> Unit = {},
    val onOpenLink: (String) -> Unit = {},
    /** حفظ سلسلة كاملة، أو إيقاف/حذف ما حُفظ منها (بعد تأكيد المستخدم). */
    val onDownloadAll: (List<String>) -> Unit = {},
    val onRemoveAll: (List<String>) -> Unit = {}
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdabHomeScreen(
    catalog: AdabCatalog,
    nowPlaying: NowPlaying?,
    isPlaying: Boolean,
    downloaded: Set<String>,
    progress: Map<String, Float>,
    actions: HomeActions,
    downloadsTab: @Composable () -> Unit,
    initialTab: Int = 0,
    initialAudioSeries: String = "all"
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(initialTab) }
    var selectedBookSeries by rememberSaveable { mutableStateOf("all") }
    var searchQuery by remember { mutableStateOf("") }
    var selectedVideoSeries by rememberSaveable { mutableStateOf("all") }
    var selectedAudioSeries by rememberSaveable { mutableStateOf(initialAudioSeries) }
    var selectedHistorySection by rememberSaveable { mutableStateOf("audio") }
    var selectedHistorySeries by rememberSaveable { mutableStateOf("all") }

    @Composable
    fun dl(id: String) = DownloadButton(id in downloaded, progress[id]) { actions.onDownload(id) }

    fun savedTag(id: String) = if (id in downloaded) " • محفوظة" else ""

    Scaffold(
        containerColor = OledBlack,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("أدب", color = AntiqueGold, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                        Text("موسوعة الأدب والشعر والتاريخ العربي", color = InfoText, fontSize = 12.sp)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = OledBlack)
            )
        },
        bottomBar = {
            Column {
                if (nowPlaying != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth().background(RoyalBlue).clickable(onClick = actions.onOpenPlayer)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(painterResource(nowPlaying.artwork), null, contentScale = ContentScale.Crop,
                            modifier = Modifier.size(42.dp).clip(RoundedCornerShape(8.dp)))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(nowPlaying.title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp)
                            Text(nowPlaying.seriesTitle, color = Color.White.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 11.sp)
                        }
                        IconButton(onClick = actions.onTogglePlay) {
                            Icon(
                                if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "إيقاف مؤقت" else "تشغيل",
                                tint = GoldOnBlue
                            )
                        }
                    }
                }
                NavigationBar(containerColor = NavSurface) {
                    val tabs = listOf(
                        Icons.Default.PlayCircle to "المرئيات",
                        Icons.Default.Headphones to "الصوتيات",
                        Icons.Default.MenuBook to "الكتب",
                        Icons.Default.AccountBalance to "التاريخ",
                        Icons.Default.DownloadDone to "المحمّلة"
                    )
                    tabs.forEachIndexed { i, (icon, label) ->
                        NavigationBarItem(
                            selected = selectedTab == i,
                            onClick = { selectedTab = i },
                            icon = {
                                if (i == 4 && progress.isNotEmpty()) BadgedBox(badge = { Badge(containerColor = GoldOnBlue) { Text("${progress.size}", color = Color.Black) } }) { Icon(icon, label) }
                                else Icon(icon, contentDescription = label)
                            },
                            label = { Text(label, fontSize = 12.sp, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Color.White, indicatorColor = RoyalBlue,
                                selectedTextColor = TextMain, unselectedIconColor = MutedText, unselectedTextColor = MutedText
                            )
                        )
                    }
                }
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 14.dp)) {
            if (selectedTab != 4) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("ابحث في الحلقات والمجلدات...", color = MutedText) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = AntiqueGold) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                )
            } else Spacer(Modifier.height(8.dp))

            when (selectedTab) {
                0 -> {
                    val chips = remember(catalog) {
                        buildList {
                            add("all" to "الكل (${catalog.videos.size})")
                            catalog.videos.groupBy { it.seriesId }.forEach { (sid, list) -> add(sid to "${list.first().seriesTitle} (${list.size})") }
                            val shows = catalog.externalShows.filter { it.category != "history" }
                            if (shows.isNotEmpty()) add("external_tv" to "برامج تلفزيونية ويوتيوب (${shows.size})")
                        }
                    }
                    SeriesFilterRow(chips, selectedVideoSeries) { selectedVideoSeries = it }
                    if (selectedVideoSeries == "external_tv") {
                        val shows = remember(searchQuery, catalog) {
                            catalog.externalShows.filter { it.category != "history" }.filter { s ->
                                searchQuery.isBlank() || s.title.contains(searchQuery, true) || s.hosts.contains(searchQuery, true)
                            }
                        }
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(shows, key = { it.seriesId }) { show ->
                                MediaCard(show.title, "${show.hosts} • قائمة تشغيل كاملة", Icons.Default.PlayArrow) {
                                    show.links.firstOrNull()?.let(actions.onOpenLink)
                                }
                            }
                        }
                    } else {
                        val filtered = remember(searchQuery, selectedVideoSeries) {
                            catalog.videos.filter { v ->
                                (selectedVideoSeries == "all" || v.seriesId == selectedVideoSeries) &&
                                    (searchQuery.isBlank() || v.title.contains(searchQuery, true) || v.seriesTitle.contains(searchQuery, true))
                            }
                        }
                        if (selectedVideoSeries != "all") BulkDownloadBar(filtered.map { it.id to it.sizeBytes }, downloaded, progress, Units.VIDEO, actions)
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(filtered, key = { it.id }) { item ->
                                MediaCard(
                                    title = item.title,
                                    subtitle = "${item.seriesTitle} • ${item.resolution} • ${item.format.uppercase()}${savedTag(item.id)}",
                                    icon = Icons.Default.PlayArrow,
                                    trailing = { dl(item.id) }
                                ) { actions.onOpenVideo(item) }
                            }
                        }
                    }
                }
                1 -> {
                    val adabAudios = remember(catalog) { catalog.audios.filter { it.category != "history" } }
                    val chips = remember(catalog) {
                        buildList {
                            add("all" to "الكل (${adabAudios.size})")
                            adabAudios.groupBy { it.seriesId }.forEach { (sid, list) -> add(sid to "${list.first().seriesTitle} (${list.size})") }
                        }
                    }
                    SeriesFilterRow(chips, selectedAudioSeries) { selectedAudioSeries = it }
                    val filtered = remember(searchQuery, selectedAudioSeries) {
                        adabAudios.filter { a ->
                            (selectedAudioSeries == "all" || a.seriesId == selectedAudioSeries) &&
                                (searchQuery.isBlank() || a.title.contains(searchQuery, true) || a.seriesTitle.contains(searchQuery, true))
                        }
                    }
                    if (selectedAudioSeries != "all") BulkDownloadBar(filtered.map { it.id to it.sizeBytes }, downloaded, progress, Units.EPISODE, actions)
                    AudioList(filtered, nowPlaying?.id, downloaded, actions) { dl(it) }
                }
                2 -> {
                    val adabBooks = remember(catalog) { catalog.books.filter { it.category != "history" } }
                    val chips = remember(adabBooks) {
                        buildList {
                            add("all" to "الكل (${adabBooks.size})")
                            adabBooks.groupBy { it.seriesId }.forEach { (sid, list) ->
                                val label = when (sid) {
                                    "classical_lit_books" -> "أمهات التراث"
                                    "qawl_books" -> "موسوعة قول على قول"
                                    else -> list.first().seriesTitle
                                }
                                add(sid to "$label (${list.size})")
                            }
                        }
                    }
                    SeriesFilterRow(chips, selectedBookSeries) { selectedBookSeries = it }
                    val filtered = remember(searchQuery, selectedBookSeries, adabBooks) {
                        adabBooks.filter { b ->
                            (selectedBookSeries == "all" || b.seriesId == selectedBookSeries) &&
                                (searchQuery.isBlank() || b.title.contains(searchQuery, true))
                        }
                    }
                    if (selectedBookSeries != "all") BulkDownloadBar(filtered.map { it.id to it.sizeBytes }, downloaded, progress, Units.VOLUME, actions)
                    BookList(filtered, downloaded, actions) { dl(it) }
                }
                3 -> {
                    val histAudios = remember(catalog) { catalog.audios.filter { it.category == "history" } }
                    val histBooks = remember(catalog) { catalog.books.filter { it.category == "history" } }
                    val histShows = remember(catalog) { catalog.externalShows.filter { it.category == "history" } }
                    SeriesFilterRow(
                        listOf(
                            "audio" to "مسموعة (${histAudios.size})",
                            "books" to "كتب PDF (${histBooks.size})",
                            "videos" to "مرئيات يوتيوب (${histShows.size})"
                        ),
                        selectedHistorySection
                    ) { selectedHistorySection = it; selectedHistorySeries = "all" }
                    when (selectedHistorySection) {
                        "audio" -> {
                            val chips = remember(histAudios) {
                                buildList {
                                    add("all" to "الكل (${histAudios.size})")
                                    histAudios.groupBy { it.seriesId }.forEach { (sid, list) -> add(sid to "${list.first().seriesTitle} (${list.size})") }
                                }
                            }
                            SeriesFilterRow(chips, selectedHistorySeries) { selectedHistorySeries = it }
                            val filtered = remember(searchQuery, selectedHistorySeries, histAudios) {
                                histAudios.filter { a ->
                                    (selectedHistorySeries == "all" || a.seriesId == selectedHistorySeries) &&
                                        (searchQuery.isBlank() || a.title.contains(searchQuery, true) || a.seriesTitle.contains(searchQuery, true))
                                }
                            }
                            if (selectedHistorySeries != "all") BulkDownloadBar(filtered.map { it.id to it.sizeBytes }, downloaded, progress, Units.EPISODE, actions)
                            AudioList(filtered, nowPlaying?.id, downloaded, actions) { dl(it) }
                        }
                        "books" -> {
                            val chips = remember(histBooks) {
                                buildList {
                                    add("all" to "الكل (${histBooks.size})")
                                    histBooks.groupBy { it.seriesId }.forEach { (sid, list) -> add(sid to "${list.first().seriesTitle} (${list.size})") }
                                }
                            }
                            SeriesFilterRow(chips, selectedHistorySeries) { selectedHistorySeries = it }
                            val filtered = remember(searchQuery, selectedHistorySeries, histBooks) {
                                histBooks.filter { b ->
                                    (selectedHistorySeries == "all" || b.seriesId == selectedHistorySeries) &&
                                        (searchQuery.isBlank() || b.title.contains(searchQuery, true) || b.author.contains(searchQuery, true))
                                }
                            }
                            if (selectedHistorySeries != "all") BulkDownloadBar(filtered.map { it.id to it.sizeBytes }, downloaded, progress, Units.VOLUME, actions)
                            BookList(filtered, downloaded, actions) { dl(it) }
                        }
                        else -> {
                            val filtered = remember(searchQuery, histShows) {
                                histShows.filter { s -> searchQuery.isBlank() || s.title.contains(searchQuery, true) || s.hosts.contains(searchQuery, true) }
                            }
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(filtered, key = { it.seriesId }) { show ->
                                    MediaCard(show.title, "${show.hosts} • سلسلة مرئية تاريخية", Icons.Default.PlayArrow) {
                                        show.links.firstOrNull()?.let(actions.onOpenLink)
                                    }
                                }
                            }
                        }
                    }
                }
                else -> downloadsTab()
            }
        }
    }
}

@Composable
private fun AudioList(
    items: List<AudioItem>,
    playingId: String?,
    downloaded: Set<String>,
    actions: HomeActions,
    trailing: @Composable (String) -> Unit
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(items, key = { it.id }) { item ->
            MediaCard(
                title = item.title,
                subtitle = item.seriesTitle + (if (item.id in downloaded) " • محفوظة" else "") + " • " + formatDuration(item.durationSec),
                icon = Icons.Default.Headphones,
                highlighted = item.id == playingId,
                trailing = { trailing(item.id) }
            ) { actions.onPlayAudio(item) }
        }
    }
}

@Composable
private fun BookList(
    items: List<BookItem>,
    downloaded: Set<String>,
    actions: HomeActions,
    trailing: @Composable (String) -> Unit
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(items, key = { it.id }) { item ->
            MediaCard(
                title = item.title,
                subtitle = "${item.author} • PDF (${formatBytes(item.sizeBytes)})" + (if (item.id in downloaded) " • محفوظ" else ""),
                icon = Icons.Default.MenuBook,
                trailing = { trailing(item.id) }
            ) { actions.onOpenBook(item) }
        }
    }
}
