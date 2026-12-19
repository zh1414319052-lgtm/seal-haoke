package com.junkfood.seal.ui.page.settings.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.BackButton
import com.junkfood.seal.ui.component.PreferenceItem
import com.junkfood.seal.ui.theme.LocalDeepSeaPalette
import com.junkfood.seal.updates.HaokeUpdateCheckStatus
import com.junkfood.seal.updates.HaokeUpdateController

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdatePage(onNavigateBack: () -> Unit) {
    val scrollBehavior =
        TopAppBarDefaults.exitUntilCollapsedScrollBehavior(
            rememberTopAppBarState(),
            canScroll = { true },
        )
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val palette = LocalDeepSeaPalette.current
    val isChecking by HaokeUpdateController.isCheckingFlow.collectAsStateWithLifecycle()

    val lastCheck by HaokeUpdateController.lastCheck.collectAsStateWithLifecycle()
    val supported = lastCheck?.status != HaokeUpdateCheckStatus.UNSUPPORTED &&
        HaokeUpdateController.SOFTWARE_ID.isNotBlank()

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = {
            LargeTopAppBar(
                title = {
                    Text(modifier = Modifier, text = stringResource(id = R.string.auto_update))
                },
                navigationIcon = { BackButton { onNavigateBack() } },
                colors =
                    TopAppBarDefaults.largeTopAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = palette.surfaceTrack.copy(alpha = 0.94f),
                    ),
                scrollBehavior = scrollBehavior,
            )
        },
        content = { paddings ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding =
                    PaddingValues(
                        top = paddings.calculateTopPadding() + 8.dp,
                        bottom = paddings.calculateBottomPadding() + 24.dp,
                    ),
            ) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(20.dp),
                        color = palette.surfaceCard,
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = stringResource(
                                    if (supported) R.string.haoke_update_auto_enabled
                                    else R.string.haoke_update_unsupported
                                ),
                                color = palette.textPrimary,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            if (supported) {
                                Text(
                                    text = stringResource(R.string.haoke_update_auto_desc),
                                    color = palette.textSecondary,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                lastCheck?.let { check ->
                                    val statusText = when (check.status) {
                                        HaokeUpdateCheckStatus.CURRENT -> R.string.haoke_update_current
                                        HaokeUpdateCheckStatus.AVAILABLE -> R.string.haoke_update_new
                                        HaokeUpdateCheckStatus.INCOMPATIBLE -> R.string.haoke_update_incompatible
                                        HaokeUpdateCheckStatus.INVALID -> R.string.haoke_update_invalid
                                        else -> R.string.haoke_update_unavailable
                                    }
                                    val time = android.text.format.DateFormat.getTimeFormat(context)
                                        .format(java.util.Date(check.checkedAt))
                                    Text(
                                        text = stringResource(
                                            if (check.automatic) R.string.haoke_update_last_auto
                                            else R.string.haoke_update_last_manual,
                                            time,
                                            stringResource(statusText),
                                        ),
                                        color = palette.accentPrimary,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                                ProgressIndicatorButton(
                                    modifier = Modifier.fillMaxWidth(),
                                    text = stringResource(
                                        if (isChecking) R.string.haoke_update_checking
                                        else R.string.haoke_update_check
                                    ),
                                    icon = Icons.Outlined.SystemUpdate,
                                    isLoading = isChecking,
                                ) {
                                    if (!isChecking) HaokeUpdateController.checkManually(context)
                                }
                            }
                        }
                    }
                }
                item {
                    PreferenceItem(
                        title = stringResource(id = R.string.haoke_tools),
                        description = stringResource(id = R.string.haoke_tools_desc),
                        icon = Icons.Outlined.Language,
                    ) {
                        uriHandler.openUri(HaokeUpdateController.HAOKE_TOOLS_URL)
                    }
                }
                item {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        color = palette.borderDivider,
                    )
                }
                item {
                    Text(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                        text = stringResource(R.string.haoke_update_upstream_disabled_desc),
                        color = palette.textSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        },
    )
}

@Composable
fun ProgressIndicatorButton(
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    FilledTonalButton(
        modifier = modifier,
        onClick = onClick,
        enabled = !isLoading,
        contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
    ) {
        if (isLoading)
            Box(modifier = Modifier.size(18.dp)) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp).align(Alignment.Center),
                    strokeWidth = 3.dp,
                )
            }
        else Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(text = text, modifier = Modifier.padding(start = 8.dp))
    }
}
