/*
 * Copyright (C) 2025-2026 AxionOS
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

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.animation.core.snap
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.axion.axthemestore.R
import com.android.axion.axthemestore.ui.theme.ThemeStoreTokens
import com.android.axion.axthemestore.viewmodel.SystemOverlayPackItem
import com.android.axion.axthemestore.viewmodel.ThemeStoreViewModel
import com.android.axion.compose.expressive.ExpressiveMorphButton
import com.android.axion.compose.expressive.ExpressiveMorphContainer
import com.android.axion.compose.expressive.ExpressiveMorphLoadingIndicator
import com.android.axion.compose.expressive.ExpressiveSegmentOption
import com.android.axion.compose.expressive.ExpressiveSegmentedButtonRow
import com.android.axion.compose.expressive.ExpressiveShapePreset
import com.android.axion.compose.expressive.rememberExpressiveReducedMotion
import com.android.axion.compose.preferences.PreferencePosition
import com.android.axion.compose.preferences.PreferenceTokens
import com.android.axion.compose.preferences.preferencePosition
import com.android.axion.compose.preferences.preferenceShape
import com.android.axion.compose.scaffold.AxionLargeTopAppBar
import com.android.axion.compose.scaffold.ExpressiveBackButton

@Composable
fun SystemThemePackagesScreen(
    viewModel: ThemeStoreViewModel,
    onCreateTheme: () -> Unit = {},
    onBackClick: (() -> Unit)? = null,
) {
    val _unused = onCreateTheme
    val overlayState by viewModel.systemOverlayState.collectAsStateWithLifecycle()
    val reducedMotion = rememberExpressiveReducedMotion()
    val layoutDirection = LocalLayoutDirection.current
    val isLargeFont = LocalConfiguration.current.fontScale >= 1.5f
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    val segmentOptions = listOf(
        ExpressiveSegmentOption(
            value = 0,
            label = stringResource(R.string.section_signal_icons),
            icon = Icons.Rounded.SignalCellularAlt,
        ),
        ExpressiveSegmentOption(
            value = 1,
            label = stringResource(R.string.section_wifi_icons),
            icon = Icons.Rounded.Wifi,
        ),
    )

    LaunchedEffect(Unit) {
        viewModel.loadSystemOverlayPackages()
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(
        snapAnimationSpec = if (reducedMotion) {
            snap()
        } else {
            MaterialTheme.motionScheme.defaultSpatialSpec()
        },
    )

    val packs = if (selectedTab == 0) overlayState.signalPacks else overlayState.wifiPacks
    val category = if (selectedTab == 0) {
        ThemeStoreViewModel.CATEGORY_SIGNAL
    } else {
        ThemeStoreViewModel.CATEGORY_WIFI
    }
    val groupTitle = stringResource(
        if (selectedTab == 0) R.string.section_signal_icons else R.string.section_wifi_icons,
    )

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            AxionLargeTopAppBar(
                title = stringResource(R.string.system_themes_title),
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
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = innerPadding.calculateStartPadding(layoutDirection) + 16.dp,
                end = innerPadding.calculateEndPadding(layoutDirection) + 16.dp,
                top = innerPadding.calculateTopPadding() + 6.dp,
                bottom = ThemeStoreTokens.floatingToolbarBottomPadding(),
            ),
            verticalArrangement = Arrangement.spacedBy(PreferenceTokens.ItemSpacing),
        ) {
            item(key = "tab_selector") {
                Column(modifier = Modifier.padding(bottom = 14.dp)) {
                    if (isLargeFont) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            segmentOptions.forEach { option ->
                                val selected = option.value == selectedTab
                                ExpressiveMorphButton(
                                    onClick = { selectedTab = option.value },
                                    selected = selected,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp),
                                    containerColor = if (selected) {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    contentColor = if (selected) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    leadingIcon = option.icon?.let { iconVec ->
                                        {
                                            Icon(
                                                imageVector = iconVec,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    },
                                ) {
                                    Text(
                                        text = option.label,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    } else {
                        ExpressiveSegmentedButtonRow(
                            options = segmentOptions,
                            selectedValue = selectedTab,
                            onValueSelected = { selectedTab = it },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            when {
                overlayState.isLoading && packs.isEmpty() -> {
                    item(key = "loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                ExpressiveMorphLoadingIndicator(
                                    size = 48.dp,
                                    contained = true,
                                )
                                Text(
                                    text = stringResource(R.string.loading_system_themes),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                packs.isEmpty() -> {
                    item(key = "empty") {
                        EmptyOverlayPackagesCard()
                    }
                }
                else -> {
                    item(key = "group_header_$selectedTab") {
                        Text(
                            text = groupTitle,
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
                        items = packs,
                        key = { _, item -> "${selectedTab}_${item.packageName}" },
                    ) { index, item ->
                        SegmentedOverlayPackRow(
                            item = item,
                            isSignal = selectedTab == 0,
                            position = preferencePosition(index, packs.size),
                            onApply = {
                                viewModel.applySystemOverlayPack(
                                    category = category,
                                    packageName = item.packageName,
                                    isSignal = selectedTab == 0,
                                    label = item.label,
                                )
                            },
                            onDisable = {
                                viewModel.disableSystemOverlayPack(
                                    category = category,
                                    label = item.label,
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SegmentedOverlayPackRow(
    item: SystemOverlayPackItem,
    isSignal: Boolean,
    position: PreferencePosition,
    onApply: () -> Unit,
    onDisable: () -> Unit,
) {
    val isLargeFont = LocalConfiguration.current.fontScale >= 1.5f
    val shape = preferenceShape(position)
    val containerColor = if (item.isActive) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }

    val actionButton: @Composable (Modifier) -> Unit = { btnModifier ->
        if (item.isActive) {
            OutlinedButton(
                onClick = onDisable,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = btnModifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.disable),
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            ExpressiveMorphButton(
                onClick = onApply,
                modifier = btnModifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                selected = true,
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
            ) {
                Text(
                    text = stringResource(R.string.apply),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(containerColor)
            .padding(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExpressiveMorphContainer(
                active = item.isActive,
                inactivePreset = ExpressiveShapePreset.SQUIRCLE,
                activePreset = ExpressiveShapePreset.COOKIE_7,
                containerColor = if (item.isActive) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                },
                contentColor = if (item.isActive) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onPrimaryContainer
                },
                modifier = Modifier.size(42.dp),
            ) {
                Icon(
                    imageVector = if (isSignal) Icons.Rounded.SignalCellularAlt else Icons.Rounded.Wifi,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = if (item.isActive) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.isActive) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.theme_applied),
                            style = MaterialTheme.typography.labelSmallEmphasized,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                } else {
                    Text(
                        text = item.packageName.substringAfterLast('.'),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (!isLargeFont) {
                Spacer(modifier = Modifier.width(12.dp))
                actionButton(Modifier)
            }
        }

        if (isLargeFont) {
            Spacer(modifier = Modifier.height(12.dp))
            actionButton(Modifier.fillMaxWidth())
        }

        if (item.previewResPrefix.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            PreviewRow(prefix = item.previewResPrefix)
        }
    }
}

@Composable
private fun EmptyOverlayPackagesCard() {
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
            inactivePreset = ExpressiveShapePreset.COOKIE_9,
            activePreset = ExpressiveShapePreset.SOFT_BURST,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(64.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Extension,
                contentDescription = null,
                modifier = Modifier.size(30.dp),
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.no_theme_packages),
            style = MaterialTheme.typography.titleMediumEmphasized,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.no_theme_packages_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun PreviewRow(prefix: String) {
    val context = LocalContext.current
    val resIds = remember(prefix, context) {
        (1..4).mapNotNull { i ->
            val id = context.resources.getIdentifier("${prefix}_$i", "drawable", context.packageName)
            if (id != 0) id else null
        }
    }
    if (resIds.isEmpty()) return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        resIds.forEach { resId ->
            Image(
                painter = painterResource(resId),
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurface),
            )
        }
    }
}
