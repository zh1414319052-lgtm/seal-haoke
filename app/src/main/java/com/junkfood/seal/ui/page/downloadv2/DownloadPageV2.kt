package com.junkfood.seal.ui.page.downloadv2

import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.ClearAll
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.constraintlayout.compose.ConstraintLayout
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.Task
import com.junkfood.seal.download.compareQueueEntries
import com.junkfood.seal.download.Task.DownloadState.Canceled
import com.junkfood.seal.download.Task.DownloadState.Completed
import com.junkfood.seal.download.Task.DownloadState.Error
import com.junkfood.seal.download.Task.DownloadState.FetchingInfo
import com.junkfood.seal.download.Task.DownloadState.Idle
import com.junkfood.seal.download.Task.DownloadState.ReadyWithInfo
import com.junkfood.seal.download.Task.DownloadState.Running
import com.junkfood.seal.ui.common.HapticFeedback.slightHapticFeedback
import com.junkfood.seal.ui.common.LocalDarkTheme
import com.junkfood.seal.ui.common.LocalFixedColorRoles
import com.junkfood.seal.ui.common.LocalWindowWidthState
import com.junkfood.seal.ui.common.Route
import com.junkfood.seal.ui.component.ConfirmButton
import com.junkfood.seal.ui.component.DeepSeaCircleIconButton
import com.junkfood.seal.ui.component.DeepSeaSegmentedTrack
import com.junkfood.seal.ui.component.DeepSeaTopBar
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.ExtractAudioDialog
import com.junkfood.seal.ui.component.FloatingDockClearanceDp
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.ui.component.SealModalBottomSheet
import com.junkfood.seal.ui.component.SelectionGroupDefaults
import com.junkfood.seal.ui.component.SelectionGroupItem
import com.junkfood.seal.ui.component.SelectionGroupRow
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel.Action
import com.junkfood.seal.ui.page.downloadv2.configure.Config
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialog
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel
import com.junkfood.seal.ui.page.downloadv2.configure.FormatPage
import com.junkfood.seal.ui.page.downloadv2.configure.PlaylistSelectionPage
import com.junkfood.seal.ui.page.downloadv2.configure.PreferencesMock
import com.junkfood.seal.ui.svg.DynamicColorImageVectors
import com.junkfood.seal.ui.svg.drawablevectors.download
import com.junkfood.seal.ui.theme.LocalDeepSeaPalette
import com.junkfood.seal.ui.theme.SealTheme
import com.junkfood.seal.util.DiagnosticAction
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.LocalAudioExtractor
import com.junkfood.seal.util.ToastUtil
import com.junkfood.seal.util.getErrorReport
import com.junkfood.seal.util.makeToast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.compose.koinInject

private const val TAG = "DownloadPageV2"

enum class Filter {
    All,
    Downloading,
    Canceled,
    Finished;

    @Composable
    @ReadOnlyComposable
    fun label(): String =
        when (this) {
            All -> stringResource(R.string.all)
            Downloading -> stringResource(R.string.status_downloading)
            Canceled -> stringResource(R.string.status_canceled)
            Finished -> stringResource(R.string.status_completed)
        }

    fun predict(entry: Pair<Task, Task.State>): Boolean {
        if (this == All) return true
        val state = entry.second.downloadState
        return when (this) {
            Downloading -> {
                when (state) {
                    is FetchingInfo,
                    Idle,
                    ReadyWithInfo,
                    is Running -> true
                    else -> false
                }
            }
            Canceled -> {
                state is Error || state is Task.DownloadState.Canceled
            }
            Finished -> {
                state is Completed
            }
            else -> {
                true
            }
        }
    }
}

sealed interface UiAction {
    data class OpenFile(val filePath: String?) : UiAction

    data class ShareFile(val filePath: String?) : UiAction

    data class ExtractAudio(val filePath: String, val title: String) : UiAction

    data class OpenThumbnailURL(val url: String) : UiAction

    data object CopyVideoURL : UiAction

    data class OpenVideoURL(val url: String) : UiAction

    data object Cancel : UiAction

    data object Delete : UiAction

    data object Resume : UiAction

