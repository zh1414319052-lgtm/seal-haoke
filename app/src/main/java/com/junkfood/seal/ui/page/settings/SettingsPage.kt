package com.junkfood.seal.ui.page.settings

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.EnergySavingsLeaf
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SettingsApplications
import androidx.compose.material.icons.rounded.SignalCellular4Bar
import androidx.compose.material.icons.rounded.SignalWifi4Bar
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.rounded.ViewComfy
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.ui.common.LocalWindowWidthState
import com.junkfood.seal.ui.common.Route
import com.junkfood.seal.ui.common.intState
import com.junkfood.seal.ui.component.DeepSeaCircleIconButton
import com.junkfood.seal.ui.component.DeepSeaGroupCard
import com.junkfood.seal.ui.component.DeepSeaTopBar
import com.junkfood.seal.ui.component.FloatingDockClearanceDp
import com.junkfood.seal.ui.component.PreferencesHintCard
import com.junkfood.seal.ui.component.SettingItem
import com.junkfood.seal.ui.theme.LocalDeepSeaPalette
import com.junkfood.seal.util.EXTRACT_AUDIO
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.updateInt
import com.junkfood.seal.util.SHOW_SPONSOR_MSG

@SuppressLint("BatteryLife")
@Composable
fun SettingsPage(
    onNavigateBack: () -> Unit,
    onMenuOpen: (() -> Unit)? = null,
    onNavigateTo: (String) -> Unit,
) {
    val context = LocalContext.current
    val palette = LocalDeepSeaPalette.current
    val isExpanded = LocalWindowWidthState.current == WindowWidthSizeClass.Expanded
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    var showBatteryHint by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                !pm.isIgnoringBatteryOptimizations(context.packageName)
            } else {
                false
            }
        )
    }
    val intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        } else {
            Intent()
        }
    val isActivityAvailable: Boolean =
        if (Build.VERSION.SDK_INT < 23) false
        else if (Build.VERSION.SDK_INT < 33)
            context.packageManager
                .queryIntentActivities(intent, PackageManager.MATCH_ALL)
                .isNotEmpty()
        else
            context.packageManager
                .queryIntentActivities(
                    intent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_SYSTEM_ONLY.toLong()),
                )
                .isNotEmpty()

    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                showBatteryHint = !pm.isIgnoringBatteryOptimizations(context.packageName)
            }
        }

    val showSponsorMessage by SHOW_SPONSOR_MSG.intState
    LaunchedEffect(Unit) { SHOW_SPONSOR_MSG.updateInt(showSponsorMessage + 1) }

    val rowDivider: @Composable () -> Unit = {
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 14.dp),
            thickness = 1.dp,
            color = palette.borderDivider,
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            DeepSeaTopBar(
                title = stringResource(id = R.string.settings),
                subtitle = stringResource(id = R.string.app_name),
                navigationIcon =
                    if (!isExpanded && onMenuOpen != null) {
                        {
                            DeepSeaCircleIconButton(
                                onClick = onMenuOpen,
                                contentDescription = stringResource(R.string.show_navigation_drawer),
                                icon = Icons.Outlined.Menu,
                            )
                        }
                    } else null,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(top = innerPadding.calculateTopPadding()),
            contentPadding =
                PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom =
                        innerPadding.calculateBottomPadding() +
                            if (isExpanded) 32.dp else FloatingDockClearanceDp,
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && showBatteryHint && isActivityAvailable) {
                item(key = "battery_hint") {
                    AnimatedVisibility(
                        visible = showBatteryHint,
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        PreferencesHintCard(
                            title = stringResource(R.string.battery_configuration),
                            icon = Icons.Rounded.EnergySavingsLeaf,
                            description = stringResource(R.string.battery_configuration_desc),
                            horizontalPadding = 0.dp,
                        ) {
                            launcher.launch(intent)
                            showBatteryHint =
                                !pm.isIgnoringBatteryOptimizations(context.packageName)
                        }
                    }
                }
            }
            if (!showBatteryHint && showSponsorMessage > 30) {
                item(key = "sponsor_hint") {
                    PreferencesHintCard(
                        title = stringResource(id = R.string.sponsor),
                        icon = Icons.Rounded.VolunteerActivism,
                        description = stringResource(id = R.string.sponsor_desc),
                        horizontalPadding = 0.dp,
                    ) {
                        onNavigateTo(Route.DONATE)
                    }
                }
            }
            item(key = "group_download_media") {
                DeepSeaGroupCard(sectionTitle = stringResource(R.string.settings_group_media)) {
                    Column {
                        SettingItem(
                            title = stringResource(id = R.string.general_settings),
                            description = stringResource(id = R.string.general_settings_desc),
                            icon = Icons.Rounded.SettingsApplications,
                        ) {
                            onNavigateTo(Route.GENERAL_DOWNLOAD_PREFERENCES)
                        }
                        rowDivider()
                        SettingItem(
                            title = stringResource(id = R.string.download_directory),
                            description = stringResource(id = R.string.download_directory_desc),
                            icon = Icons.Rounded.Folder,
                        ) {
                            onNavigateTo(Route.DOWNLOAD_DIRECTORY)
                        }
                        rowDivider()
                        SettingItem(
                            title = stringResource(id = R.string.format),
                            description = stringResource(id = R.string.format_settings_desc),
                            icon =
                                if (EXTRACT_AUDIO.getBoolean()) Icons.Rounded.AudioFile
                                else Icons.Rounded.VideoFile,
                        ) {
                            onNavigateTo(Route.DOWNLOAD_FORMAT)
                        }
                        rowDivider()
                        SettingItem(
                            title = stringResource(id = R.string.network),
                            description = stringResource(id = R.string.network_settings_desc),
                            icon =
                                if (App.connectivityManager.isActiveNetworkMetered)
                                    Icons.Rounded.SignalCellular4Bar
                                else Icons.Rounded.SignalWifi4Bar,
                        ) {
                            onNavigateTo(Route.NETWORK_PREFERENCES)
                        }
                        rowDivider()
                        SettingItem(
                            title = stringResource(id = R.string.custom_command),
                            description = stringResource(id = R.string.custom_command_desc),
                            icon = Icons.Rounded.Terminal,
                        ) {
                            onNavigateTo(Route.TEMPLATE)
                        }
                    }
                }
            }
            item(key = "group_system") {
                DeepSeaGroupCard(sectionTitle = stringResource(R.string.settings_group_system)) {
                    Column {
                        SettingItem(
                            title = stringResource(id = R.string.look_and_feel),
                            description = stringResource(id = R.string.display_settings),
                            icon = Icons.Rounded.Palette,
                        ) {
                            onNavigateTo(Route.APPEARANCE)
                        }
                        rowDivider()
                        SettingItem(
                            title = stringResource(id = R.string.interface_and_interaction),
                            description = stringResource(id = R.string.settings_before_download),
                            icon = Icons.Rounded.ViewComfy,
                        ) {
                            onNavigateTo(Route.INTERACTION)
                        }
                        rowDivider()
                        SettingItem(
                            title = stringResource(R.string.trouble_shooting),
                            description = stringResource(R.string.trouble_shooting_desc),
                            icon = Icons.Rounded.BugReport,
                        ) {
                            onNavigateTo(Route.TROUBLESHOOTING)
                        }
                        rowDivider()
                        SettingItem(
                            title = stringResource(id = R.string.about),
                            description = stringResource(id = R.string.about_page),
                            icon = Icons.Rounded.Info,
                        ) {
                            onNavigateTo(Route.ABOUT)
                        }
                    }
                }
            }
        }
    }
}
