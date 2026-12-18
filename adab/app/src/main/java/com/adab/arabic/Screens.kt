package com.adab.arabic

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adab.arabic.data.AudioItem
import com.adab.arabic.data.BookItem
import com.adab.arabic.data.CatalogRepository
import com.adab.arabic.ui.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val PAD = 22.dp

// ====================== أدوات مشتركة ======================

@Composable
private fun TopBar(model: AppModel, actions: @Composable RowScope.() -> Unit = {}) {
    val ms = LocalMs.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = { model.back() }) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = ms.ink)
        }
        Spacer(Modifier.weight(1f))
        actions()
    }
}

@Composable
private fun PageHeader(kicker: String?, title: String, subtitle: String?, stats: String?) {
    val ms = LocalMs.current
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = PAD),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (kicker != null) Text(kicker, color = ms.rubric, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Text(
            title,
            fontFamily = MsFonts.ruqaa,
            fontWeight = FontWeight.Bold,
            fontSize = 34.sp,
            lineHeight = 52.sp,
            color = ms.ink,
            textAlign = TextAlign.Center
        )
        if (!subtitle.isNullOrBlank()) {
            Text(subtitle, color = ms.muted, fontSize = 15.sp, textAlign = TextAlign.Center, lineHeight = 22.sp)
        }
        Spacer(Modifier.height(12.dp))
        Ornament()
        if (stats != null) {
            Spacer(Modifier.height(8.dp))
            Text(stats, color = ms.muted, fontSize = 13.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    val ms = LocalMs.current
    Text(
        text,
        fontFamily = MsFonts.ruqaa,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        color = ms.rubric,
        modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 4.dp),
        textAlign = TextAlign.Center
    )
}

@Composable
private fun EmptyNote(text: String) {
    val ms = LocalMs.current
    Text(
        text,
        color = ms.muted,
        fontSize = 15.sp,
        lineHeight = 24.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 36.dp, vertical = 40.dp)
    )
}

