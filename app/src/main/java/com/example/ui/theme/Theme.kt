package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.core.model.FileKind

private val TojiLightScheme = lightColorScheme(
    primary = TealPrimaryLight,
    onPrimary = TealOnPrimaryLight,
    primaryContainer = TealContainerLight,
    onPrimaryContainer = TealOnContainerLight,
    secondary = SlateSecondaryLight,
    onSecondary = SlateOnSecondaryLight,
    secondaryContainer = SlateContainerLight,
    onSecondaryContainer = SlateOnContainerLight,
    tertiary = AmberTertiaryLight,
    onTertiary = AmberOnTertiaryLight,
    tertiaryContainer = AmberContainerLight,
    onTertiaryContainer = AmberOnContainerLight,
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
    onError = Color.White
)

private val TojiDarkScheme = darkColorScheme(
    primary = TealPrimaryDark,
    onPrimary = TealOnPrimaryDark,
    primaryContainer = TealContainerDark,
    onPrimaryContainer = TealOnContainerDark,
    secondary = SlateSecondaryDark,
    onSecondary = SlateOnSecondaryDark,
    secondaryContainer = SlateContainerDark,
    onSecondaryContainer = SlateOnContainerDark,
    tertiary = AmberTertiaryDark,
    onTertiary = AmberOnTertiaryDark,
    tertiaryContainer = AmberContainerDark,
    onTertiaryContainer = AmberOnContainerDark,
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
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A)
)

val TojiShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

data class FileKindColors(
    val iconTint: Color,
    val container: Color
)

data class TojiExtendedColors(
    val isDark: Boolean
) {
    fun colorsFor(kind: FileKind): FileKindColors = when (kind) {
        FileKind.FOLDER -> if (isDark) FileKindColors(FolderTintDark, FolderBgDark) else FileKindColors(FolderTintLight, FolderBgLight)
        FileKind.TEXT -> if (isDark) FileKindColors(TextTintDark, TextBgDark) else FileKindColors(TextTintLight, TextBgLight)
        FileKind.IMAGE -> if (isDark) FileKindColors(ImageTintDark, ImageBgDark) else FileKindColors(ImageTintLight, ImageBgLight)
        FileKind.ARCHIVE -> if (isDark) FileKindColors(ArchiveTintDark, ArchiveBgDark) else FileKindColors(ArchiveTintLight, ArchiveBgLight)
        FileKind.AUDIO, FileKind.VIDEO -> if (isDark) FileKindColors(MediaTintDark, MediaBgDark) else FileKindColors(MediaTintLight, MediaBgLight)
        FileKind.DOCUMENT -> if (isDark) FileKindColors(DocTintDark, DocBgDark) else FileKindColors(DocTintLight, DocBgLight)
        FileKind.OTHER -> if (isDark) FileKindColors(OtherTintDark, OtherBgDark) else FileKindColors(OtherTintLight, OtherBgLight)
    }
}

val LocalTojiColors = staticCompositionLocalOf { TojiExtendedColors(isDark = false) }

@Composable
fun TojiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val scheme = if (darkTheme) TojiDarkScheme else TojiLightScheme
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