    data class CopyErrorReport(val throwable: Throwable) : UiAction
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadPageV2(
    modifier: Modifier = Modifier,
    onMenuOpen: (() -> Unit) = {},
    onNavigateToRoute: (String) -> Unit = {},
    dialogViewModel: DownloadDialogViewModel,
    downloader: DownloaderV2 = koinInject(),
) {
    val view = LocalView.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    var extractTarget by remember { mutableStateOf<Pair<String, String>?>(null) }

    val handleDiagnosticAction: (DiagnosticAction) -> Unit = { action ->
        dialogViewModel.postAction(Action.HideSheet)
        when (action) {
            DiagnosticAction.UPDATE_YTDLP,
            DiagnosticAction.OPEN_TROUBLESHOOTING -> onNavigateToRoute(Route.TROUBLESHOOTING)
            DiagnosticAction.OPEN_COOKIES -> onNavigateToRoute(Route.COOKIE_PROFILE)
            DiagnosticAction.OPEN_DIRECTORY_SETTINGS -> onNavigateToRoute(Route.DOWNLOAD_DIRECTORY)
            DiagnosticAction.OPEN_NETWORK_SETTINGS -> onNavigateToRoute(Route.NETWORK_PREFERENCES)
            DiagnosticAction.OPEN_STORAGE_PERMISSION -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
                                    .setData(Uri.parse("package:${context.packageName}"))
                            )
                        }
                        .onFailure { onNavigateToRoute(Route.DOWNLOAD_DIRECTORY) }
                } else {
                    onNavigateToRoute(Route.DOWNLOAD_DIRECTORY)
                }
            }
            DiagnosticAction.NONE -> {}
        }
    }

    DownloadPageImplV2(
        modifier = modifier,
        taskDownloadStateMap = downloader.getTaskStateMap(),
        downloadCallback = {
            view.slightHapticFeedback()
            dialogViewModel.postAction(Action.ShowSheet())
        },
        onMenuOpen = onMenuOpen,
        onOpenHistory = { onNavigateToRoute(Route.DOWNLOADS) },
        onDiagnosticAction = handleDiagnosticAction,
        onRetryAll = {
            val count = downloader.retryAllRestartable()
            if (count > 0) context.makeToast(context.getString(R.string.queue_retried_count, count))
        },
        onClearCompleted = {
            val count = downloader.clearCompleted()
            if (count > 0) context.makeToast(context.getString(R.string.queue_cleared_count, count))
        },
        onCancelAll = {
            val count = downloader.cancelAllActive()
            if (count > 0) context.makeToast(context.getString(R.string.queue_canceled_count, count))
        },
        onClearAll = {
            val count = downloader.clearAll()
            if (count > 0) context.makeToast(context.getString(R.string.queue_cleared_count, count))
        },
    ) { task, action ->
        view.slightHapticFeedback()
        when (action) {
            UiAction.Cancel -> downloader.cancel(task)
            UiAction.Delete -> downloader.remove(task)
            UiAction.Resume -> downloader.restart(task)
            is UiAction.CopyErrorReport -> {
                clipboardManager.setText(
                    AnnotatedString(getErrorReport(action.throwable, task.url))
                )
                context.makeToast(R.string.error_copied)
            }
            UiAction.CopyVideoURL -> {
                clipboardManager.setText(AnnotatedString(task.url))
                context.makeToast(R.string.link_copied)
            }
            is UiAction.OpenFile -> {
                action.filePath?.let {
                    FileUtil.openFile(path = it) { context.makeToast(R.string.file_unavailable) }
                }
            }
            is UiAction.OpenThumbnailURL -> {
                uriHandler.openUri(action.url)
            }
            is UiAction.OpenVideoURL -> {
                uriHandler.openUri(action.url)
            }
            is UiAction.ShareFile -> {
                val shareTitle = context.getString(R.string.share)
                FileUtil.createIntentForSharingFile(action.filePath)?.let {
                    context.startActivity(Intent.createChooser(it, shareTitle))
                }
            }
            is UiAction.ExtractAudio -> {
                extractTarget = action.filePath to action.title
            }
        }
    }

    if (extractTarget != null) {
        val (path, title) = extractTarget!!
        ExtractAudioDialog(
            onDismissRequest = { extractTarget = null },
            onConfirm = { format ->
                context.makeToast(R.string.extract_audio_started)
                scope.launch {
                    val result =
                        LocalAudioExtractor.extractAudio(
                            appContext = context.applicationContext,
                            sourcePath = path,
                            title = title,
                            format = format,
                        )
                    withContext(Dispatchers.Main) {
                        result
                            .onSuccess { out ->
                                ToastUtil.makeToast(
                                    context.getString(R.string.extract_audio_success, out.name)
                                )
                            }
                            .onFailure {
                                ToastUtil.makeToast(R.string.extract_audio_failed)
                            }
                    }
                }
            },
        )
    }

    var preferences by remember {
        mutableStateOf(DownloadUtil.DownloadPreferences.createFromPreferences())
    }
    val sheetValue by dialogViewModel.sheetValueFlow.collectAsStateWithLifecycle()
    val state by dialogViewModel.sheetStateFlow.collectAsStateWithLifecycle()

    val selectionState = dialogViewModel.selectionStateFlow.collectAsStateWithLifecycle().value

    var showDialog by remember { mutableStateOf(false) }
    var dialogSessionKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(sheetValue) {
        if (sheetValue == DownloadDialogViewModel.SheetValue.Expanded) {
            preferences = DownloadUtil.DownloadPreferences.createFromPreferences()
            if (!showDialog) {
                dialogSessionKey++
                showDialog = true
            }
        }
    }

    LaunchedEffect(sheetValue, showDialog) {
        if (showDialog && sheetValue == DownloadDialogViewModel.SheetValue.Hidden) {
            delay(450L)
            if (
                showDialog &&
                    dialogViewModel.sheetValueFlow.value ==
                        DownloadDialogViewModel.SheetValue.Hidden
            ) {
                showDialog = false
            }
        }
    }

    if (showDialog) {
        key(dialogSessionKey) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            LaunchedEffect(sheetValue) {
                if (sheetValue == DownloadDialogViewModel.SheetValue.Hidden) {
                    try {
                        withTimeoutOrNull(350L) { sheetState.hide() }
                    } finally {
                        if (
                            dialogViewModel.sheetValueFlow.value ==
                                DownloadDialogViewModel.SheetValue.Hidden
                        ) {
                            showDialog = false
                        }
                    }
                }
            }
            DownloadDialog(
                state = state,
                sheetState = sheetState,
                config = Config(),
                preferences = preferences,
                onPreferencesUpdate = { preferences = it },
                onDiagnosticAction = handleDiagnosticAction,
                onDismissRequest = {
                    dialogViewModel.postAction(Action.HideSheet)
                    showDialog = false
                },
                onActionPost = { action ->
                    dialogViewModel.postAction(action)
                    if (action == Action.HideSheet) {
                        showDialog = false
                    }
                },
            )
        }
    }
    when (selectionState) {
        is DownloadDialogViewModel.SelectionState.FormatSelection ->
            FormatPage(
                state = selectionState,
                onDismissRequest = { dialogViewModel.postAction(Action.Reset) },
            )

        is DownloadDialogViewModel.SelectionState.PlaylistSelection -> {
            PlaylistSelectionPage(
                state = selectionState,
                onDismissRequest = { dialogViewModel.postAction(Action.Reset) },
            )
        }

        DownloadDialogViewModel.SelectionState.Idle -> {}
    }
}