/** سطر فهرس قابل للضغط: عنوان … قيمة، وتحته سطر صغير. */
@Composable
private fun IndexEntry(
    title: String,
    value: String,
    sub: String? = null,
    titleColor: Color = LocalMs.current.ink,
    titleSize: Int = 19,
    onClick: () -> Unit
) {
    val ms = LocalMs.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = PAD, vertical = 11.dp)
    ) {
        LeaderRow(
            title = {
                Text(title, color = titleColor, fontSize = titleSize.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            },
            trailing = { Text(value, color = ms.muted, fontSize = 14.sp, maxLines = 1) }
        )
        if (!sub.isNullOrBlank()) {
            Text(sub, color = ms.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun episodesAr(n: Int) = countAr(n, "حلقة واحدة", "حلقتان", "حلقات", "حلقة")
private fun seriesAr(n: Int) = countAr(n, "سلسلة واحدة", "سلسلتان", "سلاسل", "سلسلة")
private fun volumesAr(n: Int) = countAr(n, "مجلد واحد", "مجلدان", "مجلدات", "مجلدًا")
private fun itemsAr(n: Int) = countAr(n, "مادة واحدة", "مادتان", "مواد", "مادة")

private fun sizeAr(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    val raw = if (mb >= 10) "%.0f".format(java.util.Locale.US, mb) else "%.1f".format(java.util.Locale.US, mb)
    return raw.replace('.', '٫').arabicDigits() + " م.ب"
}

private fun bookSeriesLabel(sid: String, list: List<BookItem>): String = when (sid) {
    "classical_lit_books" -> "أمهات التراث"
    "qawl_books" -> "موسوعة قول على قول"
    else -> shortSeries(list.first().seriesTitle)
}

/** زر حفظ الحلقة دون إنترنت: سهم، أو تقدّم، أو علامة المحفوظ. */
@Composable
private fun SaveButton(model: AppModel, item: AudioItem) {
    val ms = LocalMs.current
    val p = model.progress[item.id]
    Box(
        modifier = Modifier.size(34.dp).clip(CircleShape).clickable { model.toggleDownload(item) },
        contentAlignment = Alignment.Center
    ) {
        when {
            p != null -> CircularProgressIndicator(
                progress = { p },
                modifier = Modifier.size(18.dp),
                color = ms.rubric,
                trackColor = ms.rule,
                strokeWidth = 2.dp
            )
            item.id in model.downloaded -> Icon(Icons.Default.DownloadDone, contentDescription = "محفوظة — اضغط للحذف", tint = ms.rubric, modifier = Modifier.size(18.dp))
            else -> Icon(Icons.Default.Download, contentDescription = "احفظ للاستماع دون إنترنت", tint = ms.leader, modifier = Modifier.size(18.dp))
        }
    }
}

// ====================== الرئيسية: الفهرس ======================

@Composable
fun HomeScreen(model: AppModel, mode: String, onMode: (String) -> Unit) {
    val ms = LocalMs.current
    val c = model.catalog
    val verse = remember { Verses.today() }
    val verseAudio = remember(verse) { model.findAudioAbout(verse.poet) }
    var menu by remember { mutableStateOf(false) }

    fun names(list: List<Pair<String, List<AudioItem>>>) =
        list.take(3).joinToString("، ") { shortSeries(it.second.first().seriesTitle) } + (if (list.size > 3) "…" else "")

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 20.dp)) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { model.navigate(Route.Search) }) {
                    Icon(Icons.Default.Search, contentDescription = "بحث", tint = ms.ink)
                }
                Spacer(Modifier.weight(1f))
                Box {
                    IconButton(onClick = { menu = true }) {
                        Icon(Icons.Default.Contrast, contentDescription = "الورق والحبر", tint = ms.ink)
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        listOf(
                            AdabThemes.MODE_AUTO to "تلقائي مع الجهاز",
                            AdabThemes.MODE_PAPER to "ورق (نهاري)",
                            AdabThemes.MODE_INK to "حبر (ليلي)"
                        ).forEach { (id, label) ->
                            DropdownMenuItem(
                                text = { Text(label, color = ms.ink) },
                                trailingIcon = { if (id == mode) Icon(Icons.Default.Check, null, tint = ms.rubric) },
                                onClick = { menu = false; onMode(id) }
                            )
                        }
                    }
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Ornament()
                Text(
                    "أدب",
                    fontFamily = MsFonts.ruqaa,
                    fontWeight = FontWeight.Bold,
                    fontSize = 64.sp,
                    lineHeight = 86.sp,
                    color = ms.ink
                )
                Text("ديوان المسموع والمقروء من أدب العرب وتاريخهم", color = ms.muted, fontSize = 14.sp)
                Spacer(Modifier.height(14.dp))
                Ornament()
            }
        }
        item {
            Column(
                modifier = Modifier
                    .padding(horizontal = PAD, vertical = 18.dp)
                    .fillMaxWidth()
                    .manuscriptFrame(ms.rubric)
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("بيت اليوم", color = ms.rubric, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(verse.first, fontFamily = MsFonts.amiri, fontSize = 21.sp, lineHeight = 38.sp, color = ms.ink, textAlign = TextAlign.Center)
                Text(verse.second, fontFamily = MsFonts.amiri, fontSize = 21.sp, lineHeight = 38.sp, color = ms.ink, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(verse.poet, color = ms.muted, fontSize = 13.sp)
                    if (verseAudio != null) {
                        Text("  •  ", color = ms.muted, fontSize = 13.sp)
                        Row(
                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { model.play(verseAudio) }.padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.PlayArrow, null, tint = ms.rubric, modifier = Modifier.size(16.dp))
                            Text(
                                "استمع: ${episodeTitle(verseAudio)}",
                                color = ms.rubric,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 210.dp)
                            )
                        }
                    }
                }
            }
        }
        item { SectionLabel("الفهرس") }
        item { IndexEntry("البودكاست الأدبي", seriesAr(c.podcastSeries.size), names(c.podcastSeries)) { model.navigate(Route.Section(0)) } }
        item { IndexEntry("التراث وقصص العرب", seriesAr(c.heritageSeries.size), names(c.heritageSeries)) { model.navigate(Route.Section(1)) } }
        item { IndexEntry("التاريخ المسموع", seriesAr(c.historySeries.size), names(c.historySeries)) { model.navigate(Route.Section(2)) } }
        item { IndexEntry("خزانة الكتب", volumesAr(c.raw.books.size), "أمهات التراث، قول على قول، كتب التاريخ…") { model.navigate(Route.Library) } }
        item {
            val n = model.downloaded.size + model.savedBooks.size
            IndexEntry("محفوظاتي", if (n == 0) "فارغة" else itemsAr(n), "ما حفظته للاستماع والقراءة دون إنترنت", titleColor = ms.rubric) {
                model.navigate(Route.Saved)
            }
        }
    }
}

