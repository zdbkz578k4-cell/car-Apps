package com.adab.arabic.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** ما يُعرض في شاشة المشغّل. */
data class NowPlaying(
    val id: String,
    val title: String,
    val seriesTitle: String,
    val author: String,
    @DrawableRes val artwork: Int
)

data class PlayerUiState(
    val isPlaying: Boolean,
    val isBuffering: Boolean,
    val positionMs: Long,
    val durationMs: Long,
    val speed: Float,
    val skipSilence: Boolean,
    val sleepRemainingMs: Long,
    val isDownloaded: Boolean,
    val downloadProgress: Float?,
    val playingOffline: Boolean,
    val hasPrevious: Boolean,
    val hasNext: Boolean,
    val queueLabel: String,
    val autoSave: Boolean = false
)

class PlayerActions(
    val onClose: () -> Unit = {},
    val onPlayPause: () -> Unit = {},
    val onSeek: (Long) -> Unit = {},
    val onRewind: () -> Unit = {},
    val onForward: () -> Unit = {},
    val onPrevious: () -> Unit = {},
    val onNext: () -> Unit = {},
    val onSpeed: () -> Unit = {},
    val onSkipSilence: () -> Unit = {},
    val onSleep: () -> Unit = {},
    val onDownload: () -> Unit = {}
)

/**
 * مشغّل المواد الصوتية. لا صورة متحركة للمادة الصوتية، فالشاشة تتفاعل مع الصوت نفسه:
 *  - الغلاف يتنفس ويتوهج بقدر علوّ الصوت (level).
 *  - 32 عمودًا تحته تتبع ترددات الكلام لحظة بلحظة (bands)، وتهبط إلى السكون عند الإيقاف.
 */
@Composable
fun AudioPlayerScreen(
    np: NowPlaying,
    state: PlayerUiState,
    bands: FloatArray,
    level: Float,
    actions: PlayerActions
) {
    val live = state.isPlaying && !state.isBuffering
    val glow by animateFloatAsState(if (live) level else 0f, tween(120), label = "glow")
    var dragging by remember { mutableStateOf<Float?>(null) }

    Box(
        Modifier.fillMaxSize().background(OledBlack).background(
            Brush.radialGradient(
                if (LocalAdabColors.current.isDark) listOf(RoyalBlue.copy(alpha = 0.55f + glow * 0.35f), LocalAdabColors.current.glowMid, OledBlack)
                else listOf(RoyalBlue.copy(alpha = 0.16f + glow * 0.18f), LocalAdabColors.current.glowMid.copy(alpha = 0.5f), OledBlack),
                center = Offset(540f, 620f), radius = 1300f
            )
        )
    ) {
        Column(
            Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // الشريط العلوي
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = actions.onClose) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "إغلاق المشغّل", tint = TextMain, modifier = Modifier.size(30.dp))
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("يعمل الآن", color = InfoText, fontSize = 12.sp)
                    Text(np.seriesTitle, color = TextMain, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.size(48.dp))
            }

            Spacer(Modifier.height(8.dp))

            // الغلاف: يأخذ المساحة الباقية فقط، فيصغر على الشاشات القصيرة أو مع تكبير الخط
            // ولا تُدفع أزرار المشغّل خارج الشاشة. يتنفس ويتوهج بقدر علوّ الصوت.
            BoxWithConstraints(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f).fillMaxWidth()) {
                val side = minOf(maxWidth, maxHeight, 330.dp)
                val art = side * 0.8f
                Box(
                    Modifier.size(side).scale(0.86f + glow * 0.16f).clip(CircleShape)
                        .background(Brush.radialGradient(listOf(AntiqueGold.copy(alpha = 0.05f + glow * 0.55f), RoyalBlue.copy(alpha = 0.25f * glow), Color.Transparent)))
                )
                Image(
                    painter = painterResource(np.artwork),
                    contentDescription = np.seriesTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(art).scale(1f + glow * 0.04f)
                        .border(BorderStroke(2.dp, AntiqueGold.copy(alpha = 0.15f + glow * 0.85f)), RoundedCornerShape(22.dp))
                        .clip(RoundedCornerShape(22.dp))
                )
            }

            SpectrumBars(bands = bands, active = live, modifier = Modifier.fillMaxWidth().height(56.dp))
            Spacer(Modifier.height(8.dp))

            Text(np.title, color = TextMain, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Text(np.author, color = InfoText, fontSize = 15.sp)
            Text(state.queueLabel, color = InfoText.copy(alpha = 0.8f), fontSize = 12.sp)

            Spacer(Modifier.height(6.dp))
            val dur = state.durationMs.coerceAtLeast(1L)
            Slider(
                value = dragging ?: (state.positionMs.toFloat() / dur).coerceIn(0f, 1f),
                onValueChange = { dragging = it },
                onValueChangeFinished = { dragging?.let { actions.onSeek((it * dur).toLong()) }; dragging = null },
                colors = SliderDefaults.colors(thumbColor = AntiqueGold, activeTrackColor = AntiqueGold, inactiveTrackColor = TrackColor)
            )
            Row(Modifier.fillMaxWidth()) {
                val shown = dragging?.let { (it * dur).toLong() } ?: state.positionMs
                Text(formatMs(shown), color = InfoText, fontSize = 13.sp)
                Spacer(Modifier.weight(1f))
                Text(if (state.durationMs > 0) "-" + formatMs(state.durationMs - shown) else "--:--", color = InfoText, fontSize = 13.sp)
            }

            Spacer(Modifier.height(10.dp))
            // أزرار التشغيل لا تُعكس في الواجهة العربية (اصطلاح أنظمة الوسائط)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                    IconButton(onClick = actions.onPrevious, enabled = state.hasPrevious) {
                        Icon(Icons.Default.SkipPrevious, "الحلقة السابقة", tint = if (state.hasPrevious) TextMain else MutedText, modifier = Modifier.size(34.dp))
                    }
                    IconButton(onClick = actions.onRewind) { Icon(Icons.Default.Replay10, "رجوع 10 ثوانٍ", tint = TextMain, modifier = Modifier.size(32.dp)) }
                    Box(
                        Modifier.size(82.dp).clip(CircleShape).background(AntiqueGold),
                        contentAlignment = Alignment.Center
                    ) {
                        if (state.isBuffering) CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 3.dp, modifier = Modifier.size(40.dp))
                        else IconButton(onClick = actions.onPlayPause, modifier = Modifier.fillMaxSize()) {
                            Icon(if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                if (state.isPlaying) "إيقاف مؤقت" else "تشغيل", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(46.dp))
                        }
                    }
                    IconButton(onClick = actions.onForward) { Icon(Icons.Default.Forward30, "تقديم 30 ثانية", tint = TextMain, modifier = Modifier.size(32.dp)) }
                    IconButton(onClick = actions.onNext, enabled = state.hasNext) {
                        Icon(Icons.Default.SkipNext, "الحلقة التالية", tint = if (state.hasNext) TextMain else MutedText, modifier = Modifier.size(34.dp))
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                PlayerChip(label = "${trimSpeed(state.speed)}×", icon = Icons.Default.Speed, on = state.speed != 1f, onClick = actions.onSpeed, modifier = Modifier.weight(1f))
                PlayerChip(label = "تخطي الصمت", icon = Icons.Default.GraphicEq, on = state.skipSilence, onClick = actions.onSkipSilence, modifier = Modifier.weight(1f))
                PlayerChip(
                    label = if (state.sleepRemainingMs > 0) "${(state.sleepRemainingMs / 60_000) + 1} د" else "مؤقت",
                    icon = Icons.Default.Bedtime, on = state.sleepRemainingMs > 0, onClick = actions.onSleep, modifier = Modifier.weight(1f)
                )
                PlayerChip(
                    label = when {
                        state.isDownloaded -> "محفوظة"
                        state.downloadProgress != null && state.downloadProgress >= 0f -> "${(state.downloadProgress * 100).toInt()}٪"
                        state.downloadProgress != null -> "بانتظار Wi-Fi"
                        else -> "حفظ"
                    },
                    icon = if (state.isDownloaded) Icons.Default.DownloadDone else Icons.Default.Download,
                    on = state.isDownloaded, onClick = actions.onDownload, modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
                Icon(if (state.playingOffline) Icons.Default.OfflinePin else Icons.Default.Wifi, null, tint = InfoText, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    when {
                        state.playingOffline -> "يُشغَّل من الجهاز — دون إنترنت"
                        state.autoSave -> "يُشغَّل عبر الإنترنت، ويُحفظ تلقائيًا"
                        else -> "يُشغَّل عبر الإنترنت • اضغط «حفظ» للاستماع دونه"
                    },
                    color = InfoText, fontSize = 12.sp
                )
            }
        }
    }
}