@Composable
private operator fun PaddingValues.plus(other: PaddingValues): PaddingValues {
    val layoutDirection = LocalLayoutDirection.current
    return PaddingValues(
        top = calculateTopPadding() + other.calculateTopPadding(),
        bottom = calculateBottomPadding() + other.calculateBottomPadding(),
        start =
            calculateStartPadding(layoutDirection) + other.calculateStartPadding(layoutDirection),
        end = calculateEndPadding(layoutDirection) + other.calculateEndPadding(layoutDirection),
    )
}

private const val HeaderSpacingDp = 28

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadPageImplV2(
    modifier: Modifier = Modifier,
    taskDownloadStateMap: SnapshotStateMap<Task, Task.State>,
    downloadCallback: () -> Unit = {},
    onMenuOpen: (() -> Unit) = {},
    onOpenHistory: (() -> Unit)? = null,
    onDiagnosticAction: ((DiagnosticAction) -> Unit)? = null,
    onRetryAll: () -> Unit = {},
    onClearCompleted: () -> Unit = {},
    onCancelAll: () -> Unit = {},
    onClearAll: () -> Unit = {},
    onActionPost: (Task, UiAction) -> Unit,
) {
    var activeFilter by remember { mutableStateOf(Filter.All) }
    val sortedTasks by
        remember(activeFilter, taskDownloadStateMap) {
            derivedStateOf {
                taskDownloadStateMap.entries
                    .filter { activeFilter.predict(it.toPair()) }
                    .sortedWith { a, b -> compareQueueEntries(a.toPair(), b.toPair()) }
                    .map { it.key }
            }
        }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var selectedTask by remember { mutableStateOf<Task?>(null) }
    var actionSheetKey by remember { mutableIntStateOf(0) }
    var showQueueMenu by remember { mutableStateOf(false) }
    var showClearAllDialog by remember { mutableStateOf(false) }
    val view = LocalView.current

    fun showActionSheet(task: Task) {
        view.slightHapticFeedback()
        actionSheetKey++
        selectedTask = task
    }

    LaunchedEffect(selectedTask, taskDownloadStateMap.size) {
        if (selectedTask != null && !taskDownloadStateMap.contains(selectedTask)) {
            selectedTask = null
        }
    }

    val palette = LocalDeepSeaPalette.current
    val windowWidthSizeClass = LocalWindowWidthState.current
    val isExpanded = windowWidthSizeClass == WindowWidthSizeClass.Expanded

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        floatingActionButton = {
            if (isExpanded) {
                FABs(modifier = Modifier, downloadCallback = downloadCallback)
            }
        },
    ) { windowInsetsPadding ->
        val lazyListState = rememberLazyGridState()
        var lastTaskCount by remember { mutableIntStateOf(taskDownloadStateMap.size) }
        LaunchedEffect(taskDownloadStateMap.size) {
            val currentCount = taskDownloadStateMap.size
            if (currentCount > lastTaskCount && activeFilter != Filter.Finished) {
                lazyListState.animateScrollToItem(0)
            }
            lastTaskCount = currentCount
        }
        val canCollapseHeader = windowWidthSizeClass == WindowWidthSizeClass.Compact
        val spacerHeight =
            with(LocalDensity.current) {
                if (canCollapseHeader) 4.dp.toPx() else 0f
            }
        var headerOffset by remember { mutableFloatStateOf(spacerHeight) }
        var isGridView by rememberSaveable { mutableStateOf(true) }

        Column(
            modifier =
                Modifier.fillMaxSize()
                    .then(
                        if (!canCollapseHeader) Modifier
                        else
                            Modifier.nestedScroll(
                                connection =
                                    TopBarNestedScrollConnection(
                                        maxOffset = spacerHeight,
                                        flingAnimationSpec = rememberSplineBasedDecay(),
                                        offset = { headerOffset },
                                        onOffsetUpdate = { headerOffset = it },
                                    )
                            )
                    )
        ) {
            CompositionLocalProvider(LocalOverscrollFactory provides null) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    DeepSeaTopBar(
                        title = stringResource(R.string.download_queue),
                        subtitle = stringResource(R.string.app_name),
                        navigationIcon =
                            if (!isExpanded) {
                                {
                                    DeepSeaCircleIconButton(
                                        onClick = onMenuOpen,
                                        contentDescription =
                                            stringResource(R.string.show_navigation_drawer),
                                        icon = Icons.Outlined.Menu,
                                    )
                                }
                            } else null,
                        actions =
                            if (onOpenHistory != null) {
                                {
                                    DeepSeaCircleIconButton(
                                        onClick = onOpenHistory,
                                        contentDescription =
                                            stringResource(R.string.downloads_history),
                                        icon = Icons.Outlined.History,
                                    )
                                }
                            } else null,
                    )
                    Spacer(Modifier.height(with(LocalDensity.current) { headerOffset.toDp() }))
                    DeepSeaSegmentedTrack(
                        items = Filter.entries,
                        selectedItem = activeFilter,
                        onSelect = { filter ->
                            if (activeFilter == filter) {
                                scope.launch { lazyListState.animateScrollToItem(0) }
                                scope.launch {
                                    AnimationState(initialValue = headerOffset).animateTo(
                                        spacerHeight
                                    ) {
                                        headerOffset = value
                                    }
                                }
                            } else {
                                view.slightHapticFeedback()
                                activeFilter = filter
                            }
                        },
                        label = { it.label() },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    if (lazyListState.firstVisibleItemIndex > 0 ||
                        lazyListState.firstVisibleItemScrollOffset > 8
                    ) {
                        HorizontalDivider(thickness = 1.dp, color = palette.borderDivider)
                    }
                }

                LazyVerticalGrid(
                    modifier = Modifier.weight(1f),
                    state = lazyListState,
                    columns = GridCells.Adaptive(240.dp),
                    contentPadding =
                        PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 0.dp,
                            bottom =
                                windowInsetsPadding.calculateBottomPadding() +
                                    if (isExpanded) 88.dp else FloatingDockClearanceDp,
                        ),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (sortedTasks.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            val counts by
                                remember(sortedTasks, taskDownloadStateMap) {
                                    derivedStateOf {
                                        var video = 0
                                        var audio = 0
                                        var other = 0
                                        sortedTasks.forEach { task ->
                                            val vs = taskDownloadStateMap[task]?.viewState
                                            when {
                                                !vs?.videoFormats.isNullOrEmpty() -> video++
                                                !vs?.audioOnlyFormats.isNullOrEmpty() -> audio++
                                                else -> other++
                                            }
                                        }
                                        Triple(video, audio, other)
                                    }
                                }
                            SubHeader(
                                modifier = Modifier,
                                videoCount = counts.first,
                                audioCount = counts.second,
                                otherCount = counts.third,
                                isGridView = isGridView,
                                onToggleView = { isGridView = !isGridView },
                                onShowMenu = { showQueueMenu = true },
                                menuContent = {
                                    val hasRestartable =
                                        taskDownloadStateMap.values.any {
                                            it.downloadState is Task.DownloadState.Restartable
                                        }
                                    val hasCompleted =
                                        taskDownloadStateMap.values.any {
                                            it.downloadState is Completed
                                        }
                                    val hasActive =
                                        taskDownloadStateMap.values.any {
                                            val ds = it.downloadState
                                            ds is Task.DownloadState.Cancelable ||
                                                ds == Idle ||
                                                ds == ReadyWithInfo
                                        }
                                    DropdownMenu(
                                        expanded = showQueueMenu,
                                        onDismissRequest = { showQueueMenu = false },
                                        containerColor = palette.surfaceMenu,
                                        shape = RoundedCornerShape(16.dp),
                                        border = BorderStroke(1.dp, palette.borderSubtle),
                                        tonalElevation = 0.dp,
                                    ) {
                                        if (hasRestartable) {
                                            DropdownMenuItem(
                                                leadingIcon = {
                                                    Icon(Icons.Outlined.RestartAlt, null)
                                                },
                                                text = {
                                                    Text(stringResource(R.string.queue_retry_all))
                                                },
                                                onClick = {
                                                    showQueueMenu = false
                                                    onRetryAll()
                                                },
                                            )
                                        }
                                        if (hasActive) {
                                            DropdownMenuItem(
                                                leadingIcon = { Icon(Icons.Outlined.Cancel, null) },
                                                text = {
                                                    Text(stringResource(R.string.queue_cancel_all))
                                                },
                                                onClick = {
                                                    showQueueMenu = false
                                                    onCancelAll()
                                                },
                                            )
                                        }
                                        if (hasCompleted) {
                                            DropdownMenuItem(
                                                leadingIcon = {
                                                    Icon(Icons.Outlined.ClearAll, null)
                                                },
                                                text = {
                                                    Text(
                                                        stringResource(
                                                            R.string.queue_clear_completed
                                                        )
                                                    )
                                                },
                                                onClick = {
                                                    showQueueMenu = false
                                                    onClearCompleted()
                                                },
                                            )
                                        }
                                        DropdownMenuItem(
                                            leadingIcon = {
                                                Icon(Icons.Outlined.DeleteSweep, null)
                                            },
                                            text = {
                                                Text(stringResource(R.string.queue_clear_all))
                                            },
                                            onClick = {
                                                showQueueMenu = false
                                                showClearAllDialog = true
                                            },
                                        )
                                    }
                                },
                            )
                        }
                    }

                    if (isGridView) {
                        items(
                            items = sortedTasks,
                            key = { task -> task.id },
                            contentType = { "video_card" },
                        ) { task ->
                            val state = taskDownloadStateMap[task] ?: return@items
                            with(state.viewState) {
                                VideoCardV2(
                                    modifier = Modifier.padding(bottom = 14.dp),
                                    viewState = this,
                                    downloadState = state.downloadState,
                                    actionButton = {
                                        ActionButton(
                                            modifier = Modifier,
                                            downloadState = state.downloadState,
                                        ) {
                                            onActionPost(task, it)
                                        }
                                    },
                                    stateIndicator = {
                                        CardStateIndicator(
                                            modifier = Modifier,
                                            downloadState = state.downloadState,
                                        )
                                    },
                                    onButtonClick = { showActionSheet(task) },
                                )
                            }
                        }
                    } else {
                        items(
                            items = sortedTasks,
                            key = { task -> task.id },
                            contentType = { "video_list_item" },
                            span = { GridItemSpan(maxLineSpan) },
                        ) { task ->
                            val state = taskDownloadStateMap[task] ?: return@items
                            VideoListItem(
                                modifier = Modifier.padding(bottom = 16.dp),
                                viewState = state.viewState,
                                stateIndicator = {
                                    ListItemStateText(
                                        modifier = Modifier.padding(top = 3.dp),
                                        downloadState = state.downloadState,
                                    )
                                },
                                onButtonClick = { showActionSheet(task) },
                            )
                        }
                    }
                }
            }
        }
        if (sortedTasks.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize()) {
                DownloadQueuePlaceholder(
                    modifier =
                        Modifier.fillMaxHeight(0.4f).widthIn(max = 360.dp).align(Alignment.Center)
                )
            }
        }
    }
    val activeTask = selectedTask
    val activeState = activeTask?.let { taskDownloadStateMap[it] }
    if (activeTask != null && activeState != null) {
        key(actionSheetKey) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
            var isDismissing by remember { mutableStateOf(false) }
            val dismissSheet: () -> Unit = {
                if (!isDismissing) {
                    isDismissing = true
                    scope.launch {
                        try {
                            withTimeoutOrNull(350L) { sheetState.hide() }
                        } finally {
                            if (selectedTask == activeTask) {
                                selectedTask = null
                            }
                        }
                    }
                }
            }
            SealModalBottomSheet(
                sheetState = sheetState,
                contentPadding = PaddingValues(),
                onDismissRequest = { selectedTask = null },
            ) {
                val currentState = taskDownloadStateMap[activeTask] ?: activeState
                SheetContent(
                    task = activeTask,
                    downloadState = currentState.downloadState,
                    viewState = currentState.viewState,
                    onDismissRequest = dismissSheet,
                    onDiagnosticAction = onDiagnosticAction,
                    onActionPost = onActionPost,
                )
            }
        }
    }
    if (showClearAllDialog) {
        SealDialog(
            onDismissRequest = { showClearAllDialog = false },
            icon = { Icon(Icons.Outlined.DeleteSweep, null) },
            title = { Text(stringResource(R.string.queue_clear_all)) },
            text = {
                Text(
                    stringResource(R.string.queue_clear_all_confirm),
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
            },
            dismissButton = { DismissButton { showClearAllDialog = false } },
            confirmButton = {
                ConfirmButton {
                    showClearAllDialog = false
                    onClearAll()
                }
            },
        )
    }
}