// ====================== قسم: قائمة السلاسل ======================

@Composable
fun SectionScreen(model: AppModel, kind: Int) {
    val ms = LocalMs.current
    val c = model.catalog
    val (title, list) = when (kind) {
        0 -> "البودكاست الأدبي" to c.podcastSeries
        1 -> "التراث وقصص العرب" to c.heritageSeries
        else -> "التاريخ المسموع" to c.historySeries
    }
    val total = remember(list) { list.sumOf { it.second.size } }
    val activeSeries = model.activeAudio?.seriesId
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 20.dp)) {
        item { TopBar(model) }
        item { PageHeader(null, title, null, "${seriesAr(list.size)} • ${episodesAr(total)}") }
        item { Spacer(Modifier.height(8.dp)) }
        items(list, key = { it.first }) { (sid, eps) ->
            val first = eps.first()
            val by = first.author
            IndexEntry(
                title = shortSeries(first.seriesTitle),
                value = episodesAr(eps.size),
                sub = if (sid == activeSeries) "يُشغَّل منها الآن" else by,
                titleColor = if (sid == activeSeries) ms.rubric else ms.ink,
                titleSize = 18
            ) { model.navigate(Route.Series(sid)) }
        }
    }
}

// ====================== السلسلة: فهرس كتاب ======================

