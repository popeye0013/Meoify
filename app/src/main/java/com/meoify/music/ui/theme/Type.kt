package com.meoify.music.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.meoify.music.R
import com.meoify.music.data.model.AppFont

val GoogleSansFlex = FontFamily(
    Font(R.font.google_sans_flex_400, FontWeight.Normal),
    Font(R.font.google_sans_flex_500, FontWeight.Medium),
    Font(R.font.google_sans_flex_600, FontWeight.SemiBold),
    Font(R.font.google_sans_flex_700, FontWeight.Bold),
    Font(R.font.google_sans_flex_800, FontWeight.ExtraBold),
    Font(R.font.google_sans_flex_900, FontWeight.Black),
)

/**
 * Rounded Pixel-style fallback family until dedicated Google Sans Rounded `.ttf`
 * font files are placed in `res/font/`. Slightly wider letter spacing + rounder
 * system sans-serif fallback distinguishes it visually from Google Sans Flex.
 */
val GoogleSansRounded = FontFamily.SansSerif

fun typographyFor(font: AppFont): Typography {
    val family = when (font) {
        AppFont.GOOGLE_SANS_FLEX -> GoogleSansFlex
        AppFont.GOOGLE_SANS_ROUNDED -> GoogleSansRounded
    }
    val extraTracking = if (font == AppFont.GOOGLE_SANS_ROUNDED) 0.15f else 0f
    return Typography(
        displayLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.ExtraBold, fontSize = 52.sp, lineHeight = 56.sp, letterSpacing = (-2f + extraTracking).sp),
        displayMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.ExtraBold, fontSize = 44.sp, lineHeight = 48.sp, letterSpacing = (-1.5f + extraTracking).sp),
        displaySmall = TextStyle(fontFamily = family, fontWeight = FontWeight.ExtraBold, fontSize = 36.sp, lineHeight = 40.sp, letterSpacing = (-1f + extraTracking).sp),
        headlineLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.ExtraBold, fontSize = 32.sp, lineHeight = 36.sp, letterSpacing = (-0.8f + extraTracking).sp),
        headlineMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 32.sp, letterSpacing = (-0.6f + extraTracking).sp),
        headlineSmall = TextStyle(fontFamily = family, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 28.sp, letterSpacing = (-0.4f + extraTracking).sp),
        titleLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.Bold, fontSize = 21.sp, lineHeight = 26.sp, letterSpacing = (-0.3f + extraTracking).sp),
        titleMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 21.sp, letterSpacing = extraTracking.sp),
        titleSmall = TextStyle(fontFamily = family, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp, letterSpacing = extraTracking.sp),
        bodyLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = extraTracking.sp),
        bodyMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = extraTracking.sp),
        bodySmall = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = extraTracking.sp),
        labelLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp, letterSpacing = (0.1f + extraTracking).sp),
        labelMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = (0.2f + extraTracking).sp),
        labelSmall = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = (0.3f + extraTracking).sp),
    )
}

val MeoifyTypography = typographyFor(AppFont.GOOGLE_SANS_FLEX)
