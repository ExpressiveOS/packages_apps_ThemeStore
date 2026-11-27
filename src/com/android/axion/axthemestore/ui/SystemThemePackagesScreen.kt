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

import android.graphics.drawable.Drawable
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.android.axion.axthemestore.R
import com.android.axion.axthemestore.ui.theme.ThemeStoreTokens
import com.android.axion.axthemestore.viewmodel.ThemeStoreViewModel
import com.android.axion.compose.expressive.ExpressiveMorphButton
import com.android.axion.compose.expressive.ExpressiveMorphContainer
import com.android.axion.compose.expressive.ExpressiveSegmentOption
import com.android.axion.compose.expressive.ExpressiveSegmentedButtonRow
import com.android.axion.compose.expressive.ExpressiveShapePreset
import com.android.axion.compose.expressive.rememberExpressiveReducedMotion
import com.android.axion.compose.preferences.LocalPreferencePosition
import com.android.axion.compose.preferences.PreferenceGroup
import com.android.axion.compose.preferences.preferenceShape
import com.android.axion.compose.scaffold.AxionLargeTopAppBar

private const val CATEGORY_SIGNAL = "android.theme.customization.signal_icon"
private const val CATEGORY_WIFI = "android.theme.customization.wifi_icon"

data class OverlayPackItem(
    val packageName: String,
    val label: String,
    val isActive: Boolean,
    val icon: Drawable?,
    val previewResPrefix: String = "",
)

@Composable
fun SystemThemePackagesScreen(
    viewModel: ThemeStoreViewModel,
    onCreateTheme: () -> Unit = {},
) {
    val _unused = onCreateTheme
    val context = LocalContext.current
    val reducedMotion = rememberExpressiveReducedMotion()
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

    var signalPacks by remember { mutableStateOf<List<OverlayPackItem>>(emptyList()) }
    var wifiPacks by remember { mutableStateOf<List<OverlayPackItem>>(emptyList()) }

    val previewMap = remember {
        val map = mutableMapOf<String, String>()
        try {
            val entries = context.resources.getStringArray(R.array.overlay_preview_map)
            for (entry in entries) {
                val parts = entry.split("|", limit = 2)
                if (parts.size == 2) map[parts[0]] = parts[1]
            }
        } catch (_: Exception) {}
        map
    }

    fun refreshPacks() {
        val proxy = viewModel.getThemeEngineProxy()
        val pm = context.packageManager

        val activeSignal = proxy.getCategoryTheme(CATEGORY_SIGNAL)
        val activeWifi = proxy.getCategoryTheme(CATEGORY_WIFI)

        signalPacks = proxy.getAvailableOverlays(CATEGORY_SIGNAL).mapNotNull { pkg ->
            try {
                val ai = pm.getApplicationInfo(pkg, 0)
                OverlayPackItem(
                    packageName = pkg,
                    label = ai.loadLabel(pm).toString(),
                    isActive = pkg == activeSignal,
                    icon = try { pm.getApplicationIcon(pkg) } catch (_: Exception) { null },
                    previewResPrefix = previewMap[pkg] ?: "",
                )
            } catch (_: Exception) {
                null
            }
        }

        wifiPacks = proxy.getAvailableOverlays(CATEGORY_WIFI).mapNotNull { pkg ->
            try {
                val ai = pm.getApplicationInfo(pkg, 0)
                OverlayPackItem(
                    packageName = pkg,
                    label = ai.loadLabel(pm).toString(),
                    isActive = pkg == activeWifi,
                    icon = try { pm.getApplicationIcon(pkg) } catch (_: Exception) { null },
                    previewResPrefix = previewMap[pkg] ?: "",
                )
            } catch (_: Exception) {
                null
            }
        }
    }

    LaunchedEffect(Unit) { refreshPacks() }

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
                title = stringResource(R.string.system_themes_title),
                scrollBehavior = scrollBehavior,
                collapsedByDefault = false,
                containerColor = MaterialTheme.colorScheme.surface,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = 6.dp,
                    bottom = ThemeStoreTokens.FloatingToolbarClearance,
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ExpressiveSegmentedButtonRow(
                options = segmentOptions,
                selectedValue = selectedTab,
                onValueSelected = { selectedTab = it },
                modifier = Modifier.fillMaxWidth(),
            )

            val motionScheme = MaterialTheme.motionScheme
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    if (reducedMotion) {
                        ContentTransform(fadeIn(snap()), fadeOut(snap()))
                    } else {
                        fadeIn(motionScheme.defaultEffectsSpec())
                            .togetherWith(fadeOut(motionScheme.fastEffectsSpec()))
                    }
                },
                label = "SystemThemePackagesTabContent",
            ) { tabIndex ->
                val packs = if (tabIndex == 0) signalPacks else wifiPacks
                val category = if (tabIndex == 0) CATEGORY_SIGNAL else CATEGORY_WIFI
                val groupTitle = stringResource(
                    if (tabIndex == 0) R.string.section_signal_icons else R.string.section_wifi_icons,
                )

                if (packs.isEmpty()) {
                    EmptyOverlayPackagesCard()
                } else {
                    PreferenceGroup(title = groupTitle) {
                        packs.forEach { item ->
                            item {
                                SegmentedOverlayPackRow(
                                    item = item,
                                    isSignal = tabIndex == 0,
                                    onApply = {
                                        val proxy = viewModel.getThemeEngineProxy()
                                        proxy.setCategoryTheme(category, item.packageName)
                                        proxy.setIconThemeWithTargets(
                                            item.packageName,
                                            (proxy.getIconThemeTargets() + listOf(
                                                if (tabIndex == 0) "signal" else "wifi",
                                            )).distinct(),
                                        )
                                        proxy.notifyThemeChanged()
                                        refreshPacks()
                                    },
                                    onDisable = {
                                        val proxy = viewModel.getThemeEngineProxy()
                                        proxy.clearCategoryTheme(category)
                                        proxy.notifyThemeChanged()
                                        refreshPacks()
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SegmentedOverlayPackRow(
    item: OverlayPackItem,
    isSignal: Boolean,
    onApply: () -> Unit,
    onDisable: () -> Unit,
) {
    val shape = preferenceShape(LocalPreferencePosition.current)
    val containerColor = if (item.isActive) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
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
                )
                if (item.isActive) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.theme_applied),
                            style = MaterialTheme.typography.labelSmallEmphasized,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                } else {
                    Text(
                        text = item.packageName.substringAfterLast('.'),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            if (item.isActive) {
                OutlinedButton(
                    onClick = onDisable,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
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
                    )
                }
            } else {
                ExpressiveMorphButton(
                    onClick = onApply,
                    selected = true,
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                ) {
                    Text(stringResource(R.string.apply))
                }
            }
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
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ExpressiveMorphContainer(
            active = false,
            inactivePreset = ExpressiveShapePreset.COOKIE_9,
            activePreset = ExpressiveShapePreset.SOFT_BURST,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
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
    val resIds = (1..4).mapNotNull { i ->
        val id = context.resources.getIdentifier("${prefix}_$i", "drawable", context.packageName)
        if (id != 0) id else null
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