@Composable
fun SeriesScreen(model: AppModel, seriesId: String) {
    val ms = LocalMs.current
    val c = model.catalog
    val eps = remember(seriesId) { c.adabAudioBySeries[seriesId] ?: c.historyAudioBySeries[seriesId] ?: emptyList() }
    if (eps.isEmpty()) {
        Column { TopBar(model); EmptyNote("هذه السلسلة غير موجودة في المكتبة") }
        return
    }
    val first = eps.first()
    val kicker = when {
        c.podcastSeries.any { it.first == seriesId } -> "من البودكاست الأدبي"
        c.historyAudioBySeries.containsKey(seriesId) -> "من التاريخ المسموع"
        else -> "من خزانة التراث"
    }
    val by = first.author
    val heard = model.heard
    val activeId = model.activeId
    val positions = remember(eps, heard, activeId, model.isPlaying) { eps.associate { it.id to model.positionOf(it.id) } }
    val heardCount = remember(eps, heard, positions) { eps.count { model.isHeard(it) } }
    val totalSec = remember(eps) { eps.sumOf { it.durationSec.toLong() } }

    // أين يكمل القارئ: الحالي، ثم آخر ما سُمع من هذه السلسلة، ثم أول ما بدأه ولم يتمّه، ثم أول ما لم يُسمع
    val target = remember(eps, heard, activeId, model.lastId, positions) {
        eps.firstOrNull { it.id == activeId }
            ?: eps.firstOrNull { it.id == model.lastId && !model.isHeard(it) }
            ?: eps.firstOrNull { (positions[it.id] ?: 0L) > 3_000L && !model.isHeard(it) }
            ?: eps.firstOrNull { !model.isHeard(it) }
            ?: eps.first()
    }
    val started = heardCount > 0 || (positions[target.id] ?: 0L) > 3_000L || target.id == activeId
    val allSaved = eps.all { it.id in model.downloaded }
    val bulk = model.isBulkRunning(seriesId)

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 20.dp)) {
        item {
            TopBar(model) {
                if (bulk) {
                    Text("${model.bulkDone.ar()} من ${model.bulkTotal.ar()}", color = ms.muted, fontSize = 13.sp)
                    IconButton(onClick = { model.downloadAll(seriesId, eps) }) {
                        Icon(Icons.Default.Close, contentDescription = "أوقف الحفظ", tint = ms.rubric)
                    }
                } else {
                    TextButton(onClick = { model.downloadAll(seriesId, eps) }) {
                        Icon(
                            if (allSaved) Icons.Default.DownloadDone else Icons.Default.Download,
                            contentDescription = null,
                            tint = if (allSaved) ms.rubric else ms.ink,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (allSaved) "محفوظة كلها" else "احفظ الكل", color = if (allSaved) ms.rubric else ms.ink, fontSize = 14.sp)
                    }
                }
            }
        }
        item {
            val stats = buildString {
                append(episodesAr(eps.size))
                if (totalSec > 0) append(" • ").append(hoursAr(totalSec))
                if (heardCount > 0) append(" • سمعتَ ").append(heardCount.ar())
            }
            PageHeader(kicker, shortSeries(first.seriesTitle), by, stats)
        }
        item {
            val isActivePlaying = target.id == activeId && model.isPlaying
            Button(
                onClick = { model.play(target, eps) },
                colors = ButtonDefaults.buttonColors(containerColor = ms.solid, contentColor = ms.onSolid),
                shape = RoundedCornerShape(26.dp),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = PAD, vertical = 16.dp)
            ) {
                Icon(if (isActivePlaying) Icons.Default.Pause else Icons.Default.PlayArrow, null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    when {
                        isActivePlaying -> "إيقاف مؤقت"
                        started -> "أكمل من ${episodeTitle(target)}"
                        else -> "ابدأ من ${episodeTitle(target)}"
                    },
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        items(eps, key = { it.id }) { ep ->
            EpisodeRow(model, ep, eps, isCurrent = ep.id == target.id, heard = model.isHeard(ep), position = positions[ep.id] ?: 0L)
        }
    }
}

@Composable
private fun EpisodeRow(model: AppModel, ep: AudioItem, queue: List<AudioItem>, isCurrent: Boolean, heard: Boolean, position: Long) {
    val ms = LocalMs.current
    val isActive = ep.id == model.activeId
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isCurrent) ms.mark else Color.Transparent)
            .clickable { model.play(ep, queue) }
    ) {
        Column(Modifier.padding(start = PAD, end = 10.dp, top = 9.dp, bottom = 9.dp)) {
            LeaderRow(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            episodeTitle(ep),
                            color = when {
                                isCurrent -> ms.rubric
                                heard -> ms.muted
                                else -> ms.ink
                            },
                            fontSize = 16.sp,
                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (heard && !isCurrent) {
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.Default.Check, contentDescription = "سُمعت", tint = ms.muted, modifier = Modifier.size(15.dp))
                        }
                    }
                },
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (ep.durationSec > 0) Text(minutesAr(ep.durationSec), color = ms.muted, fontSize = 13.sp)
                        SaveButton(model, ep)
                    }
                }
            )
            if (isCurrent) {
                val status = when {
                    isActive && model.durationMs > 0 -> {
                        val leftMin = ((model.durationMs - model.positionMs) / 60_000L).toInt().coerceAtLeast(0)
                        (if (model.isPlaying) "يُشغَّل الآن" else "متوقف") + " • بقي " +
                            if (leftMin < 1) "أقل من دقيقة" else countAr(leftMin, "دقيقة", "دقيقتان", "دقائق", "دقيقة")
                    }
                    position > 3_000L -> "توقفتَ عند ${clockAr(position)}"
                    else -> "التالي في القراءة"
                }
                Text(status, color = ms.muted, fontSize = 12.sp)
            }
        }
        if (isCurrent) Ribbon(Modifier.align(Alignment.TopStart).padding(start = 4.dp), height = 32.dp)
    }
}

// ====================== خزانة الكتب ======================

@Composable
fun LibraryScreen(model: AppModel) {
    val c = model.catalog
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 20.dp)) {
        item { TopBar(model) }
        item { PageHeader(null, "خزانة الكتب", null, volumesAr(c.raw.books.size) + " للقراءة والحفظ") }
        shelfGroup(model, "كتب الأدب", c.adabBookBySeries)
        shelfGroup(model, "كتب التاريخ", c.historyBookBySeries)
    }
}

private fun LazyListScope.shelfGroup(model: AppModel, label: String, groups: Map<String, List<BookItem>>) {
    if (groups.isEmpty()) return
    item { SectionLabel(label) }
    items(groups.entries.toList(), key = { "g_" + it.key }) { (sid, list) ->
        val first = list.first()
        val authors = list.map { it.author.trim() }.filter { it.isNotEmpty() }.distinct()
        IndexEntry(
            title = bookSeriesLabel(sid, list),
            value = volumesAr(list.size),
            sub = if (authors.size <= 1) first.author else authors.take(3).joinToString("، ") + if (authors.size > 3) "…" else "",
            titleSize = 17
        ) {
            if (list.size == 1) model.openBook(first) else model.navigate(Route.Shelf(sid))
        }
    }
}

