package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.model.AccentTheme
import com.example.model.AppFontChoice
import com.example.model.LayoutDirectionMode

val KaiShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

@Composable
fun KaiBrowserTheme(
    darkTheme: Boolean = true,
    accentTheme: AccentTheme = AccentTheme.CRIMSON,
    appFont: AppFontChoice = AppFontChoice.VAZIRMATN,
    layoutDirectionMode: LayoutDirectionMode = LayoutDirectionMode.AUTO,
    content: @Composable () -> Unit
) {
    val primary = Color(accentTheme.primaryColorValue)
    val secondary = Color(accentTheme.secondaryColorValue)

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = primary.copy(alpha = 0.22f),
            onPrimaryContainer = Color.White,
            secondary = secondary,
            onSecondary = Color(0xFF081018),
            secondaryContainer = secondary.copy(alpha = 0.18f),
            onSecondaryContainer = secondary,
            tertiary = IncognitoViolet,
            background = ObsidianBg,
            onBackground = InkPrimaryDark,
            surface = ObsidianSurface,
            onSurface = InkPrimaryDark,
            surfaceVariant = ObsidianSurfaceElevated,
            onSurfaceVariant = InkSecondaryDark,
            outline = ObsidianBorder,
            error = ErrorCrimson
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = primary.copy(alpha = 0.14f),
            onPrimaryContainer = primary,
            secondary = secondary,
            onSecondary = Color.White,
            secondaryContainer = secondary.copy(alpha = 0.15f),
            onSecondaryContainer = Color(0xFF0A2A36),
            tertiary = IncognitoViolet,
            background = SilkLightBg,
            onBackground = InkPrimaryLight,
            surface = SilkLightSurface,
            onSurface = InkPrimaryLight,
            surfaceVariant = SilkLightSurfaceElevated,
            onSurfaceVariant = InkSecondaryLight,
            outline = SilkLightBorder,
            error = ErrorCrimson
        )
    }

    val currentDirection = LocalLayoutDirection.current
    val resolvedDirection = when (layoutDirectionMode) {
        LayoutDirectionMode.AUTO -> currentDirection
        LayoutDirectionMode.RTL -> LayoutDirection.Rtl
        LayoutDirectionMode.LTR -> LayoutDirection.Ltr
    }

    CompositionLocalProvider(LocalLayoutDirection provides resolvedDirection) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildKaiTypography(appFont),
            shapes = KaiShapes,
            content = content
        )
    }
}
