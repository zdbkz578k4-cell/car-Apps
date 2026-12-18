package com.adab.arabic.ui

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

@Immutable
data class AdabThemeSpec(
    val id: String,
    val name: String,
    val group: String,
    val isLight: Boolean,
    val background: Color,
    val navBackground: Color,
    val cardSurface: Color,
    val activeCardSurface: Color,
    val border: Color,
    val primary: Color,
    val onPrimary: Color,
    val playerSurface: Color,
    val playerSecondarySurface: Color,
    val onPlayer: Color,
    val onPlayerMuted: Color,
    val playerAccent: Color,
    val onPlayerAccent: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val chipSelectedBg: Color,
    val chipSelectedText: Color
) {
    val statusBarArgb: Int get() = background.toArgb()
    val navBarArgb: Int get() = navBackground.toArgb()
}

object AdabThemes {
    private const val PREF_NAME = "adab_prefs"
    private const val KEY_THEME_ID = "selected_theme_id"

    val all: List<AdabThemeSpec> = listOf(
        // Classic
        AdabThemeSpec(
            id = "emerald_gold",
            name = "الزمردي والذهب العتيق",
            group = "كلاسيكي",
            isLight = false,
            background = Color(0xFF000000),
            navBackground = Color(0xFF090B0A),
            cardSurface = Color(0xFF111413),
            activeCardSurface = Color(0xFF12211B),
            border = Color(0xFF212825),
            primary = Color(0xFFD4AF37),
            onPrimary = Color(0xFF000000),
            playerSurface = Color(0xFF0F4C3A),
            playerSecondarySurface = Color(0xFF0A2E23),
            onPlayer = Color(0xFFFFFFFF),
            onPlayerMuted = Color(0xFFD0DDD7),
            playerAccent = Color(0xFFD4AF37),
            onPlayerAccent = Color(0xFF000000),
            textPrimary = Color(0xFFFFFFFF),
            textMuted = Color(0xFF9EA6A2),
            chipSelectedBg = Color(0xFF0A2E23),
            chipSelectedText = Color(0xFFD4AF37)
        ),
        // Royal 1
        AdabThemeSpec(
            id = "royal_navy_silver",
            name = "الأزرق الليلي والفضّي",
            group = "ملكي",
            isLight = false,
            background = Color(0xFF000000),
            navBackground = Color(0xFF080C12),
            cardSurface = Color(0xFF0F141C),
            activeCardSurface = Color(0xFF121E33),
            border = Color(0xFF222D3D),
            primary = Color(0xFFC9D1DC),
            onPrimary = Color(0xFF0A1220),
            playerSurface = Color(0xFF162B4D),
            playerSecondarySurface = Color(0xFF0D1B32),
            onPlayer = Color(0xFFFFFFFF),
            onPlayerMuted = Color(0xFFC6D0DE),
            playerAccent = Color(0xFFC9D1DC),
            onPlayerAccent = Color(0xFF0E1A2E),
            textPrimary = Color(0xFFF3F6FA),
            textMuted = Color(0xFF95A2B5),
            chipSelectedBg = Color(0xFF162B4D),
            chipSelectedText = Color(0xFFE6ECF5)
        ),
        // Royal 2
        AdabThemeSpec(
            id = "andalusian_burgundy",
            name = "العنّابي الأندلسي والشمبانيا",
            group = "ملكي",
            isLight = false,
            background = Color(0xFF000000),
            navBackground = Color(0xFF0C080A),
            cardSurface = Color(0xFF161013),
            activeCardSurface = Color(0xFF26121A),
            border = Color(0xFF2F2127),
            primary = Color(0xFFD8C3A5),
            onPrimary = Color(0xFF1F0C12),
            playerSurface = Color(0xFF4A1424),
            playerSecondarySurface = Color(0xFF2F0C17),
            onPlayer = Color(0xFFFFFFFF),
            onPlayerMuted = Color(0xFFE2D3CA),
            playerAccent = Color(0xFFD8C3A5),
            onPlayerAccent = Color(0xFF2D0B16),
            textPrimary = Color(0xFFFAF5F0),
            textMuted = Color(0xFFA9979B),
            chipSelectedBg = Color(0xFF4A1424),
            chipSelectedText = Color(0xFFF0E0C8)
        ),
        // Royal 3
        AdabThemeSpec(
            id = "imperial_aubergine",
            name = "الباذنجاني الإمبراطوري واللؤلؤي",
            group = "ملكي",
            isLight = false,
            background = Color(0xFF000000),
            navBackground = Color(0xFF0A080D),
            cardSurface = Color(0xFF131018),
            activeCardSurface = Color(0xFF21162E),
            border = Color(0xFF2C2338),
            primary = Color(0xFFE2DCE8),
            onPrimary = Color(0xFF1B1026),
            playerSurface = Color(0xFF2D1B3D),
            playerSecondarySurface = Color(0xFF1C1028),
            onPlayer = Color(0xFFFFFFFF),
            onPlayerMuted = Color(0xFFD5CDE0),
            playerAccent = Color(0xFFE2DCE8),
            onPlayerAccent = Color(0xFF1F122B),
            textPrimary = Color(0xFFF7F4FA),
            textMuted = Color(0xFF9E94AA),
            chipSelectedBg = Color(0xFF2D1B3D),
            chipSelectedText = Color(0xFFF0EAF5)
        ),
        // Royal 4
        AdabThemeSpec(
            id = "charcoal_copper",
            name = "الفحمي الملكي والنحاس المطفي",
            group = "ملكي",
            isLight = false,
            background = Color(0xFF000000),
            navBackground = Color(0xFF0A0A0B),
            cardSurface = Color(0xFF121212),
            activeCardSurface = Color(0xFF1E1C1A),
            border = Color(0xFF2A2B2E),
            primary = Color(0xFFB88663),
            onPrimary = Color(0xFF120D0A),
            playerSurface = Color(0xFF23272D),
            playerSecondarySurface = Color(0xFF17191D),
            onPlayer = Color(0xFFFFFFFF),
            onPlayerMuted = Color(0xFFCACCCF),
            playerAccent = Color(0xFFB88663),
            onPlayerAccent = Color(0xFF120D0A),
            textPrimary = Color(0xFFF5F3F0),
            textMuted = Color(0xFF9A9A9C),
            chipSelectedBg = Color(0xFF23272D),
            chipSelectedText = Color(0xFFD9AE8F)
        ),
        // Bold 1
        AdabThemeSpec(
            id = "brutalist_vermilion",
            name = "القرمزي المتحفي وحبر الكربون",
            group = "جريء",
            isLight = true,
            background = Color(0xFFF5F2EB),
            navBackground = Color(0xFFF5F2EB),
            cardSurface = Color(0xFFFFFFFF),
            activeCardSurface = Color(0xFFFDF0ED),
            border = Color(0xFF0B0B0C),
            primary = Color(0xFFE03A24),
            onPrimary = Color(0xFFFFFFFF),
            playerSurface = Color(0xFFE03A24),
            playerSecondarySurface = Color(0xFFC22E1A),
            onPlayer = Color(0xFFFFFFFF),
            onPlayerMuted = Color(0xFFFBE1DC),
            playerAccent = Color(0xFF0B0B0C),
            onPlayerAccent = Color(0xFFFFFFFF),
            textPrimary = Color(0xFF0B0B0C),
            textMuted = Color(0xFF4F4D49),
            chipSelectedBg = Color(0xFFE03A24),
            chipSelectedText = Color(0xFFFFFFFF)
        ),
        // Bold 2
        AdabThemeSpec(
            id = "electric_saffron",
            name = "الزعفران الكهربائي والفحم",
            group = "جريء",
            isLight = false,
            background = Color(0xFF09090B),
            navBackground = Color(0xFF09090B),
            cardSurface = Color(0xFF141418),
            activeCardSurface = Color(0xFF241E0A),
            border = Color(0xFF27272D),
            primary = Color(0xFFFFB800),
            onPrimary = Color(0xFF09090B),
            playerSurface = Color(0xFFFFB800),
            playerSecondarySurface = Color(0xFFD99B00),
            onPlayer = Color(0xFF09090B),
            onPlayerMuted = Color(0xFF2C2306),
            playerAccent = Color(0xFF09090B),
            onPlayerAccent = Color(0xFFFFB800),
            textPrimary = Color(0xFFFFFFFF),
            textMuted = Color(0xFFA1A1AA),
            chipSelectedBg = Color(0xFFFFB800),
            chipSelectedText = Color(0xFF09090B)
        ),
        // Bold 3
        AdabThemeSpec(
            id = "cobalt_chalk",
            name = "اللازوردي الكوبالت والطباشيري",
            group = "جريء",
            isLight = true,
            background = Color(0xFFF7F7F5),
            navBackground = Color(0xFFFFFFFF),
            cardSurface = Color(0xFFFFFFFF),
            activeCardSurface = Color(0xFFEEF2FF),
            border = Color(0xFFCBD2DF),
            primary = Color(0xFF0038FF),
            onPrimary = Color(0xFFFFFFFF),
            playerSurface = Color(0xFF0038FF),
            playerSecondarySurface = Color(0xFF002BD1),
            onPlayer = Color(0xFFFFFFFF),
            onPlayerMuted = Color(0xFFDCE4FF),
            playerAccent = Color(0xFFFFFFFF),
            onPlayerAccent = Color(0xFF0038FF),
            textPrimary = Color(0xFF0E1420),
            textMuted = Color(0xFF535D70),
            chipSelectedBg = Color(0xFF0038FF),
            chipSelectedText = Color(0xFFFFFFFF)
        ),
        // Bold 4
        AdabThemeSpec(
            id = "desert_terracotta",
            name = "التيراكوتا الصحراوية والبازلت",
            group = "جريء",
            isLight = false,
            background = Color(0xFF120E0D),
            navBackground = Color(0xFF0E0B0A),
            cardSurface = Color(0xFF1C1614),
            activeCardSurface = Color(0xFF2E1A14),
            border = Color(0xFF332622),
            primary = Color(0xFFD95D39),
            onPrimary = Color(0xFFFFFFFF),
            playerSurface = Color(0xFFD95D39),
            playerSecondarySurface = Color(0xFFB54829),
            onPlayer = Color(0xFFFFFFFF),
            onPlayerMuted = Color(0xFFF6DDD5),
            playerAccent = Color(0xFF120E0D),
            onPlayerAccent = Color(0xFFEDE3D5),
            textPrimary = Color(0xFFEDE3D5),
            textMuted = Color(0xFFA8998B),
            chipSelectedBg = Color(0xFFD95D39),
            chipSelectedText = Color(0xFFFFFFFF)
        )
    )

    val defaultTheme: AdabThemeSpec = all.first()

    fun byId(id: String?): AdabThemeSpec =
        all.firstOrNull { it.id == id } ?: defaultTheme

    fun loadSavedThemeId(context: Context): String =
        context.applicationContext
            .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_THEME_ID, defaultTheme.id) ?: defaultTheme.id

    fun saveThemeId(context: Context, id: String) {
        context.applicationContext
            .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME_ID, id)
            .apply()
    }
}

val LocalAdabTheme = staticCompositionLocalOf { AdabThemes.defaultTheme }
