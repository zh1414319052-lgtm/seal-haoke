package com.junkfood.seal.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Single source of truth for Style B ("深海磨砂暗室风 / Deep-Sea Matte Dark Media Studio").
 * Values match `design/generated_tokens/compose/DesignTokens.kt` exported from
 * `design/design.haoke-ui.json`.
 */
@Immutable
data class DeepSeaPalette(
    val isDark: Boolean,
    val bgCanvas: Color,
    val bgGlowTop: Color,
    val bgGlowMid: Color,
    val surfaceCard: Color,
    val surfaceCardElevated: Color,
    val surfaceTrack: Color,
    val surfaceInput: Color,
    val surfaceChip: Color,
    val surfaceCircleBtn: Color,
    val surfaceIconBadge: Color,
    val surfaceSheet: Color,
    val surfaceDialog: Color,
    val surfaceMenu: Color,
    val surfaceDockTop: Color,
    val surfaceDockBottom: Color,
    val scrimModal: Color,
    val scrimMediaPill: Color,
    val borderCardTop: Color,
    val borderCardBottom: Color,
    val borderSubtle: Color,
    val borderTrack: Color,
    val borderDockTop: Color,
    val borderDockBottom: Color,
    val borderDivider: Color,
    val accentPrimary: Color,
    val accentPrimaryEnd: Color,
    val accentGlow: Color,
    val accentActivePill: Color,
    val accentActiveBorder: Color,
    val accentOnPrimary: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val textMuted: Color,
    val statusSuccess: Color,
    val statusError: Color,
    val statusWarning: Color,
    val progressTrack: Color,
    val handleColor: Color,
) {
    val cardBorderBrush: Brush
        get() = Brush.verticalGradient(listOf(borderCardTop, borderCardBottom))

    val dockBackgroundBrush: Brush
        get() = Brush.verticalGradient(listOf(surfaceDockTop, surfaceDockBottom))

    val dockBorderBrush: Brush
        get() = Brush.verticalGradient(listOf(borderDockTop, borderDockBottom))

    val fabGradientBrush: Brush
        get() = Brush.verticalGradient(listOf(accentPrimary, accentPrimaryEnd))

    val bottomScrimBrush: Brush
        get() =
            Brush.verticalGradient(
                0.0f to bgCanvas.copy(alpha = 0.0f),
                0.42f to bgCanvas.copy(alpha = 0.85f),
                1.0f to bgCanvas.copy(alpha = 1.0f),
            )
}

val DeepSeaDarkPalette =
    DeepSeaPalette(
        isDark = true,
        bgCanvas = Color(0xFF0B1117L),
        bgGlowTop = Color(0xCC103248L),
        bgGlowMid = Color(0x550C1E2BL),
        surfaceCard = Color(0xFF131C26L),
        surfaceCardElevated = Color(0xFF172330L),
        surfaceTrack = Color(0xFF0F1720L),
        surfaceInput = Color(0xFF0C131BL),
        surfaceChip = Color(0xFF1A2735L),
        surfaceCircleBtn = Color(0xFF16222EL),
        surfaceIconBadge = Color(0xFF132B3AL),
        surfaceSheet = Color(0xFA141E29L),
        surfaceDialog = Color(0xFA15202CL),
        surfaceMenu = Color(0xFC16212DL),
        surfaceDockTop = Color(0xEB1A2734L),
        surfaceDockBottom = Color(0xF2111A24L),
        scrimModal = Color(0xB805090EL),
        scrimMediaPill = Color(0xBA081018L),
        borderCardTop = Color(0x24BAE6FDL),
        borderCardBottom = Color(0x1294A3B8L),
        borderSubtle = Color(0x1FBAE6FDL),
        borderTrack = Color(0x2494A3B8L),
        borderDockTop = Color(0x2EBAE6FDL),
        borderDockBottom = Color(0x1894A3B8L),
        borderDivider = Color(0x1A94A3B8L),
        accentPrimary = Color(0xFF38BDF8L),
        accentPrimaryEnd = Color(0xFF0EA5E9L),
        accentGlow = Color(0x5238BDF8L),
        accentActivePill = Color(0xE61E3A4CL),
        accentActiveBorder = Color(0x4038BDF8L),
        accentOnPrimary = Color(0xFF06202EL),
        textPrimary = Color(0xFFF1F5F9L),
        textSecondary = Color(0xFF8FA3B8L),
        textTertiary = Color(0xFF7D93A8L),
        textMuted = Color(0xFF94A3B8L),
        statusSuccess = Color(0xFF34D399L),
        statusError = Color(0xFFFB7185L),
        statusWarning = Color(0xFFFBBF24L),
        progressTrack = Color(0xFF1E293BL),
        handleColor = Color(0x47BAE6FDL),
    )

