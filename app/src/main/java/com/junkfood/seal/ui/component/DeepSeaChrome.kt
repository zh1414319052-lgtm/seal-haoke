package com.junkfood.seal.ui.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.ui.common.HapticFeedback.slightHapticFeedback
import com.junkfood.seal.ui.common.Route
import com.junkfood.seal.ui.theme.LocalDeepSeaPalette

/** Extra bottom padding required so scrollable lists clear the floating split dock. */
val FloatingDockClearanceDp = 104.dp

/** Allows a top-level screen (e.g. VideoListPage multi-select) to temporarily hide the dock. */
val LocalSetFloatingDockHidden = compositionLocalOf<(Boolean) -> Unit> { {} }

/**
 * Full-bleed abyssal canvas with a subtle static top radial teal glow.
 * Drawn via `drawBehind` with zero per-frame blur so 120Hz scrolling stays silky smooth.
 */
@Composable
fun DeepSeaBackdrop(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val palette = LocalDeepSeaPalette.current
    Box(
        modifier =
            modifier.fillMaxSize().background(palette.bgCanvas).drawBehind {
                val glowRadius = size.width * 0.92f
                drawRect(
                    brush =
                        Brush.radialGradient(
                            0.0f to palette.bgGlowTop,
                            0.52f to palette.bgGlowMid,
                            1.0f to Color.Transparent,
                            center = Offset(size.width * 0.5f, glowRadius * 0.08f),
                            radius = glowRadius,
                        ),
                    size = size.copy(height = (size.width * 0.85f).coerceAtMost(size.height)),
                )
            },
        content = content,
    )
}