@Composable
fun Header(modifier: Modifier = Modifier, onMenuOpen: () -> Unit = {}) {
    val windowWidthSizeClass = LocalWindowWidthState.current
    when (windowWidthSizeClass) {
        WindowWidthSizeClass.Expanded -> {
            HeaderExpanded(modifier = modifier)
        }
        else -> {
            HeaderCompact(modifier = modifier, onMenuOpen = onMenuOpen)
        }
    }
}

@Composable
private fun HeaderCompact(modifier: Modifier = Modifier, onMenuOpen: () -> Unit) {

    Row(modifier = modifier.height(64.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onMenuOpen, modifier = Modifier) {
            Icon(
                imageVector = Icons.Outlined.Menu,
                contentDescription = stringResource(R.string.show_navigation_drawer),
                modifier = Modifier,
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            stringResource(R.string.download_queue),
            style =
                MaterialTheme.typography.titleLarge.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                ),
        )
    }
}

@Composable
private fun HeaderExpanded(modifier: Modifier = Modifier) {
    Row(modifier = modifier.height(64.dp), verticalAlignment = Alignment.CenterVertically) {
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            stringResource(R.string.download_queue),
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Medium),
        )
    }
    Spacer(Modifier.height(4.dp))
}

@Composable
fun FABs(modifier: Modifier = Modifier, downloadCallback: () -> Unit = {}) {
    val palette = LocalDeepSeaPalette.current
    val expanded = LocalWindowWidthState.current != WindowWidthSizeClass.Compact
    Column(modifier = modifier.padding(6.dp), horizontalAlignment = Alignment.End) {
        FloatingActionButton(
            onClick = downloadCallback,
            shape = RoundedCornerShape(20.dp),
            containerColor = palette.accentPrimary,
            contentColor = palette.accentOnPrimary,
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
            content = {
                if (expanded) {
                    Row(
                        modifier = Modifier.widthIn(min = 80.dp).padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.FileDownload, contentDescription = null)
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(R.string.download))
                    }
                } else {
                    Icon(
                        Icons.Outlined.FileDownload,
                        contentDescription = stringResource(R.string.download),
                    )
                }
            },
            modifier = Modifier.padding(vertical = 12.dp),
        )
    }
}

