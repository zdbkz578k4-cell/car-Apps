package com.adab.arabic

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adab.arabic.ui.*
import kotlinx.coroutines.delay

/** المشغّل صفحةً من مخطوطة: عنوان الحلقة بالرقعة في إطار، وموجة صوت بالحبر. */
@Composable
fun PlayerScreen(model: AppModel) {
    val ms = LocalMs.current
    val item = model.activeAudio ?: return
    val series = remember(item.seriesId) { model.seriesOf(item) }
    val idx = series.indexOfFirst { it.id == item.id }
    val next = if (idx >= 0 && idx + 1 < series.size) series[idx + 1] else null
    val by = item.author

    var scrub by remember { mutableStateOf<Float?>(null) }
    val dur = model.durationMs
    val frac = scrub ?: if (dur > 0) (model.positionMs.toFloat() / dur).coerceIn(0f, 1f) else 0f
    var sleepMenu by remember { mutableStateOf(false) }

    // ينتهي عدّاد مؤقت النوم من تلقاء نفسه
    LaunchedEffect(model.sleepAt) {
        val at = model.sleepAt ?: return@LaunchedEffect
        if (at > 0L) {
            delay((at - System.currentTimeMillis()).coerceAtLeast(0L))
            model.sleepAt = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(ms.paper, ms.paperDeep)))
            .clickable(enabled = false) {}
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 22.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { model.playerOpen = false }, modifier = Modifier.offset(x = (-12).dp)) {
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "إغلاق المشغّل", tint = ms.ink, modifier = Modifier.size(30.dp))
            }
            Text(
                shortSeries(item.seriesTitle) + if (idx >= 0) " • ${(idx + 1).ar()} من ${series.size.ar()}" else "",
                color = ms.muted,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            val p = model.progress[item.id]
            IconButton(onClick = { model.toggleDownload(item) }, modifier = Modifier.offset(x = 12.dp)) {
                when {
                    p != null -> CircularProgressIndicator(progress = { p }, modifier = Modifier.size(20.dp), color = ms.rubric, trackColor = ms.rule, strokeWidth = 2.dp)
                    item.id in model.downloaded -> Icon(Icons.Default.DownloadDone, contentDescription = "محفوظة — اضغط للحذف", tint = ms.rubric)
                    else -> Icon(Icons.Default.Download, contentDescription = "احفظ للاستماع دون إنترنت", tint = ms.ink)
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .manuscriptFrame(ms.rubric)
                    .padding(horizontal = 18.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Ornament(lineWidth = 48.dp)
                Spacer(Modifier.height(14.dp))
                Text(
                    episodeTitle(item),
                    fontFamily = MsFonts.ruqaa,
                    fontWeight = FontWeight.Bold,
                    fontSize = 28.sp,
                    lineHeight = 46.sp,
                    color = ms.ink,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Text(shortSeries(item.seriesTitle), color = ms.inkSoft, fontSize = 15.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(14.dp))
                Ornament(lineWidth = 48.dp)
                if (by.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(by, color = ms.muted, fontSize = 13.sp, textAlign = TextAlign.Center)
                }
            }
            Ribbon(Modifier.align(Alignment.TopEnd).padding(end = 26.dp), width = 14.dp, height = 40.dp)
        }

        Spacer(Modifier.weight(1f))

        Waveform(
            seed = item.id.hashCode(),
            fraction = frac,
            onScrub = { scrub = it },
            onSeek = { f ->
                scrub = null
                if (dur > 0) model.seekTo((f * dur).toLong())
            },
            modifier = Modifier.fillMaxWidth().height(56.dp)
        )
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(clockAr(if (scrub != null) (frac * dur).toLong() else model.positionMs), color = ms.muted, fontSize = 13.sp)
            Text(if (dur > 0) clockAr(dur) else "—", color = ms.muted, fontSize = 13.sp)
        }

        Spacer(Modifier.height(18.dp))
        // أزرار التحكم باتجاه الزمن المعتاد (من اليسار إلى اليمين)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CtrlButton(Icons.Default.SkipPrevious, "الحلقة السابقة") { model.previous() }
                CtrlButton(Icons.Default.Replay10, "رجوع ١٠ ثوانٍ") { model.seekBy(-10_000L) }
                Box(
                    modifier = Modifier
                        .size(78.dp)
                        .border(1.5.dp, ms.solid, CircleShape)
                        .padding(5.dp)
                        .clip(CircleShape)
                        .background(ms.solid)
                        .clickable { model.togglePlay() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (model.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (model.isPlaying) "إيقاف مؤقت" else "تشغيل",
                        tint = ms.onSolid,
                        modifier = Modifier.size(36.dp)
                    )
                }
                CtrlButton(Icons.Default.Forward30, "تقديم ٣٠ ثانية") { model.seekBy(30_000L) }
                CtrlButton(Icons.Default.SkipNext, "الحلقة التالية") { model.next() }
            }
        }

        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { model.cycleSpeed() }) {
                Text(speedAr(model.speed), color = if (model.speed != 1f) ms.rubric else ms.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
            Box {
                val sleepLabel = when (val at = model.sleepAt) {
                    null -> "مؤقت النوم"
                    0L -> "نهاية الحلقة"
                    else -> "بعد ${((at - System.currentTimeMillis() + 59_999L) / 60_000L).toInt().coerceAtLeast(1).ar()} د"
                }
                TextButton(onClick = { sleepMenu = true }) {
                    Icon(Icons.Default.Bedtime, null, tint = if (model.sleepAt != null) ms.rubric else ms.ink, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(sleepLabel, color = if (model.sleepAt != null) ms.rubric else ms.ink, fontSize = 14.sp)
                }
                DropdownMenu(expanded = sleepMenu, onDismissRequest = { sleepMenu = false }) {
                    listOf(
                        0 to "عند نهاية الحلقة",
                        15 to "بعد ١٥ دقيقة",
                        30 to "بعد ٣٠ دقيقة",
                        60 to "بعد ساعة",
                        -1 to "بلا مؤقت"
                    ).forEach { (m, label) ->
                        DropdownMenuItem(text = { Text(label, color = ms.ink) }, onClick = { sleepMenu = false; model.setSleep(m) })
                    }
                }
            }
            TextButton(onClick = { model.playerOpen = false; model.navigate(Route.Series(item.seriesId)) }) {
                Icon(Icons.AutoMirrored.Filled.List, null, tint = ms.ink, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text("الفهرس", color = ms.ink, fontSize = 14.sp)
            }
        }

        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(ms.rule))
        Text(
            if (next != null) "التالي: ${episodeTitle(next)}" + (if (next.durationSec > 0) " • ${minutesAr(next.durationSec)}" else "")
            else "آخر حلقة في السلسلة",
            color = ms.muted,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
        )
    }
}