/** Frosted dark/light circular icon button matching Style B header and sub-header controls. */
@Composable
fun DeepSeaCircleIconButton(
    onClick: () -> Unit,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    enabled: Boolean = true,
    icon: ImageVector,
    tint: Color = LocalDeepSeaPalette.current.textPrimary,
) {
    val palette = LocalDeepSeaPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by
        animateFloatAsState(
            targetValue = if (pressed) 0.93f else 1f,
            animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
            label = "circleBtnScale",
        )

    Box(
        modifier =
            modifier
                .defaultMinSize(minWidth = size, minHeight = size)
                .requiredSize(size)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    alpha = if (enabled) 1f else 0.45f
                }
                .clip(CircleShape)
                .background(palette.surfaceCircleBtn)
                .border(1.dp, palette.borderSubtle, CircleShape)
                .clickable(
                    enabled = enabled,
                    interactionSource = interactionSource,
                    indication = ripple(bounded = true, color = palette.accentPrimary),
                    role = Role.Button,
                    onClickLabel = contentDescription,
                    onClick = onClick,
                ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

/** Style B top bar resting over `DeepSeaBackdrop` with title, subtle subtitle, and circle buttons. */
@Composable
fun DeepSeaTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    includeStatusBarsPadding: Boolean = true,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    val palette = LocalDeepSeaPalette.current
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .then(if (includeStatusBarsPadding) Modifier.statusBarsPadding() else Modifier)
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (navigationIcon != null) {
            navigationIcon()
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(
                text = title,
                style =
                    MaterialTheme.typography.titleLarge.copy(
                        fontSize = 21.sp,
                        lineHeight = 25.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                color = palette.textPrimary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style =
                        MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.5.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Normal,
                        ),
                    color = palette.textTertiary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (actions != null) {
            Spacer(Modifier.width(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        }
    }
}

/**
 * Full-width recessed segmented filter track with animated glacier-cyan active pill (Motion M4).
 */
@Composable
fun <T> DeepSeaSegmentedTrack(
    items: List<T>,
    selectedItem: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalDeepSeaPalette.current
    val trackShape = RoundedCornerShape(20.dp)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(42.dp)
                .clip(trackShape)
                .background(palette.surfaceTrack)
                .border(1.dp, palette.borderTrack, trackShape)
                .padding(4.dp)
                .selectableGroup(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { item ->
            val selected = item == selectedItem
            val textColor by
                animateColorAsState(
                    targetValue = if (selected) palette.accentOnPrimary else palette.textMuted,
                    animationSpec = tween(durationMillis = 180),
                    label = "segTextColor",
                )
            val pillShape = RoundedCornerShape(16.dp)
            val itemBg =
                if (selected) {
                    Modifier.background(palette.fabGradientBrush, pillShape)
                } else {
                    Modifier
                }
            Box(
                modifier =
                    Modifier.weight(1f)
                        .fillMaxHeight()
                        .clip(pillShape)
                        .then(itemBg)
                        .selectable(
                            selected = selected,
                            role = Role.Tab,
                            onClick = { onSelect(item) },
                        )
                        .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label(item),
                    style =
                        MaterialTheme.typography.labelLarge.copy(
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                    color = textColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Grouped card container for Settings and secondary option lists with directional hairline border. */
@Composable
fun DeepSeaGroupCard(
    modifier: Modifier = Modifier,
    sectionTitle: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalDeepSeaPalette.current
    Column(modifier = modifier.fillMaxWidth()) {
        if (!sectionTitle.isNullOrBlank()) {
            Text(
                text = sectionTitle,
                style =
                    MaterialTheme.typography.labelMedium.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                color = palette.textTertiary,
                modifier = Modifier.padding(start = 6.dp, bottom = 8.dp),
            )
        }
        val shape = RoundedCornerShape(18.dp)
        Surface(
            modifier = Modifier.fillMaxWidth().border(1.dp, palette.cardBorderBrush, shape),
            shape = shape,
            color = palette.surfaceCard,
            tonalElevation = 0.dp,
            shadowElevation = if (palette.isDark) 0.dp else 1.dp,
        ) {
            Column(modifier = Modifier.fillMaxWidth(), content = content)
        }
    }
}

/**
 * Style B floating split bottom dock:
 * - Smooth bottom gradient scrim covering the navigation bar area (no stray clipped text peeking).
 * - Left frosted pill containing 4 real top destinations (队列 / 记录 / 命令 / 设置).
 * - Right standalone circular glacier-cyan download FAB with spring press animation.
 */
@Composable
fun FloatingSplitDock(
    visible: Boolean,
    currentRoute: String?,
    onNavigateToRoute: (String) -> Unit,
    onDownloadClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalDeepSeaPalette.current
    val view = LocalView.current

    val navItems =
        remember {
            listOf(
                DockItem(Route.HOME, R.string.nav_tab_queue, Icons.AutoMirrored.Rounded.FormatListBulleted),
                DockItem(Route.DOWNLOADS, R.string.nav_tab_history, Icons.Outlined.History),
                DockItem(Route.TASK_LIST, R.string.nav_tab_command, Icons.Outlined.Terminal),
                DockItem(Route.SETTINGS_PAGE, R.string.nav_tab_settings, Icons.Outlined.Settings),
            )
        }

    AnimatedVisibility(
        visible = visible,
        modifier = modifier.fillMaxWidth(),
        enter =
            fadeIn(animationSpec = tween(220, easing = FastOutSlowInEasing)) +
                slideInVertically(
                    animationSpec = tween(220, easing = FastOutSlowInEasing),
                    initialOffsetY = { it / 3 },
                ),
        exit =
            fadeOut(animationSpec = tween(160, easing = FastOutLinearInEasing)) +
                slideOutVertically(
                    animationSpec = tween(160, easing = FastOutLinearInEasing),
                    targetOffsetY = { it / 3 },
                ),
    ) {
        Box(
            modifier =
                Modifier.fillMaxWidth()
                    .background(palette.bottomScrimBrush)
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val pillShape = RoundedCornerShape(29.dp)
                Row(
                    modifier =
                        Modifier.weight(1f)
                            .height(58.dp)
                            .shadow(
                                elevation = if (palette.isDark) 12.dp else 6.dp,
                                shape = pillShape,
                                ambientColor = Color.Black.copy(alpha = 0.45f),
                                spotColor = Color.Black.copy(alpha = 0.55f),
                                clip = false,
                            )
                            .clip(pillShape)
                            .background(palette.dockBackgroundBrush)
                            .border(1.dp, palette.dockBorderBrush, pillShape)
                            .padding(horizontal = 5.dp, vertical = 5.dp)
                            .selectableGroup(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    navItems.forEach { item ->
                        val selected = currentRoute == item.route
                        val tint by
                            animateColorAsState(
                                targetValue =
                                    if (selected) palette.accentPrimary else palette.textSecondary,
                                animationSpec = tween(200),
                                label = "dockTint_${item.route}",
                            )
                        val capsuleScale by
                            animateFloatAsState(
                                targetValue = if (selected) 1f else 0.94f,
                                animationSpec =
                                    spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium),
                                label = "dockScale_${item.route}",
                            )
                        val tabLabel = stringResource(item.labelRes)
                        val activeShape = RoundedCornerShape(24.dp)
                        Box(
                            modifier =
                                Modifier.weight(1f)
                                    .fillMaxHeight()
                                    .graphicsLayer {
                                        scaleX = capsuleScale
                                        scaleY = capsuleScale
                                    }
                                    .clip(activeShape)
                                    .then(
                                        if (selected) {
                                            Modifier.background(palette.accentActivePill)
                                                .border(
                                                    BorderStroke(0.8.dp, palette.accentActiveBorder),
                                                    activeShape,
                                                )
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .selectable(
                                        selected = selected,
                                        role = Role.Tab,
                                        onClick = {
                                            if (!selected) {
                                                view.slightHapticFeedback()
                                                onNavigateToRoute(item.route)
                                            }
                                        },
                                    )
                                    .semantics { contentDescription = tabLabel },
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = tint,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = tabLabel,
                                    style =
                                        MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 11.5.sp,
                                            lineHeight = 13.sp,
                                            fontWeight =
                                                if (selected) FontWeight.SemiBold
                                                else FontWeight.Normal,
                                        ),
                                    color = tint,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                // Standalone circular glacier-cyan download FAB (Motion M2)
                val fabInteraction = remember { MutableInteractionSource() }
                val fabPressed by fabInteraction.collectIsPressedAsState()
                val fabScale by
                    animateFloatAsState(
                        targetValue = if (fabPressed) 0.92f else 1f,
                        animationSpec =
                            spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                        label = "fabScale",
                    )
                val downloadDesc = stringResource(R.string.download)
                Box(
                    modifier =
                        Modifier.requiredSize(58.dp)
                            .graphicsLayer {
                                scaleX = fabScale
                                scaleY = fabScale
                            }
                            .shadow(
                                elevation = 12.dp,
                                shape = CircleShape,
                                ambientColor = palette.accentPrimary,
                                spotColor = palette.accentPrimary,
                                clip = false,
                            )
                            .clip(CircleShape)
                            .background(palette.fabGradientBrush)
                            .clickable(
                                interactionSource = fabInteraction,
                                indication = ripple(bounded = true, color = Color.White),
                                role = Role.Button,
                                onClickLabel = downloadDesc,
                                onClick = {
                                    view.slightHapticFeedback()
                                    onDownloadClick()
                                },
                            ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileDownload,
                        contentDescription = downloadDesc,
                        tint = palette.accentOnPrimary,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
        }
    }
}

private data class DockItem(val route: String, val labelRes: Int, val icon: ImageVector)
