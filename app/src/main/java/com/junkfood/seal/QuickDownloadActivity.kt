package com.junkfood.seal

import android.content.Context
import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.ui.common.LocalDarkTheme
import com.junkfood.seal.ui.common.Route
import com.junkfood.seal.ui.common.SettingsProvider
import com.junkfood.seal.ui.page.downloadv2.configure.Config
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialog
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel.Action
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel.SelectionState
import com.junkfood.seal.ui.page.downloadv2.configure.FormatPage
import com.junkfood.seal.ui.page.downloadv2.configure.PlaylistSelectionPage
import com.junkfood.seal.ui.theme.SealTheme
import com.junkfood.seal.util.DiagnosticAction
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.matchUrlFromSharedText
import com.junkfood.seal.util.wrapContextWithAppLocale
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.androidx.viewmodel.ext.android.getViewModel

private const val TAG = "QuickDownloadActivity"

class QuickDownloadActivity : ComponentActivity() {
    private var sharedUrlCached: String = ""

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(wrapContextWithAppLocale(newBase))
    }

    private fun Intent.getSharedURL(): String? {
        val intent = this

        return when (intent.action) {
            Intent.ACTION_VIEW -> {
                intent.dataString?.let { matchUrlFromSharedText(it) }?.takeIf { it.isNotEmpty() }
            }

            Intent.ACTION_SEND -> {
                intent
                    .getStringExtra(Intent.EXTRA_TEXT)
                    ?.let { sharedContent ->
                        intent.removeExtra(Intent.EXTRA_TEXT)
                        matchUrlFromSharedText(sharedContent)
                    }
                    ?.takeIf { it.isNotEmpty() }
            }

            else -> {
                null
            }
        }
    }

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class, ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        intent.getSharedURL()?.let { sharedUrlCached = it }

        if (sharedUrlCached.isEmpty()) {
            finish()
            return
        }

        App.refreshLocalizedContext()
        App.startService()

        enableEdgeToEdge()

        window.run {
            setBackgroundDrawable(ColorDrawable(0))
            setLayout(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
            } else {
                setType(WindowManager.LayoutParams.TYPE_SYSTEM_ALERT)
            }
        }

        val viewModel: DownloadDialogViewModel = getViewModel()
        viewModel.postAction(Action.ShowSheet(listOf(sharedUrlCached)))

        setContent {
            SettingsProvider(calculateWindowSizeClass(this).widthSizeClass) {
                SealTheme(
                    darkTheme = LocalDarkTheme.current.isDarkTheme(),
                    isHighContrastModeEnabled = LocalDarkTheme.current.isHighContrastModeEnabled,
                ) {
                    var preferences by remember {
                        mutableStateOf(DownloadUtil.DownloadPreferences.createFromPreferences())
                    }

                    val sheetValue = viewModel.sheetValueFlow.collectAsStateWithLifecycle().value

                    val state = viewModel.sheetStateFlow.collectAsStateWithLifecycle().value

                    val selectionState =
                        viewModel.selectionStateFlow.collectAsStateWithLifecycle().value

                    var showDialog by remember { mutableStateOf(false) }
                    var hasShownDialog by remember { mutableStateOf(false) }
                    var dialogSessionKey by remember { mutableIntStateOf(0) }

                    LaunchedEffect(sheetValue, selectionState) {
                        if (sheetValue == DownloadDialogViewModel.SheetValue.Expanded) {
                            hasShownDialog = true
                            if (!showDialog) {
                                dialogSessionKey++
                                showDialog = true
                            }
                        } else if (
                            hasShownDialog &&
                                sheetValue == DownloadDialogViewModel.SheetValue.Hidden &&
                                !showDialog &&
                                selectionState == SelectionState.Idle
                        ) {
                            this@QuickDownloadActivity.finish()
                        }
                    }

                    if (showDialog) {
                        key(dialogSessionKey) {
                            val sheetState =
                                rememberModalBottomSheetState(skipPartiallyExpanded = true)
                            LaunchedEffect(sheetValue, selectionState) {
                                if (sheetValue == DownloadDialogViewModel.SheetValue.Hidden) {
                                    try {
                                        withTimeoutOrNull(350L) { sheetState.hide() }
                                    } finally {
                                        if (
                                            viewModel.sheetValueFlow.value ==
                                                DownloadDialogViewModel.SheetValue.Hidden
                                        ) {
                                            showDialog = false
                                            if (selectionState == SelectionState.Idle) {
                                                this@QuickDownloadActivity.finish()
                                            }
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
                                onDiagnosticAction = { action ->
                                    when (action) {
                                        DiagnosticAction.OPEN_STORAGE_PERMISSION -> {
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                                runCatching {
                                                    startActivity(
                                                        Intent(
                                                                Settings
                                                                    .ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION
                                                            )
                                                            .setData(
                                                                Uri.parse("package:$packageName")
                                                            )
                                                    )
                                                }
                                            }
                                        }
                                        DiagnosticAction.UPDATE_YTDLP,
                                        DiagnosticAction.OPEN_TROUBLESHOOTING ->
                                            openMainRoute(Route.TROUBLESHOOTING)
                                        DiagnosticAction.OPEN_COOKIES ->
                                            openMainRoute(Route.COOKIE_PROFILE)
                                        DiagnosticAction.OPEN_DIRECTORY_SETTINGS ->
                                            openMainRoute(Route.DOWNLOAD_DIRECTORY)
                                        DiagnosticAction.OPEN_NETWORK_SETTINGS ->
                                            openMainRoute(Route.NETWORK_PREFERENCES)
                                        DiagnosticAction.NONE -> {}
                                    }
                                },
                                onDismissRequest = {
                                    viewModel.postAction(Action.HideSheet)
                                    showDialog = false
                                    if (selectionState == SelectionState.Idle) {
                                        this@QuickDownloadActivity.finish()
                                    }
                                },
                                onActionPost = { action ->
                                    viewModel.postAction(action)
                                    if (action == Action.HideSheet) {
                                        showDialog = false
                                        if (selectionState == SelectionState.Idle) {
                                            this@QuickDownloadActivity.finish()
                                        }
                                    }
                                },
                            )
                        }
                    }

                    when (selectionState) {
                        is SelectionState.FormatSelection ->
                            FormatPage(
                                state = selectionState,
                                onDismissRequest = {
                                    viewModel.postAction(Action.Reset)
                                    this.finish()
                                },
                            )

                        SelectionState.Idle -> {}
                        is SelectionState.PlaylistSelection -> {
                            PlaylistSelectionPage(
                                state = selectionState,
                                onDismissRequest = {
                                    viewModel.postAction(Action.Reset)
                                    this.finish()
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    private fun openMainRoute(route: String) {
        startActivity(
            Intent(this, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_TARGET_ROUTE, route)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        finish()
    }
}
