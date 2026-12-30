package app.darb.car.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.darb.car.ui.cockpit.Alexandria
import app.darb.car.ui.cockpit.Look
import net.prototux.aare.R
import net.prototux.aare.ui.theme.CarColors
import net.prototux.aare.ui.theme.CarDimens
import net.prototux.aare.ui.theme.CarThemeSpec

/*
 * The cockpit's two looks, for what lies beside its rail: lists, players and settings. Its home
 * screen is dressed by `Look`. Behind a page is the look's plate, blurred and under a veil; the
 * backdrops here are the colours measured there (the middle one, then the lightest and the darkest),
 * so that the contrast test reads what a driver would. The first is also what glass is made solid with
 * over a live map (OverMap): the City's by night is the colour of the rail there.
 */

private fun white(alpha: Float) = Color.White.copy(alpha = alpha)

private fun type(size: Int, line: Int, weight: FontWeight) = TextStyle(
    fontFamily = Alexandria, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None), platformStyle = PlatformTextStyle(includeFontPadding = false),
)

/** AARE's scale, a little smaller: Alexandria's letters are wide. */
private val CockpitTypography = Typography(
    displaySmall = type(40, 56, FontWeight.Bold),
    headlineMedium = type(30, 42, FontWeight.Bold),
    headlineSmall = type(26, 37, FontWeight.Bold),
    titleLarge = type(24, 34, FontWeight.SemiBold),
    titleMedium = type(22, 31, FontWeight.SemiBold),
    titleSmall = type(18, 26, FontWeight.SemiBold),
    bodyLarge = type(21, 30, FontWeight.Medium),
    bodyMedium = type(19, 27, FontWeight.Normal),
    bodySmall = type(16, 23, FontWeight.Normal),
    labelLarge = type(19, 27, FontWeight.Medium),
    labelMedium = type(16, 23, FontWeight.Medium),
    labelSmall = type(13, 19, FontWeight.Medium),
)

/** A town by the water: cards of smoked glass over its evening, of white glass over its morning. */
val DarbCityTheme: CarThemeSpec = CarThemeSpec(
    id = Look.CITY,
    name = "City",
    nameRes = R.string.darb_theme_city,
    nightBackdrop = listOf(Color(0xFF1B1431), Color(0xFF2D1825), Color(0xFF4E282C), Color(0xFF453C42), Color(0xFF0B0712)),
    dayBackdrop = listOf(Color(0xFFDEE4F0), Color(0xFFB1C4E1), Color(0xFFF5F7FB)),
    night = darkColorScheme(
        primary = Color(0xFFFFB27A),
        onPrimary = Color(0xFF1A1030),
        primaryContainer = white(.24f),
        onPrimaryContainer = Color.White,
        secondary = Color(0xFFCFCAE4),
        onSecondary = Color(0xFF1A1030),
        secondaryContainer = white(.16f),
        onSecondaryContainer = Color.White,
        tertiary = Color(0xFFFFD9A8),
        onTertiary = Color(0xFF2B1600),
        background = Color.Transparent,
        onBackground = Color.White,
        surface = white(.10f),
        onSurface = Color.White,
        surfaceVariant = white(.14f),
        onSurfaceVariant = Color(0xFFDAD5E8),
        surfaceContainerLowest = Color.Transparent,
        surfaceContainerLow = white(.07f),
        surfaceContainer = white(.09f),
        surfaceContainerHigh = white(.14f),
        surfaceContainerHighest = Color(0xFF392D47), // solid: it can lie on a live map
        outline = white(.30f),
        outlineVariant = white(.15f),
        error = Color(0xFFFF8A80),
    ),
    day = lightColorScheme(
        primary = Color(0xFFB92A16),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFFD9CC),
        onPrimaryContainer = Color(0xFF5A1206),
        secondary = Color(0xFF453E66),
        onSecondary = Color.White,
        secondaryContainer = white(.74f),
        onSecondaryContainer = Color(0xFF17132E),
        tertiary = Color(0xFF7A3A00),
        onTertiary = Color.White,
        background = Color.Transparent,
        onBackground = Color(0xFF17132E),
        surface = white(.55f),
        onSurface = Color(0xFF17132E),
        surfaceVariant = white(.62f),
        onSurfaceVariant = Color(0xFF3B3558),
        surfaceContainerLowest = Color.Transparent,
        surfaceContainerLow = white(.46f),
        surfaceContainer = white(.58f),
        surfaceContainerHigh = white(.74f),
        surfaceContainerHighest = Color(0xFFF3F5FB),
        outline = white(.92f),
        outlineVariant = white(.66f),
        error = Color(0xFFB3141E),
    ),
    nightColors = CarColors(
        accept = Color(0xFF1F7A3E), decline = Color(0xFFC62836), onCall = Color.White,
        red = Color(0xFFFF8A80), green = Color(0xFF86E3A8), blue = Color(0xFF9CC8FF), yellow = Color(0xFFFFD98A), inkOnLight = Color(0xFF17132E),
        turn = Color(0xFFCB3524), onTurn = Color.White,
    ),
    dayColors = CarColors(
        accept = Color(0xFF1F7A3E), decline = Color(0xFFC62836), onCall = Color.White,
        red = Color(0xFFB3141E), green = Color(0xFF12613A), blue = Color(0xFF1B4FB8), yellow = Color(0xFF7A5200), inkOnLight = Color(0xFF17132E),
        turn = Color(0xFFC63423), onTurn = Color.White,
    ),
    typography = CockpitTypography,
    shapes = Shapes(
        extraSmall = RoundedCornerShape(8.dp),
        small = RoundedCornerShape(14.dp),
        medium = RoundedCornerShape(18.dp),
        large = RoundedCornerShape(24.dp),
        extraLarge = RoundedCornerShape(30.dp),
    ),
    appIcon = RoundedCornerShape(32),
    dimens = CarDimens(cardRadius = 24.dp),
    ownAccent = true,
    cardBorder = 1.dp,
)

