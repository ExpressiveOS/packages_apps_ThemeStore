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

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.android.axion.axthemestore.ui

import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SettingsApplications
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.SwipeLeft
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.axion.axthemestore.R
import com.android.axion.axthemestore.ui.theme.ThemeStoreTokens
import com.android.axion.axthemestore.viewmodel.ThemeStoreViewModel
import com.android.axion.compose.expressive.ExpressiveMorphContainer
import com.android.axion.compose.expressive.ExpressiveShapePreset
import com.android.axion.compose.expressive.rememberExpressiveReducedMotion
import com.android.axion.compose.preferences.PreferencePosition
import com.android.axion.compose.preferences.PreferenceTokens
import com.android.axion.compose.preferences.preferencePosition
import com.android.axion.compose.preferences.preferenceShape
import com.android.axion.compose.scaffold.AxionLargeTopAppBar
import com.android.axion.compose.scaffold.ExpressiveBackButton

private fun canonicalDisplayKey(category: String): String = when (category) {
    "signal", "statusbar_signal", ThemeStoreViewModel.CATEGORY_SIGNAL -> ThemeStoreViewModel.CATEGORY_SIGNAL
    "wifi", "statusbar_wifi", ThemeStoreViewModel.CATEGORY_WIFI -> ThemeStoreViewModel.CATEGORY_WIFI
    "back_gesture" -> "android.theme.customization.back_gesture"
    "charging_animation" -> "android.theme.customization.charging_animation"
    "battery_style" -> "android.theme.customization.battery_style"
    else -> category
}

@Composable
fun InstalledComponentsScreen(
    viewModel: ThemeStoreViewModel,
    onBackClick: (() -> Unit)? = null,
) {
    val categoryThemes by viewModel.categoryThemesState.collectAsStateWithLifecycle()
    val reducedMotion = rememberExpressiveReducedMotion()
    val layoutDirection = LocalLayoutDirection.current

    val dedupedEntries = remember(categoryThemes) {
        val seen = LinkedHashMap<String, Pair<String, String>>()
        categoryThemes.forEach { (category, packageName) ->
            val canonical = canonicalDisplayKey(category)
            if (!seen.containsKey(canonical)) {
                seen[canonical] = category to packageName
            }
        }
        seen.values.toList()
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(
        snapAnimationSpec = if (reducedMotion) {
            snap()
        } else {
            MaterialTheme.motionScheme.defaultSpatialSpec()
        },
    )

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            AxionLargeTopAppBar(
                title = stringResource(R.string.installed_components),
                scrollBehavior = scrollBehavior,
                collapsedByDefault = false,
                containerColor = MaterialTheme.colorScheme.surface,
                navigationIcon = if (onBackClick != null) {
                    { ExpressiveBackButton(onClick = onBackClick) }
                } else {
                    {}
                },
            )
        },
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = paddingValues.calculateStartPadding(layoutDirection) + 16.dp,
                end = paddingValues.calculateEndPadding(layoutDirection) + 16.dp,
                top = paddingValues.calculateTopPadding() + 8.dp,
                bottom = ThemeStoreTokens.floatingToolbarBottomPadding(),
            ),
            verticalArrangement = Arrangement.spacedBy(PreferenceTokens.ItemSpacing),
        ) {
            // Hero Summary Bento Card
            item(key = "hero_summary") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp)
                        .clip(ThemeStoreTokens.BentoCardShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    ExpressiveMorphContainer(
                        active = dedupedEntries.isNotEmpty(),
                        inactivePreset = ExpressiveShapePreset.SQUIRCLE,
                        activePreset = ExpressiveShapePreset.COOKIE_9,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(52.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = null,
                            modifier = Modifier.size(26.dp),
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.active_theme_components),
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.active_theme_components_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (dedupedEntries.isNotEmpty()) {
                item(key = "components_header") {
                    Text(
                        text = stringResource(R.string.icon_theme_components),
                        style = MaterialTheme.typography.titleSmallEmphasized,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { heading() }
                            .padding(
                                start = PreferenceTokens.CategoryPaddingStart,
                                bottom = PreferenceTokens.CategoryPaddingBottom,
                                top = PreferenceTokens.CategoryPaddingTop,
                            ),
                    )
                }

                itemsIndexed(
                    items = dedupedEntries,
                    key = { _, (category, _) -> category },
                ) { index, (category, packageName) ->
                    SegmentedComponentRow(
                        componentName = categoryDisplayName(category),
                        packageOrId = packageName,
                        icon = getCategoryIcon(category),
                        position = preferencePosition(index, dedupedEntries.size),
                        onClear = { viewModel.clearCategoryTheme(category) },
                    )
                }
            } else {
                item(key = "empty_components") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ThemeStoreTokens.BentoCardShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        ExpressiveMorphContainer(
                            active = false,
                            inactivePreset = ExpressiveShapePreset.COOKIE_7,
                            activePreset = ExpressiveShapePreset.SOFT_BURST,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(64.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = null,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = stringResource(R.string.no_icon_themes_installed),
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.browse_for_icon_themes),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SegmentedComponentRow(
    componentName: String,
    packageOrId: String,
    icon: ImageVector,
    position: PreferencePosition,
    onClear: () -> Unit,
) {
    val shape = preferenceShape(position)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ExpressiveMorphContainer(
            active = true,
            inactivePreset = ExpressiveShapePreset.SQUIRCLE,
            activePreset = ExpressiveShapePreset.COOKIE_7,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(44.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
            )
        }

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = componentName,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = packageOrId.substringAfterLast('.'),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = stringResource(R.string.active),
                    style = MaterialTheme.typography.labelSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }

            ExpressiveMorphContainer(
                active = false,
                inactivePreset = ExpressiveShapePreset.PILL,
                activePreset = ExpressiveShapePreset.SQUIRCLE,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = onClear,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.disable_component, componentName),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun categoryDisplayName(categoryId: String): String {
    return when {
        categoryId.endsWith("android") -> stringResource(R.string.component_android_framework)
        categoryId.endsWith("systemui") -> stringResource(R.string.component_systemui)
        categoryId.contains("wifi") -> stringResource(R.string.component_wifi_icons)
        categoryId.contains("signal") -> stringResource(R.string.component_signal_icons)
        categoryId.contains("back_gesture") -> stringResource(R.string.component_back_gesture)
        categoryId.contains("charging_animation") -> stringResource(R.string.component_charging_animation)
        categoryId.contains("battery_style") -> stringResource(R.string.component_battery_style)
        else -> categoryId.substringAfterLast('.').replace('_', ' ').replaceFirstChar { it.uppercase() }
    }
}

private fun getCategoryIcon(categoryId: String): ImageVector {
    return when {
        categoryId.contains("wifi") -> Icons.Rounded.Wifi
        categoryId.contains("signal") -> Icons.Rounded.SignalCellularAlt
        categoryId.endsWith("systemui") -> Icons.Rounded.SettingsApplications
        categoryId.endsWith("android") -> Icons.Rounded.Android
        categoryId.contains("back_gesture") -> Icons.Rounded.SwipeLeft
        categoryId.contains("charging_animation") -> Icons.Rounded.Bolt
        categoryId.contains("battery_style") -> Icons.Rounded.BatteryFull
        else -> Icons.Rounded.Category
    }
}