@Composable
@Preview
private fun DownloadQueuePlaceholder(modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier = modifier) {
        ConstraintLayout {
            val (image, text) = createRefs()
            val showImage =
                with(LocalDensity.current) {
                    this@BoxWithConstraints.constraints.maxHeight >= 240.dp.toPx()
                }
            if (showImage) {
                Image(
                    painter = rememberVectorPainter(image = DynamicColorImageVectors.download()),
                    contentDescription = null,
                    modifier =
                        Modifier.fillMaxHeight(0.5f).widthIn(max = 240.dp).constrainAs(image) {
                            top.linkTo(parent.top)
                            bottom.linkTo(parent.bottom)
                            start.linkTo(parent.start)
                            end.linkTo(parent.end)
                        },
                )
            } else {
                Spacer(Modifier.height(72.dp).constrainAs(image) { top.linkTo(parent.top) })
            }
            Column(
                modifier = Modifier.constrainAs(text) { top.linkTo(image.bottom, margin = 36.dp) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.you_ll_find_your_downloads_here),
                    modifier = Modifier.padding(horizontal = 24.dp),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.download_hint),
                    modifier = Modifier.padding(top = 6.dp).padding(horizontal = 16.dp),
                    style =
                        MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                        ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
fun SubHeader(
    modifier: Modifier = Modifier,
    containerColor: Color =
        MaterialTheme.colorScheme.run {
            if (LocalDarkTheme.current.isDarkTheme()) surfaceContainer else surfaceContainerLowest
        },
    videoCount: Int = 0,
    audioCount: Int = 0,
    otherCount: Int = 0,
    isGridView: Boolean = true,
    onToggleView: () -> Unit,
    onShowMenu: () -> Unit,
    menuContent: @Composable () -> Unit = {},
) {
    val text = buildString {
        if (videoCount > 0) {
            append(pluralStringResource(R.plurals.video_count, videoCount).format(videoCount))
            if (audioCount > 0 || otherCount > 0) {
                append(", ")
            }
        }
        if (audioCount > 0) {
            append(pluralStringResource(R.plurals.audio_count, audioCount).format(audioCount))
            if (otherCount > 0) {
                append(", ")
            }
        }
        if (otherCount > 0) {
            append(pluralStringResource(R.plurals.item_count, otherCount).format(otherCount))
        }
    }

    val palette = LocalDeepSeaPalette.current
    Row(
        modifier = modifier.padding(top = 8.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.padding(start = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                color = palette.textSecondary,
            )
            Spacer(Modifier.width(4.dp))
        }

        Spacer(modifier = Modifier.weight(1f))

        DeepSeaCircleIconButton(
            onClick = onToggleView,
            contentDescription = null,
            size = 32.dp,
            iconSize = 16.dp,
            icon = if (isGridView) Icons.AutoMirrored.Outlined.List else Icons.Outlined.GridView,
            tint = palette.textSecondary,
            modifier = Modifier.clearAndSetSemantics {},
        )

        Spacer(Modifier.width(8.dp))

        Box {
            DeepSeaCircleIconButton(
                onClick = onShowMenu,
                contentDescription = stringResource(R.string.show_more_actions),
                size = 32.dp,
                iconSize = 16.dp,
                icon = Icons.Outlined.MoreVert,
                tint = palette.textSecondary,
            )
            menuContent()
        }
    }
}

internal class DownloadPageV2Test {
    private val mockDownloader =
        object : DownloaderV2 {
            private val map = mutableStateMapOf<Task, Task.State>()

            init {
                val viewState =
                    Task.ViewState(title = "Sample title", uploader = "dummy video uploader")
                val list =
                    listOf(
                        Task.State(Idle, null, viewState),
                        Task.State(Canceled(Task.RestartableAction.Download), null, viewState),
                        Task.State(Completed(null), null, viewState),
                    )
                map.run {
                    repeat(9) {
                        put(Task(url = "$it", preferences = PreferencesMock), list[it % 3])
                    }
                }
                val scope = CoroutineScope(SupervisorJob())

                scope.launch(Dispatchers.Default) {
                    while (true) {
                        delay(1000)
                        val newEntries =
                            map.toMap().map { (task, state) ->
                                val newDownloadState =
                                    when (state.downloadState) {
                                        is Canceled -> Idle
                                        is Completed -> Idle
                                        is Error -> Idle
                                        is FetchingInfo -> ReadyWithInfo
                                        Idle -> FetchingInfo(Job(), task.id)
                                        ReadyWithInfo -> Running(Job(), task.id)
                                        is Running -> {
                                            val preState: Running = state.downloadState
                                            if (preState.progress >= 1f) Completed(null)
                                            else preState.copy(progress = preState.progress + 0.1f)
                                        }
                                    }
                                task to state.copy(downloadState = newDownloadState)
                            }
                        Snapshot.withMutableSnapshot {
                            newEntries.forEach { (task, state) ->
                                delay(100)
                                map[task] = state
                            }
                        }
                    }
                }
            }

            override fun getTaskStateMap(): SnapshotStateMap<Task, Task.State> {
                return map
            }

            override fun cancel(task: Task): Boolean {
                return false
            }

            override fun restart(task: Task) {}

            override fun enqueue(task: Task) {}

            override fun enqueue(task: Task, state: Task.State) {}

            override fun remove(task: Task): Boolean {
                return true
            }

            override fun retryAllRestartable(): Int = 0

            override fun clearCompleted(): Int = 0

            override fun cancelAllActive(): Int = 0

            override fun clearAll(): Int = 0

            override fun schedulePending() {}
        }

    @Composable
    @Preview(name = "Light", uiMode = Configuration.UI_MODE_NIGHT_NO)
    @Preview(name = "Tablet", device = "spec:width=600dp,height=800dp,dpi=240")
    private fun Preview() {

        val downloader: DownloaderV2 = mockDownloader
        SealTheme {
            Column() {
                DownloadPageImplV2(
                    taskDownloadStateMap = downloader.getTaskStateMap(),
                    onActionPost = { task, state -> },
                    onMenuOpen = {},
                )
            }
        }
    }
}