val DeepSeaLightPalette =
    DeepSeaPalette(
        isDark = false,
        bgCanvas = Color(0xFFF0F5F8L),
        bgGlowTop = Color(0xCCE0F0F8L),
        bgGlowMid = Color(0x55E7F2F7L),
        surfaceCard = Color(0xFFFFFFFFL),
        surfaceCardElevated = Color(0xFFFFFFFFL),
        surfaceTrack = Color(0xFFE4EDF2L),
        surfaceInput = Color(0xFFF5F9FBL),
        surfaceChip = Color(0xFFE9F2F7L),
        surfaceCircleBtn = Color(0xFFFFFFFFL),
        surfaceIconBadge = Color(0xFFE0F2FEL),
        surfaceSheet = Color(0xFCFFFFFFL),
        surfaceDialog = Color(0xFCFFFFFFL),
        surfaceMenu = Color(0xFCFFFFFFL),
        surfaceDockTop = Color(0xF5FFFFFFL),
        surfaceDockBottom = Color(0xFAF4F8FBL),
        scrimModal = Color(0x7A0F172AL),
        scrimMediaPill = Color(0xBA081018L),
        borderCardTop = Color(0x1F0F293AL),
        borderCardBottom = Color(0x140F293AL),
        borderSubtle = Color(0x1A0F293AL),
        borderTrack = Color(0x1F0F293AL),
        borderDockTop = Color(0x240F293AL),
        borderDockBottom = Color(0x1A0F293AL),
        borderDivider = Color(0x140F293AL),
        accentPrimary = Color(0xFF0284C7L),
        accentPrimaryEnd = Color(0xFF0369A1L),
        accentGlow = Color(0x400284C7L),
        accentActivePill = Color(0xFFE0F2FEL),
        accentActiveBorder = Color(0x4D0284C7L),
        accentOnPrimary = Color(0xFFFFFFFFL),
        textPrimary = Color(0xFF0F172AL),
        textSecondary = Color(0xFF475569L),
        textTertiary = Color(0xFF64748BL),
        textMuted = Color(0xFF64748BL),
        statusSuccess = Color(0xFF059669L),
        statusError = Color(0xFFDC2626L),
        statusWarning = Color(0xFFD97706L),
        progressTrack = Color(0xFFDCE7EEL),
        handleColor = Color(0x3D0F172AL),
    )

val LocalDeepSeaPalette = staticCompositionLocalOf { DeepSeaDarkPalette }

/**
 * Explicit Material 3 dark scheme overriding every `surfaceContainer*` role and clearing
 * `surfaceTint` so zero default M3 lilac ever bleeds into dialogs, menus, sheets, or cards.
 */
