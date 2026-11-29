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
    ExperimentalGlideComposeApi::class,
)

package com.android.axion.axthemestore.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.android.axion.axthemestore.R
import com.android.axion.axthemestore.data.model.Theme
import com.android.axion.axthemestore.data.model.ThemeInstallState
import com.android.axion.axthemestore.ui.components.AsyncNetworkImage
import com.android.axion.axthemestore.ui.components.BackGesturePreview
import com.android.axion.axthemestore.ui.components.BatteryStylePreview
import com.android.axion.axthemestore.ui.components.CategoryBentoPreviewCard
import com.android.axion.axthemestore.ui.components.ChargingAnimationBannerPreview
import com.android.axion.axthemestore.ui.components.ThemeCard
import com.android.axion.axthemestore.ui.components.ThemePackagePreview
import com.android.axion.axthemestore.ui.components.categoryIcon
import com.android.axion.axthemestore.ui.components.previewResIdsFor
import com.android.axion.axthemestore.ui.theme.ThemeStoreTokens
import com.android.axion.axthemestore.viewmodel.ThemeStoreUiState
import com.android.axion.axthemestore.viewmodel.ThemeStoreViewModel
import com.android.axion.compose.expressive.ExpressiveMorphButton
import com.android.axion.compose.expressive.ExpressiveMorphContainer
import com.android.axion.compose.expressive.ExpressiveMorphLoadingIndicator
import com.android.axion.compose.expressive.ExpressiveSearchBar
import com.android.axion.compose.expressive.ExpressiveSegmentOption
import com.android.axion.compose.expressive.ExpressiveSegmentedButtonRow
import com.android.axion.compose.expressive.ExpressiveShapePreset
import com.android.axion.compose.expressive.ExpressiveWavyCircularProgress
import com.android.axion.compose.expressive.rememberExpressiveHaptics
import com.android.axion.compose.expressive.rememberExpressiveReducedMotion
import com.android.axion.compose.preferences.PreferencePosition
import com.android.axion.compose.preferences.PreferenceTokens
import com.android.axion.compose.preferences.preferencePosition
import com.android.axion.compose.preferences.preferenceShape
import com.android.axion.compose.scaffold.AxionLargeTopAppBar
import com.android.axion.compose.scaffold.AxionScaffold
import com.android.axion.compose.scaffold.ExpressiveBackButton
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

private const val FILTER_ALL = "__all__"
private const val FILTER_INSTALLED = "__installed__"

@Composable
fun ThemeStoreScreen(
    viewModel: ThemeStoreViewModel,
    onThemeClick: (Theme) -> Unit,
    onNavigateToCategory: (String) -> Unit = {},
    onNavigateToInstalledComponents: () -> Unit = {},
    isSearchActive: Boolean = false,
    onSearchActiveChange: (Boolean) -> Unit = {},
    onBackClick: (() -> Unit)? = null,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val themeStates by viewModel.themeStates.collectAsStateWithLifecycle()

    var searchQuery by rememberSaveable { mutableStateOf("") }

    if (isSearchActive) {
        SearchScreen(
            viewModel = viewModel,
            searchQuery = searchQuery,
            onSearchChange = {
                searchQuery = it
                viewModel.searchThemes(it)
            },
            onSubmitSearch = {
                viewModel.submitSearchQuery(it)
            },
            onBack = {
                onSearchActiveChange(false)
                searchQuery = ""
                viewModel.searchThemes("")
            },
            themes = viewModel.getFilteredThemes(),
            themeStates = themeStates,
            onThemeClick = { theme ->
                viewModel.submitSearchQuery(searchQuery)
                onThemeClick(theme)
            },
        )
    } else {
        BrowseScreen(
            uiState = uiState,
            themeStates = themeStates,
            onBackClick = onBackClick,
            onSearchClick = { onSearchActiveChange(true) },
            onRefresh = { viewModel.loadThemes(forceRefresh = true) },
            onThemeClick = onThemeClick,
            onQuickAction = { theme -> viewModel.performQuickAction(theme, onThemeClick) },
            onNavigateToCategory = onNavigateToCategory,
            onNavigateToInstalledComponents = onNavigateToInstalledComponents,
        )
    }
}

