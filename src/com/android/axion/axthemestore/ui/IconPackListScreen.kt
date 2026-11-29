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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.snap
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.axion.axthemestore.R
import com.android.axion.axthemestore.engine.ThemeEngineProxy
import com.android.axion.axthemestore.ui.components.AppIconPackPreview
import com.android.axion.axthemestore.ui.theme.ThemeStoreTokens
import com.android.axion.axthemestore.viewmodel.ThemeStoreViewModel
import com.android.axion.compose.expressive.ExpressiveMorphButton
import com.android.axion.compose.expressive.ExpressiveMorphContainer
import com.android.axion.compose.expressive.ExpressiveSegmentOption
import com.android.axion.compose.expressive.ExpressiveSegmentedButtonRow
import com.android.axion.compose.expressive.ExpressiveShapePreset
import com.android.axion.compose.expressive.rememberExpressiveReducedMotion
import com.android.axion.compose.preferences.MainSwitchPreference
import com.android.axion.compose.scaffold.AxionLargeTopAppBar
import com.android.axion.compose.scaffold.ExpressiveBackButton
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun IconPackListScreen(
    viewModel: ThemeStoreViewModel,
    onBackClick: (() -> Unit)? = null,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val reducedMotion = rememberExpressiveReducedMotion()
    val layoutDirection = LocalLayoutDirection.current

    LaunchedEffect(Unit) {
        viewModel.loadIconPacks()
        viewModel.loadThemedIconStyle()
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
                title = stringResource(R.string.app_icon_packs),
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
                top = paddingValues.calculateTopPadding() + 4.dp,
                bottom = ThemeStoreTokens.floatingToolbarBottomPadding(),
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "themed_icon_style_section") {
                ThemedIconStyleSection(
                    enabled = uiState.themedIconsEnabled,
                    currentStyle = uiState.themedIconStyle,
                    onEnabledChange = { viewModel.setThemedIconsEnabled(it) },
                    onStyleChange = { viewModel.setThemedIconStyle(it) },
                )
            }

            items(uiState.iconPacks, key = { it.packageName }) { pack ->
                val isSelected = if (pack.packageName.isEmpty()) {
                    uiState.currentIconPack.isNullOrEmpty() && !uiState.themedIconsEnabled
                } else {
                    pack.packageName == uiState.currentIconPack
                }
                IconPackDetailCard(
                    packageName = pack.packageName,
                    label = pack.label,
                    isSelected = isSelected,
                    onApplyClick = { viewModel.applyIconPack(pack.packageName) },
                )
            }
        }
    }
}

@Composable
private fun ThemedIconStyleSection(
    enabled: Boolean,
    currentStyle: String,
    onEnabledChange: (Boolean) -> Unit,
    onStyleChange: (String) -> Unit,
) {
    val reducedMotion = rememberExpressiveReducedMotion()
    val isLargeFont = LocalConfiguration.current.fontScale >= 1.5f
    val styleOptions = listOf(
        ExpressiveSegmentOption(
            value = ThemeEngineProxy.Companion.ThemedIconStyle.AXION,
            label = "${stringResource(R.string.axicons)} (${stringResource(R.string.neutral)})",
            icon = Icons.Rounded.AutoAwesome,
        ),
        ExpressiveSegmentOption(
            value = ThemeEngineProxy.Companion.ThemedIconStyle.AOSP,
            label = "${stringResource(R.string.aosp)} (${stringResource(R.string.accent)})",
            icon = Icons.Rounded.Palette,
        ),
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        MainSwitchPreference(
            title = stringResource(R.string.themed_icons),
            summary = stringResource(R.string.themed_icons_desc),
            checked = enabled,
            onCheckedChange = onEnabledChange,
        )

        val styleContent: @Composable () -> Unit = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ThemeStoreTokens.BentoCardShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(20.dp),
            ) {
                Text(
                    text = stringResource(R.string.icon_style),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ThemedIconPreview(
                        isAxIcons = currentStyle == ThemeEngineProxy.Companion.ThemedIconStyle.AXION,
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                if (isLargeFont) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        styleOptions.forEach { option ->
                            val selected = option.value == currentStyle
                            ExpressiveMorphButton(
                                onClick = { onStyleChange(option.value) },
                                selected = selected,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp),
                                containerColor = if (selected) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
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
                        options = styleOptions,
                        selectedValue = currentStyle,
                        onValueSelected = onStyleChange,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        if (reducedMotion) {
            if (enabled) {
                styleContent()
            }
        } else {
            AnimatedVisibility(
                visible = enabled,
                enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()) +
                    expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()),
                exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
                    shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec()),
            ) {
                styleContent()
            }
        }
    }
}

