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
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalFoundationApi::class,
)

package com.android.axion.axthemestore.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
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
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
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
import com.android.axion.compose.expressive.rememberExpressiveReducedMotion
import com.android.axion.compose.preferences.ExpressiveSwitch
import com.android.axion.compose.preferences.PreferenceGroup
import com.android.axion.compose.preferences.LocalPreferencePosition
import com.android.axion.compose.preferences.preferenceShape
import com.android.axion.compose.scaffold.AxionLargeTopAppBar
import com.android.axion.compose.scaffold.ExpressiveBackButton
import com.android.axion.compose.theme.EmphasizedTabularStyle
import com.android.axion.compose.theme.withTabularNums
import androidx.compose.animation.core.snap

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
                            onApplyClick = { viewModel.applyTheme(theme) },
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
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Bento Hero Preview Stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ThemeStoreTokens.BentoCardShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(ThemeStoreTokens.BentoStageShape),
                ) {
                    DetailPreviewBox(theme = theme, installState = installState)
                }
            }

            // Metadata Bento Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ThemeStoreTokens.BentoCardShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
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
                                text = "by ${theme.author}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (theme.version.isNotEmpty()) {
                            MetadataPill(text = "v${theme.version}")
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
            if (theme.isUnified && theme.overlays.isNotEmpty()) {
                val overlay = theme.overlays.first()
                val packageName = overlay.packageName
                val isInstalled = installState is ThemeInstallState.Installed ||
                    installState is ThemeInstallState.InstalledInactive

                val categoryThemes by viewModel.categoryThemesState.collectAsStateWithLifecycle()

                if (overlay.targets.isNotEmpty()) {
                    val headerTitle = if (hasPendingChanges) {
                        "${stringResource(R.string.components)} \u00b7 ${stringResource(R.string.pending_changes)}"
                    } else {
                        stringResource(R.string.components)
                    }
                    PreferenceGroup(title = headerTitle) {
                        overlay.targets.forEach { target ->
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
}

@Composable
private fun MetadataPill(text: String) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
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
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = getComponentDisplayName(overlay.componentId),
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
            Text(
                text = overlay.fileSize.formatFileSize(),
                style = MaterialTheme.typography.labelMedium.withTabularNums(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun getComponentDisplayName(componentId: String): String {
    return when (componentId) {
        "statusbar_wifi", "wifi" -> "WiFi Icons"
        "statusbar_signal", "signal" -> "Signal Icons"
        "android" -> "Android Framework"
        "systemui", "systemui_icons" -> "System UI"
        "ui_qs" -> "QuickSettings Style"
        "ui_volume" -> "Volume Panel Style"
        "ui_style" -> "UI Style"
        else -> componentId.replaceFirstChar { it.uppercase() }
    }
}

private fun getComponentDescription(componentId: String): String {
    return when (componentId) {
        "statusbar_wifi", "wifi" -> "WiFi signal indicators in status bar"
        "statusbar_signal", "signal" -> "Mobile network indicators in status bar"
        "android" -> "Core Android framework icons"
        "systemui", "systemui_icons" -> "Status bar and quick settings icons"
        "ui_qs" -> "QuickSettings tiles and brightness slider style"
        "ui_volume" -> "Volume panel appearance"
        "ui_style" -> "Overall UI appearance"
        else -> "Theme component"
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
            .clip(shape)
            .background(
                if (isEnabled) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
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
                text = getComponentDisplayName(componentId),
                style = MaterialTheme.typography.titleMedium,
                color = if (isEnabled) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
            if (currentSource != null) {
                Text(
                    text = "Currently from: $currentSource",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            } else {
                Text(
                    text = getComponentDescription(componentId),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isEnabled) {
                        MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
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
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(22.dp),
            )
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
    Column(modifier = Modifier.fillMaxWidth()) {
        if (theme.isUiStyle) {
            when (installState) {
                is ThemeInstallState.Installed -> {
                    ExpressiveMorphButton(
                        onClick = {},
                        enabled = false,
                        selected = true,
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                    ) {
                        Text(stringResource(R.string.active))
                    }
                }
                is ThemeInstallState.Error -> {
                    ErrorActionSection(
                        message = installState.message ?: "",
                        onRetry = {
                            onClearError()
                            onApplyClick()
                        },
                    )
                }
                else -> {
                    ExpressiveMorphButton(
                        onClick = onApplyClick,
                        selected = true,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.apply))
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
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                ) {
                    Text(stringResource(R.string.download))
                }
            }

            is ThemeInstallState.Downloaded -> {
                ExpressiveMorphButton(
                    onClick = onInstallClick,
                    selected = true,
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                ) {
                    Text(stringResource(R.string.install))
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
                            onClick = onInstallClick,
                            selected = true,
                            containerColor = MaterialTheme.colorScheme.tertiary,
                            contentColor = MaterialTheme.colorScheme.onTertiary,
                            modifier = Modifier.fillMaxWidth(),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Update,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                            },
                        ) {
                            Text(stringResource(R.string.update_to, theme.version))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ExpressiveMorphButton(
                            onClick = onApplyClick,
                            enabled = hasSelection,
                            selected = true,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(R.string.apply))
                        }

                        OutlinedButton(
                            onClick = onUninstallClick,
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error,
                            ),
                        ) {
                            Text(
                                text = stringResource(R.string.uninstall),
                                style = MaterialTheme.typography.labelLargeEmphasized,
                            )
                        }
                    }
                }
            }

            is ThemeInstallState.Installed -> {
                val hasUpdate = theme.hasUpdate(installState.installedVersionCode)
                if (hasUpdate) {
                    ExpressiveMorphButton(
                        onClick = onInstallClick,
                        selected = true,
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary,
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Update,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                    ) {
                        Text(stringResource(R.string.update_to, theme.version))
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
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(stringResource(R.string.apply_changes))
                            }
                        } else {
                            ExpressiveMorphButton(
                                onClick = {},
                                selected = false,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                hapticOnClick = false,
                                modifier = Modifier.fillMaxWidth(),
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                            ) {
                                Text(stringResource(R.string.active))
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            OutlinedButton(
                                onClick = onDisableClick,
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                            ) {
                                Text(
                                    text = stringResource(R.string.disable),
                                    style = MaterialTheme.typography.labelLargeEmphasized,
                                )
                            }

                            OutlinedButton(
                                onClick = onUninstallClick,
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error,
                                ),
                            ) {
                                Text(
                                    text = stringResource(R.string.uninstall),
                                    style = MaterialTheme.typography.labelLargeEmphasized,
                                )
                            }
                        }
                    }
                }
            }

            is ThemeInstallState.Downloading -> {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.downloading, installState.currentOverlay),
                            style = MaterialTheme.typography.bodyMediumEmphasized,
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
                        onClick = onInstallClick,
                        selected = true,
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                    ) {
                        Text(stringResource(R.string.resume_installation))
                    }
                }
            }

            is ThemeInstallState.Error -> {
                ErrorActionSection(
                    message = installState.message,
                    onRetry = {
                        onClearError()
                        onDownloadClick()
                    },
                )
            }
        }
    }
}

