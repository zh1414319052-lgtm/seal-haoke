@file:OptIn(ExperimentalTextApi::class)

package com.junkfood.seal.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.sp

val Typography =
    Typography().run {
        copy(
            bodyLarge =
                bodyLarge.copy(fontFamily = FontFamily.SansSerif, fontSize = 15.5.sp)
                    .applyLinebreak()
                    .applyTextDirection(),
            bodyMedium =
                bodyMedium.copy(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, lineHeight = 20.sp)
                    .applyLinebreak()
                    .applyTextDirection(),
            bodySmall =
                bodySmall.copy(fontFamily = FontFamily.SansSerif, fontSize = 12.5.sp, lineHeight = 17.sp)
                    .applyLinebreak()
                    .applyTextDirection(),
            titleLarge =
                titleLarge.copy(
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    .applyTextDirection(),
            titleMedium =
                titleMedium.copy(
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    .applyTextDirection(),
            titleSmall =
                titleSmall.copy(
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 14.5.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    .applyTextDirection(),
            headlineSmall =
                headlineSmall.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold)
                    .applyTextDirection(),
            headlineMedium =
                headlineMedium.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold)
                    .applyTextDirection(),
            headlineLarge =
                headlineLarge.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold)
                    .applyTextDirection(),
            displaySmall =
                displaySmall.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold)
                    .applyTextDirection(),
            displayMedium = displayMedium.copy(fontFamily = FontFamily.SansSerif).applyTextDirection(),
            displayLarge = displayLarge.copy(fontFamily = FontFamily.SansSerif).applyTextDirection(),
            labelLarge =
                labelLarge.copy(
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    .applyTextDirection(),
            labelMedium =
                labelMedium.copy(
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    .applyTextDirection(),
            labelSmall =
                labelSmall.copy(
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    .applyTextDirection(),
        )
    }

private fun TextStyle.applyLinebreak(): TextStyle = this.copy(lineBreak = LineBreak.Paragraph)

private fun TextStyle.applyTextDirection(): TextStyle =
    this.copy(textDirection = TextDirection.Content)
