package com.junkfood.seal

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.junkfood.seal.ui.common.LocalDarkTheme
import com.junkfood.seal.ui.common.Route
import com.junkfood.seal.ui.common.SettingsProvider
import com.junkfood.seal.ui.page.AppEntry
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel
import com.junkfood.seal.ui.theme.SealTheme
import com.junkfood.seal.util.findURLsFromString
import com.junkfood.seal.util.matchUrlFromSharedText
import org.koin.androidx.viewmodel.ext.android.viewModel
import org.koin.compose.KoinContext

class MainActivity : AppCompatActivity() {
    private val dialogViewModel: DownloadDialogViewModel by viewModel()
    private var pendingRoute by mutableStateOf<String?>(null)

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        App.refreshLocalizedContext()
        enableEdgeToEdge(
            statusBarStyle =
                androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle =
                androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )

        if (savedInstanceState == null) {
            handleLaunchIntent(intent)
        }
        setContent {
            KoinContext {
                val windowSizeClass = calculateWindowSizeClass(this)
                SettingsProvider(windowWidthSizeClass = windowSizeClass.widthSizeClass) {
                    SealTheme(
                        darkTheme = LocalDarkTheme.current.isDarkTheme(),
                        isHighContrastModeEnabled = LocalDarkTheme.current.isHighContrastModeEnabled,
                    ) {
                        AppEntry(
                            dialogViewModel = dialogViewModel,
                            pendingRoute = pendingRoute,
                            onPendingRouteConsumed = { pendingRoute = null },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun handleLaunchIntent(intent: Intent?) {
        if (intent == null) return
        val targetRoute = intent.getStringExtra(EXTRA_TARGET_ROUTE)
        if (!targetRoute.isNullOrBlank()) {
            intent.removeExtra(EXTRA_TARGET_ROUTE)
            pendingRoute = targetRoute
            return
        }
        when (intent.action) {
            ACTION_OPEN_HISTORY -> {
                pendingRoute = Route.DOWNLOADS
                return
            }
            ACTION_PASTE_AND_DOWNLOAD -> {
                pendingRoute = Route.HOME
                val clipText =
                    App.clipboard.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty()
                val urls = findURLsFromString(clipText).distinct()
                if (urls.size == 1) {
                    dialogViewModel.postAction(DownloadDialogViewModel.Action.ShowSheet(urls))
                } else {
                    dialogViewModel.postAction(DownloadDialogViewModel.Action.ShowSheet())
                }
                return
            }
        }
        intent.getSharedURL()?.let { url ->
            dialogViewModel.postAction(DownloadDialogViewModel.Action.ShowSheet(listOf(url)))
        }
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
                        matchUrlFromSharedText(sharedContent).also { matchedUrl ->
                            if (matchedUrl.isNotEmpty() && sharedUrlCached != matchedUrl) {
                                sharedUrlCached = matchedUrl
                            }
                        }
                    }
                    ?.takeIf { it.isNotEmpty() }
            }

            else -> {
                null
            }
        }
    }

    companion object {
        private const val TAG = "MainActivity"
        private var sharedUrlCached = ""
        const val ACTION_PASTE_AND_DOWNLOAD = "com.junkfood.seal.action.PASTE_AND_DOWNLOAD"
        const val ACTION_OPEN_HISTORY = "com.junkfood.seal.action.OPEN_HISTORY"
        const val EXTRA_TARGET_ROUTE = "com.junkfood.seal.extra.TARGET_ROUTE"
    }
}