private fun trimSpeed(s: Float) = if (s % 1f == 0f) "%.1f".format(s) else "%.2f".format(s).trimEnd('0')

@Composable
private fun PlayerChip(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, on: Boolean, onClick: () -> Unit, modifier: Modifier) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (on) RoyalBlue else ChipColor,
        modifier = modifier.heightIn(min = 52.dp)
    ) {
        // الأيقونة فوق الكلمة: تتسع الكلمة كاملة حتى مع تكبير الخط في الهاتف
        Column(Modifier.padding(horizontal = 4.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(icon, null, tint = if (on) GoldOnBlue else AntiqueGold, modifier = Modifier.size(18.dp))
            Text(label, color = if (on) Color.White else InfoText, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 1, softWrap = false,
                overflow = TextOverflow.Clip, textAlign = TextAlign.Center)
        }
    }
}

/** أعمدة الطيف: متناظرة حول خط الوسط، ذهبية في القمة وزرقاء عند القاعدة. */
@Composable
fun SpectrumBars(bands: FloatArray, active: Boolean, modifier: Modifier = Modifier) {
    val animated = bands.indices.map { i ->
        animateFloatAsState(if (active) bands[i] else 0f, tween(if (active) 70 else 450), label = "b$i").value
    }
    val top = AntiqueGold
    val bottom = RoyalBlue
    Canvas(modifier) {
        val n = animated.size
        val gap = size.width / n * 0.35f
        val w = size.width / n - gap
        val mid = size.height / 2
        val half = n / 2
        for (i in 0 until n) {
            // الترددات المنخفضة (حيث طاقة الصوت البشري) في الوسط، والعالية على الأطراف:
            // الزوجية يسار الوسط والفردية يمينه، فتُستعمل الأعمدة الـ32 كلها
            val band = if (i < half) (half - 1 - i) * 2 else (i - half) * 2 + 1
            val value = animated[band.coerceIn(0, n - 1)]
            val h = (0.04f + value * 0.96f) * mid
            val x = i * (w + gap) + gap / 2
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(top, bottom), startY = mid - h, endY = mid + h),
                topLeft = Offset(x, mid - h),
                size = Size(w, h * 2),
                cornerRadius = CornerRadius(w / 2, w / 2)
            )
        }
    }
}