@Composable
private fun ThemedIconPreview(isAxIcons: Boolean) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PreviewIcon(isAxIcons, IconType.PHONE, ExpressiveShapePreset.SQUIRCLE)
        PreviewIcon(isAxIcons, IconType.MESSAGES, ExpressiveShapePreset.COOKIE_7)
        PreviewIcon(isAxIcons, IconType.CAMERA, ExpressiveShapePreset.PILL)
        PreviewIcon(isAxIcons, IconType.SETTINGS, ExpressiveShapePreset.COOKIE_9)
    }
}

private enum class IconType {
    PHONE, MESSAGES, CAMERA, SETTINGS
}

@Composable
private fun PreviewIcon(
    isAxIcons: Boolean,
    type: IconType,
    activeShape: ExpressiveShapePreset,
) {
    val bgColor = if (isAxIcons) {
        MaterialTheme.colorScheme.surfaceContainerHighest
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val fgColor = if (isAxIcons) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }
    val iconSize = if (isAxIcons) 22.dp else 26.dp

    ExpressiveMorphContainer(
        active = !isAxIcons,
        inactivePreset = ExpressiveShapePreset.SQUIRCLE,
        activePreset = activeShape,
        containerColor = bgColor,
        contentColor = fgColor,
        modifier = Modifier.size(56.dp),
    ) {
        Spacer(
            modifier = Modifier
                .size(iconSize)
                .drawWithCache {
                    val canvasSize = size.minDimension
                    val stroke = Stroke(width = canvasSize * 0.12f)

                    when (type) {
                        IconType.PHONE -> {
                            val w = canvasSize
                            val h = canvasSize
                            val phonePath = Path().apply {
                                moveTo(w * 0.35f, h * 0.15f)
                                cubicTo(w * 0.25f, h * 0.15f, w * 0.2f, h * 0.2f, w * 0.2f, h * 0.3f)
                                lineTo(w * 0.2f, h * 0.7f)
                                cubicTo(w * 0.2f, h * 0.8f, w * 0.25f, h * 0.85f, w * 0.35f, h * 0.85f)
                                lineTo(w * 0.65f, h * 0.85f)
                                cubicTo(w * 0.75f, h * 0.85f, w * 0.8f, h * 0.8f, w * 0.8f, h * 0.7f)
                                lineTo(w * 0.8f, h * 0.3f)
                                cubicTo(w * 0.8f, h * 0.2f, w * 0.75f, h * 0.15f, w * 0.65f, h * 0.15f)
                                close()
                            }
                            val dotCenter = Offset(canvasSize * 0.5f, canvasSize * 0.75f)
                            val dotRadius = canvasSize * 0.05f
                            onDrawBehind {
                                drawPath(phonePath, fgColor, style = stroke)
                                drawCircle(fgColor, radius = dotRadius, center = dotCenter)
                            }
                        }

                        IconType.MESSAGES -> {
                            val w = canvasSize
                            val h = canvasSize
                            val msgPath = Path().apply {
                                moveTo(w * 0.15f, h * 0.3f)
                                cubicTo(w * 0.15f, h * 0.2f, w * 0.2f, h * 0.15f, w * 0.3f, h * 0.15f)
                                lineTo(w * 0.7f, h * 0.15f)
                                cubicTo(w * 0.8f, h * 0.15f, w * 0.85f, h * 0.2f, w * 0.85f, h * 0.3f)
                                lineTo(w * 0.85f, h * 0.6f)
                                cubicTo(w * 0.85f, h * 0.7f, w * 0.8f, h * 0.75f, w * 0.7f, h * 0.75f)
                                lineTo(w * 0.55f, h * 0.75f)
                                lineTo(w * 0.45f, h * 0.85f)
                                lineTo(w * 0.45f, h * 0.75f)
                                lineTo(w * 0.3f, h * 0.75f)
                                cubicTo(w * 0.2f, h * 0.75f, w * 0.15f, h * 0.7f, w * 0.15f, h * 0.6f)
                                close()
                            }
                            onDrawBehind {
                                drawPath(msgPath, fgColor)
                            }
                        }

                        IconType.CAMERA -> {
                            val bodyTopLeft = Offset(canvasSize * 0.15f, canvasSize * 0.3f)
                            val bodySize = Size(canvasSize * 0.7f, canvasSize * 0.5f)
                            val bodyCorner = CornerRadius(canvasSize * 0.08f)
                            val lensCenter = Offset(canvasSize * 0.5f, canvasSize * 0.55f)
                            val lensRadius = canvasSize * 0.15f
                            val topTopLeft = Offset(canvasSize * 0.35f, canvasSize * 0.2f)
                            val topSize = Size(canvasSize * 0.3f, canvasSize * 0.1f)
                            onDrawBehind {
                                drawRoundRect(
                                    color = fgColor,
                                    topLeft = bodyTopLeft,
                                    size = bodySize,
                                    cornerRadius = bodyCorner,
                                    style = stroke,
                                )
                                drawCircle(
                                    color = fgColor,
                                    radius = lensRadius,
                                    center = lensCenter,
                                    style = stroke,
                                )
                                drawRect(
                                    color = fgColor,
                                    topLeft = topTopLeft,
                                    size = topSize,
                                )
                            }
                        }

                        IconType.SETTINGS -> {
                            val centerX = canvasSize * 0.5f
                            val centerY = canvasSize * 0.5f
                            val outerRadius = canvasSize * 0.35f
                            val innerRadius = canvasSize * 0.15f
                            val holeRadius = canvasSize * 0.12f
                            val center = Offset(centerX, centerY)

                            val gearPath = Path().apply {
                                for (i in 0 until 6) {
                                    val angle = (i * 60f - 90f) * (Math.PI / 180f).toFloat()
                                    val x = centerX + outerRadius * cos(angle)
                                    val y = centerY + outerRadius * sin(angle)
                                    if (i == 0) moveTo(x, y) else lineTo(x, y)

                                    val nextAngle = ((i + 1) * 60f - 90f) * (Math.PI / 180f).toFloat()
                                    val midAngle = (angle + nextAngle) / 2f
                                    val midX = centerX + innerRadius * cos(midAngle)
                                    val midY = centerY + innerRadius * sin(midAngle)
                                    lineTo(midX, midY)
                                }
                                close()
                            }
                            onDrawBehind {
                                drawPath(gearPath, fgColor)
                                drawCircle(bgColor, radius = holeRadius, center = center)
                            }
                        }
                    }
                },
        )
    }
}