@Composable
fun ShelfScreen(model: AppModel, seriesId: String) {
    val c = model.catalog
    val list = remember(seriesId) { c.adabBookBySeries[seriesId] ?: c.historyBookBySeries[seriesId] ?: emptyList() }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 20.dp)) {
        item { TopBar(model) }
        if (list.isEmpty()) {
            item { EmptyNote("لا كتب هنا") }
            return@LazyColumn
        }
        item { PageHeader("من خزانة الكتب", bookSeriesLabel(seriesId, list), list.first().author, volumesAr(list.size)) }
        item { Spacer(Modifier.height(8.dp)) }
        items(list, key = { it.id }) { b -> BookRow(model, b) }
    }
}

@Composable
private fun BookRow(model: AppModel, b: BookItem, showSeries: Boolean = false) {
    val ms = LocalMs.current
    val saved = b.id in model.savedBooks
    Row(
        modifier = Modifier.fillMaxWidth().clickable { model.openBook(b) }.padding(start = PAD, end = 10.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            LeaderRow(
                title = { Text(b.title, color = ms.ink, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                trailing = { if (b.sizeBytes > 0) Text(sizeAr(b.sizeBytes), color = ms.muted, fontSize = 13.sp) }
            )
            val sub = listOfNotNull(
                if (showSeries) shortSeries(b.seriesTitle) else null,
                if (saved) "محفوظ للقراءة دون إنترنت" else null
            ).joinToString(" • ")
            if (sub.isNotEmpty()) Text(sub, color = if (saved) ms.rubric else ms.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (saved) {
            IconButton(onClick = { model.deleteBook(b) }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "احذف النسخة المحفوظة", tint = ms.muted, modifier = Modifier.size(19.dp))
            }
        } else Spacer(Modifier.width(36.dp))
    }
}

// ====================== البحث ======================

@Composable
fun SearchScreen(model: AppModel) {
    val ms = LocalMs.current
    val c = model.catalog
    var query by rememberSaveableQuery()
    var audios by remember { mutableStateOf<List<AudioItem>>(emptyList()) }
    var books by remember { mutableStateOf<List<BookItem>>(emptyList()) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    LaunchedEffect(query) {
        val q = query.trim()
        if (q.isEmpty()) { audios = emptyList(); books = emptyList(); return@LaunchedEffect }
        delay(160)
        val words = CatalogRepository.normalizeArabic(q).split(' ').filter { it.isNotBlank() }
        val (a, b) = withContext(Dispatchers.Default) {
            c.raw.audios.filter { x -> val k = c.audioSearchKey[x.id].orEmpty(); words.all { k.contains(it) } } to
                c.raw.books.filter { x -> val k = c.bookSearchKey[x.id].orEmpty(); words.all { k.contains(it) } }
        }
        audios = a; books = b
    }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 20.dp)) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = PAD, top = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { model.back() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = ms.ink)
                }
                Column(Modifier.weight(1f)) {
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) Text("ابحث عن شاعر، سلسلة، حلقة، أو كتاب", color = ms.muted, fontSize = 17.sp)
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = TextStyle(color = ms.ink, fontSize = 18.sp, fontFamily = MsFonts.naskh),
                            cursorBrush = SolidColor(ms.rubric),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            modifier = Modifier.fillMaxWidth().focusRequester(focus).padding(vertical = 8.dp)
                        )
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(ms.rubric.copy(alpha = 0.6f)))
                }
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, contentDescription = "مسح", tint = ms.muted) }
                }
            }
        }
        if (query.isNotBlank() && audios.isEmpty() && books.isEmpty()) {
            item { EmptyNote("لا شيء يطابق «${query.trim()}»") }
        }
        if (audios.isNotEmpty()) {
            item { SectionLabel("الحلقات (${audios.size.ar()})") }
            items(audios.take(150), key = { "a_" + it.id }) { a ->
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { model.play(a) }.padding(start = PAD, end = 10.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        LeaderRow(
                            title = { Text(episodeTitle(a), color = if (a.id == model.activeId) ms.rubric else ms.ink, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                            trailing = { if (a.durationSec > 0) Text(minutesAr(a.durationSec), color = ms.muted, fontSize = 13.sp) }
                        )
                        Text(shortSeries(a.seriesTitle), color = ms.muted, fontSize = 12.sp, maxLines = 1)
                    }
                    SaveButton(model, a)
                }
            }
            if (audios.size > 150) item { EmptyNote("وغيرها ${(audios.size - 150).ar()}… زد كلمة للتضييق") }
        }
        if (books.isNotEmpty()) {
            item { SectionLabel("الكتب (${books.size.ar()})") }
            items(books.take(80), key = { "b_" + it.id }) { b -> BookRow(model, b, showSeries = true) }
        }
    }
}

