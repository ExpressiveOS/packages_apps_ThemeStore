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

@file:OptIn(
    ExperimentalLayoutApi::class,
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalFoundationApi::class,
)

package com.android.axion.axthemestore.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.axion.axthemestore.R
import com.android.axion.axthemestore.data.model.Theme
import com.android.axion.axthemestore.data.model.ThemeInstallState
import com.android.axion.axthemestore.data.model.ThemeOverlay
import com.android.axion.axthemestore.data.model.formatFileSize
import com.android.axion.axthemestore.data.model.hasUpdate
import com.android.axion.axthemestore.ui.components.AsyncNetworkImage
import com.android.axion.axthemestore.ui.components.BackGesturePreview
import com.android.axion.axthemestore.ui.components.BatteryStylePreview
import com.android.axion.axthemestore.ui.components.ChargingAnimationBannerPreview
import com.android.axion.axthemestore.ui.components.ThemePackagePreview
import com.android.axion.axthemestore.ui.components.categoryIcon
import com.android.axion.axthemestore.ui.components.previewResIdsFor
import com.android.axion.axthemestore.ui.theme.ThemeStoreTokens
import com.android.axion.axthemestore.viewmodel.ThemeStoreViewModel
import com.android.axion.compose.expressive.ExpressiveBlurSurface
import com.android.axion.compose.expressive.ExpressiveMorphButton
import com.android.axion.compose.expressive.ExpressiveMorphContainer
import com.android.axion.compose.expressive.ExpressiveMorphLoadingIndicator
import com.android.axion.compose.expressive.ExpressiveShapePreset
import com.android.axion.compose.expressive.ExpressiveWavyLinearProgress
import com.android.axion.compose.expressive.rememberExpressiveHaptics
import com.android.axion.compose.expressive.rememberExpressiveReducedMotion
import com.android.axion.compose.preferences.ExpressiveSwitch
import com.android.axion.compose.preferences.LocalPreferencePosition
import com.android.axion.compose.preferences.PreferenceGroup
import com.android.axion.compose.preferences.preferenceShape
import com.android.axion.compose.scaffold.AxionLargeTopAppBar
import com.android.axion.compose.scaffold.ExpressiveBackButton
import com.android.axion.compose.theme.EmphasizedTabularStyle
import com.android.axion.compose.theme.withTabularNums

