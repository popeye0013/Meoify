package com.meoify.music.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.graphics.ColorUtils
import androidx.core.view.WindowCompat
import com.meoify.music.data.model.AppSettings
import com.meoify.music.data.model.ThemeMode
import com.meoify.music.data.model.ThemePreset
import com.meoify.music.ui.navigation.LocalPlayerState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Transparent, luminance-aware system bar treatment. */
@Composable
private fun MeoifyStatusBarStyle(color: Color) {
    val view = LocalView.current
    if (view.isInEditMode) return
    val darkIcons = ColorUtils.calculateLuminance(color.toArgb()) > 0.55
    SideEffect {
        val window = view.context.findActivity()?.window ?: return@SideEffect
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        WindowCompat.getInsetsController(window, view).run {
            isAppearanceLightStatusBars = darkIcons
            isAppearanceLightNavigationBars = darkIcons
        }
    }
}

private val FallbackLightScheme = lightColorScheme(
    primary = Crimson,
    secondary = AccentTeal,
    tertiary = AccentPurple,
)

private val FallbackDarkScheme = darkColorScheme(
    primary = Crimson,
    secondary = AccentPink,
    tertiary = AccentOrange,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MeoifyTheme(
    settings: AppSettings,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (settings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    val context = LocalContext.current
    val player = LocalPlayerState.current
    var albumSeed by remember { mutableStateOf<Color?>(null) }
    val artUrl = player.track?.thumbnailUrl
    LaunchedEffect(settings.useAlbumArtTheme, artUrl, darkTheme) {
        albumSeed = if (settings.useAlbumArtTheme && !artUrl.isNullOrBlank()) {
            ArtworkColorCache.extract(artUrl, artUrl)
        } else null
    }
    val colorScheme = remember(
        context,
        settings.themePreset,
        settings.useAlbumArtTheme,
        settings.monochromeTheme,
        albumSeed,
        darkTheme,
        settings.pureBlack,
    ) {
        val fallback = if (darkTheme) FallbackDarkScheme else FallbackLightScheme
        val generated = when {
            settings.useAlbumArtTheme && albumSeed != null -> runCatching {
                dynamicColorScheme(albumSeed!!, darkTheme, PaletteStyle.TONAL_SPOT)
            }.getOrDefault(fallback)

            settings.themePreset == ThemePreset.DYNAMIC &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> runCatching {
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }.getOrDefault(fallback)

            settings.themePreset.seedArgb != null -> runCatching {
                dynamicColorScheme(Color(settings.themePreset.seedArgb!!.toInt()), darkTheme)
            }.getOrDefault(fallback)

            else -> fallback
        }
        val themed = if (settings.monochromeTheme) generated.monochrome() else generated
        if (darkTheme && settings.pureBlack) themed.amoled() else themed
    }

    MeoifyStatusBarStyle(color = colorScheme.background)

    val activeFontFamily = when (settings.appFont) {
        com.meoify.music.data.model.AppFont.GOOGLE_SANS_FLEX -> GoogleSansFlex
        com.meoify.music.data.model.AppFont.GOOGLE_SANS_ROUNDED -> GoogleSansRounded
    }
    MaterialTheme(
        colorScheme = colorScheme,
        motionScheme = MotionScheme.expressive(),
        typography = typographyFor(settings.appFont),
        shapes = MeoifyShapes,
    ) {
        CompositionLocalProvider(
            LocalTextStyle provides LocalTextStyle.current.copy(fontFamily = activeFontFamily),
            content = content,
        )
    }
}

/** Keeps the palette but uses true black surfaces for OLED screens. */
private fun ColorScheme.amoled() = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceDim = Color.Black,
    surfaceBright = Color(0xFF1C1C20),
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0A0A0C),
    surfaceContainer = Color(0xFF101013),
    surfaceContainerHigh = Color(0xFF161619),
    surfaceContainerHighest = Color(0xFF1D1D21),
)

/** Converts a color scheme to balanced grayscale while keeping contrast intact. */
private fun Color.toGrayscale(): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(toArgb(), hsl)
    hsl[1] = 0f
    return Color(ColorUtils.HSLToColor(hsl)).copy(alpha = alpha)
}

private fun ColorScheme.monochrome() = copy(
    primary = primary.toGrayscale(),
    onPrimary = onPrimary.toGrayscale(),
    primaryContainer = primaryContainer.toGrayscale(),
    onPrimaryContainer = onPrimaryContainer.toGrayscale(),
    inversePrimary = inversePrimary.toGrayscale(),
    secondary = secondary.toGrayscale(),
    onSecondary = onSecondary.toGrayscale(),
    secondaryContainer = secondaryContainer.toGrayscale(),
    onSecondaryContainer = onSecondaryContainer.toGrayscale(),
    tertiary = tertiary.toGrayscale(),
    onTertiary = onTertiary.toGrayscale(),
    tertiaryContainer = tertiaryContainer.toGrayscale(),
    onTertiaryContainer = onTertiaryContainer.toGrayscale(),
    background = background.toGrayscale(),
    onBackground = onBackground.toGrayscale(),
    surface = surface.toGrayscale(),
    onSurface = onSurface.toGrayscale(),
    surfaceVariant = surfaceVariant.toGrayscale(),
    onSurfaceVariant = onSurfaceVariant.toGrayscale(),
    surfaceTint = surfaceTint.toGrayscale(),
    inverseSurface = inverseSurface.toGrayscale(),
    inverseOnSurface = inverseOnSurface.toGrayscale(),
    outline = outline.toGrayscale(),
    outlineVariant = outlineVariant.toGrayscale(),
    surfaceBright = surfaceBright.toGrayscale(),
    surfaceDim = surfaceDim.toGrayscale(),
    surfaceContainerLowest = surfaceContainerLowest.toGrayscale(),
    surfaceContainerLow = surfaceContainerLow.toGrayscale(),
    surfaceContainer = surfaceContainer.toGrayscale(),
    surfaceContainerHigh = surfaceContainerHigh.toGrayscale(),
    surfaceContainerHighest = surfaceContainerHighest.toGrayscale(),
)