val DeepSeaDarkColorScheme =
    darkColorScheme(
        primary = Color(0xFF38BDF8L),
        onPrimary = Color(0xFF06202EL),
        primaryContainer = Color(0xFF133144L),
        onPrimaryContainer = Color(0xFFBAE6FDL),
        inversePrimary = Color(0xFF0284C7L),
        secondary = Color(0xFF7DD3FCL),
        onSecondary = Color(0xFF082433L),
        secondaryContainer = Color(0xFF182938L),
        onSecondaryContainer = Color(0xFFE0F2FEL),
        tertiary = Color(0xFF34D399L),
        onTertiary = Color(0xFF05261AL),
        tertiaryContainer = Color(0xFF112F27L),
        onTertiaryContainer = Color(0xFFA7F3D0L),
        background = Color(0xFF0B1117L),
        onBackground = Color(0xFFF1F5F9L),
        surface = Color(0xFF0B1117L),
        onSurface = Color(0xFFF1F5F9L),
        surfaceVariant = Color(0xFF16222EL),
        onSurfaceVariant = Color(0xFF8FA3B8L),
        surfaceTint = Color.Transparent,
        inverseSurface = Color(0xFFE2E8F0L),
        inverseOnSurface = Color(0xFF0F172AL),
        error = Color(0xFFFB7185L),
        onError = Color(0xFF3B0812L),
        errorContainer = Color(0xFF38131CL),
        onErrorContainer = Color(0xFFFECDD3L),
        outline = Color(0xFF334A5EL),
        outlineVariant = Color(0xFF1F3242L),
        scrim = Color(0xFF05090EL),
        surfaceBright = Color(0xFF1E2D3BL),
        surfaceDim = Color(0xFF080D12L),
        surfaceContainerLowest = Color(0xFF090E13L),
        surfaceContainerLow = Color(0xFF0F1720L),
        surfaceContainer = Color(0xFF131C26L),
        surfaceContainerHigh = Color(0xFF16212DL),
        surfaceContainerHighest = Color(0xFF1B2836L),
    )

val DeepSeaLightColorScheme =
    lightColorScheme(
        primary = Color(0xFF0284C7L),
        onPrimary = Color(0xFFFFFFFFL),
        primaryContainer = Color(0xFFE0F2FEL),
        onPrimaryContainer = Color(0xFF0C4A6EL),
        inversePrimary = Color(0xFF38BDF8L),
        secondary = Color(0xFF0369A1L),
        onSecondary = Color(0xFFFFFFFFL),
        secondaryContainer = Color(0xFFE6F0F6L),
        onSecondaryContainer = Color(0xFF0F293AL),
        tertiary = Color(0xFF059669L),
        onTertiary = Color(0xFFFFFFFFL),
        tertiaryContainer = Color(0xFFD1FAE5L),
        onTertiaryContainer = Color(0xFF064E3BL),
        background = Color(0xFFF0F5F8L),
        onBackground = Color(0xFF0F172AL),
        surface = Color(0xFFF0F5F8L),
        onSurface = Color(0xFF0F172AL),
        surfaceVariant = Color(0xFFE2ECF2L),
        onSurfaceVariant = Color(0xFF475569L),
        surfaceTint = Color.Transparent,
        inverseSurface = Color(0xFF131C26L),
        inverseOnSurface = Color(0xFFF1F5F9L),
        error = Color(0xFFDC2626L),
        onError = Color(0xFFFFFFFFL),
        errorContainer = Color(0xFFFEE2E2L),
        onErrorContainer = Color(0xFF7F1D1DL),
        outline = Color(0xFF94A3B8L),
        outlineVariant = Color(0xFFCBD5E1L),
        scrim = Color(0xFF0F172AL),
        surfaceBright = Color(0xFFFFFFFFL),
        surfaceDim = Color(0xFFE2ECF2L),
        surfaceContainerLowest = Color(0xFFFFFFFFL),
        surfaceContainerLow = Color(0xFFF7FAFCL),
        surfaceContainer = Color(0xFFFFFFFFL),
        surfaceContainerHigh = Color(0xFFEBF2F6L),
        surfaceContainerHighest = Color(0xFFE2ECF2L),
    )

val LocalUseDeepSeaBrand = staticCompositionLocalOf { true }