@Composable
private fun ErrorActionSection(
    message: String,
    onRetry: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.error_prefix, message),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
        Spacer(modifier = Modifier.height(8.dp))
        ExpressiveMorphButton(
            onClick = onRetry,
            selected = true,
            modifier = Modifier.fillMaxWidth(),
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

@Composable
private fun DetailPreviewBox(
    theme: Theme,
    installState: ThemeInstallState,
) {
    val packageName = theme.overlays.firstOrNull()?.packageName ?: ""
    val category = theme.category.ifEmpty { theme.overlays.firstOrNull()?.componentId ?: "" }
    val context = LocalContext.current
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
                        val drawable = remember(resId) {
                            ContextCompat.getDrawable(context, resId)
                        }
                        if (drawable != null) {
                            Image(
                                bitmap = remember(drawable) {
                                    drawable.toBitmap().asImageBitmap()
                                },
                                contentDescription = null,
                                modifier = Modifier.size(48.dp),
                                colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurface),
                            )
                        }
                    }
                }
            }
            theme.previewImages.isNotEmpty() -> {
                val pagerState = rememberPagerState(pageCount = { theme.previewImages.size })
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                ) { page ->
                    AsyncNetworkImage(
                        url = theme.previewImages[page],
                        contentDescription = theme.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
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
