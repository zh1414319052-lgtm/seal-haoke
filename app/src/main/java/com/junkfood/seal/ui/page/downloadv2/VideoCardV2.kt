package com.junkfood.seal.ui.page.downloadv2

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.download.Task
import com.junkfood.seal.download.Task.DownloadState.Canceled
import com.junkfood.seal.download.Task.DownloadState.Completed
import com.junkfood.seal.download.Task.DownloadState.Error
import com.junkfood.seal.download.Task.DownloadState.FetchingInfo
import com.junkfood.seal.download.Task.DownloadState.Idle
import com.junkfood.seal.download.Task.DownloadState.ReadyWithInfo
import com.junkfood.seal.download.Task.DownloadState.Running
import com.junkfood.seal.download.Task.RestartableAction
import com.junkfood.seal.ui.common.AsyncImageImpl
import com.junkfood.seal.ui.common.LocalDarkTheme
import com.junkfood.seal.ui.common.LocalFixedColorRoles
import com.junkfood.seal.ui.common.motion.materialSharedAxisY
import com.junkfood.seal.ui.component.GreenTonalPalettes
import com.junkfood.seal.ui.theme.LocalDeepSeaPalette
import com.junkfood.seal.ui.theme.SealTheme
import com.junkfood.seal.util.toDurationText
import com.junkfood.seal.util.toFileSizeText
import java.util.Locale
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay

private val IconButtonSize = 52.dp
private val IconSize = 26.dp
private val ActionButtonContainerColor: Color = Color(0xB80B1117L)
private val ActionButtonContentColor: Color = Color(0xFFF1F5F9L)

@Composable
fun VideoCardV2(
    modifier: Modifier = Modifier,
    viewState: Task.ViewState,
    downloadState: Task.DownloadState? = null,
    stateIndicator: @Composable (BoxScope.() -> Unit)? = null,
    actionButton: @Composable (BoxScope.() -> Unit)? = null,
    onButtonClick: () -> Unit,
) {
    with(viewState) {
        VideoCardV2(
            modifier = modifier,
            thumbnailModel = thumbnailUrl,
            title = title,
            uploader = uploader,
            duration = duration,
            fileSizeApprox = fileSizeApprox,
            downloadState = downloadState,
            stateIndicator = stateIndicator,
            actionButton = actionButton,
            onButtonClick = onButtonClick,
        )
    }
}

@Composable
fun VideoListItem(
    modifier: Modifier = Modifier,
    viewState: Task.ViewState,
    stateIndicator: @Composable (() -> Unit)? = null,
    onButtonClick: () -> Unit,
) {
    with(viewState) {
        VideoListItem(
            modifier = modifier,
            thumbnailModel = thumbnailUrl,
            title = title,
            uploader = uploader,
            duration = duration,
            fileSizeApprox = fileSizeApprox,
            stateIndicator = stateIndicator,
            onButtonClick = onButtonClick,
        )
    }
}

