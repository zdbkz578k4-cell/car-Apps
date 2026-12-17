package com.adab.arabic.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.adab.arabic.R
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** ألوان الواجهة في الوضعين. التباين محسوب ليبقى النص واضحًا (4.5:1 فأعلى). */
@Immutable
data class AdabColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val nav: Color,
    val text: Color,        // العناوين
    val info: Color,        // المعلومات: المؤلف، المدة، الحجم…
    val accent: Color,      // الذهبي للنصوص والأزرار
    val blue: Color,
    val onBlue: Color,      // النص فوق الأزرق
    val iconOnBlue: Color,  // الأيقونة الذهبية فوق الأزرق
    val track: Color,
    val chip: Color,
    val muted: Color,
    val danger: Color,
    val border: Color,
    val glowMid: Color
)

val DarkAdabColors = AdabColors(
    isDark = true,
    background = Color(0xFF000000), surface = Color(0xFF10141C), nav = Color(0xFF0A0D14),
    text = Color(0xFFFFFFFF), info = Color(0xFFFFFFFF), accent = Color(0xFFD4AF37),
    blue = Color(0xFF1A4D8F), onBlue = Color(0xFFFFFFFF), iconOnBlue = Color(0xFFE8C55A),
    track = Color(0xFF2A3346), chip = Color(0xFF141A26), muted = Color(0xFF8A93A6),
    danger = Color(0xFFFF8A80), border = Color(0x00000000), glowMid = Color(0xFF061024)
)

val LightAdabColors = AdabColors(
    isDark = false,
    background = Color(0xFFF6F4EE), surface = Color(0xFFFFFFFF), nav = Color(0xFFFFFFFF),
    text = Color(0xFF0F1420), info = Color(0xFF2A3242), accent = Color(0xFF8A6A10),
    blue = Color(0xFF1A4D8F), onBlue = Color(0xFFFFFFFF), iconOnBlue = Color(0xFFF0CF66),
    track = Color(0xFFD5DAE4), chip = Color(0xFFE9EDF4), muted = Color(0xFF6B7385),
    danger = Color(0xFFB3261E), border = Color(0xFFE2E5EC), glowMid = Color(0xFFDCE6F5)
)

val LocalAdabColors = staticCompositionLocalOf { DarkAdabColors }

// أسماء الألوان المستعملة في الشاشات، تتبع الوضع الحالي
val OledBlack: Color @Composable @ReadOnlyComposable get() = LocalAdabColors.current.background
val CardSurface: Color @Composable @ReadOnlyComposable get() = LocalAdabColors.current.surface
val NavSurface: Color @Composable @ReadOnlyComposable get() = LocalAdabColors.current.nav
val TextMain: Color @Composable @ReadOnlyComposable get() = LocalAdabColors.current.text
val InfoText: Color @Composable @ReadOnlyComposable get() = LocalAdabColors.current.info
val AntiqueGold: Color @Composable @ReadOnlyComposable get() = LocalAdabColors.current.accent
val RoyalBlue: Color @Composable @ReadOnlyComposable get() = LocalAdabColors.current.blue
val GoldOnBlue: Color @Composable @ReadOnlyComposable get() = LocalAdabColors.current.iconOnBlue
val TrackColor: Color @Composable @ReadOnlyComposable get() = LocalAdabColors.current.track
val ChipColor: Color @Composable @ReadOnlyComposable get() = LocalAdabColors.current.chip
val MutedText: Color @Composable @ReadOnlyComposable get() = LocalAdabColors.current.muted
val DangerText: Color @Composable @ReadOnlyComposable get() = LocalAdabColors.current.danger

/** خط النسخ (Noto Naskh Arabic UI) لكل نصوص التطبيق. */
val Naskh = FontFamily(
    Font(R.font.naskh_regular, FontWeight.Normal),
    Font(R.font.naskh_medium, FontWeight.Medium),
    Font(R.font.naskh_semibold, FontWeight.SemiBold),
    Font(R.font.naskh_bold, FontWeight.Bold)
)

private fun naskhTypography(): Typography {
    val base = Typography()
    fun TextStyle.n() = copy(fontFamily = Naskh, lineHeight = fontSize * 1.45)
    return Typography(
        displayLarge = base.displayLarge.n(), displayMedium = base.displayMedium.n(), displaySmall = base.displaySmall.n(),
        headlineLarge = base.headlineLarge.n(), headlineMedium = base.headlineMedium.n(), headlineSmall = base.headlineSmall.n(),
        titleLarge = base.titleLarge.n(), titleMedium = base.titleMedium.n(), titleSmall = base.titleSmall.n(),
        bodyLarge = base.bodyLarge.n(), bodyMedium = base.bodyMedium.n(), bodySmall = base.bodySmall.n(),
        labelLarge = base.labelLarge.n(), labelMedium = base.labelMedium.n(), labelSmall = base.labelSmall.n()
    )
}