@Composable
fun ThemeDetailScreen(
    theme: Theme,
    viewModel: ThemeStoreViewModel,
    onBackClick: () -> Unit,
) {
    val themeStates by viewModel.themeStates.collectAsStateWithLifecycle()
    val installState = themeStates[theme.id] ?: ThemeInstallState.NotInstalled
    val pendingChanges by viewModel.pendingComponentChanges.collectAsStateWithLifecycle()
    val hasPendingChanges = pendingChanges.containsKey(theme.id)
    val reducedMotion = rememberExpressiveReducedMotion()
    val layoutDirection = LocalLayoutDirection.current
    var fullscreenPreviewPage by rememberSaveable(theme.id) { mutableStateOf<Int?>(null) }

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
                title = theme.name,
                scrollBehavior = scrollBehavior,
                collapsedByDefault = true,
                containerColor = MaterialTheme.colorScheme.surface,
                navigationIcon = { ExpressiveBackButton(onClick = onBackClick) },
            )
        },
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                ExpressiveBlurSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = ThemeStoreTokens.BentoCardShape,
                    tintColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Box(modifier = Modifier.padding(16.dp)) {
                        InstallSection(
                            theme = theme,
                            installState = installState,
                            hasPendingChanges = hasPendingChanges,
                            onDownloadClick = { viewModel.downloadTheme(theme) },
                            onInstallClick = { viewModel.installTheme(theme) },
                            onApplyClick = {
                                if (theme.isUiStyle) {
                                    viewModel.applyUiStyle(theme)
                                } else {
                                    viewModel.applyTheme(theme)
                                }
                            },
                            onApplyPendingClick = { viewModel.applyPendingChanges(theme) },
                            onDisableClick = { viewModel.disableTheme(theme) },
                            onUninstallClick = {
                                viewModel.uninstallTheme(theme, onComplete = onBackClick)
                            },
                            onClearError = { viewModel.clearError(theme.id) },
                        )
                    }
                }
            }
        },
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = paddingValues.calculateStartPadding(layoutDirection) + 16.dp,
                    end = paddingValues.calculateEndPadding(layoutDirection) + 16.dp,
                    top = paddingValues.calculateTopPadding() + 8.dp,
                    bottom = paddingValues.calculateBottomPadding() + 16.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (installState is ThemeInstallState.Error) {
                InlineErrorRetryBanner(
                    message = installState.message,
                    onRetry = {
                        viewModel.clearError(theme.id)
                        if (theme.isUiStyle) {
                            viewModel.applyUiStyle(theme)
                        } else {
                            viewModel.downloadTheme(theme)
                        }
                    },
                    onDismiss = { viewModel.clearError(theme.id) },
                )
            }

            // Bento Hero Preview Stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ThemeStoreTokens.BentoCardShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(ThemeStoreTokens.BentoStageShape),
                ) {
                    DetailPreviewBox(
                        theme = theme,
                        installState = installState,
                        onOpenFullscreen = { page -> fullscreenPreviewPage = page },
                    )
                }
            }

            // Metadata Bento Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ThemeStoreTokens.BentoCardShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(20.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = theme.name,
                            style = MaterialTheme.typography.headlineSmallEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (theme.author.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.theme_by_author, theme.author),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    ExpressiveMorphContainer(
                        active = installState is ThemeInstallState.Installed,
                        inactivePreset = ExpressiveShapePreset.COOKIE_7,
                        activePreset = ExpressiveShapePreset.PILL,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            imageVector = categoryIcon(theme),
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                if (theme.version.isNotEmpty() || theme.totalFileSize > 0) {
                    Spacer(modifier = Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (theme.version.isNotEmpty()) {
                            MetadataPill(text = stringResource(R.string.version_format, theme.version))
                        }
                        if (theme.totalFileSize > 0) {
                            MetadataPill(text = theme.totalFileSize.formatFileSize())
                        }
                    }
                }

                if (theme.description.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = theme.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (theme.tags.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        items(theme.tags.size) { index ->
                            TagChip(tag = theme.tags[index])
                        }
                    }
                }
            }

            // Segmented 24dp/4dp Components Group
            val firstUnifiedOverlay = if (theme.isUnified) theme.overlays.firstOrNull() else null
            if (firstUnifiedOverlay != null) {
                val packageName = firstUnifiedOverlay.packageName
                val isInstalled = installState is ThemeInstallState.Installed ||
                    installState is ThemeInstallState.InstalledInactive

                val categoryThemes by viewModel.categoryThemesState.collectAsStateWithLifecycle()

                if (firstUnifiedOverlay.targets.isNotEmpty()) {
                    val headerTitle = if (hasPendingChanges) {
                        "${stringResource(R.string.components)} \u00b7 ${stringResource(R.string.pending_changes)}"
                    } else {
                        stringResource(R.string.components)
                    }
                    PreferenceGroup(title = headerTitle) {
                        firstUnifiedOverlay.targets.forEach { target ->
                            val isFromThisTheme = categoryThemes[target] == packageName
                            val currentThemePkg = categoryThemes[target]
                            val pendingSet = pendingChanges[theme.id]
                            val isEnabled = when {
                                pendingSet != null -> pendingSet.contains(target)
                                isFromThisTheme -> true
                                else -> false
                            }

                            item {
                                ComponentSelectionItem(
                                    componentId = target,
                                    isEnabled = isEnabled,
                                    isToggleable = isInstalled,
                                    currentSource = if (!isFromThisTheme && currentThemePkg != null) {
                                        currentThemePkg.substringAfterLast('.')
                                    } else {
                                        null
                                    },
                                    onToggle = { enabled ->
                                        if (isInstalled) {
                                            viewModel.toggleComponent(theme, target, enabled)
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            } else if (theme.overlays.isNotEmpty() && !theme.isUiStyle) {
                PreferenceGroup(title = stringResource(R.string.components)) {
                    theme.overlays.forEach { overlay ->
                        item {
                            ComponentOverlayItem(overlay = overlay)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    val activeFullscreenPage = fullscreenPreviewPage
    if (activeFullscreenPage != null && theme.previewImages.isNotEmpty()) {
        FullscreenPreviewDialog(
            themeName = theme.name,
            previewImages = theme.previewImages,
            initialPage = activeFullscreenPage.coerceIn(0, theme.previewImages.lastIndex),
            onDismiss = { fullscreenPreviewPage = null },
        )
    }
}

@Composable
private fun InlineErrorRetryBanner(
    message: String,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ThemeStoreTokens.BentoCardShape)
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = stringResource(R.string.error_prefix, message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.dismiss),
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 8.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            ExpressiveMorphButton(
                onClick = onRetry,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                selected = true,
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
            ) {
                Text(stringResource(R.string.retry))
            }
        }
    }
}

@Composable
private fun MetadataPill(text: String) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(horizontal = 12.dp, vertical = 5.dp),
    ) {
        Text(
            text = text,
            style = EmphasizedTabularStyle(MaterialTheme.typography.labelMediumEmphasized),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TagChip(tag: String) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = tag,
            style = MaterialTheme.typography.labelMediumEmphasized,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
}

@Composable
private fun ComponentOverlayItem(overlay: ThemeOverlay) {
    val shape = preferenceShape(LocalPreferencePosition.current)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = componentDisplayName(overlay.componentId),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = overlay.targetPackage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (overlay.fileSize > 0) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = overlay.fileSize.formatFileSize(),
                style = MaterialTheme.typography.labelMedium.withTabularNums(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun componentDisplayName(componentId: String): String {
    return when (componentId) {
        "statusbar_wifi", "wifi" -> stringResource(R.string.component_wifi_icons)
        "statusbar_signal", "signal" -> stringResource(R.string.component_signal_icons)
        "android" -> stringResource(R.string.component_android_framework)
        "systemui", "systemui_icons" -> stringResource(R.string.component_systemui)
        "ui_qs" -> stringResource(R.string.component_qs_style)
        "ui_volume" -> stringResource(R.string.component_volume_style)
        "ui_style" -> stringResource(R.string.ui_style)
        "back_gesture" -> stringResource(R.string.component_back_gesture)
        "charging_animation" -> stringResource(R.string.component_charging_animation)
        "battery_style" -> stringResource(R.string.component_battery_style)
        else -> componentId.replace('_', ' ').replaceFirstChar { it.uppercase() }
    }
}

@Composable
private fun componentDescription(componentId: String): String {
    return when (componentId) {
        "statusbar_wifi", "wifi" -> stringResource(R.string.component_wifi_icons_desc)
        "statusbar_signal", "signal" -> stringResource(R.string.component_signal_icons_desc)
        "android" -> stringResource(R.string.component_android_framework_desc)
        "systemui", "systemui_icons" -> stringResource(R.string.component_systemui_desc)
        "ui_qs" -> stringResource(R.string.component_qs_style_desc)
        "ui_volume" -> stringResource(R.string.component_volume_style_desc)
        "ui_style" -> stringResource(R.string.component_ui_style_desc)
        else -> stringResource(R.string.component_generic_desc)
    }
}

@Composable
private fun ComponentSelectionItem(
    componentId: String,
    isEnabled: Boolean,
    isToggleable: Boolean,
    currentSource: String? = null,
    onToggle: (Boolean) -> Unit,
) {
    val shape = preferenceShape(LocalPreferencePosition.current)
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(shape)
            .background(
                if (isEnabled) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
            )
            .then(
                if (isToggleable) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = ripple(),
                        onClick = { onToggle(!isEnabled) },
                    )
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = componentDisplayName(componentId),
                style = MaterialTheme.typography.titleMedium,
                color = if (isEnabled) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
            if (currentSource != null) {
                Text(
                    text = stringResource(R.string.currently_from_source, currentSource),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isEnabled) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            } else {
                Text(
                    text = componentDescription(componentId),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isEnabled) {
                        MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }

        Spacer(modifier = Modifier.width(16.dp))

        if (isToggleable) {
            ExpressiveSwitch(
                checked = isEnabled,
                onCheckedChange = onToggle,
                interactionSource = interactionSource,
            )
        } else {
            Icon(
                imageVector = if (isEnabled) Icons.Rounded.Check else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (isEnabled) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                },
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun ActiveThemeStatusBadge(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.theme_currently_applied),
            style = MaterialTheme.typography.labelLargeEmphasized,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AdaptiveActionPair(
    isLargeFont: Boolean,
    first: @Composable (Modifier) -> Unit,
    second: @Composable (Modifier) -> Unit,
) {
    if (isLargeFont) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            first(Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp))
            second(Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp))
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            first(Modifier.weight(1f).defaultMinSize(minHeight = 48.dp))
            second(Modifier.weight(1f).defaultMinSize(minHeight = 48.dp))
        }
    }
}

@Composable
private fun InstallSection(
    theme: Theme,
    installState: ThemeInstallState,
    hasPendingChanges: Boolean,
    onDownloadClick: () -> Unit,
    onInstallClick: () -> Unit,
    onApplyClick: () -> Unit,
    onApplyPendingClick: () -> Unit,
    onDisableClick: () -> Unit,
    onUninstallClick: () -> Unit,
    onClearError: () -> Unit,
) {
    val isLargeFont = LocalConfiguration.current.fontScale >= 1.5f

    Column(modifier = Modifier.fillMaxWidth()) {
        if (theme.isUiStyle) {
            when (installState) {
                is ThemeInstallState.Installed -> {
                    ActiveThemeStatusBadge()
                }
                is ThemeInstallState.Error -> {
                    ErrorActionSection(
                        message = installState.message,
                        isLargeFont = isLargeFont,
                        onRetry = {
                            onClearError()
                            onApplyClick()
                        },
                        onDismiss = onClearError,
                    )
                }
                else -> {
                    ExpressiveMorphButton(
                        onClick = onApplyClick,
                        selected = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.apply),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            return
        }

        when (installState) {
            is ThemeInstallState.NotInstalled -> {
                ExpressiveMorphButton(
                    onClick = onDownloadClick,
                    selected = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                ) {
                    Text(
                        text = stringResource(R.string.download),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            is ThemeInstallState.Downloaded -> {
                ExpressiveMorphButton(
                    onClick = onInstallClick,
                    selected = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                ) {
                    Text(
                        text = stringResource(R.string.install),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            is ThemeInstallState.InstalledInactive -> {
                val hasUpdate = theme.hasUpdate(installState.installedVersionCode)
                val hasSelection = if (theme.isUnified) hasPendingChanges else true

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (hasUpdate) {
                        ExpressiveMorphButton(
                            onClick = onDownloadClick,
                            selected = true,
                            containerColor = MaterialTheme.colorScheme.tertiary,
                            contentColor = MaterialTheme.colorScheme.onTertiary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Update,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                            },
                        ) {
                            Text(
                                text = stringResource(R.string.update_to, theme.version),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    AdaptiveActionPair(
                        isLargeFont = isLargeFont,
                        first = { btnModifier ->
                            ExpressiveMorphButton(
                                onClick = onApplyClick,
                                enabled = hasSelection,
                                selected = true,
                                modifier = btnModifier,
                            ) {
                                Text(
                                    text = stringResource(R.string.apply),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        },
                        second = { btnModifier ->
                            OutlinedButton(
                                onClick = onUninstallClick,
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                                modifier = btnModifier,
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error,
                                ),
                            ) {
                                Text(
                                    text = stringResource(R.string.uninstall),
                                    style = MaterialTheme.typography.labelLargeEmphasized,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        },
                    )
                }
            }

            is ThemeInstallState.Installed -> {
                val hasUpdate = theme.hasUpdate(installState.installedVersionCode)
                if (hasUpdate) {
                    ExpressiveMorphButton(
                        onClick = onDownloadClick,
                        selected = true,
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Update,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                    ) {
                        Text(
                            text = stringResource(R.string.update_to, theme.version),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (hasPendingChanges) {
                            ExpressiveMorphButton(
                                onClick = onApplyPendingClick,
                                selected = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.apply_changes),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        } else {
                            ActiveThemeStatusBadge()
                        }

                        AdaptiveActionPair(
                            isLargeFont = isLargeFont,
                            first = { btnModifier ->
                                OutlinedButton(
                                    onClick = onDisableClick,
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                    modifier = btnModifier,
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                ) {
                                    Text(
                                        text = stringResource(R.string.disable),
                                        style = MaterialTheme.typography.labelLargeEmphasized,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            },
                            second = { btnModifier ->
                                OutlinedButton(
                                    onClick = onUninstallClick,
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                    modifier = btnModifier,
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.error,
                                    ),
                                ) {
                                    Text(
                                        text = stringResource(R.string.uninstall),
                                        style = MaterialTheme.typography.labelLargeEmphasized,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            },
                        )
                    }
                }
            }

            is ThemeInstallState.Downloading -> {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.downloading, installState.currentOverlay),
                            style = MaterialTheme.typography.bodyMediumEmphasized,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondaryContainer)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "${(installState.progress * 100).toInt()}%",
                                style = EmphasizedTabularStyle(MaterialTheme.typography.labelMediumEmphasized),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    ExpressiveWavyLinearProgress(
                        progress = installState.progress,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            is ThemeInstallState.Installing -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ExpressiveMorphLoadingIndicator(
                        size = 36.dp,
                        contained = true,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.installing),
                        style = MaterialTheme.typography.bodyLargeEmphasized,
                    )
                }
            }

            is ThemeInstallState.PartiallyInstalled -> {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(
                            R.string.components_installed,
                            installState.installedOverlays.size,
                            installState.totalOverlays,
                        ),
                        style = MaterialTheme.typography.bodySmall.withTabularNums(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    ExpressiveMorphButton(
                        onClick = onDownloadClick,
                        selected = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                    ) {
                        Text(
                            text = stringResource(R.string.resume_installation),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            is ThemeInstallState.Error -> {
                ErrorActionSection(
                    message = installState.message,
                    isLargeFont = isLargeFont,
                    onRetry = {
                        onClearError()
                        onDownloadClick()
                    },
                    onDismiss = onClearError,
                )
            }
        }
    }
}

@Composable
private fun ErrorActionSection(
    message: String,
    isLargeFont: Boolean,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.error_prefix, message),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
        Spacer(modifier = Modifier.height(10.dp))
        AdaptiveActionPair(
            isLargeFont = isLargeFont,
            first = { btnModifier ->
                OutlinedButton(
                    onClick = onDismiss,
                    shape = CircleShape,
                    modifier = btnModifier,
                ) {
                    Text(
                        text = stringResource(R.string.cancel),
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
            second = { btnModifier ->
                ExpressiveMorphButton(
                    onClick = onRetry,
                    selected = true,
                    modifier = btnModifier,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                ) {
                    Text(
                        text = stringResource(R.string.retry),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
        )
    }
}

@Composable
private fun DetailPreviewBox(
    theme: Theme,
    installState: ThemeInstallState,
    onOpenFullscreen: (Int) -> Unit,
) {
    val packageName = theme.overlays.firstOrNull()?.packageName ?: ""
    val category = theme.category.ifEmpty { theme.overlays.firstOrNull()?.componentId ?: "" }
    val context = LocalContext.current
    val reducedMotion = rememberExpressiveReducedMotion()
    val haptics = rememberExpressiveHaptics()
    val resIds = remember(packageName) { previewResIdsFor(context, packageName) }
    val isInstalled = installState is ThemeInstallState.Installed ||
        installState is ThemeInstallState.InstalledInactive

    val isChargingAnim = packageName.contains("charging_animation") || category.contains("charging_animation")
    val bgModifier = if (isChargingAnim) {
        Modifier.background(Color.Black)
    } else {
        Modifier.background(
            brush = Brush.linearGradient(
                colors = listOf(
                    MaterialTheme.colorScheme.surfaceContainer,
                    MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
            ),
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(bgModifier),
        contentAlignment = Alignment.Center,
    ) {
        when {
            isChargingAnim -> {
                ChargingAnimationBannerPreview(
                    packageName = packageName,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            packageName.contains("battery") || category.contains("battery") -> {
                BatteryStylePreview(
                    packageName = packageName,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            packageName.contains("back_gesture") || category.contains("back_gesture") -> {
                BackGesturePreview(modifier = Modifier.fillMaxSize())
            }
            resIds.isNotEmpty() -> {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    resIds.forEach { resId ->
                        Image(
                            painter = painterResource(resId),
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurface),
                        )
                    }
                }
            }
            theme.previewImages.isNotEmpty() -> {
                val pageCount = theme.previewImages.size
                val pagerState = rememberPagerState(pageCount = { pageCount })
                val pageAnnouncement = stringResource(
                    R.string.preview_page_indicator,
                    pagerState.currentPage + 1,
                    pageCount,
                )
                val zoomLabel = stringResource(R.string.tap_to_zoom_preview)

                Box(modifier = Modifier.fillMaxSize()) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                    ) { page ->
                        val screenshotDesc = stringResource(
                            R.string.theme_preview_screenshot_desc,
                            theme.name,
                            page + 1,
                            pageCount,
                        )
                        AsyncNetworkImage(
                            url = theme.previewImages[page],
                            contentDescription = screenshotDesc,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable(
                                    role = Role.Button,
                                    onClickLabel = zoomLabel,
                                    onClick = {
                                        haptics.performStepTick()
                                        onOpenFullscreen(page)
                                    },
                                ),
                        )
                    }

                    // Subtle zoom affordance badge
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.52f))
                            .padding(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ZoomIn,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                    }

                    // Pager dots + TalkBack live page announcement
                    if (pageCount > 1) {
                        PreviewPagerIndicator(
                            pageCount = pageCount,
                            currentPage = pagerState.currentPage,
                            reducedMotion = reducedMotion,
                            announcement = pageAnnouncement,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 10.dp),
                        )
                    }
                }
            }
            isInstalled && packageName.isNotEmpty() -> {
                ThemePackagePreview(
                    packageName = packageName,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            else -> {
                ExpressiveMorphContainer(
                    active = false,
                    inactivePreset = ExpressiveShapePreset.COOKIE_9,
                    activePreset = ExpressiveShapePreset.SOFT_BURST,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(72.dp),
                ) {
                    Icon(
                        imageVector = categoryIcon(theme),
                        contentDescription = null,
                        modifier = Modifier.size(36.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewPagerIndicator(
    pageCount: Int,
    currentPage: Int,
    reducedMotion: Boolean,
    announcement: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.52f))
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = announcement
                liveRegion = LiveRegionMode.Polite
            },
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(pageCount) { index ->
            val selected = index == currentPage
            val width by animateDpAsState(
                targetValue = if (selected) 18.dp else 6.dp,
                animationSpec = if (reducedMotion) {
                    snap()
                } else {
                    MaterialTheme.motionScheme.fastSpatialSpec()
                },
                label = "DetailPagerDotWidth",
            )
            Box(
                modifier = Modifier
                    .size(width = width, height = 6.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) Color.White else Color.White.copy(alpha = 0.45f),
                    ),
            )
        }
    }
}

@Composable
private fun FullscreenPreviewDialog(
    themeName: String,
    previewImages: List<String>,
    initialPage: Int,
    onDismiss: () -> Unit,
) {
    val reducedMotion = rememberExpressiveReducedMotion()
    val haptics = rememberExpressiveHaptics()
    val pageCount = previewImages.size
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { pageCount })
    var isZoomed by remember { mutableStateOf(false) }

    LaunchedEffect(pagerState.currentPage) {
        isZoomed = false
    }

    val pageLabel = stringResource(
        R.string.preview_page_indicator,
        pagerState.currentPage + 1,
        pageCount,
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f)),
        ) {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !isZoomed,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                var zoomScale by remember(page) { mutableFloatStateOf(1f) }
                var panOffset by remember(page) { mutableStateOf(Offset.Zero) }

                LaunchedEffect(pagerState.currentPage) {
                    if (pagerState.currentPage != page) {
                        zoomScale = 1f
                        panOffset = Offset.Zero
                    }
                }

                val screenshotDesc = stringResource(
                    R.string.theme_preview_screenshot_desc,
                    themeName,
                    page + 1,
                    pageCount,
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(page) {
                            detectTapGestures(
                                onDoubleTap = {
                                    haptics.performStepTick()
                                    if (zoomScale > 1.05f) {
                                        zoomScale = 1f
                                        panOffset = Offset.Zero
                                        isZoomed = false
                                    } else {
                                        zoomScale = 2.5f
                                        isZoomed = true
                                    }
                                },
                            )
                        }
                        .pointerInput(page) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                do {
                                    val event = awaitPointerEvent()
                                    val pressedCount = event.changes.count { it.pressed }
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    if (pressedCount > 1 || zoomScale > 1.01f) {
                                        val nextScale = (zoomScale * zoomChange).coerceIn(1f, 4f)
                                        zoomScale = nextScale
                                        if (nextScale <= 1.01f) {
                                            zoomScale = 1f
                                            panOffset = Offset.Zero
                                            isZoomed = false
                                        } else {
                                            isZoomed = true
                                            val maxX = (size.width * (nextScale - 1f)) / 2f
                                            val maxY = (size.height * (nextScale - 1f)) / 2f
                                            panOffset = Offset(
                                                x = (panOffset.x + panChange.x).coerceIn(-maxX, maxX),
                                                y = (panOffset.y + panChange.y).coerceIn(-maxY, maxY),
                                            )
                                        }
                                        event.changes.forEach { change ->
                                            if (change.positionChanged()) {
                                                change.consume()
                                            }
                                        }
                                    }
                                } while (event.changes.any { it.pressed })
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    AsyncNetworkImage(
                        url = previewImages[page],
                        contentDescription = screenshotDesc,
                        contentScale = ContentScale.Fit,
                        overrideSize = null,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = zoomScale
                                scaleY = zoomScale
                                translationX = panOffset.x
                                translationY = panOffset.y
                            },
                    )
                }
            }

            // Top bar with horizontal displayCutout clearance and localized Close button (>= 48dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = pageLabel,
                        style = EmphasizedTabularStyle(MaterialTheme.typography.labelLargeEmphasized),
                        color = Color.White,
                    )
                }

                FilledTonalIconButton(
                    onClick = {
                        haptics.performStepTick()
                        onDismiss()
                    },
                    modifier = Modifier.size(48.dp),
                    shape = IconButtonDefaults.smallRoundShape,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = Color.Black.copy(alpha = 0.65f),
                        contentColor = Color.White,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.close_preview),
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            if (pageCount > 1) {
                PreviewPagerIndicator(
                    pageCount = pageCount,
                    currentPage = pagerState.currentPage,
                    reducedMotion = reducedMotion,
                    announcement = pageLabel,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                        .padding(bottom = 24.dp),
                )
            }
        }
    }
}
