package com.junkfood.seal.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextDirection
import androidx.core.view.WindowCompat
import com.google.android.material.color.MaterialColors
import com.junkfood.seal.ui.common.LocalDynamicColorSwitch
import com.junkfood.seal.ui.common.LocalFixedColorRoles
import com.junkfood.seal.ui.common.LocalPaletteStyleIndex
import com.junkfood.seal.ui.common.LocalSeedColor
import com.kyant.monet.LocalTonalPalettes
import com.kyant.monet.dynamicColorScheme

fun Color.applyOpacity(enabled: Boolean): Color {
    return if (enabled) this else this.copy(alpha = 0.62f)
}

@Composable
@ReadOnlyComposable
fun Color.harmonizeWith(other: Color) =
    Color(MaterialColors.harmonize(this.toArgb(), other.toArgb()))

@Composable
@ReadOnlyComposable
fun Color.harmonizeWithPrimary(): Color =
    this.harmonizeWith(other = MaterialTheme.colorScheme.primary)

private tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

@Composable
fun SealTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    isHighContrastModeEnabled: Boolean = false,
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    val isDynamicColor = LocalDynamicColorSwitch.current
    val seedColor = LocalSeedColor.current
    val paletteStyleIndex = LocalPaletteStyleIndex.current
    val useDeepSeaBrand = !isDynamicColor && seedColor == DEFAULT_SEED_COLOR && paletteStyleIndex == 0

    SideEffect {
        if (!view.isInEditMode) {
            val window = view.context.findActivity()?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    window.isNavigationBarContrastEnforced = false
                }
            }
        }
    }

    val baseScheme =
        if (useDeepSeaBrand) {
            if (darkTheme) DeepSeaDarkColorScheme else DeepSeaLightColorScheme
        } else {
            dynamicColorScheme(!darkTheme).copy(surfaceTint = Color.Transparent)
        }

    val colorScheme =
        if (isHighContrastModeEnabled && darkTheme) {
            baseScheme.copy(
                surface = Color.Black,
                background = Color.Black,
                surfaceContainerLowest = Color.Black,
                surfaceContainerLow = Color(0xFF0A0E14L),
                surfaceContainer = Color(0xFF0F151DL),
                surfaceContainerHigh = Color(0xFF131B25L),
                surfaceContainerHighest = Color(0xFF18222EL),
            )
        } else {
            baseScheme
        }

    val palette =
        when {
            !darkTheme -> DeepSeaLightPalette
            isHighContrastModeEnabled -> DeepSeaDarkPalette.copy(bgCanvas = Color.Black)
            else -> DeepSeaDarkPalette
        }

    val fixedColorRoles =
        if (useDeepSeaBrand) {
            FixedColorRoles.fromColorSchemes(
                lightColors = DeepSeaLightColorScheme,
                darkColors = DeepSeaDarkColorScheme,
            )
        } else {
            FixedColorRoles.fromTonalPalettes(LocalTonalPalettes.current)
        }

    val textStyle =
        LocalTextStyle.current.copy(
            lineBreak = LineBreak.Paragraph,
            textDirection = TextDirection.Content,
        )

    CompositionLocalProvider(
        LocalFixedColorRoles provides fixedColorRoles,
        LocalDeepSeaPalette provides palette,
        LocalUseDeepSeaBrand provides useDeepSeaBrand,
        LocalTextStyle provides textStyle,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = Shapes,
            content = content,
        )
    }
}

@Composable
@Deprecated("Use SealTheme instead", replaceWith = ReplaceWith("SealTheme(content)"))
fun PreviewThemeLight(content: @Composable () -> Unit) {
    SealTheme(darkTheme = false, content = content)
}
