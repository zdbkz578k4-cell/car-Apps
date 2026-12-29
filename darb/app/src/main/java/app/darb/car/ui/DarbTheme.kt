package app.darb.car.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.prototux.aare.R
import net.prototux.aare.ui.theme.CarColors
import net.prototux.aare.ui.theme.CarDimens
import net.prototux.aare.ui.theme.CarThemeSpec

/** The signs' lettering, Arabic and Latin: Noto Kufi Arabic (SIL Open Font License 1.1), with a lower line (tools/darb_fonts.py). */
val SignFont = FontFamily(
    Font(R.font.darb_kufi_semibold, FontWeight.SemiBold),
    Font(R.font.darb_kufi_extrabold, FontWeight.ExtraBold),
)

/** Big numbers, the clock and the speed: Overpass, drawn after road-sign lettering (SIL Open Font License 1.1). Its line is made for digits. */
val DigitFont = FontFamily(
    Font(R.font.darb_overpass_bold, FontWeight.Bold),
    Font(R.font.darb_overpass_black, FontWeight.Black),
)

private fun kufi(size: Int, line: Int, weight: FontWeight) =
    TextStyle(fontFamily = SignFont, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight)

/** A little smaller than AARE's scale: at the same size, Kufi letters look bigger than Roboto's. */
private val DarbTypography = Typography(
    displaySmall = kufi(40, 58, FontWeight.ExtraBold),
    headlineMedium = kufi(30, 44, FontWeight.ExtraBold),
    headlineSmall = kufi(26, 38, FontWeight.ExtraBold),
    titleLarge = kufi(24, 36, FontWeight.ExtraBold),
    titleMedium = kufi(22, 33, FontWeight.SemiBold),
    titleSmall = kufi(18, 27, FontWeight.SemiBold),
    bodyLarge = kufi(21, 32, FontWeight.SemiBold),
    bodyMedium = kufi(19, 29, FontWeight.SemiBold),
    bodySmall = kufi(16, 25, FontWeight.SemiBold),
    labelLarge = kufi(19, 29, FontWeight.SemiBold),
    labelMedium = kufi(16, 24, FontWeight.SemiBold),
    labelSmall = kufi(13, 20, FontWeight.SemiBold),
)

/**
 * Darb's look: road signs. Asphalt and lane amber at night, white signs and motorway blue by day.
 * The home screen's own signs ([RoadShell]) keep their colours in both; these are for the lists,
 * players and settings around them.
 */
val DarbTheme: CarThemeSpec = CarThemeSpec(
    id = "darb",
    name = "Darb",
    nameRes = R.string.darb_theme,
    night = darkColorScheme(
        primary = Color(0xFFF2B705), // lane amber
        onPrimary = Color(0xFF14171A),
        primaryContainer = Color(0xFF0A4F9E), // motorway blue
        onPrimaryContainer = Color.White,
        secondary = Color(0xFFAEB9C1),
        onSecondary = Color(0xFF14171A),
        secondaryContainer = Color(0xFF2B353D),
        onSecondaryContainer = Color(0xFFEEF1F3),
        tertiary = Color(0xFF5CC79B),
        onTertiary = Color(0xFF06251A),
        tertiaryContainer = Color(0xFF0B4A36),
        onTertiaryContainer = Color(0xFFD3EEE2),
        background = Color(0xFF14191E), // asphalt
        onBackground = Color(0xFFF1F3F4),
        surface = Color(0xFF14191E),
        onSurface = Color(0xFFF1F3F4),
        surfaceVariant = Color(0xFF273038),
        onSurfaceVariant = Color(0xFFB9C3CA),
        surfaceContainerLowest = Color(0xFF0D1114),
        surfaceContainerLow = Color(0xFF192026),
        surfaceContainer = Color(0xFF1E252B),
        surfaceContainerHigh = Color(0xFF273038),
        surfaceContainerHighest = Color(0xFF313C45),
        outline = Color(0xFF6B757D),
        outlineVariant = Color(0xFF36414A),
        error = Color(0xFFFF8A80),
    ),
    day = lightColorScheme(
        primary = Color(0xFF0A4F9E),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFCFE1F7),
        onPrimaryContainer = Color(0xFF062F60),
        secondary = Color(0xFF4A5358),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFDDE4E6),
        onSecondaryContainer = Color(0xFF14171A),
        tertiary = Color(0xFF00613F),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFCDE6DB),
        onTertiaryContainer = Color(0xFF00351F),
        background = Color(0xFFF3F5F4),
        onBackground = Color(0xFF14171A),
        surface = Color(0xFFF7F7F3), // a white sign
        onSurface = Color(0xFF14171A),
        surfaceVariant = Color(0xFFDFE4E4),
        onSurfaceVariant = Color(0xFF434C51),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFEDF0EF),
        surfaceContainer = Color(0xFFE6EAEA),
        surfaceContainerHigh = Color(0xFFDEE3E3),
        surfaceContainerHighest = Color(0xFFD5DBDC),
        outline = Color(0xFF6D777F),
        outlineVariant = Color(0xFFBFC7CA),
        error = Color(0xFFB3261E),
    ),
    nightColors = CarColors(
        accept = Color(0xFF00754C), // a guide sign's green
        decline = Color(0xFFC62828),
        onCall = Color.White,
        red = Color(0xFFFF7A70),
        green = Color(0xFF5CC79B),
        blue = Color(0xFF7FB2F0),
        yellow = Color(0xFFF2B705),
        inkOnLight = Color(0xFF14171A),
    ),
    dayColors = CarColors(
        accept = Color(0xFF00754C),
        decline = Color(0xFFC62828),
        onCall = Color.White,
        red = Color(0xFFC62828),
        green = Color(0xFF00754C),
        blue = Color(0xFF0A4F9E),
        yellow = Color(0xFF8A6400),
        inkOnLight = Color(0xFF14171A),
    ),
    typography = DarbTypography,
    // A road sign's corners: rounded, never a pill.
    shapes = Shapes(
        extraSmall = RoundedCornerShape(4.dp),
        small = RoundedCornerShape(10.dp),
        medium = RoundedCornerShape(12.dp),
        large = RoundedCornerShape(16.dp),
        extraLarge = RoundedCornerShape(18.dp),
    ),
    appIcon = RoundedCornerShape(22),
    dimens = CarDimens(cardRadius = 16.dp),
)