/** Brushed metal and amber light, by night and in daylight. */
val DarbTitaniumTheme: CarThemeSpec = CarThemeSpec(
    id = Look.TITANIUM,
    name = "Titanium",
    nameRes = R.string.darb_theme_titanium,
    nightBackdrop = listOf(Color(0xFF17181B), Color(0xFF3F4142), Color(0xFF0A0B0D)),
    dayBackdrop = listOf(Color(0xFFD1D4DC), Color(0xFFAEB1B8), Color(0xFFF1F2F4)),
    night = darkColorScheme(
        primary = Color(0xFFFFA23C),
        onPrimary = Color(0xFF1A0D02),
        primaryContainer = Color(0xFF34383F),
        onPrimaryContainer = Color(0xFFFFB45C),
        secondary = Color(0xFFC4C9D2),
        onSecondary = Color(0xFF14161A),
        secondaryContainer = Color(0xFF2A2D33),
        onSecondaryContainer = Color(0xFFF4F5F7),
        tertiary = Color(0xFFFFC98A),
        onTertiary = Color(0xFF2B1600),
        background = Color.Transparent,
        onBackground = Color(0xFFF4F5F7),
        surface = Color(0xFF14161A),
        onSurface = Color(0xFFF4F5F7),
        surfaceVariant = Color(0xFF22252A),
        onSurfaceVariant = Color(0xFFBFC4CD),
        surfaceContainerLowest = Color.Transparent,
        surfaceContainerLow = Color(0xFF101215),
        surfaceContainer = Color(0xFF16181C),
        surfaceContainerHigh = Color(0xFF212429),
        surfaceContainerHighest = Color(0xFF25282E),
        outline = white(.24f),
        outlineVariant = white(.12f),
        error = Color(0xFFFF8A80),
    ),
    day = lightColorScheme(
        primary = Color(0xFFAD4500),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFFDFBD),
        onPrimaryContainer = Color(0xFF4A1D00),
        secondary = Color(0xFF454B54),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFDDE1E7),
        onSecondaryContainer = Color(0xFF14171C),
        tertiary = Color(0xFF6B4A00),
        onTertiary = Color.White,
        background = Color.Transparent,
        onBackground = Color(0xFF14171C),
        surface = Color(0xFFF3F5F8),
        onSurface = Color(0xFF14171C),
        surfaceVariant = Color(0xFFE3E6EB),
        onSurfaceVariant = Color(0xFF3A4048),
        surfaceContainerLowest = Color.Transparent,
        surfaceContainerLow = Color(0xFFE9ECF0),
        surfaceContainer = Color(0xFFF1F3F6),
        surfaceContainerHigh = Color(0xFFE2E6EB),
        surfaceContainerHighest = Color(0xFFF7F8FA),
        outline = Color(0xFF9AA1AB),
        outlineVariant = Color(0xFFC3C8D0),
        error = Color(0xFFB3141E),
    ),
    nightColors = CarColors(
        accept = Color(0xFF1F7A3E), decline = Color(0xFFC62836), onCall = Color.White,
        red = Color(0xFFFF8A80), green = Color(0xFF86DDA0), blue = Color(0xFF9CC4F5), yellow = Color(0xFFFFCF7A), inkOnLight = Color(0xFF14171C),
        turn = Color(0xFF1E2126), onTurn = Color(0xFFFFB45C),
    ),
    dayColors = CarColors(
        accept = Color(0xFF1F7A3E), decline = Color(0xFFC62836), onCall = Color.White,
        red = Color(0xFFA5121B), green = Color(0xFF0F5733), blue = Color(0xFF17459F), yellow = Color(0xFF6E4900), inkOnLight = Color(0xFF14171C),
        turn = Color(0xFF1E2126), onTurn = Color(0xFFFFB45C),
    ),
    typography = CockpitTypography,
    shapes = Shapes(
        extraSmall = RoundedCornerShape(6.dp),
        small = RoundedCornerShape(10.dp),
        medium = RoundedCornerShape(13.dp),
        large = RoundedCornerShape(18.dp),
        extraLarge = RoundedCornerShape(20.dp),
    ),
    appIcon = RoundedCornerShape(26),
    dimens = CarDimens(cardRadius = 18.dp),
    ownAccent = true,
    cardBorder = 1.dp,
)
