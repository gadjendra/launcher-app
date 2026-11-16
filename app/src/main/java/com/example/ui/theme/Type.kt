package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.data.LauncherFontOption
import java.util.EnumMap

private val typographyCache = EnumMap<LauncherFontOption, Typography>(LauncherFontOption::class.java)

fun launcherTypography(fontOption: LauncherFontOption = LauncherFontOption.DEFAULT): Typography {
    synchronized(typographyCache) {
        typographyCache[fontOption]?.let { return it }
    }
    val built = buildLauncherTypography(fontOption)
    synchronized(typographyCache) {
        typographyCache.putIfAbsent(fontOption, built)
        return typographyCache.getValue(fontOption)
    }
}

private fun buildLauncherTypography(fontOption: LauncherFontOption): Typography {
    val family: FontFamily = fontOption.fontFamily
    val isDefault = fontOption == LauncherFontOption.DEFAULT
    val isMono = fontOption.isMonospace
    val mediumOrNormal = if (isDefault) FontWeight.Medium else FontWeight.Normal
    val displayWeight = if (isDefault) FontWeight.Light else FontWeight.Normal

    return Typography(
        displayLarge = TextStyle(
            fontFamily = family,
            fontWeight = displayWeight,
            fontStyle = FontStyle.Normal,
            fontSize = if (isMono) 48.sp else 54.sp,
            lineHeight = if (isMono) 52.sp else 58.sp,
            letterSpacing = if (isMono) (-1.0).sp else (-1.5).sp,
        ),
        displayMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontStyle = FontStyle.Normal,
            fontSize = if (isMono) 38.sp else 42.sp,
            lineHeight = if (isMono) 44.sp else 48.sp,
            letterSpacing = (-0.5).sp,
        ),
        displaySmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontStyle = FontStyle.Normal,
            fontSize = if (isMono) 30.sp else 34.sp,
            lineHeight = if (isMono) 36.sp else 40.sp,
            letterSpacing = 0.sp,
        ),
        headlineLarge = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontStyle = FontStyle.Normal,
            fontSize = if (isMono) 21.sp else 25.sp,
            lineHeight = if (isMono) 28.sp else 32.sp,
            letterSpacing = if (isMono) (-0.3).sp else (-0.2).sp,
        ),
        headlineMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontStyle = FontStyle.Normal,
            fontSize = if (isMono) 21.sp else 24.sp,
            lineHeight = if (isMono) 27.sp else 30.sp,
            letterSpacing = 0.sp,
        ),
        headlineSmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontStyle = FontStyle.Normal,
            fontSize = if (isMono) 19.sp else 22.sp,
            lineHeight = if (isMono) 25.sp else 28.sp,
            letterSpacing = 0.sp,
        ),
        titleLarge = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontStyle = FontStyle.Normal,
            fontSize = if (isMono) 18.sp else 20.sp,
            lineHeight = if (isMono) 24.sp else 26.sp,
            letterSpacing = 0.sp,
        ),
        titleMedium = TextStyle(
            fontFamily = family,
            fontWeight = mediumOrNormal,
            fontStyle = FontStyle.Normal,
            fontSize = if (isMono) 16.sp else 18.sp,
            lineHeight = if (isMono) 22.sp else 24.sp,
            letterSpacing = 0.sp,
        ),
        titleSmall = TextStyle(
            fontFamily = family,
            fontWeight = mediumOrNormal,
            fontStyle = FontStyle.Normal,
            fontSize = if (isMono) 14.sp else 15.sp,
            lineHeight = if (isMono) 19.sp else 20.sp,
            letterSpacing = if (isMono) 0.sp else 0.1.sp,
        ),
        bodyLarge = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontStyle = FontStyle.Normal,
            fontSize = if (isMono) 15.sp else 16.sp,
            lineHeight = if (isMono) 21.sp else 22.sp,
            letterSpacing = if (isMono) 0.sp else 0.1.sp,
        ),
        bodyMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontStyle = FontStyle.Normal,
            fontSize = if (isMono) 13.sp else 14.sp,
            lineHeight = if (isMono) 18.sp else 19.sp,
            letterSpacing = if (isMono) 0.sp else 0.15.sp,
        ),
        bodySmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontStyle = FontStyle.Normal,
            fontSize = if (isMono) 11.5.sp else 12.sp,
            lineHeight = if (isMono) 15.sp else 16.sp,
            letterSpacing = if (isMono) 0.sp else 0.2.sp,
        ),
        labelLarge = TextStyle(
            fontFamily = family,
            fontWeight = mediumOrNormal,
            fontStyle = FontStyle.Normal,
            fontSize = if (isMono) 13.sp else 14.sp,
            lineHeight = if (isMono) 17.sp else 18.sp,
            letterSpacing = if (isMono) 0.sp else 0.1.sp,
        ),
        labelMedium = TextStyle(
            fontFamily = family,
            fontWeight = mediumOrNormal,
            fontStyle = FontStyle.Normal,
            fontSize = if (isMono) 11.sp else 12.sp,
            lineHeight = if (isMono) 15.sp else 16.sp,
            letterSpacing = if (isMono) 0.2.sp else 0.5.sp,
        ),
        labelSmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontStyle = FontStyle.Normal,
            fontSize = if (isMono) 10.5.sp else 11.sp,
            lineHeight = if (isMono) 13.5.sp else 14.sp,
            letterSpacing = if (isMono) 0.2.sp else 0.6.sp,
        ),
    )
}

val Typography = launcherTypography(LauncherFontOption.DEFAULT)
