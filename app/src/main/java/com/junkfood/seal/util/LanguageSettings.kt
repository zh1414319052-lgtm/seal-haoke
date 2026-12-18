package com.junkfood.seal.util

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.core.os.LocaleListCompat
import com.junkfood.seal.R
import java.util.Locale

// Do not modify existing numeric IDs to preserve stored preferences.
internal const val SIMPLIFIED_CHINESE = 1
internal const val ENGLISH = 2
private const val CZECH = 3
private const val FRENCH = 4
private const val GERMAN = 5
private const val NORWEGIAN_BOKMAL = 6
private const val DANISH = 7
private const val SPANISH = 8
private const val TURKISH = 9
private const val UKRAINIAN = 10
private const val RUSSIAN = 11
private const val ARABIC = 12
private const val PERSIAN = 13
private const val INDONESIAN = 14
private const val FILIPINO = 15
private const val ITALIAN = 16
private const val DUTCH = 17
private const val PORTUGUESE_BRAZIL = 18
private const val JAPANESE = 19
private const val POLISH = 20
private const val HUNGARIAN = 21
private const val MALAY = 22
private const val TRADITIONAL_CHINESE = 23
private const val VIETNAMESE = 24
private const val BELARUSIAN = 25
private const val CROATIAN = 26
private const val BASQUE = 27
private const val HINDI = 28
private const val MALAYALAM = 29
private const val SINHALA = 30
private const val SERBIAN = 31
private const val AZERBAIJANI = 32
private const val NORWEGIAN_NYNORSK = 33
private const val PUNJABI = 34
private const val TAMIL = 35
private const val KOREAN = 36
private const val SWEDISH = 37
private const val PORTUGUESE_PORTUGAL = 38
private const val CATALAN = 39
private const val HEBREW = 40
private const val PORTUGUESE = 41
private const val THAI = 42
private const val BENGALI = 43
private const val KHMER = 44
private const val KANNADA = 45
private const val GREEK = 46
private const val MONGOLIAN = 47

val APP_LOCALE_ZH: Locale = Locale.SIMPLIFIED_CHINESE
val APP_LOCALE_EN: Locale = Locale.US

val SupportedAppLocales: List<Locale> = listOf(APP_LOCALE_ZH, APP_LOCALE_EN)

val LocaleLanguageCodeMap =
    mapOf(
        Locale("ar") to ARABIC,
        Locale("az") to AZERBAIJANI,
        Locale("eu") to BASQUE,
        Locale("be") to BELARUSIAN,
        Locale("bn") to BENGALI,
        Locale("ca") to CATALAN,
        Locale.forLanguageTag("zh-Hans") to SIMPLIFIED_CHINESE,
        APP_LOCALE_ZH to SIMPLIFIED_CHINESE,
        Locale.forLanguageTag("zh-Hant") to TRADITIONAL_CHINESE,
        Locale("hr") to CROATIAN,
        Locale("cs") to CZECH,
        Locale("da") to DANISH,
        Locale("nl") to DUTCH,
        APP_LOCALE_EN to ENGLISH,
        Locale("fil") to FILIPINO,
        Locale("fr") to FRENCH,
        Locale("de") to GERMAN,
        Locale("el") to GREEK,
        Locale("he") to HEBREW,
        Locale("hi") to HINDI,
        Locale("hu") to HUNGARIAN,
        Locale("in") to INDONESIAN,
        Locale("it") to ITALIAN,
        Locale("ja") to JAPANESE,
        Locale("kn") to KANNADA,
        Locale("km") to KHMER,
        Locale("ko") to KOREAN,
        Locale("ms") to MALAY,
        Locale("ml") to MALAYALAM,
        Locale("mn") to MONGOLIAN,
        Locale("nb") to NORWEGIAN_BOKMAL,
        Locale("nn") to NORWEGIAN_NYNORSK,
        Locale("fa") to PERSIAN,
        Locale("pl") to POLISH,
        Locale("pt") to PORTUGUESE,
        Locale("pt", "PT") to PORTUGUESE_PORTUGAL,
        Locale("pt", "BR") to PORTUGUESE_BRAZIL,
        Locale("pa") to PUNJABI,
        Locale("ru") to RUSSIAN,
        Locale("sr") to SERBIAN,
        Locale("si") to SINHALA,
        Locale("es") to SPANISH,
        Locale("sv") to SWEDISH,
        Locale("ta") to TAMIL,
        Locale("th") to THAI,
        Locale("tr") to TURKISH,
        Locale("uk") to UKRAINIAN,
        Locale("vi") to VIETNAMESE,
    )

