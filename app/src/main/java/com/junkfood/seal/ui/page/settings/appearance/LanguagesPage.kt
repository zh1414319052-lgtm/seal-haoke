package com.junkfood.seal.ui.page.settings.appearance

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.BackButton
import com.junkfood.seal.ui.component.PreferenceSingleChoiceItem
import com.junkfood.seal.ui.component.PreferenceSubtitle
import com.junkfood.seal.ui.component.PreferencesHintCard
import com.junkfood.seal.ui.page.settings.about.weblate
import com.junkfood.seal.ui.theme.SealTheme
import com.junkfood.seal.util.APP_LOCALE_ZH
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.SupportedAppLocales
import com.junkfood.seal.util.setLanguage
import com.junkfood.seal.util.toDisplayName
import java.util.Locale

@Composable
fun LanguagePage(onNavigateBack: () -> Unit = {}) {
    var selectedLocale by remember { mutableStateOf(PreferenceUtil.getLocaleFromPreference()) }

    LanguagePageImpl(
        onNavigateBack = onNavigateBack,
        supportedLocales = SupportedAppLocales,
        selectedLocale = selectedLocale,
    ) { locale ->
        selectedLocale = locale
        PreferenceUtil.saveLocalePreference(locale)
        App.refreshLocalizedContext()
        setLanguage(locale)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LanguagePageImpl(
    onNavigateBack: () -> Unit = {},
    supportedLocales: List<Locale>,
    selectedLocale: Locale?,
    onLanguageSelected: (Locale?) -> Unit = {},
) {
    val scrollBehavior =
        TopAppBarDefaults.exitUntilCollapsedScrollBehavior(
            rememberTopAppBarState(),
            canScroll = { true },
        )
    val uriHandler = LocalUriHandler.current

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = {
                    Text(modifier = Modifier, text = stringResource(id = R.string.language))
                },
                navigationIcon = { BackButton { onNavigateBack() } },
                scrollBehavior = scrollBehavior,
            )
        },
        content = {
            LazyColumn(modifier = Modifier, contentPadding = it) {
                item(key = "translate_hint") {
                    PreferencesHintCard(
                        title = stringResource(R.string.translate),
                        description = stringResource(R.string.translate_desc),
                        icon = Icons.Outlined.Translate,
                    ) {
                        uriHandler.openUri(weblate)
                    }
                }

                item(key = "suggested_header") {
                    PreferenceSubtitle(text = stringResource(id = R.string.suggested))
                }

                item(key = "follow_system") {
                    PreferenceSingleChoiceItem(
                        text = stringResource(id = R.string.follow_system),
                        selected = selectedLocale == null,
                    ) {
                        onLanguageSelected(null)
                    }
                }

                item(key = "all_languages_header") {
                    PreferenceSubtitle(text = stringResource(id = R.string.all_languages))
                }

                for (locale in supportedLocales) {
                    item(key = locale.toLanguageTag()) {
                        PreferenceSingleChoiceItem(
                            text = locale.toDisplayName(),
                            selected = selectedLocale == locale,
                        ) {
                            onLanguageSelected(locale)
                        }
                    }
                }
            }
        },
    )
}

@Preview
@Composable
private fun LanguagePagePreview() {
    var language by remember { mutableStateOf<Locale?>(APP_LOCALE_ZH) }
    SealTheme {
        LanguagePageImpl(supportedLocales = SupportedAppLocales, selectedLocale = language) {
            language = it
        }
    }
}
