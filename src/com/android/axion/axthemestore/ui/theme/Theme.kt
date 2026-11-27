/*
 * Copyright (C) 2025-2026 AxionOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.android.axion.axthemestore.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.axion.compose.preferences.PreferenceTokens
import com.android.axion.compose.theme.AxionTheme
import com.android.axion.compose.theme.GoogleSansFlexFontFamily

/**
 * Shared Material 3 Expressive design tokens for AxThemeStore, unified on `ax_compose`
 * (`MaterialExpressiveTheme` + `MotionScheme.expressive()` + [GoogleSansFlexFontFamily]).
 */
object ThemeStoreTokens {
    val BrandFontFamily: FontFamily = GoogleSansFlexFontFamily
    val BentoOuterRadius: Dp = PreferenceTokens.CornerRadiusOuter // 24.dp
    val BentoStageRadius: Dp = 20.dp
    val SegmentedInnerRadius: Dp = PreferenceTokens.CornerRadiusInner // 4.dp
    val SegmentedItemGap: Dp = PreferenceTokens.ItemSpacing // 2.dp
    val FloatingToolbarClearance: Dp = 104.dp

    val BentoCardShape = RoundedCornerShape(BentoOuterRadius)
    val BentoStageShape = RoundedCornerShape(BentoStageRadius)
}

@Composable
fun AxThemeStoreTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    applySystemBars: Boolean = true,
    content: @Composable () -> Unit,
) {
    AxionTheme(
        darkTheme = darkTheme,
        applySystemBars = applySystemBars,
        content = content,
    )
}
