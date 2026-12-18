package com.adab.arabic.ui

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/** ألوان «المخطوطة»: ورق عتيق وحبر بالنهار، وحبر يصير ورقًا بالليل. */
@Immutable
data class Ms(
    val dark: Boolean,
    val paper: Color,
    val paperDeep: Color,
    val ink: Color,
    val inkSoft: Color,
    val muted: Color,
    val rubric: Color,
    val rule: Color,
    val leader: Color,
    val mark: Color,
    val solid: Color,
    val onSolid: Color,
    val onSolidMuted: Color
) {
    val argb: Int get() = paper.toArgb()
}

val PaperMs = Ms(
    dark = false,
    paper = Color(0xFFF3EBD7),
    paperDeep = Color(0xFFEADFC4),
    ink = Color(0xFF1E1A14),
    inkSoft = Color(0xFF3A3328),
    muted = Color(0xFF6B5F4C),
    rubric = Color(0xFF9E2B1F),
    rule = Color(0xFFC9B993),
    leader = Color(0xFFAE9E7C),
    mark = Color(0xFFEBD8C2),
    solid = Color(0xFF1E1A14),
    onSolid = Color(0xFFF3EBD7),
    onSolidMuted = Color(0xFFB9AD95)
)

val InkMs = Ms(
    dark = true,
    paper = Color(0xFF17140F),
    paperDeep = Color(0xFF110F0B),
    ink = Color(0xFFEDE3CC),
    inkSoft = Color(0xFFD3C7AE),
    muted = Color(0xFF9F937C),
    rubric = Color(0xFFE2826A),
    rule = Color(0xFF3B342A),
    leader = Color(0xFF574E40),
    mark = Color(0xFF2A211A),
    solid = Color(0xFFEDE3CC),
    onSolid = Color(0xFF17140F),
    onSolidMuted = Color(0xFF5E5545)
)

val LocalMs = staticCompositionLocalOf { PaperMs }

/** واجهة الألوان القديمة، تُشتق الآن من المخطوطة (يستعملها حوار التحديث). */
@Immutable
data class AdabThemeSpec(
    val isLight: Boolean,
    val background: Color,
    val cardSurface: Color,
    val border: Color,
    val primary: Color,
    val onPrimary: Color,
    val textPrimary: Color,
    val textMuted: Color
)

fun Ms.toSpec() = AdabThemeSpec(
    isLight = !dark,
    background = paper,
    cardSurface = paper,
    border = rule,
    primary = rubric,
    onPrimary = onSolid,
    textPrimary = ink,
    textMuted = muted
)

object AdabThemes {
    const val MODE_AUTO = "auto"
    const val MODE_PAPER = "paper"
    const val MODE_INK = "ink"

    private const val PREF_NAME = "adab_prefs"
    private const val KEY_MODE = "manuscript_mode"

    fun loadMode(context: Context): String =
        context.applicationContext
            .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_MODE, MODE_AUTO)
            ?.takeIf { it == MODE_PAPER || it == MODE_INK } ?: MODE_AUTO

    fun saveMode(context: Context, mode: String) {
        context.applicationContext
            .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MODE, mode)
            .apply()
    }

    fun resolve(mode: String, systemDark: Boolean): Ms = when (mode) {
        MODE_PAPER -> PaperMs
        MODE_INK -> InkMs
        else -> if (systemDark) InkMs else PaperMs
    }
}

val LocalAdabTheme = staticCompositionLocalOf { PaperMs.toSpec() }
