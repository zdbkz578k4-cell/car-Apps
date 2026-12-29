package app.darb.car.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

/**
 * A player's buttons and its bar run the same way in every language, like the recording they stand
 * for: back is on the left and its arrow points there. Mirrored with the text around them, "previous"
 * and "next" would point at each other.
 */
@Composable
internal fun LeftToRight(content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr, content = content)
