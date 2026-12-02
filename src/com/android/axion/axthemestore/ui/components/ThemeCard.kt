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
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalGlideComposeApi::class,
)

package com.android.axion.axthemestore.ui.components

import android.content.Context
import android.util.Log
import android.util.LruCache
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SignalCellular4Bar
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.axion.axthemestore.R
import com.android.axion.axthemestore.data.model.Theme
import com.android.axion.axthemestore.data.model.ThemeInstallState
import com.android.axion.axthemestore.data.model.formatFileSize
import com.android.axion.axthemestore.data.model.hasUpdate
import com.android.axion.axthemestore.ui.theme.ThemeStoreTokens
import com.android.axion.compose.expressive.ExpressiveMorphButton
import com.android.axion.compose.expressive.ExpressiveMorphContainer
import com.android.axion.compose.expressive.ExpressiveMorphLoadingIndicator
import com.android.axion.compose.expressive.ExpressiveShapePreset
import com.android.axion.compose.expressive.ExpressiveWavyCircularProgress
import com.android.axion.compose.expressive.ExpressiveWavyLinearProgress
import com.android.axion.compose.expressive.rememberExpressiveHaptics
import com.android.axion.compose.expressive.rememberExpressiveReducedMotion
import com.android.axion.compose.theme.EmphasizedTabularStyle
import com.android.axion.compose.theme.withTabularNums
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage
import java.util.concurrent.ConcurrentHashMap

/**
 * 24.dp M3 Expressive tonal bento card (`surfaceContainerHigh` outer `#1C1C1C` in Pure Black +
 * `surfaceContainer` recessed stage) with morphing `ExpressiveMorphContainer` shape badges,
 * wavy download/install progress, and morphing `ExpressiveMorphButton` *Apply* / *Active* pills.
 */
