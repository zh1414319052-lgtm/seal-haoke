package com.junkfood.seal.util

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class LanguageSettingsTest {

    @Test
    fun resolvePrimaryAppLocale_mapsAllChineseVariantsToSimplifiedChinese() {
        val chineseLocales =
            listOf(
                Locale.forLanguageTag("zh"),
                Locale.forLanguageTag("zh-CN"),
                Locale.forLanguageTag("zh-SG"),
                Locale.forLanguageTag("zh-HK"),
                Locale.forLanguageTag("zh-TW"),
                Locale.forLanguageTag("zh-MO"),
                Locale.forLanguageTag("zh-Hans"),
                Locale.forLanguageTag("zh-Hans-CN"),
                Locale.forLanguageTag("zh-Hant"),
                Locale.forLanguageTag("zh-Hant-TW"),
            )
        chineseLocales.forEach { locale ->
            assertEquals("Expected zh-CN for $locale", APP_LOCALE_ZH, resolvePrimaryAppLocale(locale))
        }
    }

    @Test
    fun resolvePrimaryAppLocale_mapsEnglishAndOtherOrNullToEnglish() {
        val englishFallbackLocales =
            listOf(
                null,
                Locale.forLanguageTag("en"),
                Locale.forLanguageTag("en-US"),
                Locale.forLanguageTag("en-GB"),
                Locale.forLanguageTag("ja-JP"),
                Locale.forLanguageTag("ko-KR"),
                Locale.forLanguageTag("fr-FR"),
                Locale.forLanguageTag("de-DE"),
                Locale.forLanguageTag("ar-SA"),
            )
        englishFallbackLocales.forEach { locale ->
            assertEquals("Expected en-US for $locale", APP_LOCALE_EN, resolvePrimaryAppLocale(locale))
        }
    }

    @Test
    fun resolveEffectiveAppLocale_usesOnlyFirstCandidateWhenFollowingSystem() {
        // [en-US, zh-CN] -> primary is en-US -> English
        assertEquals(
            APP_LOCALE_EN,
            resolveEffectiveAppLocale(
                savedLocale = null,
                systemPrimaryLocale = listOf(Locale.US, Locale.SIMPLIFIED_CHINESE).first(),
            ),
        )
        // [ja-JP, zh-TW] -> primary is ja-JP -> English
        assertEquals(
            APP_LOCALE_EN,
            resolveEffectiveAppLocale(
                savedLocale = null,
                systemPrimaryLocale = listOf(Locale.JAPAN, Locale.TRADITIONAL_CHINESE).first(),
            ),
        )
        // [zh-TW, en-US] -> primary is zh-TW -> Simplified Chinese
        assertEquals(
            APP_LOCALE_ZH,
            resolveEffectiveAppLocale(
                savedLocale = null,
                systemPrimaryLocale = listOf(Locale.TRADITIONAL_CHINESE, Locale.US).first(),
            ),
        )
    }

    @Test
    fun resolveEffectiveAppLocale_respectsExplicitSavedOverride() {
        assertEquals(
            APP_LOCALE_EN,
            resolveEffectiveAppLocale(
                savedLocale = Locale.US,
                systemPrimaryLocale = Locale.SIMPLIFIED_CHINESE,
            ),
        )
        assertEquals(
            APP_LOCALE_ZH,
            resolveEffectiveAppLocale(
                savedLocale = Locale.TRADITIONAL_CHINESE,
                systemPrimaryLocale = Locale.US,
            ),
        )
    }
}
