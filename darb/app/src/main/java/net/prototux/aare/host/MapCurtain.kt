package net.prototux.aare.host

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.Surface
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Darb: what stands where a navigation app's map will be, until the app has drawn it. A map lies
 * behind the car's screen and is seen through a hole in it, which is black while nothing is there.
 * Null: that hole.
 */
internal val LocalMapCurtain = staticCompositionLocalOf<(@Composable () -> Unit)?> { null }

/** [curtain] over the map of [surface] (null: there's none yet), which fades once there's something to see. */
@Composable
internal fun MapCurtain(surface: Surface?, modifier: Modifier, curtain: @Composable () -> Unit) {
    var drawn by remember { mutableStateOf(false) }
    LaunchedEffect(surface) {
        drawn = false
        if (surface != null) { awaitPicture(surface); drawn = true }
    }
    val cover = animateFloatAsState(if (drawn) 0f else 1f, if (drawn) tween(FADE_MS) else snap(), label = "map curtain")
    val there by remember { derivedStateOf { cover.value > 0f } }
    if (there) Box(modifier.graphicsLayer { alpha = cover.value }) { curtain() }
}

/** Until there's a picture on [surface] that isn't all black: nobody tells when an app draws its first one, so it's asked for. */
private suspend fun awaitPicture(surface: Surface) = withContext(Dispatchers.Default) {
    val small = Bitmap.createBitmap(ACROSS, ACROSS, Bitmap.Config.ARGB_8888)
    withTimeoutOrNull(LONGEST_MS) { while (!hasPicture(copy(surface, small), small)) delay(EVERY_MS) }
}

/** What [PixelCopy] answered is a picture; or it can't tell, and then there's nothing to wait for. */
internal fun hasPicture(answer: Int, small: Bitmap): Boolean = when (answer) {
    PixelCopy.SUCCESS -> (0 until small.width * small.height).any { (small.getPixel(it % small.width, it / small.width) and 0xFFFFFF) != 0 }
    PixelCopy.ERROR_SOURCE_NO_DATA, PixelCopy.ERROR_TIMEOUT -> false
    else -> true
}

private suspend fun copy(surface: Surface, into: Bitmap): Int = suspendCancellableCoroutine { answer ->
    // Throws once the surface is gone.
    runCatching { PixelCopy.request(surface, into, { answer.resume(it) }, Handler(Looper.getMainLooper())) }.onFailure { answer.resume(PixelCopy.ERROR_SOURCE_INVALID) }
}

private const val ACROSS = 8
private const val EVERY_MS = 80L
/** A map that's black all over isn't waited for longer than this. */
private const val LONGEST_MS = 4_000L
private const val FADE_MS = 260