@Composable
fun VideoListItem(
    modifier: Modifier = Modifier,
    thumbnailModel: Any? = null,
    title: String = "",
    uploader: String = "",
    duration: Int = 0,
    fileSizeApprox: Double = .0,
    stateIndicator: @Composable (() -> Unit)? = null,
    onButtonClick: () -> Unit,
) {
    val palette = LocalDeepSeaPalette.current
    val shape = RoundedCornerShape(16.dp)
    Surface(
        modifier = modifier.fillMaxWidth().border(1.dp, palette.cardBorderBrush, shape),
        shape = shape,
        color = palette.surfaceCard,
        tonalElevation = 0.dp,
        shadowElevation = if (palette.isDark) 0.dp else 1.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(10.dp).height(IntrinsicSize.Min),
            verticalAlignment = Alignment.Top,
        ) {
            Box(modifier = Modifier) {
                ListItemImage(modifier = Modifier, thumbnailModel = thumbnailModel)
                VideoInfoLabel(
                    modifier = Modifier.align(Alignment.BottomEnd),
                    duration = duration,
                    fileSizeApprox = fileSizeApprox,
                )
            }
            Box(modifier = Modifier.weight(1f)) {
                Column(modifier = Modifier.fillMaxSize().padding(start = 12.dp, end = 24.dp)) {
                    TitleText(
                        modifier = Modifier,
                        title = title,
                        uploader = uploader,
                        contentPadding = PaddingValues(),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    stateIndicator?.invoke()
                }
                IconButton(
                    onButtonClick,
                    modifier = Modifier.align(Alignment.BottomEnd).offset(x = 8.dp, y = 8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = stringResource(R.string.show_more_actions),
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Preview
@Composable
@Preview(name = "Dark Mode", uiMode = Configuration.UI_MODE_NIGHT_YES)
private fun VideoListItemPreview() {
    SealTheme {
        val fakeStateList =
            listOf(
                Running(Job(), "", 0.58f),
                Error(throwable = Throwable(), RestartableAction.Download),
                FetchingInfo(Job(), ""),
                Canceled(RestartableAction.Download),
                ReadyWithInfo,
                Idle,
                Completed(null),
            )

        var downloadState: Task.DownloadState by remember { mutableStateOf(Idle) }

        LaunchedEffect(Unit) {
            fakeStateList.forEach {
                delay(2000)
                downloadState = it
            }
        }

        Surface {
            VideoListItem(
                modifier = Modifier.padding(vertical = 8.dp, horizontal = 20.dp),
                thumbnailModel = R.drawable.sample3,
                title = stringResource(R.string.video_title_sample_text),
                uploader = stringResource(R.string.video_creator_sample_text),
                stateIndicator = {
                    ListItemStateText(
                        modifier = Modifier.padding(top = 3.dp),
                        downloadState = downloadState,
                    )
                },
            ) {}
        }
    }
}

@Composable
fun VideoCardV2(
    modifier: Modifier = Modifier,
    thumbnailModel: Any? = null,
    title: String = "",
    uploader: String = "",
    duration: Int = 0,
    fileSizeApprox: Double = .0,
    downloadState: Task.DownloadState? = null,
    stateIndicator: @Composable (BoxScope.() -> Unit)? = null,
    actionButton: @Composable (BoxScope.() -> Unit)? = null,
    onButtonClick: () -> Unit,
) {
    val palette = LocalDeepSeaPalette.current
    val cardShape = RoundedCornerShape(20.dp)
    val isActive =
        downloadState is Running ||
            downloadState is FetchingInfo ||
            downloadState is Idle ||
            downloadState is ReadyWithInfo

    Card(
        modifier = modifier.fillMaxWidth().border(1.dp, palette.cardBorderBrush, cardShape),
        shape = cardShape,
        colors = CardDefaults.cardColors(containerColor = palette.surfaceCard),
        elevation =
            CardDefaults.cardElevation(defaultElevation = if (palette.isDark) 0.dp else 1.5.dp),
    ) {
        Column {
            Box(Modifier.fillMaxWidth()) {
                CardImage(modifier = Modifier, thumbnailModel = thumbnailModel)
                // Subtle top & bottom vignette so frosted pills stay legible over bright thumbnails
                Box(
                    modifier =
                        Modifier.matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color.Black.copy(alpha = 0.28f),
                                    0.32f to Color.Transparent,
                                    0.68f to Color.Transparent,
                                    1.0f to Color.Black.copy(alpha = 0.36f),
                                )
                            )
                )
                Box(Modifier.align(Alignment.TopStart)) { stateIndicator?.invoke(this) }
                Box(Modifier.align(Alignment.Center)) { actionButton?.invoke(this) }
                VideoInfoLabel(
                    modifier = Modifier.align(Alignment.BottomEnd),
                    duration = duration,
                    fileSizeApprox = fileSizeApprox,
                )
            }
            if (isActive) {
                val runningProgress = (downloadState as? Running)?.progress ?: -1f
                if (runningProgress >= 0f) {
                    val animatedProgress by
                        animateFloatAsState(
                            targetValue = runningProgress.coerceIn(0f, 1f),
                            animationSpec = tween(durationMillis = 220, easing = LinearEasing),
                            label = "cardLinearProgress",
                        )
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier.fillMaxWidth().height(3.dp),
                        color = palette.accentPrimary,
                        trackColor = palette.progressTrack,
                        strokeCap = StrokeCap.Butt,
                        gapSize = 0.dp,
                        drawStopIndicator = {},
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(3.dp),
                        color = palette.accentPrimary,
                        trackColor = palette.progressTrack,
                        strokeCap = StrokeCap.Butt,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TitleText(
                    modifier = Modifier.weight(1f),
                    title = title,
                    uploader = uploader,
                    contentPadding = PaddingValues(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
                )
                IconButton(
                    onButtonClick,
                    modifier = Modifier.padding(end = 4.dp).align(Alignment.CenterVertically),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = stringResource(R.string.show_more_actions),
                        tint = palette.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
@Preview
@Preview(name = "Dark Mode", uiMode = Configuration.UI_MODE_NIGHT_YES)
fun VideoCardV2Preview() {
    SealTheme {
        val downloadState = Error(throwable = Throwable(), action = RestartableAction.Download)
        VideoCardV2(
            thumbnailModel = R.drawable.sample3,
            title = stringResource(R.string.video_title_sample_text),
            uploader = stringResource(R.string.video_creator_sample_text),
            actionButton = { ActionButton(modifier = Modifier, downloadState = downloadState) {} },
            stateIndicator = {
                CardStateIndicator(modifier = Modifier, downloadState = downloadState)
            },
        ) {}
    }
}

@Composable
private fun CardImage(modifier: Modifier = Modifier, thumbnailModel: Any? = null) {
    if (thumbnailModel != null) {
        AsyncImageImpl(
            modifier =
                modifier
                    .padding()
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f, matchHeightConstraintsFirst = true),
            model = thumbnailModel,
            contentDescription = null,
            contentScale = ContentScale.Crop,
        )
    } else {
        Surface(
            modifier =
                modifier
                    .padding()
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f, matchHeightConstraintsFirst = true),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
        ) {}
    }
}

@Composable
private fun ListItemImage(modifier: Modifier = Modifier, thumbnailModel: Any? = null) {
    val thumbShape = RoundedCornerShape(10.dp)
    if (thumbnailModel != null) {
        AsyncImageImpl(
            model = thumbnailModel,
            modifier =
                Modifier.width(136.dp)
                    .aspectRatio(16f / 9f, matchHeightConstraintsFirst = true)
                    .clip(thumbShape),
            contentScale = ContentScale.Crop,
            contentDescription = null,
        )
    } else {
        Box(
            modifier =
                modifier
                    .width(136.dp)
                    .aspectRatio(16f / 9f, matchHeightConstraintsFirst = true)
                    .clip(thumbShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
        ) {}
    }
}

@Composable
private fun TitleText(
    modifier: Modifier = Modifier,
    title: String,
    uploader: String,
    contentPadding: PaddingValues = PaddingValues(12.dp),
) {
    Column(
        modifier = modifier.padding(contentPadding),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Top,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            modifier = Modifier.padding(top = 3.dp),
            text = uploader,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun VideoInfoLabel(modifier: Modifier = Modifier, duration: Int, fileSizeApprox: Double) {
    val fileSizeText = fileSizeApprox.toFileSizeText().trim()
    val durationText = duration.toDurationText().trim()
    val combined =
        when {
            fileSizeText.isNotEmpty() && durationText.isNotEmpty() -> "$fileSizeText · $durationText"
            fileSizeText.isNotEmpty() -> fileSizeText
            durationText.isNotEmpty() -> durationText
            else -> return
        }
    val palette = LocalDeepSeaPalette.current
    val pillShape = RoundedCornerShape(11.dp)
    Surface(
        modifier = modifier.padding(10.dp),
        color = palette.scrimMediaPill,
        shape = pillShape,
        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.14f)),
        tonalElevation = 0.dp,
    ) {
        Text(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            text = combined,
            style =
                MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum",
                ),
            color = Color.White,
            maxLines = 1,
        )
    }
}

@Composable
fun CardStateIndicator(modifier: Modifier = Modifier, downloadState: Task.DownloadState) {
    val palette = LocalDeepSeaPalette.current
    val pillShape = RoundedCornerShape(12.dp)
    Surface(
        modifier = modifier.padding(10.dp),
        color = palette.scrimMediaPill,
        shape = pillShape,
        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.14f)),
        tonalElevation = 0.dp,
    ) {
        CardItemStateText(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            downloadState = downloadState,
        )
    }
}

@Composable
fun ListItemStateText(
    modifier: Modifier = Modifier,
    isDarkTheme: Boolean = LocalDarkTheme.current.isDarkTheme(),
    downloadState: Task.DownloadState,
) {
    val sizeModifier = Modifier.size(14.dp)

    AnimatedContent(
        downloadState,
        transitionSpec = {
            materialSharedAxisY(initialOffsetY = { it / 5 }, targetOffsetY = { -it / 5 })
        },
        contentKey = { it::class.simpleName },
    ) { downloadState ->
        val text =
            when (downloadState) {
                is Canceled -> stringResource(R.string.status_canceled)
                is Completed -> stringResource(R.string.status_downloaded)
                is Error -> stringResource(R.string.status_error)
                is FetchingInfo -> stringResource(R.string.status_fetching_video_info)
                Idle -> stringResource(R.string.status_enqueued)
                ReadyWithInfo -> stringResource(R.string.status_enqueued)
                is Running -> {
                    val progress = downloadState.progress
                    if (progress >= 0) {
                        "%.1f %%".format(downloadState.progress * 100)
                    } else {
                        stringResource(R.string.status_downloading)
                    }
                }
            }
        Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
            when (downloadState) {
                is Canceled -> {
                    Icon(
                        imageVector = Icons.Outlined.Cancel,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = sizeModifier,
                    )
                }
                is Completed -> {
                    val color = GreenTonalPalettes.accent1(if (isDarkTheme) 80.0 else 40.0)
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = color,
                        modifier = sizeModifier,
                    )
                }
                is Error -> {
                    Icon(
                        imageVector = Icons.Rounded.Error,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = sizeModifier,
                    )
                }
                is FetchingInfo,
                Idle,
                ReadyWithInfo -> {
                    CircularProgressIndicator(modifier = sizeModifier, strokeWidth = 2.5.dp)
                }
                is Running -> {
                    val progress = downloadState.progress
                    CircularProgressIndicator(
                        progress = { progress },
                        modifier = sizeModifier,
                        strokeWidth = 2.5.dp,
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            Text(
                text = text,
                modifier = Modifier,
                style = MaterialTheme.typography.labelMedium.merge(letterSpacing = 0.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CardItemStateText(modifier: Modifier = Modifier, downloadState: Task.DownloadState) {
    val palette = LocalDeepSeaPalette.current
    val textStyle =
        MaterialTheme.typography.labelSmall.copy(
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            fontFeatureSettings = "tnum",
        )
    val contentColor = Color.White

    val label =
        when (downloadState) {
            is Canceled -> stringResource(R.string.status_canceled)
            is Completed -> stringResource(R.string.status_downloaded)
            is Error -> stringResource(R.string.status_error)
            is FetchingInfo -> stringResource(R.string.status_fetching_video_info)
            Idle -> stringResource(R.string.status_enqueued)
            ReadyWithInfo -> stringResource(R.string.status_enqueued)
            is Running -> {
                if (downloadState.progress >= 0f) {
                    stringResource(R.string.status_downloading) +
                        " " +
                        String.format(Locale.US, "%.1f%%", downloadState.progress * 100f)
                } else {
                    stringResource(R.string.status_downloading)
                }
            }
        }
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        when (downloadState) {
            is Error -> {
                Icon(
                    imageVector = Icons.Rounded.Error,
                    contentDescription = null,
                    tint = palette.statusError,
                    modifier = Modifier.size(13.dp),
                )
            }
            is Completed -> {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = palette.statusSuccess,
                    modifier = Modifier.size(13.dp),
                )
            }
            is Canceled -> {
                Box(
                    modifier =
                        Modifier.size(7.dp).clip(CircleShape).background(Color(0xFF94A3B8L))
                )
            }
            is Running,
            is FetchingInfo,
            Idle,
            ReadyWithInfo -> {
                Box(
                    modifier =
                        Modifier.size(7.dp).clip(CircleShape).background(palette.accentPrimary)
                )
            }
        }
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            modifier = Modifier,
            style = textStyle,
            color = contentColor,
            maxLines = 1,
        )
    }
}

@Composable
fun ActionButton(
    modifier: Modifier = Modifier,
    downloadState: Task.DownloadState,
    onActionPost: (UiAction) -> Unit,
) =
    when (downloadState) {
        is Error -> {
            RestartButton(modifier = modifier) { onActionPost(UiAction.Resume) }
        }
        is Canceled -> {
            ResumeButton(modifier = modifier, downloadState.progress) {
                onActionPost(UiAction.Resume)
            }
        }
        is Completed -> {
            PlayVideoButton(modifier = modifier) {
                onActionPost(UiAction.OpenFile(downloadState.filePath))
            }
        }
        is FetchingInfo,
        ReadyWithInfo,
        Idle -> {
            ProgressButton(modifier = modifier, progress = -1f) { onActionPost(UiAction.Cancel) }
        }
        is Running -> {
            ProgressButton(modifier = modifier, progress = downloadState.progress) {
                onActionPost(UiAction.Cancel)
            }
        }
    }

@Composable
private fun ResumeButton(
    modifier: Modifier = Modifier,
    progress: Float? = null,
    onClick: () -> Unit,
) {
    val palette = LocalDeepSeaPalette.current
    Box(
        modifier =
            modifier
                .size(IconButtonSize)
                .clip(CircleShape)
                .drawBehind { drawCircle(ActionButtonContainerColor) }
                .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                .clickable(onClickLabel = stringResource(R.string.restart), onClick = onClick)
    ) {
        if (progress != null && progress >= 0f) {
            CircularProgressIndicator(
                progress = { progress },
                modifier = Modifier.size(IconButtonSize).align(Alignment.Center),
                color = palette.accentPrimary,
                trackColor = Color.White.copy(alpha = 0.14f),
                strokeWidth = 2.5.dp,
                gapSize = 0.dp,
            )
        }
        Icon(
            imageVector = Icons.Rounded.Download,
            contentDescription = stringResource(R.string.restart),
            modifier = Modifier.size(IconSize).align(Alignment.Center),
            tint = ActionButtonContentColor,
        )
    }
}

@Composable
fun RestartButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier =
            modifier
                .size(IconButtonSize)
                .clip(CircleShape)
                .drawBehind { drawCircle(ActionButtonContainerColor) }
                .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                .clickable(onClickLabel = stringResource(R.string.restart), onClick = onClick)
    ) {
        Icon(
            imageVector = Icons.Rounded.RestartAlt,
            contentDescription = stringResource(R.string.restart),
            modifier = Modifier.size(IconSize).align(Alignment.Center),
            tint = ActionButtonContentColor,
        )
    }
}

@Composable
private fun PlayVideoButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    FilledIconButton(
        onClick = onClick,
        modifier =
            modifier
                .size(IconButtonSize)
                .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape),
        colors =
            IconButtonDefaults.filledIconButtonColors(
                containerColor = ActionButtonContainerColor,
                contentColor = ActionButtonContentColor,
            ),
    ) {
        Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = stringResource(R.string.open_file),
            modifier = Modifier.size(IconSize),
        )
    }
}

@Composable
private fun ProgressButton(modifier: Modifier = Modifier, progress: Float, onClick: () -> Unit) {
    val palette = LocalDeepSeaPalette.current
    val animatedProgress by
        animateFloatAsState(
            progress,
            animationSpec = ProgressIndicatorDefaults.ProgressAnimationSpec,
            label = "progress",
        )

    Box(
        modifier =
            modifier
                .size(IconButtonSize)
                .clip(CircleShape)
                .drawBehind { drawCircle(ActionButtonContainerColor) }
                .clickable(onClickLabel = stringResource(R.string.cancel), onClick = onClick)
    ) {
        if (progress < 0) {
            CircularProgressIndicator(
                modifier = Modifier.size(IconButtonSize).align(Alignment.Center),
                color = palette.accentPrimary,
                trackColor = Color.White.copy(alpha = 0.14f),
                strokeWidth = 3.dp,
            )
        } else {
            CircularProgressIndicator(
                { animatedProgress },
                modifier = Modifier.size(IconButtonSize).align(Alignment.Center),
                color = palette.accentPrimary,
                strokeWidth = 3.dp,
                gapSize = 0.dp,
                trackColor = Color.White.copy(alpha = 0.14f),
            )
        }
        Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = stringResource(R.string.cancel),
            modifier = Modifier.align(Alignment.Center).size(22.dp),
            tint = ActionButtonContentColor,
        )
    }
}