@Composable
private fun rememberSaveableQuery(): MutableState<String> =
    androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }

// ====================== محفوظاتي ======================

@Composable
fun SavedScreen(model: AppModel) {
    val ms = LocalMs.current
    val c = model.catalog
    val audios = remember(model.downloaded) { c.raw.audios.filter { it.id in model.downloaded } }
    val books = remember(model.savedBooks) { c.raw.books.filter { it.id in model.savedBooks } }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 20.dp)) {
        item { TopBar(model) }
        item { PageHeader(null, "محفوظاتي", "تُسمع وتُقرأ دون إنترنت، والحلقات تظهر في السيارة", null) }
        if (audios.isEmpty() && books.isEmpty()) {
            item { EmptyNote("لم تحفظ شيئًا بعد.\nاضغط سهم الحفظ بجانب أي حلقة، أو «احفظ الكل» في صفحة السلسلة.") }
        }
        if (audios.isNotEmpty()) {
            item { SectionLabel("حلقات محفوظة (${audios.size.ar()})") }
            items(audios, key = { "a_" + it.id }) { a ->
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { model.play(a, audios) }.padding(start = PAD, end = 10.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        LeaderRow(
                            title = { Text(episodeTitle(a), color = if (a.id == model.activeId) ms.rubric else ms.ink, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                            trailing = { if (a.durationSec > 0) Text(minutesAr(a.durationSec), color = ms.muted, fontSize = 13.sp) }
                        )
                        Text(shortSeries(a.seriesTitle), color = ms.muted, fontSize = 12.sp, maxLines = 1)
                    }
                    IconButton(onClick = { model.toggleDownload(a) }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "احذف النسخة المحفوظة", tint = ms.muted, modifier = Modifier.size(19.dp))
                    }
                }
            }
        }
        if (books.isNotEmpty()) {
            item { SectionLabel("كتب محفوظة (${books.size.ar()})") }
            items(books, key = { "b_" + it.id }) { b -> BookRow(model, b, showSeries = true) }
        }
    }
}

// ====================== الشريط السفلي ======================

@Composable
fun MiniPlayer(model: AppModel) {
    val ms = LocalMs.current
    val active = model.activeAudio
    val item = active ?: model.lastAudio ?: return
    val progress = if (active != null && model.durationMs > 0) (model.positionMs.toFloat() / model.durationMs).coerceIn(0f, 1f) else 0f
    val sub = if (active != null && model.durationMs > 0) {
        val leftMin = ((model.durationMs - model.positionMs) / 60_000L).toInt().coerceAtLeast(0)
        shortSeries(item.seriesTitle) + " • بقي " + if (leftMin < 1) "أقل من دقيقة" else countAr(leftMin, "دقيقة", "دقيقتان", "دقائق", "دقيقة")
    } else "تابع من حيث توقفت • ${shortSeries(item.seriesTitle)}"

    Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(ms.solid)
                .clickable { if (active != null) model.playerOpen = true else model.togglePlay() }
                .padding(start = 26.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(episodeTitle(item), color = ms.onSolid, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(5.dp))
                Box(Modifier.fillMaxWidth().height(2.dp).background(ms.onSolidMuted.copy(alpha = 0.35f))) {
                    Box(Modifier.fillMaxWidth(progress).height(2.dp).background(ms.rubric))
                }
                Spacer(Modifier.height(4.dp))
                Text(sub, color = ms.onSolidMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(12.dp))
            Box(
                modifier = Modifier.size(42.dp).clip(CircleShape).background(ms.onSolid).clickable { model.togglePlay() },
                contentAlignment = Alignment.Center
            ) {
                val playing = active != null && model.isPlaying
                Icon(
                    if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (playing) "إيقاف مؤقت" else "تشغيل",
                    tint = ms.solid,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Ribbon(Modifier.align(Alignment.TopStart).padding(start = 10.dp).offset(y = (-4).dp), width = 10.dp, height = 24.dp)
    }
}
