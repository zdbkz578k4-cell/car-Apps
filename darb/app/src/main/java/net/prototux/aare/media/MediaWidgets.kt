package net.prototux.aare.media

import android.app.ActivityOptions
import android.app.PendingIntent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.darb.car.ui.underLetters
import net.prototux.aare.R
import net.prototux.aare.ui.car.carClickable
import net.prototux.aare.ui.theme.CarThemeSpec
import net.prototux.aare.ui.theme.LocalCarDimens
import net.prototux.aare.ui.theme.LocalCarTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Artwork for a browse item, loaded off the main thread; null until (or unless) it loads. */
@Composable
internal fun rememberArt(loader: ArtLoader, uri: Uri?, data: ByteArray?, owner: String?, maxPx: Int): Bitmap? {
    val key = ArtLoader.artKey(uri, data, owner, maxPx)
    val bmp by produceState(loader.cached(key), key) {
        value = loader.cached(key)
        if (value == null && key != null) value = loader.art(uri, data, owner, maxPx)
    }
    return bmp
}

@Composable
internal fun rememberIcon(loader: ArtLoader, ref: IconRef?, sizePx: Int): Bitmap? {
    val bmp by produceState<Bitmap?>(null, ref) {
        value = ref?.let { loader.icon(it, sizePx) }
    }
    return bmp
}

/** A rounded square of artwork, or a tinted placeholder icon. */
@Composable
internal fun ArtBox(art: Bitmap?, placeholder: ImageVector, modifier: Modifier, shape: Shape = MaterialTheme.shapes.small) {
    if (art != null) {
        Image(art.asImageBitmap(), null, modifier.clip(shape), contentScale = ContentScale.Crop)
    } else {
        Box(modifier.clip(shape).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
            Icon(placeholder, null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.fillMaxSize(0.5f))
        }
    }
}

/** A cover's colours behind the words of a page: how strong they are in [scheme], and how each is [changed] so that the words can still be read on it. */
internal class SoftCover(scheme: ColorScheme, theme: CarThemeSpec) {
    // By the letters, not the background, which a glass theme leaves transparent.
    val strength = if (scheme.onSurface.luminance() > .5f) .55f else .38f

    private val pages = (if (scheme == theme.night) theme.nightBackdrop else theme.dayBackdrop).ifEmpty { listOf(scheme.background) }
    private val inks = listOf(scheme.onSurface, scheme.onSurfaceVariant)

    fun changed(color: Color): Color {
        var shown = color
        for (page in pages) for (ink in inks) shown = underLetters(shown, ink, page, strength)
        return shown
    }
}