@Composable
fun ThemeCard(
    theme: Theme,
    installState: ThemeInstallState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onQuickAction: (() -> Unit)? = null,
) {
    val reducedMotion = rememberExpressiveReducedMotion()
    val haptics = rememberExpressiveHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isLargeFont = LocalConfiguration.current.fontScale >= 1.5f

    val scale by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) 0.98f else 1f,
        animationSpec = if (reducedMotion) {
            snap()
        } else {
            MaterialTheme.motionScheme.fastSpatialSpec()
        },
        label = "ThemeCardScale",
    )

    val isActive = installState is ThemeInstallState.Installed &&
        !theme.hasUpdate(installState.installedVersionCode)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(ThemeStoreTokens.BentoCardShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = {
                    haptics.performConfirm()
                    onClick()
                },
            ),
        shape = ThemeStoreTokens.BentoCardShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
                    .clip(ThemeStoreTokens.BentoStageShape),
            ) {
                LocalPreviewBox(theme = theme, installState = installState)

                // Top-start morphing category/pack shape badge
                ExpressiveMorphContainer(
                    active = isActive,
                    inactivePreset = ExpressiveShapePreset.SQUIRCLE,
                    activePreset = ExpressiveShapePreset.COOKIE_7,
                    containerColor = if (isActive) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.92f)
                    },
                    contentColor = if (isActive) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .size(36.dp),
                ) {
                    Icon(
                        imageVector = categoryIcon(theme),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }

                // Wavy download progress strip docked at bottom of preview stage
                if (installState is ThemeInstallState.Downloading) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(
                                MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.9f),
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        ExpressiveWavyLinearProgress(
                            progress = installState.progress,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
            ) {
                Text(
                    text = theme.name,
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                if (theme.description.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = theme.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                val metadataChips: @Composable (Modifier) -> Unit = { chipModifier ->
                    FlowRow(
                        modifier = chipModifier,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (theme.author.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = theme.author,
                                    style = MaterialTheme.typography.labelMediumEmphasized,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        if (theme.totalFileSize > 0) {
                            Text(
                                text = theme.totalFileSize.formatFileSize(),
                                style = MaterialTheme.typography.labelMedium.withTabularNums(),
                                color = MaterialTheme.colorScheme.outline,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                if (isLargeFont) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        metadataChips(Modifier.fillMaxWidth())
                        InstallStateActionPill(
                            state = installState,
                            theme = theme,
                            onAction = onQuickAction ?: onClick,
                            modifier = Modifier.align(Alignment.End),
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        metadataChips(Modifier.weight(1f))

                        InstallStateActionPill(
                            state = installState,
                            theme = theme,
                            onAction = onQuickAction ?: onClick,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun InstallStateActionPill(
    state: ThemeInstallState,
    theme: Theme,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (state) {
        is ThemeInstallState.Downloading -> {
            Row(
                modifier = modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ExpressiveWavyCircularProgress(
                    progress = state.progress,
                    size = 20.dp,
                    strokeWidth = 2.5.dp,
                )
                Text(
                    text = "${(state.progress * 100).toInt()}%",
                    style = EmphasizedTabularStyle(MaterialTheme.typography.labelMediumEmphasized),
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }

        is ThemeInstallState.Installing -> {
            ExpressiveMorphLoadingIndicator(
                modifier = modifier,
                size = 36.dp,
                contained = true,
            )
        }

        is ThemeInstallState.Installed -> {
            val hasUpdate = theme.hasUpdate(state.installedVersionCode)
            ExpressiveMorphButton(
                onClick = onAction,
                modifier = modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                selected = !hasUpdate,
                restingPreset = ExpressiveShapePreset.PILL,
                pressedPreset = ExpressiveShapePreset.SQUIRCLE,
                selectedPreset = ExpressiveShapePreset.PILL,
                containerColor = if (hasUpdate) {
                    MaterialTheme.colorScheme.tertiaryContainer
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                },
                contentColor = if (hasUpdate) {
                    MaterialTheme.colorScheme.onTertiaryContainer
                } else {
                    MaterialTheme.colorScheme.onPrimaryContainer
                },
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                leadingIcon = {
                    Icon(
                        imageVector = if (hasUpdate) Icons.Rounded.Update else Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
            ) {
                Text(
                    text = if (hasUpdate) {
                        stringResource(R.string.update_to, theme.version)
                    } else {
                        stringResource(R.string.active)
                    },
                    style = MaterialTheme.typography.labelMediumEmphasized,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        is ThemeInstallState.InstalledInactive -> {
            val hasUpdate = theme.hasUpdate(state.installedVersionCode)
            ExpressiveMorphButton(
                onClick = onAction,
                modifier = modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                selected = false,
                restingPreset = ExpressiveShapePreset.PILL,
                pressedPreset = ExpressiveShapePreset.SQUIRCLE,
                containerColor = if (hasUpdate) {
                    MaterialTheme.colorScheme.tertiaryContainer
                } else {
                    MaterialTheme.colorScheme.primary
                },
                contentColor = if (hasUpdate) {
                    MaterialTheme.colorScheme.onTertiaryContainer
                } else {
                    MaterialTheme.colorScheme.onPrimary
                },
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text(
                    text = if (hasUpdate) {
                        stringResource(R.string.update_to, theme.version)
                    } else {
                        stringResource(R.string.apply)
                    },
                    style = MaterialTheme.typography.labelMediumEmphasized,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        is ThemeInstallState.Downloaded -> {
            ExpressiveMorphButton(
                onClick = onAction,
                modifier = modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                restingPreset = ExpressiveShapePreset.PILL,
                pressedPreset = ExpressiveShapePreset.SQUIRCLE,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text(
                    text = stringResource(R.string.install),
                    style = MaterialTheme.typography.labelMediumEmphasized,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        is ThemeInstallState.Error -> {
            ExpressiveMorphContainer(
                active = false,
                inactivePreset = ExpressiveShapePreset.SQUIRCLE,
                activePreset = ExpressiveShapePreset.PILL,
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                onClick = onAction,
                modifier = modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = stringResource(R.string.retry),
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        is ThemeInstallState.PartiallyInstalled,
        is ThemeInstallState.NotInstalled -> {
            ExpressiveMorphContainer(
                active = false,
                inactivePreset = ExpressiveShapePreset.SQUIRCLE,
                activePreset = ExpressiveShapePreset.PILL,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                onClick = onAction,
                modifier = modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = stringResource(
                        if (state is ThemeInstallState.PartiallyInstalled) {
                            R.string.resume_installation
                        } else {
                            R.string.download
                        },
                    ),
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun LocalPreviewBox(
    theme: Theme,
    installState: ThemeInstallState,
) {
    val context = LocalContext.current
    val packageName = theme.overlays.firstOrNull()?.packageName ?: ""
    val category = theme.category.ifEmpty { theme.overlays.firstOrNull()?.componentId ?: "" }
    val resIds = remember(packageName) { previewResIdsFor(context, packageName) }

    val isBattery = packageName.contains("battery") || category.contains("battery")
    val isBackGesture = packageName.contains("back_gesture") || category.contains("back_gesture")
    val isChargingAnim = packageName.contains("charging_animation") || category.contains("charging_animation")
    val isInstalled = installState is ThemeInstallState.Installed ||
        installState is ThemeInstallState.InstalledInactive

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer),
        contentAlignment = Alignment.Center,
    ) {
        when {
            resIds.isNotEmpty() -> {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 16.dp),
                ) {
                    resIds.forEach { resId ->
                        GlideImage(
                            model = resId,
                            contentDescription = null,
                            modifier = Modifier.size(30.dp),
                            colorFilter = ColorFilter.tint(
                                MaterialTheme.colorScheme.onSurface,
                            ),
                        )
                    }
                }
            }
            isBattery -> {
                BatteryStylePreview(
                    packageName = packageName,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            isBackGesture -> {
                BackGesturePreview(modifier = Modifier.fillMaxSize())
            }
            isChargingAnim -> {
                ChargingAnimationBannerPreview(
                    packageName = packageName,
                    modifier = Modifier.fillMaxSize(),
                    animate = false,
                )
            }
            theme.previewImages.isNotEmpty() -> {
                AsyncNetworkImage(
                    url = theme.previewImages.first(),
                    contentDescription = theme.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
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
                    modifier = Modifier.size(64.dp),
                ) {
                    Icon(
                        imageVector = categoryIcon(theme),
                        contentDescription = null,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
        }
    }
}

private const val THEME_CARD_TAG = "ThemeCard"
private val sPreviewPrefixLock = Any()
private val sPreviewPrefixCache = ConcurrentHashMap<String, String>()
@Volatile
private var sPreviewPrefixLoaded = false
private val sPreviewIdsCache = LruCache<String, List<Int>>(256)

internal fun previewResIdsFor(context: Context, packageName: String): List<Int> {
    if (packageName.isEmpty()) return emptyList()
    if (!sPreviewPrefixLoaded) {
        synchronized(sPreviewPrefixLock) {
            if (!sPreviewPrefixLoaded) {
                try {
                    val entries = context.resources.getStringArray(R.array.overlay_preview_map)
                    for (entry in entries) {
                        val parts = entry.split("|", limit = 2)
                        if (parts.size == 2) sPreviewPrefixCache[parts[0]] = parts[1]
                    }
                } catch (e: Exception) {
                    Log.w(THEME_CARD_TAG, "Failed to load overlay_preview_map", e)
                }
                sPreviewPrefixLoaded = true
            }
        }
    }
    sPreviewIdsCache.get(packageName)?.let { return it }
    val prefix = sPreviewPrefixCache[packageName] ?: run {
        sPreviewIdsCache.put(packageName, emptyList())
        return emptyList()
    }
    val ids = (1..4).mapNotNull { i ->
        val id = context.resources.getIdentifier("${prefix}_$i", "drawable", context.packageName)
        if (id != 0) id else null
    }
    sPreviewIdsCache.put(packageName, ids)
    return ids
}

internal fun categoryIcon(theme: Theme): ImageVector {
    val category = theme.category.ifEmpty {
        theme.overlays.firstOrNull()?.componentId ?: ""
    }
    return when {
        "charging" in category -> Icons.Rounded.BatteryChargingFull
        "battery" in category -> Icons.Rounded.BatteryFull
        "wifi" in category -> Icons.Rounded.Wifi
        "signal" in category -> Icons.Rounded.SignalCellular4Bar
        "icon_pack" in category -> Icons.Rounded.Apps
        "back_gesture" in category -> Icons.Rounded.Gesture
        "volume" in category -> Icons.Rounded.VolumeUp
        "ui_qs" in category || "qs" in category -> Icons.Rounded.Dashboard
        else -> Icons.Rounded.Palette
    }
}
