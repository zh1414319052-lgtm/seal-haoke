package com.junkfood.seal.ui.page.settings.network

import android.annotation.SuppressLint
import android.util.Log
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.accompanist.web.AccompanistWebChromeClient
import com.google.accompanist.web.AccompanistWebViewClient
import com.google.accompanist.web.WebView
import com.google.accompanist.web.rememberWebViewState
import com.junkfood.seal.R
import com.junkfood.seal.ui.theme.LocalDeepSeaPalette
import com.junkfood.seal.util.PreferenceUtil.updateString
import com.junkfood.seal.util.USER_AGENT_STRING
import java.util.Locale

private const val TAG = "WebViewPage"

data class Cookie(
    val domain: String = "",
    val name: String = "",
    val value: String = "",
    val includeSubdomains: Boolean = true,
    val path: String = "/",
    val secure: Boolean = true,
    val expiry: Long = 0L,
) {
    constructor(
        url: String,
        name: String,
        value: String,
    ) : this(domain = url.toDomain(), name = name, value = value)

    fun toNetscapeCookieString(): String {
        return listOf(
                domain,
                includeSubdomains.toString().uppercase(Locale.ROOT),
                path,
                secure.toString().uppercase(Locale.ROOT),
                expiry.toString(),
                name,
                value,
            )
            .joinToString("\t")
    }
}

private val domainRegex = Regex("""http(s)?://(\w*(www|m|account|sso))?|/.*""")

private fun String.toDomain(): String {
    return this.replace(domainRegex, "")
}

private fun makeCookie(url: String, cookieString: String): Cookie {
    cookieString.split("=").run {
        return Cookie(url = url, name = first(), value = last())
    }
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebViewPage(cookiesViewModel: CookiesViewModel, onDismissRequest: () -> Unit) {

    val state by cookiesViewModel.stateFlow.collectAsStateWithLifecycle()
    Log.d(TAG, state.editingCookieProfile.url)

    val palette = LocalDeepSeaPalette.current
    val cookieManager = CookieManager.getInstance()
    val websiteUrl = state.editingCookieProfile.url
    val preferDesktop = remember(websiteUrl) { websiteUrl.contains("douyin.com", ignoreCase = true) }
    var desktopMode by remember(websiteUrl) { mutableStateOf(preferDesktop) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    val webViewState = rememberWebViewState(websiteUrl)

    fun resolveUa(defaultUa: String, desktop: Boolean): String =
        if (!desktop) defaultUa
        else {
            defaultUa
                .replace(Regex("\\(Linux; Android [^)]*\\)"), "(X11; Linux x86_64)")
                .replace("Mobile ", "")
                .replace("; wv", "")
        }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = palette.bgCanvas,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        webViewState.pageTitle.orEmpty(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palette.surfaceTrack),
                navigationIcon = {
                    IconButton(onClick = { onDismissRequest() }) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.close),
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            desktopMode = !desktopMode
                            webViewRef?.let { view ->
                                val baseUa = WebSettings.getDefaultUserAgent(view.context)
                                val nextUa = resolveUa(baseUa, desktopMode)
                                view.settings.userAgentString = nextUa
                                view.settings.useWideViewPort = desktopMode
                                view.settings.loadWithOverviewMode = desktopMode
                                USER_AGENT_STRING.updateString(nextUa)
                                view.loadUrl(websiteUrl)
                            }
                        }
                    ) {
                        Icon(
                            imageVector =
                                if (desktopMode) Icons.Outlined.Computer
                                else Icons.Outlined.PhoneAndroid,
                            contentDescription =
                                stringResource(
                                    if (desktopMode) R.string.webview_switch_mobile
                                    else R.string.webview_switch_desktop
                                ),
                            tint = if (desktopMode) palette.accentPrimary else palette.textPrimary,
                        )
                    }
                    TextButton(onClick = onDismissRequest) {
                        Text(text = stringResource(id = androidx.appcompat.R.string.abc_action_mode_done))
                    }
                },
            )
        },
    ) { paddingValues ->
        val webViewClient = remember {
            object : AccompanistWebViewClient() {
                override fun onPageFinished(view: WebView, url: String?) {
                    super.onPageFinished(view, url)
                    if (url.isNullOrEmpty()) return
                }

                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?,
                ): Boolean {
                    return if (request?.url?.scheme?.contains("http") == true)
                        super.shouldOverrideUrlLoading(view, request)
                    else true
                }
            }
        }
        val webViewChromeClient = remember { object : AccompanistWebChromeClient() {} }
        WebView(
            state = webViewState,
            client = webViewClient,
            chromeClient = webViewChromeClient,
            modifier = Modifier.padding(paddingValues).fillMaxSize(),
            captureBackPresses = true,
            factory = { context ->
                WebView(context).apply {
                    webViewRef = this
                    settings.run {
                        javaScriptCanOpenWindowsAutomatically = true
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        useWideViewPort = desktopMode
                        loadWithOverviewMode = desktopMode
                        val baseUa = WebSettings.getDefaultUserAgent(context)
                        userAgentString = resolveUa(baseUa, desktopMode)
                        USER_AGENT_STRING.updateString(userAgentString)
                    }
                    cookieManager.setAcceptThirdPartyCookies(this, true)
                }
            },
        )
    }
}