@Composable
fun CategoryThemesScreen(
    categoryId: String,
    viewModel: ThemeStoreViewModel,
    onThemeClick: (Theme) -> Unit,
    onBackClick: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val themeStates by viewModel.themeStates.collectAsStateWithLifecycle()
    val layoutDirection = LocalLayoutDirection.current

    val category = uiState.categories.find { it.id == categoryId }
    val categoryName = when (categoryId) {
        "installed" -> stringResource(R.string.installed)
        else -> category?.name ?: stringResource(R.string.themes)
    }

    val drillData by produceState<DrillDownData?>(null, uiState.themes, themeStates, categoryId) {
        value = withContext(Dispatchers.Default) {
            val source = when (categoryId) {
                "installed" -> uiState.themes.filter { theme ->
                    val s = themeStates[theme.id]
                    s is ThemeInstallState.Installed ||
                        s is ThemeInstallState.InstalledInactive ||
                        theme.isLocal
                }
                "local" -> uiState.themes.filter { it.isLocal }
                else -> uiState.themes.filter { it.category == categoryId }
            }
            val sorted = source.sortedBy { it.name.lowercase() }
            val grouped = sorted.groupBy { it.pack }
            DrillDownData(
                ungrouped = grouped[null].orEmpty(),
                packs = grouped.filterKeys { it != null }.toSortedMap(compareBy { it!!.lowercase() }),
            )
        }
    }

    AxionScaffold(
        title = categoryName,
        onBackClick = onBackClick,
        collapsedByDefault = false,
        containerColor = MaterialTheme.colorScheme.surface,
    ) { paddingValues ->
        val data = drillData
        val errorMessage = uiState.error
        when {
            uiState.isLoading || data == null -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
            ) {
                LoadingState()
            }
            errorMessage != null -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
            ) {
                ErrorState(
                    message = errorMessage,
                    onRetry = { viewModel.loadThemes(forceRefresh = true) },
                )
            }
            data.isEmpty -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
            ) {
                EmptyState(isSearching = false)
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = paddingValues.calculateStartPadding(layoutDirection) + 16.dp,
                    end = paddingValues.calculateEndPadding(layoutDirection) + 16.dp,
                    top = paddingValues.calculateTopPadding() + 12.dp,
                    bottom = paddingValues.calculateBottomPadding() + 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                itemsIndexed(
                    items = data.ungrouped,
                    key = { _, theme -> theme.id },
                ) { _, theme ->
                    ThemeCard(
                        theme = theme,
                        installState = themeStates[theme.id] ?: ThemeInstallState.NotInstalled,
                        onClick = { onThemeClick(theme) },
                        onQuickAction = { viewModel.performQuickAction(theme, onThemeClick) },
                    )
                }

                data.packs.forEach { (pack, packThemes) ->
                    item(key = "pack_header_$pack") {
                        PackHeader(pack!!)
                    }
                    itemsIndexed(
                        items = packThemes,
                        key = { _, theme -> "${pack}_${theme.id}" },
                    ) { _, theme ->
                        ThemeCard(
                            theme = theme,
                            installState = themeStates[theme.id] ?: ThemeInstallState.NotInstalled,
                            onClick = { onThemeClick(theme) },
                            onQuickAction = { viewModel.performQuickAction(theme, onThemeClick) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchScreen(
    viewModel: ThemeStoreViewModel,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onSubmitSearch: (String) -> Unit,
    onBack: () -> Unit,
    themes: List<Theme>,
    themeStates: Map<String, ThemeInstallState>,
    onThemeClick: (Theme) -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val haptics = rememberExpressiveHaptics()
    val navBottomPadding = ThemeStoreTokens.navigationBarBottomPadding()

    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            )
            .imePadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ExpressiveBackButton(onClick = onBack)

            ExpressiveSearchBar(
                query = searchQuery,
                onQueryChange = onSearchChange,
                placeholder = stringResource(R.string.search_themes),
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester),
                onSearch = {
                    if (searchQuery.isNotBlank()) {
                        onSubmitSearch(searchQuery)
                    }
                },
            )
        }

        if (themes.isEmpty() && searchQuery.isNotEmpty()) {
            EmptyState(isSearching = true)
        } else if (searchQuery.isNotEmpty()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = navBottomPadding,
                ),
                verticalArrangement = Arrangement.spacedBy(PreferenceTokens.ItemSpacing),
            ) {
                itemsIndexed(themes, key = { _, t -> t.id }) { index, theme ->
                    ThemeListItem(
                        theme = theme,
                        installState = themeStates[theme.id] ?: ThemeInstallState.NotInstalled,
                        position = preferencePosition(index, themes.size),
                        onClick = { onThemeClick(theme) },
                    )
                }
            }
        } else {
            val searchHistory by viewModel.searchHistory.collectAsStateWithLifecycle()

            if (searchHistory.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = navBottomPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ExpressiveMorphContainer(
                            active = false,
                            inactivePreset = ExpressiveShapePreset.COOKIE_7,
                            activePreset = ExpressiveShapePreset.SOFT_BURST,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(64.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        Text(
                            text = stringResource(R.string.no_recent_searches),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.recent_searches),
                            style = MaterialTheme.typography.titleSmallEmphasized,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        TextButton(
                            onClick = { viewModel.clearSearchHistory() },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text(stringResource(R.string.clear_all))
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = navBottomPadding),
                        verticalArrangement = Arrangement.spacedBy(PreferenceTokens.ItemSpacing),
                    ) {
                        itemsIndexed(searchHistory) { index, query ->
                            val shape = preferenceShape(preferencePosition(index, searchHistory.size))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(shape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .clickable {
                                        haptics.performStepTick()
                                        onSearchChange(query)
                                        onSubmitSearch(query)
                                    }
                                    .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Text(
                                    text = query,
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = {
                                        haptics.performStepTick()
                                        viewModel.removeSearchHistoryItem(query)
                                    },
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.remove_search_history, query),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }
}

@Composable
private fun BrowseScreen(
    uiState: ThemeStoreUiState,
    themeStates: Map<String, ThemeInstallState>,
    onBackClick: (() -> Unit)?,
    onSearchClick: () -> Unit,
    onRefresh: () -> Unit,
    onThemeClick: (Theme) -> Unit,
    onQuickAction: (Theme) -> Unit,
    onNavigateToCategory: (String) -> Unit,
    onNavigateToInstalledComponents: () -> Unit,
) {
    val reducedMotion = rememberExpressiveReducedMotion()
    val haptics = rememberExpressiveHaptics()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(
        snapAnimationSpec = if (reducedMotion) {
            snap()
        } else {
            MaterialTheme.motionScheme.defaultSpatialSpec()
        },
    )

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            AxionLargeTopAppBar(
                title = stringResource(R.string.themes),
                scrollBehavior = scrollBehavior,
                collapsedByDefault = false,
                containerColor = MaterialTheme.colorScheme.surface,
                navigationIcon = if (onBackClick != null) {
                    { ExpressiveBackButton(onClick = onBackClick) }
                } else {
                    {}
                },
                actions = {
                    FilledTonalIconButton(
                        onClick = {
                            haptics.performStepTick()
                            onSearchClick()
                        },
                        modifier = Modifier.size(48.dp),
                        shape = IconButtonDefaults.smallRoundShape,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = stringResource(R.string.search),
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    FilledTonalIconButton(
                        onClick = {
                            haptics.performConfirm()
                            onRefresh()
                        },
                        modifier = Modifier.size(48.dp),
                        shape = IconButtonDefaults.smallRoundShape,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.refresh),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                },
            )
        },
    ) { innerPadding ->
        val errorMessage = uiState.error
        when {
            uiState.isLoading -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                LoadingState()
            }
            errorMessage != null -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                ErrorState(
                    message = errorMessage,
                    onRetry = onRefresh,
                )
            }
            uiState.themes.isEmpty() -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                EmptyState(isSearching = false)
            }
            else -> DashboardContent(
                uiState = uiState,
                themeStates = themeStates,
                contentPadding = innerPadding,
                onRefresh = onRefresh,
                onThemeClick = onThemeClick,
                onQuickAction = onQuickAction,
                onNavigateToCategory = onNavigateToCategory,
                onNavigateToInstalledComponents = onNavigateToInstalledComponents,
            )
        }
    }
}

private const val RAIL_LIMIT = 6
private const val SECTION_LIMIT = 9

private data class DrillDownData(
    val ungrouped: List<Theme>,
    val packs: Map<String?, List<Theme>>,
) {
    val isEmpty: Boolean get() = ungrouped.isEmpty() && packs.isEmpty()
}

private data class ThemePreviewMeta(
    val packageName: String,
    val isBattery: Boolean,
    val isBackGesture: Boolean,
    val isChargingAnim: Boolean,
)

@Composable
private fun DashboardContent(
    uiState: ThemeStoreUiState,
    themeStates: Map<String, ThemeInstallState>,
    contentPadding: PaddingValues,
    onRefresh: () -> Unit,
    onThemeClick: (Theme) -> Unit,
    onQuickAction: (Theme) -> Unit,
    onNavigateToCategory: (String) -> Unit,
    onNavigateToInstalledComponents: () -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    val isLargeFont = LocalConfiguration.current.fontScale >= 1.5f
    var selectedFilter by rememberSaveable { mutableStateOf(FILTER_ALL) }

    val themesByCategory = remember(uiState.themes) {
        uiState.themes.groupBy { it.category }
            .mapValues { (_, list) -> list.sortedBy { it.name.lowercase() } }
    }
    val installedThemes = remember(uiState.themes, themeStates) {
        uiState.themes.filter { theme ->
            val s = themeStates[theme.id]
            s is ThemeInstallState.Installed ||
                s is ThemeInstallState.InstalledInactive ||
                theme.isLocal
        }.sortedBy { it.name.lowercase() }
    }
    val featuredThemes = remember(uiState.themes) {
        uiState.themes.take(RAIL_LIMIT)
    }
    val categoriesWithThemes = remember(uiState.categories, themesByCategory) {
        uiState.categories.filter { cat -> (themesByCategory[cat.id] ?: emptyList()).isNotEmpty() }
    }

    val primaryModeOptions = listOf(
        ExpressiveSegmentOption(
            value = FILTER_ALL,
            label = stringResource(R.string.featured),
            icon = Icons.Rounded.AutoAwesome,
        ),
        ExpressiveSegmentOption(
            value = FILTER_INSTALLED,
            label = stringResource(R.string.installed),
            icon = Icons.Rounded.Layers,
        ),
    )

    val isPrimarySegmentSelected = selectedFilter == FILTER_ALL || selectedFilter == FILTER_INSTALLED
    val filteredThemes = when (selectedFilter) {
        FILTER_INSTALLED -> installedThemes
        FILTER_ALL -> emptyList()
        else -> themesByCategory[selectedFilter].orEmpty()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = contentPadding.calculateStartPadding(layoutDirection),
            end = contentPadding.calculateEndPadding(layoutDirection),
            top = contentPadding.calculateTopPadding() + 4.dp,
            bottom = ThemeStoreTokens.floatingToolbarBottomPadding(),
        ),
    ) {
        if (uiState.isOffline) {
            item(key = "offline_banner") {
                OfflineRetryBanner(
                    onRetry = onRefresh,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }
        }

        // Connected M3 Expressive Segmented Mode Selector
        item(key = "mode_selector") {
            ExpressiveSegmentedButtonRow(
                options = primaryModeOptions,
                selectedValue = if (isPrimarySegmentSelected) selectedFilter else "",
                onValueSelected = { selectedFilter = it },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
        }

        // Category Bento Preview Strip (lazy horizontal strip)
        if (categoriesWithThemes.isNotEmpty()) {
            item(key = "category_strip") {
                val bentoWidth = if (isLargeFont) 204.dp else 156.dp
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(categoriesWithThemes, key = { it.id }) { cat ->
                        val catThemes = themesByCategory[cat.id].orEmpty()
                        val representativeTheme = catThemes.firstOrNull()
                        CategoryBentoPreviewCard(
                            title = cat.name,
                            icon = representativeTheme?.let { categoryIcon(it) } ?: Icons.Rounded.Palette,
                            count = catThemes.size,
                            selected = selectedFilter == cat.id,
                            onClick = {
                                selectedFilter = if (selectedFilter == cat.id) FILTER_ALL else cat.id
                            },
                            modifier = Modifier.widthIn(min = bentoWidth, max = bentoWidth + 24.dp),
                        )
                    }
                }
            }
        }

        when (selectedFilter) {
            FILTER_ALL -> {
                if (featuredThemes.isNotEmpty()) {
                    item(key = "featured_carousel") {
                        FeaturedCarousel(
                            themes = featuredThemes,
                            themeStates = themeStates,
                            onThemeClick = onThemeClick,
                        )
                    }
                }
                if (installedThemes.isNotEmpty()) {
                    item(key = "section_installed") {
                        ThemeSection(
                            title = stringResource(R.string.installed),
                            themes = installedThemes.take(SECTION_LIMIT),
                            themeStates = themeStates,
                            onThemeClick = onThemeClick,
                            onSeeAll = if (installedThemes.size > SECTION_LIMIT) {
                                { onNavigateToCategory("installed") }
                            } else {
                                onNavigateToInstalledComponents
                            },
                        )
                    }
                }
                items(
                    items = categoriesWithThemes,
                    key = { "section_${it.id}" },
                ) { cat ->
                    val catThemes = themesByCategory[cat.id].orEmpty()
                    ThemeSection(
                        title = cat.name,
                        themes = catThemes.take(SECTION_LIMIT),
                        themeStates = themeStates,
                        onThemeClick = onThemeClick,
                        onSeeAll = if (catThemes.size > SECTION_LIMIT) {
                            { onNavigateToCategory(cat.id) }
                        } else {
                            null
                        },
                    )
                }
            }

            else -> {
                if (filteredThemes.isEmpty()) {
                    item(key = "empty_$selectedFilter") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            EmptyState(isSearching = false)
                        }
                    }
                } else {
                    items(
                        items = filteredThemes,
                        key = { "card_${selectedFilter}_${it.id}" },
                    ) { theme ->
                        ThemeCard(
                            theme = theme,
                            installState = themeStates[theme.id] ?: ThemeInstallState.NotInstalled,
                            onClick = { onThemeClick(theme) },
                            onQuickAction = { onQuickAction(theme) },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OfflineRetryBanner(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(ThemeStoreTokens.BentoStageShape)
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.WifiOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = stringResource(R.string.offline_mode_banner),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.weight(1f),
        )
        TextButton(
            onClick = onRetry,
            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
        ) {
            Text(
                text = stringResource(R.string.retry),
                style = MaterialTheme.typography.labelLargeEmphasized,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}

@Composable
private fun ThemeSection(
    title: String,
    themes: List<Theme>,
    themeStates: Map<String, ThemeInstallState>,
    onThemeClick: (Theme) -> Unit,
    onSeeAll: (() -> Unit)?,
) {
    val configuration = LocalConfiguration.current
    val isLargeFont = configuration.fontScale >= 1.5f
    val maxScreenColumn = (configuration.screenWidthDp - 48).coerceAtLeast(260).dp
    val columnWidth = minOf(if (isLargeFont) 340.dp else 304.dp, maxScreenColumn)
    val chunks = remember(themes) { themes.chunked(3) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 16.dp),
    ) {
        SectionHeader(title = title, onSeeAll = onSeeAll)
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(
                items = chunks,
                key = { chunkIdx, chunk -> "${title}_${chunkIdx}_${chunk.firstOrNull()?.id}" },
            ) { _, chunk ->
                Column(
                    modifier = Modifier.width(columnWidth),
                    verticalArrangement = Arrangement.spacedBy(PreferenceTokens.ItemSpacing),
                ) {
                    chunk.forEachIndexed { index, theme ->
                        ThemeListItem(
                            theme = theme,
                            installState = themeStates[theme.id] ?: ThemeInstallState.NotInstalled,
                            position = preferencePosition(index, chunk.size),
                            onClick = { onThemeClick(theme) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FeaturedCarousel(
    themes: List<Theme>,
    themeStates: Map<String, ThemeInstallState>,
    onThemeClick: (Theme) -> Unit,
) {
    if (themes.isEmpty()) return
    val lifecycleOwner = LocalLifecycleOwner.current
    val reducedMotion = rememberExpressiveReducedMotion()
    val isLargeFont = LocalConfiguration.current.fontScale >= 1.5f
    val pagerState = rememberPagerState(pageCount = { themes.size })

    LaunchedEffect(lifecycleOwner, themes.size, reducedMotion) {
        if (!reducedMotion && themes.size > 1) {
            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    snapshotFlow { pagerState.isScrollInProgress }.first { !it }
                    delay(5000)
                    if (!pagerState.isScrollInProgress) {
                        val next = (pagerState.currentPage + 1) % themes.size
                        pagerState.animateScrollToPage(next)
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isLargeFont) 256.dp else 216.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            pageSpacing = 12.dp,
        ) { page ->
            val theme = themes[page]
            FeaturedCard(
                theme = theme,
                installState = themeStates[theme.id] ?: ThemeInstallState.NotInstalled,
                onClick = { onThemeClick(theme) },
            )
        }
        if (themes.size > 1) {
            val indicatorDesc = stringResource(
                R.string.featured_carousel_page_indicator,
                pagerState.currentPage + 1,
                themes.size,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .semantics(mergeDescendants = true) {
                        contentDescription = indicatorDesc
                    },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(themes.size) { index ->
                    val selected = pagerState.currentPage == index
                    val indicatorWidth by animateDpAsState(
                        targetValue = if (selected) 24.dp else 8.dp,
                        animationSpec = if (reducedMotion) {
                            snap()
                        } else {
                            MaterialTheme.motionScheme.fastSpatialSpec()
                        },
                        label = "PagerIndicatorWidth",
                    )
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .size(width = indicatorWidth, height = 8.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceContainerHighest,
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun FeaturedCard(
    theme: Theme,
    installState: ThemeInstallState,
    onClick: () -> Unit,
) {
    val reducedMotion = rememberExpressiveReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) 0.98f else 1f,
        animationSpec = if (reducedMotion) {
            snap()
        } else {
            MaterialTheme.motionScheme.fastSpatialSpec()
        },
        label = "FeaturedCardScale",
    )

    val gradient = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.secondaryContainer,
        ),
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(ThemeStoreTokens.BentoCardShape)
            .background(gradient)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick,
            ),
    ) {
        ThemePreviewBox(theme = theme, transparentBg = true)

        ExpressiveMorphContainer(
            active = installState is ThemeInstallState.Installed,
            inactivePreset = ExpressiveShapePreset.COOKIE_7,
            activePreset = ExpressiveShapePreset.PILL,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(14.dp)
                .size(40.dp),
        ) {
            Icon(
                imageVector = if (installState is ThemeInstallState.Installed) {
                    Icons.Rounded.Check
                } else {
                    categoryIcon(theme)
                },
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomStart)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.68f)),
                    ),
                )
                .padding(horizontal = 20.dp, vertical = 14.dp),
        ) {
            Column {
                Text(
                    text = theme.name,
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (theme.author.isNotEmpty()) {
                    Text(
                        text = theme.author,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, onSeeAll: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 12.dp, top = 16.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLargeEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (onSeeAll != null) {
            TextButton(
                onClick = onSeeAll,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text(
                    text = stringResource(R.string.see_all),
                    style = MaterialTheme.typography.labelLargeEmphasized,
                )
            }
        }
    }
}

@Composable
private fun ThemePreviewBox(theme: Theme, transparentBg: Boolean = false) {
    val context = LocalContext.current
    val previewMeta = remember(theme.id) {
        val packageName = theme.overlays.firstOrNull()?.packageName ?: ""
        val category = theme.category.ifEmpty { theme.overlays.firstOrNull()?.componentId ?: "" }
        ThemePreviewMeta(
            packageName = packageName,
            isBattery = packageName.contains("battery") || category.contains("battery"),
            isBackGesture = packageName.contains("back_gesture") || category.contains("back_gesture"),
            isChargingAnim = packageName.contains("charging_animation") || category.contains("charging_animation"),
        )
    }
    val packageName = previewMeta.packageName
    val previewResIds = remember(packageName) { previewResIdsFor(context, packageName) }

    val bgModifier = if (transparentBg) {
        Modifier
    } else {
        Modifier.background(MaterialTheme.colorScheme.surfaceContainer)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(bgModifier),
        contentAlignment = Alignment.Center,
    ) {
        when {
            previewResIds.isNotEmpty() -> {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    previewResIds.forEach { id ->
                        Image(
                            painter = painterResource(id),
                            contentDescription = null,
                            modifier = Modifier.size(36.dp),
                            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onPrimaryContainer),
                        )
                    }
                }
            }
            previewMeta.isBattery -> BatteryStylePreview(packageName, Modifier.fillMaxSize())
            previewMeta.isBackGesture -> BackGesturePreview(Modifier.fillMaxSize())
            previewMeta.isChargingAnim -> ChargingAnimationBannerPreview(
                packageName = packageName,
                modifier = Modifier.fillMaxSize(),
                animate = false,
            )
            theme.previewImages.isNotEmpty() -> AsyncNetworkImage(
                url = theme.previewImages.first(),
                contentDescription = theme.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            else -> Icon(
                imageVector = categoryIcon(theme),
                contentDescription = null,
                modifier = Modifier.size(44.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun PackHeader(name: String) {
    Text(
        text = name,
        style = MaterialTheme.typography.titleMediumEmphasized,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 2.dp),
    )
}

@Composable
private fun ThemeListItem(
    theme: Theme,
    installState: ThemeInstallState,
    position: PreferencePosition = PreferencePosition.Single,
    onClick: () -> Unit,
) {
    val haptics = rememberExpressiveHaptics()
    val shape = preferenceShape(position)
    val isActive = installState is ThemeInstallState.Installed

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(),
                onClick = {
                    haptics.performConfirm()
                    onClick()
                },
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ExpressiveMorphContainer(
            active = isActive,
            inactivePreset = ExpressiveShapePreset.SQUIRCLE,
            activePreset = ExpressiveShapePreset.COOKIE_7,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(56.dp),
        ) {
            val isInstalled = installState is ThemeInstallState.Installed ||
                installState is ThemeInstallState.InstalledInactive
            val previewMeta = remember(theme.id) {
                val pkg = theme.overlays.firstOrNull()?.packageName ?: ""
                val cat = theme.category.ifEmpty { theme.overlays.firstOrNull()?.componentId ?: "" }
                ThemePreviewMeta(
                    packageName = pkg,
                    isBattery = pkg.contains("battery") || cat.contains("battery"),
                    isBackGesture = pkg.contains("back_gesture") || cat.contains("back_gesture"),
                    isChargingAnim = pkg.contains("charging_animation") || cat.contains("charging_animation"),
                )
            }
            val packageName = previewMeta.packageName
            val ctx = LocalContext.current
            val previewResIds = remember(packageName) { previewResIdsFor(ctx, packageName) }

            when {
                previewResIds.isNotEmpty() -> {
                    Image(
                        painter = painterResource(previewResIds.first()),
                        contentDescription = null,
                        modifier = Modifier.size(26.dp),
                        colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurface),
                    )
                }
                previewMeta.isBattery -> BatteryStylePreview(
                    packageName = packageName,
                    modifier = Modifier.fillMaxSize(),
                )
                previewMeta.isBackGesture -> BackGesturePreview(modifier = Modifier.fillMaxSize())
                previewMeta.isChargingAnim -> ChargingAnimationBannerPreview(
                    packageName = packageName,
                    modifier = Modifier.fillMaxSize(),
                    animate = false,
                )
                theme.previewImages.isNotEmpty() -> AsyncNetworkImage(
                    url = theme.previewImages.first(),
                    contentDescription = theme.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    errorContent = {
                        if (isInstalled && packageName.isNotEmpty()) {
                            ThemePackagePreview(
                                packageName = packageName,
                                modifier = Modifier.fillMaxSize(),
                                showSingleIcon = true,
                            )
                        } else {
                            Icon(
                                imageVector = categoryIcon(theme),
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                )
                isInstalled && packageName.isNotEmpty() -> ThemePackagePreview(
                    packageName = packageName,
                    modifier = Modifier.fillMaxSize(),
                    showSingleIcon = true,
                )
                else -> Icon(
                    imageVector = categoryIcon(theme),
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = theme.name,
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = theme.description.ifEmpty { theme.author.ifEmpty { theme.category } },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        when (installState) {
            is ThemeInstallState.Downloading -> {
                ExpressiveWavyCircularProgress(
                    progress = installState.progress,
                    size = 24.dp,
                    strokeWidth = 3.dp,
                )
            }
            is ThemeInstallState.Installing -> {
                ExpressiveMorphLoadingIndicator(
                    size = 28.dp,
                    contained = false,
                )
            }
            is ThemeInstallState.Installed -> {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.active),
                        style = MaterialTheme.typography.labelSmallEmphasized,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            is ThemeInstallState.InstalledInactive -> {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.installed),
                        style = MaterialTheme.typography.labelSmallEmphasized,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
            else -> Unit
        }
    }
}

@Composable
private fun LoadingState() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            ExpressiveMorphLoadingIndicator(
                size = 56.dp,
                contained = true,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.loading_themes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ErrorState(
    message: String,
    onRetry: () -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(32.dp),
        ) {
            ExpressiveMorphContainer(
                active = false,
                inactivePreset = ExpressiveShapePreset.COOKIE_7,
                activePreset = ExpressiveShapePreset.SOFT_BURST,
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(64.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    modifier = Modifier.size(30.dp),
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.failed_to_load_themes),
                style = MaterialTheme.typography.titleMediumEmphasized,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(24.dp))
            ExpressiveMorphButton(
                onClick = onRetry,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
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
private fun EmptyState(isSearching: Boolean) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(24.dp),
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
                    imageVector = if (isSearching) Icons.Rounded.SearchOff else Icons.Rounded.Inbox,
                    contentDescription = null,
                    modifier = Modifier.size(30.dp),
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(
                    if (isSearching) R.string.no_themes_found else R.string.no_themes_available,
                ),
                style = MaterialTheme.typography.titleMediumEmphasized,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(
                    if (isSearching) R.string.try_different_search
                    else R.string.check_back_later,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