@Composable
private fun IconPackDetailCard(
    packageName: String,
    label: String,
    isSelected: Boolean,
    onApplyClick: () -> Unit,
) {
    val isLargeFont = LocalConfiguration.current.fontScale >= 1.5f

    Card(
        modifier = Modifier.fillMaxWidth(),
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
                    .height(164.dp)
                    .clip(ThemeStoreTokens.BentoStageShape),
            ) {
                AppIconPackPreview(
                    packageName = packageName,
                    modifier = Modifier.fillMaxSize(),
                )

                ExpressiveMorphContainer(
                    active = isSelected,
                    inactivePreset = ExpressiveShapePreset.SQUIRCLE,
                    activePreset = ExpressiveShapePreset.COOKIE_7,
                    containerColor = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.9f)
                    },
                    contentColor = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .size(38.dp),
                ) {
                    Icon(
                        imageVector = if (isSelected) Icons.Rounded.Check else Icons.Rounded.Apps,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            val labelColumn: @Composable (Modifier) -> Unit = { colModifier ->
                Column(modifier = colModifier) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = packageName.ifEmpty { stringResource(R.string.default_system_icon_pack) },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            val actionControl: @Composable (Modifier) -> Unit = { actionModifier ->
                if (isSelected) {
                    Row(
                        modifier = actionModifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .semantics(mergeDescendants = true) {},
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.active),
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    ExpressiveMorphButton(
                        onClick = onApplyClick,
                        modifier = actionModifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                        selected = true,
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ) {
                        Text(
                            text = stringResource(R.string.apply),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (isLargeFont) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    labelColumn(Modifier.fillMaxWidth())
                    actionControl(Modifier.fillMaxWidth())
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    labelColumn(Modifier.weight(1f))
                    actionControl(Modifier)
                }
            }
        }
    }
}
