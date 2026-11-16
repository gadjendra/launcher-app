package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.example.data.LauncherFontOption

private val VoidDarkColorScheme = darkColorScheme(
    primary = PureWhite,
    onPrimary = VoidBlack,
    primaryContainer = ObsidianSurfaceVariant,
    onPrimaryContainer = PureWhite,
    secondary = MutedSilver,
    onSecondary = VoidBlack,
    secondaryContainer = ObsidianSurface,
    onSecondaryContainer = SoftWhite,
    tertiary = AshGray,
    onTertiary = VoidBlack,
    background = VoidBlack,
    onBackground = PureWhite,
    surface = VoidBlack,
    onSurface = PureWhite,
    surfaceVariant = ObsidianSurface,
    onSurfaceVariant = AshGray,
    surfaceContainer = ObsidianSurface,
    surfaceContainerHigh = ObsidianSurfaceVariant,
    outline = HairlineBorder,
    outlineVariant = DimTrack,
    error = ErrorRose,
    onError = VoidBlack,
)

@Composable
fun VoidHomeTheme(
    fontOption: LauncherFontOption = LauncherFontOption.DEFAULT,
    content: @Composable () -> Unit,
) {
    val typography = remember(fontOption) { launcherTypography(fontOption) }
    MaterialTheme(
        colorScheme = VoidDarkColorScheme,
        typography = typography,
        content = content,
    )
}