/**
 * Resolves the application locale strictly from the first/primary system locale.
 * - Any `zh` variant (Simplified or Traditional, any region/script) -> Simplified Chinese.
 * - `en` or any other language (or null) -> English.
 */
fun resolvePrimaryAppLocale(primaryLocale: Locale?): Locale {
    if (primaryLocale == null) return APP_LOCALE_EN
    val normalizedLanguage =
        primaryLocale.language.lowercase(Locale.ROOT).substringBefore('-').substringBefore('_')
    if (normalizedLanguage == "zh") return APP_LOCALE_ZH
    val normalizedTag = primaryLocale.toLanguageTag().lowercase(Locale.ROOT).replace('_', '-')
    return if (normalizedTag == "zh" || normalizedTag.startsWith("zh-")) {
        APP_LOCALE_ZH
    } else {
        APP_LOCALE_EN
    }
}

fun getSystemPrimaryLocale(): Locale? {
    val systemConfig = Resources.getSystem().configuration
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        val locales = systemConfig.locales
        if (locales.isEmpty) null else locales.get(0)
    } else {
        @Suppress("DEPRECATION") systemConfig.locale
    }
}

fun normalizeSupportedLocale(locale: Locale?): Locale? =
    locale?.let { resolvePrimaryAppLocale(it) }

fun resolveEffectiveAppLocale(
    savedLocale: Locale? = PreferenceUtil.getLocaleFromPreference(),
    systemPrimaryLocale: Locale? = getSystemPrimaryLocale(),
): Locale = normalizeSupportedLocale(savedLocale) ?: resolvePrimaryAppLocale(systemPrimaryLocale)

fun wrapContextWithAppLocale(base: Context, targetLocale: Locale? = null): Context {
    val resolved =
        targetLocale
            ?: runCatching { resolveEffectiveAppLocale() }
                .getOrElse { resolvePrimaryAppLocale(getSystemPrimaryLocale()) }
    // Use a fresh empty Configuration overriding only locales so uiMode/fontScale/density
    // continue inheriting dynamically from the system and never freeze DayNight switching.
    val config = Configuration()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        config.setLocales(LocaleList(resolved))
        config.setLocale(resolved)
    } else {
        @Suppress("DEPRECATION") config.setLocale(resolved)
    }
    return base.createConfigurationContext(config)
}

@Composable
fun Locale?.toDisplayName(): String =
    when (normalizeSupportedLocale(this)) {
        APP_LOCALE_ZH -> "简体中文"
        APP_LOCALE_EN -> "English"
        else -> stringResource(id = R.string.follow_system)
    }

fun setLanguage(locale: Locale?) {
    val effective = resolveEffectiveAppLocale(savedLocale = normalizeSupportedLocale(locale))
    Locale.setDefault(effective)
    val desired = LocaleListCompat.create(effective)
    val current = AppCompatDelegate.getApplicationLocales()
    if (!current.toLanguageTags().equals(desired.toLanguageTags(), ignoreCase = true)) {
        AppCompatDelegate.setApplicationLocales(desired)
    }
}

fun syncLanguageFromPreference(): Locale {
    val effective = resolveEffectiveAppLocale()
    Locale.setDefault(effective)
    val desired = LocaleListCompat.create(effective)
    val current = AppCompatDelegate.getApplicationLocales()
    if (!current.toLanguageTags().equals(desired.toLanguageTags(), ignoreCase = true)) {
        AppCompatDelegate.setApplicationLocales(desired)
    }
    return effective
}