/** [art] far out of focus over the whole page, weaker towards its edges: its colours, and nothing that runs through the text. */
@Composable
internal fun SoftBackdrop(art: Bitmap, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val theme = LocalCarTheme.current
    val cover = remember(scheme, theme) { SoftCover(scheme, theme) }
    // Not on the screen's own thread: the one before stays until this one is made.
    val made by produceState<ImageBitmap?>(null, art, cover) { value = withContext(Dispatchers.Default) { runCatching { outOfFocus(art, cover::changed).asImageBitmap() }.getOrNull() } }
    val soft = made ?: return
    Image(
        soft, null, contentScale = ContentScale.Crop, alpha = cover.strength,
        modifier = modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
            drawContent()
            drawRect(Brush.verticalGradient(0f to Color.Transparent, .2f to Color.Black, .7f to Color.Black, 1f to Color.Black.copy(alpha = .25f)), blendMode = BlendMode.DstIn)
            drawRect(Brush.horizontalGradient(0f to Color.Transparent, .12f to Color.Black, .88f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
        },
    )
}

/** [art] made very small by halves, each of its colours [changed], and big again by doubling: each step smooths what the one before left. */
internal fun outOfFocus(art: Bitmap, changed: (Color) -> Color): Bitmap {
    var b = art
    while (maxOf(b.width, b.height) > 20) b = Bitmap.createScaledBitmap(b, maxOf(b.width / 2, 1), maxOf(b.height / 2, 1), true)
    b = b.copy(Bitmap.Config.ARGB_8888, true)
    val dots = IntArray(b.width * b.height)
    b.getPixels(dots, 0, b.width, 0, 0, b.width, b.height)
    for (i in dots.indices) dots[i] = changed(Color(dots[i]).copy(alpha = 1f)).toArgb()
    b.setPixels(dots, 0, b.width, 0, 0, b.width, b.height)
    repeat(4) { b = Bitmap.createScaledBitmap(b, b.width * 2, b.height * 2, true) }
    return b
}

/** A circular icon button with a car-size touch target; [filled] for the primary action. */
@Composable
internal fun CircleButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    filled: Boolean = false,
    enabled: Boolean = true,
    size: Dp = LocalCarDimens.current.touchTarget,
    modifier: Modifier = Modifier,
) {
    val bg = if (filled) MaterialTheme.colorScheme.primary else Color.Transparent
    val fg = if (filled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Box(
        modifier.size(size).clip(CircleShape).background(bg).alpha(if (enabled) 1f else 0.38f)
            .carClickable(CircleShape, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, tint = fg, modifier = Modifier.size(size * 0.47f))
    }
}

/** A pill with an optional icon: tabs, "Retry", error actions. */
@Composable
internal fun Pill(text: String, selected: Boolean, onClick: () -> Unit, icon: ImageVector? = null) {
    val bg = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
    val fg = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    Row(
        Modifier.height(56.dp).clip(MaterialTheme.shapes.large).background(bg)
            .carClickable(MaterialTheme.shapes.large, onClick = onClick).padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** An error the app reported, with its fix-it action and/or a retry. */
@Composable
internal fun ErrorCard(error: MediaError, modifier: Modifier = Modifier, onRetry: (() -> Unit)? = null) {
    val r = LocalCarDimens.current.cardRadius
    Row(
        modifier.clip(RoundedCornerShape(r)).background(MaterialTheme.colorScheme.surfaceContainerHighest).padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(40.dp))
        Spacer(Modifier.width(16.dp))
        Text(error.message, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), maxLines = 3, overflow = TextOverflow.Ellipsis)
        if (error.action != null) {
            Spacer(Modifier.width(12.dp))
            // the app's own resolution (e.g. its sign-in screen) opens on the phone
            Pill(error.actionLabel ?: stringResource(R.string.media_error_fix), selected = true, onClick = { sendAction(error.action) })
        }
        if (onRetry != null) {
            Spacer(Modifier.width(12.dp))
            Pill(stringResource(R.string.media_action_retry), selected = error.action == null, onClick = onRetry)
        }
    }
}

/**
 * Sends an app's fix-it intent (usually its sign-in screen). From API 34 the app that made the
 * PendingIntent no longer lends us its right to start activities from the background: the sender
 * must opt in, or the start is dropped without any error.
 */
@Suppress("DEPRECATION") // MODE_BACKGROUND_ACTIVITY_START_ALLOWED on API 34-35
internal fun sendAction(action: PendingIntent) {
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_ALWAYS
            else ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
            action.send(ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(mode).toBundle())
        } else {
            action.send()
        }
    } catch (e: Exception) {
        // CanceledException (the app dropped it) or a refused start
        Log.w("AareMedia", "error action of ${action.creatorPackage} failed: $e")
    }
}

/** Centered spinner or message for empty states. */
@Composable
internal fun Placeholder(text: String, loading: Boolean, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    Column(modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center) {
        when {
            loading -> CircularProgressIndicator(Modifier.size(56.dp))
            icon != null -> Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(56.dp))
        }
        Spacer(Modifier.height(20.dp))
        Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** "1:05", "12:34", "1:02:03". */
internal fun formatTime(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    val h = s / 3600
    val m = s % 3600 / 60
    val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
}

/** Fills the width with a header row: used by section titles in lists and grids. */
@Composable
internal fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.fillMaxWidth().padding(start = 8.dp, top = 16.dp, bottom = 4.dp),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