/** الوضع يتبع الجهاز تلقائيًا: نهاري أو ليلي. */
@Composable
fun AdabTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val c = if (dark) DarkAdabColors else LightAdabColors
    val scheme = if (dark) darkColorScheme(
        primary = c.accent, onPrimary = Color.Black,
        secondary = c.blue, secondaryContainer = c.blue, onSecondaryContainer = c.onBlue,
        background = c.background, surface = c.surface, onBackground = c.text, onSurface = c.text,
        onSurfaceVariant = c.info, outline = Color(0xFF3A4458), surfaceContainerHighest = c.chip
    ) else lightColorScheme(
        primary = c.accent, onPrimary = Color.White,
        secondary = c.blue, secondaryContainer = c.blue, onSecondaryContainer = c.onBlue,
        background = c.background, surface = c.surface, onBackground = c.text, onSurface = c.text,
        onSurfaceVariant = c.info, outline = Color(0xFFB9C0CE), surfaceContainerHighest = c.chip
    )
    CompositionLocalProvider(LocalAdabColors provides c) {
        MaterialTheme(colorScheme = scheme, typography = naskhTypography()) {
            // كل Text يرث خط النسخ ولون النص
            CompositionLocalProvider(LocalTextStyle provides MaterialTheme.typography.bodyLarge.copy(color = c.text), content = content)
        }
    }
}

@Composable
fun SeriesFilterRow(chips: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    // يُظهر الشريحة المختارة دائمًا، حتى لو كانت في آخر الشريط
    val state = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(selected, chips) {
        val i = chips.indexOfFirst { it.first == selected }
        if (i > 0) state.animateScrollToItem(i) else if (i == 0) state.scrollToItem(0)
    }
    LazyRow(state = state, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 10.dp)) {
        items(chips) { (id, label) ->
            FilterChip(selected = selected == id, onClick = { onSelect(id) }, label = { Text(label) })
        }
    }
}

@Composable
fun MediaCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    highlighted: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    Surface(
        color = CardSurface,
        shape = RoundedCornerShape(14.dp),
        border = when {
            highlighted -> BorderStroke(1.5.dp, AntiqueGold)
            LocalAdabColors.current.isDark -> null
            else -> BorderStroke(1.dp, LocalAdabColors.current.border)
        },
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick)
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(42.dp).background(RoyalBlue, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = GoldOnBlue)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = TextMain, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Text(subtitle, color = InfoText, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            trailing?.invoke()
        }
    }
}

/** حالة الحفظ: محفوظة، أو تحميل جارٍ (نسبة، وسالب = بانتظار الشبكة)، أو غير محفوظة. */
@Composable
fun DownloadButton(isDownloaded: Boolean, progress: Float?, onClick: () -> Unit) {
    Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
        when {
            progress != null && progress < 0f -> IconButton(onClick = onClick) {
                Icon(Icons.Default.WifiOff, contentDescription = "بانتظار Wi-Fi — اضغط للإلغاء", tint = MutedText)
            }
            progress != null -> CircularProgressIndicator(
                progress = { progress.coerceIn(0.02f, 1f) },
                color = AntiqueGold,
                trackColor = TrackColor,
                strokeWidth = 3.dp,
                modifier = Modifier.size(26.dp).clickable(onClick = onClick)
            )
            else -> IconButton(onClick = onClick) {
                Icon(
                    if (isDownloaded) Icons.Default.DownloadDone else Icons.Default.Download,
                    contentDescription = if (isDownloaded) "حذف من المحمّلة" else "حفظ على الجهاز",
                    tint = if (isDownloaded) AntiqueGold else MutedText
                )
            }
        }
    }
}

fun formatDuration(sec: Int): String {
    if (sec <= 0) return "حلقة صوتية"
    val h = sec / 3600
    val m = (sec % 3600) / 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec % 60) else "%d:%02d".format(m, sec % 60)
}

fun formatMs(ms: Long): String = formatDuration(((ms.coerceAtLeast(0)) / 1000).toInt()).let { if (ms < 1000) "0:00" else it }

fun formatBytes(b: Long): String = when {
    b >= 1L shl 30 -> "%.1f GB".format(b / (1024.0 * 1024 * 1024))
    b >= 1L shl 20 -> "%.0f MB".format(b / (1024.0 * 1024))
    else -> "%.0f KB".format(b / 1024.0)
}