@Composable
private fun CtrlButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(52.dp)) {
        Icon(icon, contentDescription = label, tint = LocalMs.current.ink, modifier = Modifier.size(30.dp))
    }
}

/**
 * موجة صوت مرسومة بالحبر: ما سُمع بالحُمرة. الضغط أو السحب يقفز إلى الموضع.
 * تسير مع اتجاه القراءة العربي (من اليمين).
 */
@Composable
private fun Waveform(
    seed: Int,
    fraction: Float,
    onScrub: (Float) -> Unit,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val ms = LocalMs.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val bars = remember(seed) {
        val r = java.util.Random(seed.toLong())
        List(54) { i ->
            val wave = 0.55f + 0.35f * kotlin.math.sin(i / 3.2f + seed % 7).toFloat()
            (wave * (0.45f + 0.55f * r.nextFloat())).coerceIn(0.12f, 1f)
        }
    }
    fun toFrac(x: Float, width: Float): Float {
        val f = (x / width).coerceIn(0f, 1f)
        return if (rtl) 1f - f else f
    }
    Canvas(
        modifier
            .pointerInput(rtl) {
                detectTapGestures { onSeek(toFrac(it.x, size.width.toFloat())) }
            }
            .pointerInput(rtl) {
                var last = 0f
                detectHorizontalDragGestures(
                    onDragStart = { last = toFrac(it.x, size.width.toFloat()); onScrub(last) },
                    onDragEnd = { onSeek(last) },
                    onDragCancel = { onSeek(last) },
                    onHorizontalDrag = { change, _ ->
                        last = toFrac(change.position.x, size.width.toFloat())
                        onScrub(last)
                    }
                )
            }
    ) {
        val n = bars.size
        val slot = size.width / n
        val barW = slot * 0.5f
        for (i in 0 until n) {
            val x = i * slot + (slot - barW) / 2f
            val pos = (i + 0.5f) / n
            val played = if (rtl) pos >= 1f - fraction else pos <= fraction
            val h = bars[i] * size.height
            drawRoundRect(
                color = if (played) ms.rubric else ms.leader,
                topLeft = Offset(x, (size.height - h) / 2f),
                size = Size(barW, h),
                cornerRadius = CornerRadius(barW / 2f)
            )
        }
    }
}
