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

package com.android.axion.axthemestore.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.util.Log
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.android.axion.axthemestore.R
import com.android.axion.axthemestore.ui.theme.ThemeStoreTokens
import com.android.axion.axthemestore.viewmodel.ThemeStoreViewModel
import com.android.axion.compose.expressive.ExpressiveEmptyState
import com.android.axion.compose.expressive.ExpressiveFloatingToolbar
import com.android.axion.compose.expressive.ExpressiveMorphButton
import com.android.axion.compose.expressive.ExpressiveMorphLoadingIndicator
import com.android.axion.compose.expressive.ExpressiveShapePreset
import com.android.axion.compose.expressive.ExpressiveSnackbarHost
import com.android.axion.compose.expressive.ExpressiveToolbarIconButton
import com.android.axion.compose.expressive.rememberExpressiveHaptics
import com.android.axion.compose.expressive.rememberExpressiveReducedMotion
import com.android.axion.compose.scaffold.AxionScaffold

private const val MAIN_SCREEN_TAG = "MainScreen"

private enum class TopLevelDestination(
    val route: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector,
) {
    THEMES("themes", R.string.themes, Icons.Rounded.Palette),
    ICON_PACKS("icon_packs", R.string.app_icon_packs, Icons.Rounded.Apps),
    SYSTEM_THEMES("system_themes", R.string.system_themes_title, Icons.Rounded.Tune),
    INSTALLED("installed_components", R.string.installed, Icons.Rounded.Layers),
}

