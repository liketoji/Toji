package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.core.model.FileKind
import com.example.core.modules.ModuleTier

private val TojiLightScheme = lightColorScheme(
    primary = CobaltPrimaryLight,
    onPrimary = CobaltOnPrimaryLight,
    primaryContainer = CobaltContainerLight,
    onPrimaryContainer = CobaltOnContainerLight,
    secondary = IndigoSecondaryLight,
    onSecondary = IndigoOnSecondaryLight,
    secondaryContainer = IndigoContainerLight,
    onSecondaryContainer = IndigoOnContainerLight,
    tertiary = VioletTertiaryLight,
    onTertiary = VioletOnTertiaryLight,
    tertiaryContainer = VioletContainerLight,
    onTertiaryContainer = VioletOnContainerLight,
    background = BackgroundLight,
    onBackground = OnSurfaceLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    surfaceContainerLowest = SurfaceLight,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainer = SurfaceLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    error = DangerColor,
    onError = Color.White,
    errorContainer = DangerContainerLight,
    onErrorContainer = DangerOnContainerLight
)

private val TojiDarkScheme = darkColorScheme(
    primary = CobaltPrimaryDark,
    onPrimary = CobaltOnPrimaryDark,
    primaryContainer = CobaltContainerDark,
    onPrimaryContainer = CobaltOnContainerDark,
    secondary = IndigoSecondaryDark,
    onSecondary = IndigoOnSecondaryDark,
    secondaryContainer = IndigoContainerDark,
    onSecondaryContainer = IndigoOnContainerDark,
    tertiary = VioletTertiaryDark,
    onTertiary = VioletOnTertiaryDark,
    tertiaryContainer = VioletContainerDark,
    onTertiaryContainer = VioletOnContainerDark,
    background = BackgroundDark,
    onBackground = OnSurfaceDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    surfaceContainerLowest = BackgroundDark,
    surfaceContainerLow = SurfaceContainerLowDark,
    surfaceContainer = SurfaceDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    error = DangerDarkColor,
    onError = Color(0xFF450A0A),
    errorContainer = DangerContainerDark,
    onErrorContainer = DangerOnContainerDark
)

val TojiShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

data class SemanticPair(
    val iconTint: Color,
    val container: Color
)

data class TojiExtendedColors(
    val isDark: Boolean
) {
    fun colorsFor(kind: FileKind): SemanticPair = when (kind) {
        FileKind.FOLDER -> if (isDark) SemanticPair(FolderTintDark, FolderBgDark) else SemanticPair(FolderTintLight, FolderBgLight)
        FileKind.TEXT -> if (isDark) SemanticPair(TextTintDark, TextBgDark) else SemanticPair(TextTintLight, TextBgLight)
        FileKind.IMAGE -> if (isDark) SemanticPair(ImageTintDark, ImageBgDark) else SemanticPair(ImageTintLight, ImageBgLight)
        FileKind.ARCHIVE -> if (isDark) SemanticPair(ArchiveTintDark, ArchiveBgDark) else SemanticPair(ArchiveTintLight, ArchiveBgLight)
        FileKind.AUDIO, FileKind.VIDEO -> if (isDark) SemanticPair(MediaTintDark, MediaBgDark) else SemanticPair(MediaTintLight, MediaBgLight)
        FileKind.DOCUMENT -> if (isDark) SemanticPair(DocTintDark, DocBgDark) else SemanticPair(DocTintLight, DocBgLight)
        FileKind.OTHER -> if (isDark) SemanticPair(OtherTintDark, OtherBgDark) else SemanticPair(OtherTintLight, OtherBgLight)
    }

    fun colorsForTier(tier: ModuleTier): SemanticPair = when (tier) {
        ModuleTier.CORE -> if (isDark) SemanticPair(TierCoreTintDark, TierCoreBgDark) else SemanticPair(TierCoreTintLight, TierCoreBgLight)
        ModuleTier.UTILITY -> if (isDark) SemanticPair(TierUtilityTintDark, TierUtilityBgDark) else SemanticPair(TierUtilityTintLight, TierUtilityBgLight)
        ModuleTier.GOLD -> if (isDark) SemanticPair(TierGoldTintDark, TierGoldBgDark) else SemanticPair(TierGoldTintLight, TierGoldBgLight)
        ModuleTier.PRO -> if (isDark) SemanticPair(TierProTintDark, TierProBgDark) else SemanticPair(TierProTintLight, TierProBgLight)
        ModuleTier.INDUSTRY -> if (isDark) SemanticPair(TierIndustryTintDark, TierIndustryBgDark) else SemanticPair(TierIndustryTintLight, TierIndustryBgLight)
    }
}

val LocalTojiColors = staticCompositionLocalOf { TojiExtendedColors(isDark = false) }

@Composable
fun TojiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val scheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> TojiDarkScheme
        else -> TojiLightScheme
    }
    val extended = TojiExtendedColors(isDark = darkTheme)
    CompositionLocalProvider(LocalTojiColors provides extended) {
        MaterialTheme(
            colorScheme = scheme,
            typography = TojiTypography,
            shapes = TojiShapes,
            content = content
        )
    }
}