@Composable
fun MainScreen(
    viewModel: ThemeStoreViewModel,
    onExit: () -> Unit = {},
) {
    val navController = rememberNavController()
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val reducedMotion = rememberExpressiveReducedMotion()
    val haptics = rememberExpressiveHaptics()
    val snackbarHostState = remember { SnackbarHostState() }
    var isSearchActive by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(viewModel, snackbarHostState) {
        viewModel.feedbackEvents.collect { event ->
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = event.message,
                actionLabel = event.actionLabel,
                withDismissAction = true,
                duration = if (event.actionLabel != null) {
                    SnackbarDuration.Long
                } else {
                    SnackbarDuration.Short
                },
            )
            if (result == SnackbarResult.ActionPerformed) {
                event.onAction?.invoke()
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.checkInstallStates()
                viewModel.loadThemedIconStyle()
                viewModel.loadSystemOverlayPackages()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(context, viewModel) {
        val packageReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val pkg = intent?.data?.schemeSpecificPart ?: return
                viewModel.onPackageChanged(pkg, intent.action)
            }
        }

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }

        context.registerReceiver(packageReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        onDispose {
            try {
                context.unregisterReceiver(packageReceiver)
            } catch (e: Exception) {
                Log.w(MAIN_SCREEN_TAG, "Failed to unregister package receiver", e)
            }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val topLevelRoutes = remember { TopLevelDestination.entries.map { it.route }.toSet() }
    val searchBlockingToolbar = currentRoute == TopLevelDestination.THEMES.route && isSearchActive
    val showFloatingToolbar =
        (currentRoute == null || currentRoute in topLevelRoutes) && !searchBlockingToolbar

    val topLevelBack: () -> Unit = {
        if (!navController.popBackStack()) {
            onExit()
        }
    }

    val motionScheme = MaterialTheme.motionScheme
    val spatialEnter: EnterTransition = if (reducedMotion) {
        EnterTransition.None
    } else {
        fadeIn(motionScheme.defaultEffectsSpec()) +
            scaleIn(initialScale = 0.96f, animationSpec = motionScheme.defaultSpatialSpec())
    }
    val spatialExit: ExitTransition = if (reducedMotion) {
        ExitTransition.None
    } else {
        fadeOut(motionScheme.fastEffectsSpec()) +
            scaleOut(targetScale = 0.98f, animationSpec = motionScheme.fastSpatialSpec())
    }

    fun navigateTopLevel(destination: TopLevelDestination) {
        if (currentRoute == destination.route) return
        if (isSearchActive) {
            isSearchActive = false
            viewModel.searchThemes("")
        }
        haptics.performStepTick()
        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = TopLevelDestination.THEMES.route,
            modifier = Modifier.fillMaxSize(),
            enterTransition = { spatialEnter },
            exitTransition = { spatialExit },
            popEnterTransition = { spatialEnter },
            popExitTransition = { spatialExit },
        ) {
            composable(TopLevelDestination.THEMES.route) {
                ThemeStoreScreen(
                    viewModel = viewModel,
                    isSearchActive = isSearchActive,
                    onSearchActiveChange = { isSearchActive = it },
                    onBackClick = topLevelBack,
                    onThemeClick = { theme ->
                        haptics.performConfirm()
                        navController.navigate("detail/${Uri.encode(theme.id)}")
                    },
                    onNavigateToCategory = { categoryId ->
                        haptics.performStepTick()
                        navController.navigate("category/${Uri.encode(categoryId)}")
                    },
                    onNavigateToInstalledComponents = {
                        navigateTopLevel(TopLevelDestination.INSTALLED)
                    },
                )
            }

            composable(TopLevelDestination.ICON_PACKS.route) {
                IconPackListScreen(
                    viewModel = viewModel,
                    onBackClick = topLevelBack,
                )
            }

            composable(TopLevelDestination.SYSTEM_THEMES.route) {
                SystemThemePackagesScreen(
                    viewModel = viewModel,
                    onBackClick = topLevelBack,
                )
            }

            composable(TopLevelDestination.INSTALLED.route) {
                InstalledComponentsScreen(
                    viewModel = viewModel,
                    onBackClick = topLevelBack,
                )
            }

            composable(
                route = "category/{categoryId}",
                arguments = listOf(navArgument("categoryId") { type = NavType.StringType }),
            ) { backStackEntry ->
                val categoryId = backStackEntry.arguments?.getString("categoryId")?.let(Uri::decode)
                if (categoryId != null) {
                    CategoryThemesScreen(
                        categoryId = categoryId,
                        viewModel = viewModel,
                        onThemeClick = { theme ->
                            haptics.performConfirm()
                            navController.navigate("detail/${Uri.encode(theme.id)}")
                        },
                        onBackClick = { navController.popBackStack() },
                    )
                } else {
                    ThemeDetailFallbackScreen(
                        isLoading = false,
                        onBackClick = { navController.popBackStack() },
                    )
                }
            }

            composable(
                route = "detail/{themeId}",
                arguments = listOf(navArgument("themeId") { type = NavType.StringType }),
            ) { backStackEntry ->
                val themeId = backStackEntry.arguments?.getString("themeId")?.let(Uri::decode)
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val theme = uiState.themes.find { it.id == themeId }

                if (theme != null) {
                    ThemeDetailScreen(
                        theme = theme,
                        viewModel = viewModel,
                        onBackClick = { navController.popBackStack() },
                    )
                } else {
                    ThemeDetailFallbackScreen(
                        isLoading = uiState.isLoading,
                        onBackClick = { navController.popBackStack() },
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .imePadding()
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = if (showFloatingToolbar) {
                        ThemeStoreTokens.floatingToolbarBottomPadding()
                    } else {
                        ThemeStoreTokens.navigationBarBottomPadding()
                    },
                ),
        ) {
            ExpressiveSnackbarHost(hostState = snackbarHostState)
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            if (reducedMotion) {
                if (showFloatingToolbar) {
                    ThemeStoreNavigationToolbar(
                        currentRoute = currentRoute ?: TopLevelDestination.THEMES.route,
                        onSelectDestination = ::navigateTopLevel,
                    )
                }
            } else {
                AnimatedVisibility(
                    visible = showFloatingToolbar,
                    enter = fadeIn(motionScheme.fastEffectsSpec()) +
                        slideInVertically(
                            animationSpec = motionScheme.defaultSpatialSpec(),
                            initialOffsetY = { it },
                        ),
                    exit = fadeOut(motionScheme.fastEffectsSpec()) +
                        slideOutVertically(
                            animationSpec = motionScheme.fastSpatialSpec(),
                            targetOffsetY = { it },
                        ),
                ) {
                    ThemeStoreNavigationToolbar(
                        currentRoute = currentRoute ?: TopLevelDestination.THEMES.route,
                        onSelectDestination = ::navigateTopLevel,
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeDetailFallbackScreen(
    isLoading: Boolean,
    onBackClick: () -> Unit,
) {
    AxionScaffold(
        title = stringResource(R.string.themes),
        onBackClick = onBackClick,
        collapsedByDefault = true,
        containerColor = MaterialTheme.colorScheme.surface,
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentAlignment = Alignment.Center,
        ) {
            if (isLoading) {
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
            } else {
                ExpressiveEmptyState(
                    icon = Icons.Rounded.ErrorOutline,
                    title = stringResource(R.string.theme_not_found),
                    description = stringResource(R.string.theme_not_found_desc),
                    actionLabel = stringResource(R.string.go_back),
                    onAction = onBackClick,
                    isError = true,
                )
            }
        }
    }
}

@Composable
private fun ThemeStoreNavigationToolbar(
    currentRoute: String,
    onSelectDestination: (TopLevelDestination) -> Unit,
) {
    ExpressiveFloatingToolbar(
        frosted = true,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        elevation = 8.dp,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
    ) {
        TopLevelDestination.entries.forEach { destination ->
            val selected = currentRoute == destination.route
            val label = stringResource(destination.labelRes)
            if (selected) {
                ExpressiveMorphButton(
                    onClick = { onSelectDestination(destination) },
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    selected = true,
                    restingPreset = ExpressiveShapePreset.PILL,
                    pressedPreset = ExpressiveShapePreset.SQUIRCLE,
                    selectedPreset = ExpressiveShapePreset.PILL,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    hapticOnClick = false,
                    leadingIcon = {
                        Icon(
                            imageVector = destination.icon,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                ExpressiveToolbarIconButton(
                    icon = destination.icon,
                    contentDescription = label,
                    selected = false,
                    onClick = { onSelectDestination(destination) },
                )
            }
        }
    }
}
