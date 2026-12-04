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

package com.android.axion.axthemestore.viewmodel

import android.app.Application
import android.content.res.ThemeEngine
import android.content.Context
import android.database.ContentObserver
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.android.axion.axthemestore.R
import com.android.axion.axthemestore.data.model.IconPack
import com.android.axion.axthemestore.data.model.Theme
import com.android.axion.axthemestore.data.model.ThemeCategory
import com.android.axion.axthemestore.data.model.ThemeInstallState
import com.android.axion.axthemestore.data.model.ThemeOverlay
import com.android.axion.axthemestore.data.model.ThemesResponse
import com.android.axion.axthemestore.data.model.hasUpdate
import com.android.axion.axthemestore.data.repository.ThemeRepository
import com.android.axion.axthemestore.download.ThemeDownloadManager
import com.android.axion.axthemestore.engine.ThemeEngineProxy
import com.android.axion.axthemestore.install.ThemeInstaller
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.util.concurrent.ConcurrentHashMap

data class ThemeFeedbackEvent(
    val message: String,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
)

data class SystemOverlayPackItem(
    val packageName: String,
    val label: String,
    val isActive: Boolean,
    val previewResPrefix: String = "",
)

data class SystemOverlayPackagesState(
    val isLoading: Boolean = true,
    val signalPacks: List<SystemOverlayPackItem> = emptyList(),
    val wifiPacks: List<SystemOverlayPackItem> = emptyList(),
)

class ThemeStoreViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        private const val TAG = "ThemeStoreViewModel"
        private const val PREFS_NAME = "theme_store_prefs"
        private const val KEY_SEARCH_HISTORY = "search_history"
        private const val MAX_SEARCH_HISTORY = 10
        const val CATEGORY_SIGNAL = "android.theme.customization.signal_icon"
        const val CATEGORY_WIFI = "android.theme.customization.wifi_icon"
    }

    private val repository = ThemeRepository(application)
    private val downloadManager = ThemeDownloadManager(application)
    private val installer = ThemeInstaller(application)
    private val themeEngineProxy = ThemeEngineProxy(application)
    private val sharedPrefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val activeDownloadJobs = ConcurrentHashMap<String, Job>()

    private val _uiState = MutableStateFlow(ThemeStoreUiState())
    val uiState: StateFlow<ThemeStoreUiState> = _uiState.asStateFlow()

    private val _themeStates = MutableStateFlow<Map<String, ThemeInstallState>>(emptyMap())
    val themeStates: StateFlow<Map<String, ThemeInstallState>> = _themeStates.asStateFlow()

    private val _enabledComponents = MutableStateFlow<Set<String>>(emptySet())
    val enabledComponents: StateFlow<Set<String>> = _enabledComponents.asStateFlow()

    private val _categoryThemes = MutableStateFlow<Map<String, String>>(emptyMap())
    val categoryThemesState: StateFlow<Map<String, String>> = _categoryThemes.asStateFlow()

    private val _pendingComponentChanges = MutableStateFlow<Map<String, Set<String>>>(emptyMap())
    val pendingComponentChanges: StateFlow<Map<String, Set<String>>> = _pendingComponentChanges.asStateFlow()

    private val _initialComponentStates = MutableStateFlow<Map<String, Set<String>>>(emptyMap())
    val initialComponentStates: StateFlow<Map<String, Set<String>>> = _initialComponentStates.asStateFlow()

    private val _searchHistory = MutableStateFlow<List<String>>(emptyList())
    val searchHistory: StateFlow<List<String>> = _searchHistory.asStateFlow()

    private val _systemOverlayState = MutableStateFlow(SystemOverlayPackagesState())
    val systemOverlayState: StateFlow<SystemOverlayPackagesState> = _systemOverlayState.asStateFlow()

    private val _feedbackEvents = MutableSharedFlow<ThemeFeedbackEvent>(extraBufferCapacity = 8)
    val feedbackEvents: SharedFlow<ThemeFeedbackEvent> = _feedbackEvents.asSharedFlow()

    private var lastCatalogResponse: ThemesResponse? = null

    private val overlayPreviewMap: Map<String, String> by lazy {
        val map = mutableMapOf<String, String>()
        runCatching {
            val entries = getApplication<Application>().resources.getStringArray(R.array.overlay_preview_map)
            for (entry in entries) {
                val parts = entry.split("|", limit = 2)
                if (parts.size == 2) map[parts[0]] = parts[1]
            }
        }.onFailure {
            Log.w(TAG, "Failed to load overlay_preview_map array", it)
        }
        map
    }

    private val themedIconsObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            loadThemedIconStyle()
        }
    }

    init {
        registerThemedIconsObservers()
        loadThemes()
        loadIconPacks()
        loadThemedIconStyle()
        loadSystemOverlayPackages()
        viewModelScope.launch { refreshComponentStates() }
        loadSearchHistory()
    }

    private fun registerThemedIconsObservers() {
        val resolver = getApplication<Application>().contentResolver
        val uris = buildList {
            Settings.Secure.getUriFor(ThemeEngineProxy.THEMED_ICONS_ENABLED_SETTING)?.let { add(it) }
            Settings.Secure.getUriFor(ThemeEngineProxy.THEMED_ICON_STYLE_SETTING)?.let { add(it) }
            addAll(themeEngineProxy.getThemedIconsProviderUris())
        }
        for (uri in uris) {
            runCatching {
                resolver.registerContentObserver(uri, true, themedIconsObserver)
            }.onFailure {
                Log.w(TAG, "Unable to observe themed icons uri: $uri", it)
            }
        }
    }

    override fun onCleared() {
        runCatching {
            getApplication<Application>().contentResolver.unregisterContentObserver(themedIconsObserver)
        }.onFailure {
            Log.w(TAG, "Failed to unregister themed icons observer", it)
        }
        super.onCleared()
    }

    private fun getString(resId: Int, vararg args: Any): String =
        if (args.isEmpty()) getApplication<Application>().getString(resId)
        else getApplication<Application>().getString(resId, *args)

    private fun emitFeedback(
        message: String,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null,
    ) {
        _feedbackEvents.tryEmit(ThemeFeedbackEvent(message, actionLabel, onAction))
    }

    fun isNetworkAvailable(): Boolean {
        val cm = getApplication<Application>().getSystemService(ConnectivityManager::class.java)
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private suspend fun refreshComponentStates() {
        val (targets, cats) = withContext(Dispatchers.IO) {
            themeEngineProxy.getIconThemeTargets().toSet() to themeEngineProxy.getCategoryThemes()
        }
        _enabledComponents.value = targets
        _categoryThemes.value = cats
    }

    private fun mergeThemesAndCategories(
        catalogResponse: ThemesResponse?,
        thirdPartyThemes: List<Theme>,
    ): Pair<List<Theme>, List<ThemeCategory>> {
        val baseThemes = catalogResponse?.themes.orEmpty()
        val baseCategories = catalogResponse?.categories.orEmpty()
        val allThemes = baseThemes + thirdPartyThemes

        val extraCategories = thirdPartyThemes
            .map { it.category }
            .distinct()
            .filter { cat -> cat != "local" && baseCategories.none { it.id == cat } }
            .map { cat ->
                val rawName = cat.replace('_', ' ')
                    .split(' ')
                    .joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
                ThemeCategory(
                    id = cat,
                    name = repository.normalizeCategoryName(cat, rawName),
                    icon = "palette"
                )
            }

        val categories = (baseCategories + extraCategories).let { cats ->
            if (thirdPartyThemes.any { it.category == "local" } && cats.none { it.id == "local" }) {
                cats + ThemeCategory(
                    id = "local",
                    name = getString(R.string.installed),
                    icon = "category"
                )
            } else {
                cats
            }
        }

        return allThemes to categories
    }

    fun onPackageChanged(packageName: String, action: String?) {
        if (packageName.isBlank()) return
        viewModelScope.launch {
            val isRelevant = withContext(Dispatchers.IO) {
                val knownOverlayPackages = _uiState.value.themes
                    .flatMap { it.overlays }
                    .map { it.packageName }
                    .toSet()
                val knownIconPacks = _uiState.value.iconPacks
                    .map { it.packageName }
                    .filter { it.isNotEmpty() }
                    .toSet()
                val knownSystemOverlays = (_systemOverlayState.value.signalPacks +
                    _systemOverlayState.value.wifiPacks)
                    .map { it.packageName }
                    .toSet()

                packageName in knownOverlayPackages ||
                    packageName in knownIconPacks ||
                    packageName in knownSystemOverlays ||
                    repository.isRelevantThemeOrIconPackPackage(packageName)
            }

            if (!isRelevant) return@launch

            Log.d(TAG, "Refreshing local theme state for package event ($action): $packageName")
            refreshLocalPackagesOnly()
        }
    }

    private suspend fun refreshLocalPackagesOnly() {
        val catalogResponse = lastCatalogResponse ?: withContext(Dispatchers.IO) {
            repository.getCachedCatalogResponse()
        }
        val storePackages = catalogResponse?.themes
            ?.flatMap { it.overlays }
            ?.map { it.packageName }
            ?.toSet()
            ?: emptySet()

        val thirdPartyThemes = withContext(Dispatchers.IO) {
            repository.getInstalledThirdPartyThemes(storePackages)
        }
        val (allThemes, categories) = mergeThemesAndCategories(catalogResponse, thirdPartyThemes)

        _uiState.update { state ->
            state.copy(
                themes = allThemes,
                categories = categories,
            )
        }
        updateInstallStates(allThemes)
        refreshComponentStates()
        loadIconPacks()
        loadSystemOverlayPackages()
    }

    fun loadThemes(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            val online = isNetworkAvailable()

            val fetchResult = withContext(Dispatchers.IO) {
                repository.fetchThemes(forceRefresh)
            }
            fetchResult.fold(
                onSuccess = { catalogResult ->
                    val response = catalogResult.response
                    lastCatalogResponse = response
                    val isOfflineMode = !online || catalogResult.isOffline

                    val storePackages = response.themes
                        .flatMap { it.overlays }
                        .map { it.packageName }
                        .toSet()

                    val thirdPartyThemes = withContext(Dispatchers.IO) {
                        repository.getInstalledThirdPartyThemes(storePackages)
                    }

                    val (allThemes, categories) = mergeThemesAndCategories(response, thirdPartyThemes)

                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            isOffline = isOfflineMode,
                            themes = allThemes,
                            categories = categories,
                            error = null
                        )
                    }
                    if (catalogResult.isOffline) {
                        emitFeedback(
                            message = getString(R.string.offline_mode_banner),
                            actionLabel = getString(R.string.retry),
                            onAction = { loadThemes(forceRefresh = true) },
                        )
                    }
                    updateInstallStates(allThemes)
                    refreshComponentStates()
                },
                onFailure = { error ->
                    Log.e(TAG, "Failed to load themes, entering offline mode", error)

                    val thirdPartyThemes = withContext(Dispatchers.IO) {
                        repository.getInstalledThirdPartyThemes(emptySet())
                    }

                    val (_, offlineCategories) = mergeThemesAndCategories(null, thirdPartyThemes)

                    val errorMessage = if (!online) {
                        getString(R.string.network_offline_error)
                    } else {
                        error.message ?: getString(R.string.failed_to_load_themes)
                    }

                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            isOffline = true,
                            themes = thirdPartyThemes,
                            categories = offlineCategories,
                            error = if (thirdPartyThemes.isEmpty()) errorMessage else null
                        )
                    }
                    if (thirdPartyThemes.isNotEmpty()) {
                        emitFeedback(
                            message = getString(R.string.offline_mode_banner),
                            actionLabel = getString(R.string.retry),
                            onAction = { loadThemes(forceRefresh = true) },
                        )
                    }
                    updateInstallStates(thirdPartyThemes)
                    refreshComponentStates()
                }
            )
        }
    }

    fun loadSystemOverlayPackages() {
        viewModelScope.launch {
            _systemOverlayState.update { it.copy(isLoading = true) }
            val result = withContext(Dispatchers.IO) {
                val pm = getApplication<Application>().packageManager
                val activeSignal = themeEngineProxy.getCategoryTheme(CATEGORY_SIGNAL)
                val activeWifi = themeEngineProxy.getCategoryTheme(CATEGORY_WIFI)

                val signalPacks = themeEngineProxy.getAvailableOverlays(CATEGORY_SIGNAL).mapNotNull { pkg ->
                    runCatching {
                        val ai = pm.getApplicationInfo(pkg, 0)
                        SystemOverlayPackItem(
                            packageName = pkg,
                            label = ai.loadLabel(pm).toString(),
                            isActive = pkg == activeSignal,
                            previewResPrefix = overlayPreviewMap[pkg] ?: "",
                        )
                    }.onFailure {
                        Log.w(TAG, "Failed to inspect signal overlay package $pkg", it)
                    }.getOrNull()
                }

                val wifiPacks = themeEngineProxy.getAvailableOverlays(CATEGORY_WIFI).mapNotNull { pkg ->
                    runCatching {
                        val ai = pm.getApplicationInfo(pkg, 0)
                        SystemOverlayPackItem(
                            packageName = pkg,
                            label = ai.loadLabel(pm).toString(),
                            isActive = pkg == activeWifi,
                            previewResPrefix = overlayPreviewMap[pkg] ?: "",
                        )
                    }.onFailure {
                        Log.w(TAG, "Failed to inspect wifi overlay package $pkg", it)
                    }.getOrNull()
                }

                SystemOverlayPackagesState(
                    isLoading = false,
                    signalPacks = signalPacks,
                    wifiPacks = wifiPacks,
                )
            }
            _systemOverlayState.value = result
        }
    }

    fun applySystemOverlayPack(
        category: String,
        packageName: String,
        isSignal: Boolean,
        label: String,
    ) {
        viewModelScope.launch {
            val targetKey = if (isSignal) "signal" else "wifi"
            val success = withContext(Dispatchers.IO) {
                val applied = themeEngineProxy.applySystemOverlayPack(
                    category = category,
                    targetKey = targetKey,
                    packageName = packageName,
                )
                if (applied) {
                    themeEngineProxy.notifyThemeChanged()
                }
                applied
            }
            refreshComponentStates()
            loadSystemOverlayPackages()
            if (success) {
                emitFeedback(getString(R.string.theme_applied_snackbar, label))
            } else {
                emitFeedback(
                    message = getString(R.string.apply_failed_snackbar, label),
                    actionLabel = getString(R.string.retry),
                    onAction = { applySystemOverlayPack(category, packageName, isSignal, label) },
                )
            }
        }
    }

    fun disableSystemOverlayPack(category: String, label: String) {
        viewModelScope.launch {
            val targetKey = when (category) {
                CATEGORY_SIGNAL -> "signal"
                CATEGORY_WIFI -> "wifi"
                else -> null
            }
            val success = withContext(Dispatchers.IO) {
                val cleared = themeEngineProxy.disableSystemOverlayPack(
                    category = category,
                    targetKey = targetKey,
                )
                if (cleared) {
                    themeEngineProxy.notifyThemeChanged()
                }
                cleared
            }
            refreshComponentStates()
            loadSystemOverlayPackages()
            if (success) {
                emitFeedback(getString(R.string.theme_disabled_snackbar, label))
            } else {
                emitFeedback(
                    message = getString(R.string.error_disable_failed),
                    actionLabel = getString(R.string.retry),
                    onAction = { disableSystemOverlayPack(category, label) },
                )
            }
        }
    }

    fun checkInstallStates() {
        viewModelScope.launch {
            refreshComponentStates()
            val themes = _uiState.value.themes
            if (themes.isNotEmpty()) {
                updateInstallStates(themes)
            }
        }
    }

    private suspend fun updateInstallStates(themes: List<Theme>) = withContext(Dispatchers.IO) {
        val currentUiStyle = themeEngineProxy.getUiStyle()
        val enabledThemes = themeEngineProxy.getEnabledThemes()
        val categoryThemes = themeEngineProxy.getCategoryThemes()
        val existingStates = _themeStates.value

        val states = themes.associate { theme ->
            val existing = existingStates[theme.id]
            if (existing is ThemeInstallState.Downloading || existing is ThemeInstallState.Installing) {
                return@associate theme.id to existing
            }

            val state = when {
                theme.isUiStyle -> {
                    if (theme.uiStyleId != null && theme.uiStyleId == currentUiStyle) {
                        ThemeInstallState.Installed(theme.versionCode)
                    } else {
                        ThemeInstallState.NotInstalled
                    }
                }
                theme.overlays.isEmpty() -> ThemeInstallState.NotInstalled
                theme.isUnified -> {
                    val firstOverlay = theme.overlays.firstOrNull()
                    if (firstOverlay == null) {
                        ThemeInstallState.NotInstalled
                    } else {
                        val packageName = firstOverlay.packageName
                        val isInstalled = repository.isThemeInstalled(packageName)
                        val targets = firstOverlay.targets
                        val isAnyComponentActive = targets.any { target ->
                            categoryThemes[target] == packageName
                        }

                        when {
                            isAnyComponentActive -> ThemeInstallState.Installed(theme.versionCode)
                            isInstalled -> ThemeInstallState.InstalledInactive(
                                repository.getInstalledVersionCode(packageName) ?: theme.versionCode
                            )
                            else -> ThemeInstallState.NotInstalled
                        }
                    }
                }
                else -> {
                    val installedOverlays = theme.overlays.filter { overlay ->
                        repository.isThemeInstalled(overlay.packageName)
                    }.map { it.componentId }.toSet()

                    val isAnyActive = theme.overlays.any { overlay ->
                        enabledThemes[overlay.componentId] == overlay.packageName
                            || categoryThemes[overlay.componentId] == overlay.packageName
                    }

                    when {
                        installedOverlays.isEmpty() -> ThemeInstallState.NotInstalled
                        installedOverlays.size == theme.overlays.size -> {
                            val firstOverlay = theme.overlays.firstOrNull()
                            val installedVersion = firstOverlay?.let {
                                repository.getInstalledVersionCode(it.packageName)
                            } ?: theme.versionCode

                            if (isAnyActive) {
                                ThemeInstallState.Installed(installedVersion)
                            } else {
                                ThemeInstallState.InstalledInactive(installedVersion)
                            }
                        }
                        else -> ThemeInstallState.PartiallyInstalled(installedOverlays, theme.overlays.size)
                    }
                }
            }
            theme.id to state
        }
        _themeStates.value = states

        val installedCount = states.values.count {
            it is ThemeInstallState.Installed || it is ThemeInstallState.InstalledInactive
        }
        Log.d(TAG, "Updated install states: $installedCount installed themes out of ${themes.size} total")
    }

    fun performQuickAction(theme: Theme, onOpenDetail: (Theme) -> Unit) {
        if (theme.isUiStyle) {
            applyUiStyle(theme)
            return
        }
        val currentState = _themeStates.value[theme.id] ?: ThemeInstallState.NotInstalled
        when (currentState) {
            is ThemeInstallState.NotInstalled,
            is ThemeInstallState.PartiallyInstalled -> downloadTheme(theme)
            is ThemeInstallState.Downloaded -> installTheme(theme)
            is ThemeInstallState.InstalledInactive -> {
                if (theme.hasUpdate(currentState.installedVersionCode)) {
                    downloadTheme(theme)
                } else if (theme.isUnified) {
                    onOpenDetail(theme)
                } else {
                    applyTheme(theme)
                }
            }
            is ThemeInstallState.Installed -> {
                if (theme.hasUpdate(currentState.installedVersionCode)) {
                    downloadTheme(theme)
                } else {
                    onOpenDetail(theme)
                }
            }
            is ThemeInstallState.Error -> {
                clearError(theme.id)
                downloadTheme(theme)
            }
            is ThemeInstallState.Downloading,
            is ThemeInstallState.Installing -> Unit
        }
    }

    fun filterByCategory(categoryId: String?) {
        _uiState.update { it.copy(selectedCategory = categoryId) }
    }

    fun searchThemes(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun submitSearchQuery(query: String) {
        val trimmed = query.trim()
        if (trimmed.length >= 2) {
            saveSearchQuery(trimmed)
        }
    }

    fun getFilteredThemes(ignoreSearchQuery: Boolean = false): List<Theme> {
        val state = _uiState.value
        var themes = state.themes

        state.selectedCategory?.let { category ->
            themes = themes.filter { it.category == category }
        }

        if (!ignoreSearchQuery && state.searchQuery.isNotBlank()) {
            val query = state.searchQuery.lowercase()
            themes = themes.filter { theme ->
                theme.name.lowercase().contains(query) ||
                    theme.description.lowercase().contains(query) ||
                    theme.author.lowercase().contains(query)
            }
        }

        return themes
    }

    fun downloadTheme(theme: Theme) {
        if (theme.isUiStyle) {
            applyUiStyle(theme)
            return
        }

        if (activeDownloadJobs[theme.id]?.isActive == true) {
            Log.d(TAG, "Ignoring duplicate download request for ${theme.id}")
            return
        }

        val overlaysToDownload = if (theme.isUnified) {
            listOfNotNull(theme.overlays.firstOrNull())
        } else {
            theme.overlays.filter { it.enabled }
        }

        if (overlaysToDownload.isEmpty()) {
            val msg = getString(R.string.error_no_overlays)
            _themeStates.update {
                it + (theme.id to ThemeInstallState.Error(msg))
            }
            emitFeedback(getString(R.string.download_failed_snackbar, theme.name))
            return
        }

        if (!isNetworkAvailable()) {
            val offlineMsg = getString(R.string.network_offline_error)
            _uiState.update { it.copy(isOffline = true) }
            _themeStates.update {
                it + (theme.id to ThemeInstallState.Error(offlineMsg))
            }
            emitFeedback(
                message = offlineMsg,
                actionLabel = getString(R.string.retry),
                onAction = { downloadTheme(theme) },
            )
            return
        }

        val job = viewModelScope.launch {
            try {
                val downloadedFiles = mutableMapOf<String, java.io.File>()

                for ((index, overlay) in overlaysToDownload.withIndex()) {
                    val baseProgress = index.toFloat() / overlaysToDownload.size
                    _themeStates.update {
                        it + (theme.id to ThemeInstallState.Downloading(baseProgress, overlay.componentId))
                    }

                    val file = downloadOverlay(theme.id, overlay) { overlayProgress ->
                        val combined = (index + overlayProgress) / overlaysToDownload.size
                        _themeStates.update {
                            it + (theme.id to ThemeInstallState.Downloading(combined, overlay.componentId))
                        }
                    }
                    if (file == null) {
                        val offlineNow = !isNetworkAvailable()
                        if (offlineNow) _uiState.update { it.copy(isOffline = true) }
                        val errorMsg = if (offlineNow) {
                            getString(R.string.network_offline_error)
                        } else {
                            getString(R.string.error_download_failed, overlay.componentId)
                        }
                        _themeStates.update {
                            it + (theme.id to ThemeInstallState.Error(errorMsg))
                        }
                        emitFeedback(
                            message = getString(R.string.download_failed_snackbar, theme.name),
                            actionLabel = getString(R.string.retry),
                            onAction = { downloadTheme(theme) },
                        )
                        return@launch
                    }
                    downloadedFiles[overlay.componentId] = file
                }

                _uiState.update { it.copy(isOffline = false) }
                _themeStates.update {
                    it + (theme.id to ThemeInstallState.Downloaded(downloadedFiles))
                }
                Log.d(TAG, "Successfully downloaded theme ${theme.name}")
            } finally {
                activeDownloadJobs.remove(theme.id)
            }
        }
        activeDownloadJobs[theme.id] = job
    }

    fun installTheme(theme: Theme) {
        if (theme.isUiStyle) {
            applyUiStyle(theme)
            return
        }

        val currentState = _themeStates.value[theme.id]
        if (currentState !is ThemeInstallState.Downloaded) {
            val msg = getString(R.string.error_files_missing)
            _themeStates.update {
                it + (theme.id to ThemeInstallState.Error(msg))
            }
            emitFeedback(
                message = getString(R.string.install_failed_snackbar, theme.name),
                actionLabel = getString(R.string.retry),
                onAction = { downloadTheme(theme) },
            )
            return
        }

        val filesToInstall = currentState.files
        val overlays = if (theme.isUnified) {
            listOfNotNull(theme.overlays.firstOrNull())
        } else {
            theme.overlays.filter { it.enabled }
        }
        if (overlays.isEmpty()) {
            val msg = getString(R.string.error_no_overlays)
            _themeStates.update { it + (theme.id to ThemeInstallState.Error(msg)) }
            emitFeedback(getString(R.string.install_failed_snackbar, theme.name))
            return
        }

        viewModelScope.launch {
            _themeStates.update { it + (theme.id to ThemeInstallState.Installing) }

            for (overlay in overlays) {
                val apkFile = filesToInstall[overlay.componentId]
                if (apkFile == null || !apkFile.exists()) {
                    val msg = getString(R.string.error_file_missing_component, overlay.componentId)
                    _themeStates.update {
                        it + (theme.id to ThemeInstallState.Error(msg))
                    }
                    emitFeedback(
                        message = getString(R.string.install_failed_snackbar, theme.name),
                        actionLabel = getString(R.string.retry),
                        onAction = { downloadTheme(theme) },
                    )
                    return@launch
                }

                val installSuccess = installOverlay(overlay.packageName, apkFile)
                if (!installSuccess) {
                    val msg = getString(R.string.error_install_failed, overlay.componentId)
                    _themeStates.update {
                        it + (theme.id to ThemeInstallState.Error(msg))
                    }
                    emitFeedback(
                        message = getString(R.string.install_failed_snackbar, theme.name),
                        actionLabel = getString(R.string.retry),
                        onAction = { downloadTheme(theme) },
                    )
                    return@launch
                }

                apkFile.delete()
            }

            val firstOverlay = theme.overlays.firstOrNull()
            if (theme.isUnified && firstOverlay != null) {
                val packageName = firstOverlay.packageName
                val actualTargets = withContext(Dispatchers.IO) {
                    readTargetsFromInstalledApk(packageName)
                }

                if (actualTargets.isNotEmpty()) {
                    val updatedOverlays = theme.overlays.map { overlay ->
                        overlay.copy(targets = actualTargets)
                    }

                    _uiState.update { state ->
                        val updatedThemes = state.themes.map { t ->
                            if (t.id == theme.id) {
                                t.copy(overlays = updatedOverlays)
                            } else t
                        }
                        state.copy(themes = updatedThemes)
                    }

                    Log.d(TAG, "Updated ${theme.name} targets from APK: $actualTargets")
                }
            }

            val installedVersion = theme.versionCode
            _themeStates.update {
                it + (theme.id to ThemeInstallState.InstalledInactive(installedVersion))
            }

            checkInstallStates()
            Log.d(TAG, "Successfully installed theme ${theme.name} - Ready to apply")
        }
    }

    private fun readTargetsFromInstalledApk(packageName: String): List<String> {
        val targets = mutableListOf<String>()

        try {
            val pm = getApplication<Application>().packageManager
            val resources = pm.getResourcesForApplication(packageName)

            val arrayToCategoryMap = mapOf(
                "target_android" to "android",
                "target_systemui" to "systemui",
                "target_wifi" to "wifi",
                "target_signal" to "signal"
            )

            arrayToCategoryMap.forEach { (arrayName, category) ->
                try {
                    val resId = resources.getIdentifier(arrayName, "array", packageName)
                    if (resId != 0) {
                        val array = resources.getStringArray(resId)
                        if (array.isNotEmpty()) {
                            targets.add(category)
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to read target array $arrayName from $packageName", e)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to read targets from $packageName", e)
        }

        val targetOrder = listOf("android", "systemui", "wifi", "signal")
        return targetOrder.filter { it in targets }
    }

    private suspend fun downloadOverlay(
        themeId: String,
        overlay: ThemeOverlay,
        onProgress: (Float) -> Unit = {},
    ): java.io.File? {
        var resultFile: java.io.File? = null

        downloadManager.downloadTheme(
            themeId = "${themeId}_${overlay.componentId}",
            downloadUrl = overlay.downloadUrl,
            expectedSha256 = overlay.sha256,
        ).collect { state ->
            when (state) {
                is ThemeDownloadManager.DownloadState.Progress -> {
                    onProgress(state.progressPercent)
                }
                is ThemeDownloadManager.DownloadState.Success -> {
                    resultFile = state.file
                }
                is ThemeDownloadManager.DownloadState.Error -> {
                    Log.e(TAG, "Download failed for ${overlay.componentId}", state.exception)
                }
                else -> Unit
            }
        }

        return resultFile
    }

    private suspend fun installOverlay(packageName: String, apkFile: java.io.File): Boolean {
        var success = false

        installer.installTheme(apkFile, packageName).collect { result ->
            success = result is ThemeInstaller.InstallResult.Success
        }

        return success
    }

    fun disableTheme(theme: Theme) {
        if (theme.overlays.isEmpty()) return

        viewModelScope.launch {
            val success = withContext(Dispatchers.IO) {
                if (theme.isUnified) {
                    val packageName = theme.overlays.firstOrNull()?.packageName ?: return@withContext false
                    val cleared = themeEngineProxy.clearCategoryThemesForPackage(packageName)
                    if (cleared) themeEngineProxy.notifyThemeChanged()
                    cleared
                } else {
                    val categories = theme.overlays.map { it.componentId }
                    val packages = theme.overlays.map { it.packageName }.toSet()
                    val cleared = themeEngineProxy.clearThemeOverlays(categories, packages)
                    if (cleared) themeEngineProxy.notifyThemeChanged()
                    cleared
                }
            }

            refreshComponentStates()
            updateInstallStates(_uiState.value.themes)
            if (success) {
                emitFeedback(getString(R.string.theme_disabled_snackbar, theme.name))
                Log.d(TAG, "Disabled theme: ${theme.name}")
            } else {
                emitFeedback(
                    message = getString(R.string.error_disable_failed),
                    actionLabel = getString(R.string.retry),
                    onAction = { disableTheme(theme) },
                )
            }
        }
    }

    fun uninstallTheme(theme: Theme, onComplete: (() -> Unit)? = null) {
        val overlaysToUninstall = if (theme.isUnified) {
            listOfNotNull(theme.overlays.firstOrNull())
        } else {
            theme.overlays
        }
        if (overlaysToUninstall.isEmpty()) {
            onComplete?.invoke()
            return
        }

        viewModelScope.launch {
            // 1. Clean up and disable overlays/config BEFORE uninstalling packages.
            withContext(Dispatchers.IO) {
                if (theme.isUnified) {
                    val packageName = overlaysToUninstall.firstOrNull()?.packageName
                    if (packageName != null) {
                        themeEngineProxy.clearCategoryThemesForPackage(packageName)
                    }
                } else {
                    val categories = overlaysToUninstall.map { it.componentId }
                    val packages = overlaysToUninstall.map { it.packageName }.toSet()
                    themeEngineProxy.clearThemeOverlays(categories, packages)
                }
                themeEngineProxy.notifyThemeChanged()
            }

            // 2. Uninstall the overlay packages cleanly.
            for (overlay in overlaysToUninstall) {
                val installed = withContext(Dispatchers.IO) {
                    repository.isThemeInstalled(overlay.packageName)
                }
                if (installed) {
                    installer.uninstallTheme(overlay.packageName).collect { result ->
                        if (result is ThemeInstaller.InstallResult.Failure) {
                            Log.e(
                                TAG,
                                "Failed to uninstall ${overlay.componentId}: code=${result.errorCode}, msg=${result.errorMessage}"
                            )
                        }
                    }
                }
            }

            refreshComponentStates()
            delay(300)
            updateInstallStates(_uiState.value.themes)
            onComplete?.invoke()
        }
    }

    fun applyUiStyle(theme: Theme) {
        val styleId = theme.uiStyleId
        if (styleId == null) {
            val msg = getString(R.string.error_apply_failed)
            _themeStates.update { it + (theme.id to ThemeInstallState.Error(msg)) }
            emitFeedback(getString(R.string.apply_failed_snackbar, theme.name))
            return
        }

        viewModelScope.launch {
            val applied = withContext(Dispatchers.IO) {
                themeEngineProxy.setUiStyle(styleId)
            }
            if (applied) {
                updateInstallStates(_uiState.value.themes)
                emitFeedback(getString(R.string.theme_applied_snackbar, theme.name))
                Log.d(TAG, "Applied UI style: $styleId")
            } else {
                val msg = getString(R.string.error_apply_failed)
                _themeStates.update { it + (theme.id to ThemeInstallState.Error(msg)) }
                emitFeedback(
                    message = getString(R.string.apply_failed_snackbar, theme.name),
                    actionLabel = getString(R.string.retry),
                    onAction = { applyUiStyle(theme) },
                )
            }
        }
    }

    fun applyTheme(theme: Theme) {
        if (theme.isUiStyle) {
            applyUiStyle(theme)
            return
        }

        if (theme.overlays.isEmpty()) {
            val msg = getString(R.string.error_no_overlays)
            _themeStates.update {
                it + (theme.id to ThemeInstallState.Error(msg))
            }
            emitFeedback(getString(R.string.apply_failed_snackbar, theme.name))
            return
        }

        viewModelScope.launch {
            if (theme.isUnified) {
                val overlay = theme.overlays.firstOrNull() ?: return@launch
                val targetsToApply = _pendingComponentChanges.value[theme.id] ?: emptySet()

                if (targetsToApply.isNotEmpty()) {
                    val applied = withContext(Dispatchers.IO) {
                        val ok = themeEngineProxy.applyThemeComponents(overlay.packageName, targetsToApply.toList())
                        if (ok) themeEngineProxy.notifyThemeChanged()
                        ok
                    }
                    if (applied) {
                        _pendingComponentChanges.update { it - theme.id }
                        _initialComponentStates.update { it - theme.id }
                        refreshComponentStates()
                        updateInstallStates(_uiState.value.themes)
                        emitFeedback(getString(R.string.theme_applied_snackbar, theme.name))
                        Log.d(TAG, "Applied unified theme components: ${theme.name}")
                    } else {
                        val msg = getString(R.string.error_apply_failed)
                        _themeStates.update {
                            it + (theme.id to ThemeInstallState.Error(msg))
                        }
                        emitFeedback(
                            message = getString(R.string.apply_failed_snackbar, theme.name),
                            actionLabel = getString(R.string.retry),
                            onAction = { applyTheme(theme) },
                        )
                    }
                } else {
                    Log.w(TAG, "Attempted to apply theme ${theme.name} with no targets selected")
                }
            } else {
                val entries = theme.overlays.associate { it.componentId to it.packageName }
                val success = withContext(Dispatchers.IO) {
                    val ok = themeEngineProxy.applyCategoryThemes(entries)
                    if (ok) {
                        themeEngineProxy.notifyThemeChanged()
                    }
                    ok
                }
                if (success) {
                    refreshComponentStates()
                    updateInstallStates(_uiState.value.themes)
                    emitFeedback(getString(R.string.theme_applied_snackbar, theme.name))
                    Log.d(TAG, "Applied overlay theme: ${theme.name}")
                } else {
                    val msg = getString(R.string.error_apply_failed)
                    _themeStates.update {
                        it + (theme.id to ThemeInstallState.Error(msg))
                    }
                    emitFeedback(
                        message = getString(R.string.apply_failed_snackbar, theme.name),
                        actionLabel = getString(R.string.retry),
                        onAction = { applyTheme(theme) },
                    )
                }
            }
        }
    }

    fun toggleComponent(theme: Theme, componentId: String, enabled: Boolean) {
        if (!theme.isUnified) return

        val themeId = theme.id

        val isThemeActive = _themeStates.value[themeId] is ThemeInstallState.Installed

        val initialState = _initialComponentStates.value[themeId] ?: if (isThemeActive) {
            val themePackage = theme.overlays.firstOrNull()?.packageName
            val currentCategoryThemes = _categoryThemes.value

            _enabledComponents.value.filter { compId ->
                currentCategoryThemes[compId] == themePackage
            }.intersect(theme.overlays.firstOrNull()?.targets?.toSet() ?: emptySet())
        } else {
            emptySet()
        }.also { initial ->
            _initialComponentStates.update { it + (themeId to initial) }
        }

        val currentPending = _pendingComponentChanges.value[themeId] ?: initialState

        val newPending = if (enabled) {
            currentPending + componentId
        } else {
            currentPending - componentId
        }

        if (newPending == initialState) {
            _pendingComponentChanges.update { it - themeId }
            _initialComponentStates.update { it - themeId }
        } else {
            _pendingComponentChanges.update { it + (themeId to newPending) }
        }

        Log.d(TAG, "Pending component toggle: $componentId -> $enabled for ${theme.name}, has actual changes: ${newPending != initialState}")
    }

    fun hasPendingChanges(themeId: String): Boolean {
        return _pendingComponentChanges.value.containsKey(themeId)
    }

    fun getPendingComponents(themeId: String): Set<String> {
        return _pendingComponentChanges.value[themeId] ?: _enabledComponents.value
    }

    fun applyPendingChanges(theme: Theme) {
        if (!theme.isUnified) return

        val themeId = theme.id
        val pending = _pendingComponentChanges.value[themeId] ?: return
        val overlay = theme.overlays.firstOrNull() ?: return

        viewModelScope.launch {
            val success = withContext(Dispatchers.IO) {
                val ok = themeEngineProxy.applyThemeComponents(overlay.packageName, pending.toList())
                if (ok) themeEngineProxy.notifyThemeChanged()
                ok
            }

            if (success) {
                _pendingComponentChanges.update { it - themeId }
                _initialComponentStates.update { it - themeId }
                refreshComponentStates()
                updateInstallStates(_uiState.value.themes)
                emitFeedback(getString(R.string.theme_applied_snackbar, theme.name))
                Log.d(TAG, "Applied pending changes for ${theme.name}: $pending")
            } else {
                val msg = getString(R.string.error_apply_failed)
                _themeStates.update { it + (themeId to ThemeInstallState.Error(msg)) }
                emitFeedback(
                    message = getString(R.string.apply_failed_snackbar, theme.name),
                    actionLabel = getString(R.string.retry),
                    onAction = { applyPendingChanges(theme) },
                )
                Log.e(TAG, "Failed to apply pending changes for ${theme.name}")
            }
        }
    }

    fun clearPendingChanges(themeId: String) {
        _pendingComponentChanges.update { it - themeId }
        _initialComponentStates.update { it - themeId }
    }

    fun isComponentEnabled(componentId: String): Boolean {
        return _enabledComponents.value.contains(componentId)
    }

    fun getEnabledComponents(): List<String> {
        return themeEngineProxy.getIconThemeTargets()
    }

    fun applyThemeComponents(theme: Theme, selectedCategories: List<String>) {
        if (!theme.isUnified) return
        val packageName = theme.overlays.firstOrNull()?.packageName ?: return

        viewModelScope.launch {
            val success = withContext(Dispatchers.IO) {
                val ok = themeEngineProxy.applyThemeComponents(packageName, selectedCategories)
                if (ok) themeEngineProxy.notifyThemeChanged()
                ok
            }
            if (success) {
                Log.d(TAG, "Applied ${selectedCategories.size} categories from ${theme.name}")
                refreshComponentStates()
                updateInstallStates(_uiState.value.themes)
            } else {
                Log.e(TAG, "Failed to apply theme components from ${theme.name}")
            }
        }
    }

    fun getCategoryThemes(): Map<String, String> {
        return _categoryThemes.value
    }

    fun isCategoryFromTheme(category: String, packageName: String): Boolean {
        return themeEngineProxy.getCategoryTheme(category) == packageName
    }

    fun getCategoryThemePackage(category: String): String? {
        return themeEngineProxy.getCategoryTheme(category)
    }

    fun clearCategoryTheme(category: String) {
        viewModelScope.launch {
            val cleared = withContext(Dispatchers.IO) {
                val ok = themeEngineProxy.clearCategoryTheme(category)
                if (ok) themeEngineProxy.notifyThemeChanged()
                ok
            }
            refreshComponentStates()
            loadSystemOverlayPackages()
            updateInstallStates(_uiState.value.themes)
            if (!cleared) {
                emitFeedback(getString(R.string.error_disable_failed))
            }
        }
    }

    fun clearError(themeId: String) {
        val currentState = _themeStates.value[themeId]
        if (currentState !is ThemeInstallState.Error) return
        val theme = _uiState.value.themes.find { it.id == themeId } ?: return
        viewModelScope.launch {
            val newState = withContext(Dispatchers.IO) {
                if (theme.isUiStyle) {
                    val currentStyle = themeEngineProxy.getUiStyle()
                    return@withContext if (theme.uiStyleId != null && theme.uiStyleId == currentStyle) {
                        ThemeInstallState.Installed(theme.versionCode)
                    } else {
                        ThemeInstallState.NotInstalled
                    }
                }
                if (theme.overlays.isEmpty()) {
                    return@withContext ThemeInstallState.NotInstalled
                }

                val installedOverlays = theme.overlays.filter { overlay ->
                    repository.isThemeInstalled(overlay.packageName)
                }.map { overlay -> overlay.componentId }.toSet()

                val enabledThemes = themeEngineProxy.getEnabledThemes()
                val categoryThemes = themeEngineProxy.getCategoryThemes()
                val isAnyActive = theme.overlays.any { overlay ->
                    enabledThemes[overlay.componentId] == overlay.packageName ||
                        categoryThemes[overlay.componentId] == overlay.packageName ||
                        overlay.targets.any { categoryThemes[it] == overlay.packageName }
                }

                when {
                    installedOverlays.isEmpty() -> ThemeInstallState.NotInstalled
                    installedOverlays.size == theme.overlays.size -> {
                        val ver = theme.overlays.firstOrNull()?.let {
                            repository.getInstalledVersionCode(it.packageName)
                        } ?: theme.versionCode
                        if (isAnyActive) ThemeInstallState.Installed(ver)
                        else ThemeInstallState.InstalledInactive(ver)
                    }
                    else -> ThemeInstallState.PartiallyInstalled(installedOverlays, theme.overlays.size)
                }
            }
            _themeStates.update { states -> states + (themeId to newState) }
        }
    }

    fun loadIconPacks() {
        viewModelScope.launch {
            val (packs, currentPack) = withContext(Dispatchers.IO) {
                repository.getInstalledIconPacks() to themeEngineProxy.getIconPack()
            }
            _uiState.update {
                it.copy(
                    iconPacks = packs,
                    currentIconPack = currentPack
                )
            }
        }
    }

    fun applyIconPack(packageName: String) {
        viewModelScope.launch {
            val packLabel = _uiState.value.iconPacks
                .firstOrNull { it.packageName == packageName }
                ?.label
                ?: if (packageName.isEmpty()) {
                    getString(R.string.system_default_icon_pack_label)
                } else {
                    packageName
                }
            val (success, liveThemedEnabled) = withContext(Dispatchers.IO) {
                val ok = if (packageName.isEmpty()) {
                    themeEngineProxy.clearIconPack()
                } else {
                    themeEngineProxy.setIconPack(packageName)
                }
                if (ok) {
                    // Selecting an icon pack (or explicitly resetting to System Default icon pack)
                    // disables monochrome themed icons so the two states remain mutually exclusive.
                    if (themeEngineProxy.isThemedIconsEnabled()) {
                        themeEngineProxy.setThemedIconsEnabled(false)
                    }
                    themeEngineProxy.notifyThemeChanged(ThemeEngine.CATEGORY_ICON_PACK)
                }
                ok to themeEngineProxy.isThemedIconsEnabled()
            }
            if (success) {
                _uiState.update {
                    it.copy(
                        currentIconPack = if (packageName.isEmpty()) null else packageName,
                        themedIconsEnabled = liveThemedEnabled,
                    )
                }
                emitFeedback(getString(R.string.theme_applied_snackbar, packLabel))
            } else {
                emitFeedback(getString(R.string.apply_failed_snackbar, packLabel))
            }
        }
    }

    fun loadThemedIconStyle() {
        viewModelScope.launch {
            val (style, enabled) = withContext(Dispatchers.IO) {
                themeEngineProxy.getThemedIconStyle() to themeEngineProxy.isThemedIconsEnabled()
            }
            _uiState.update {
                it.copy(
                    themedIconStyle = style,
                    themedIconsEnabled = enabled
                )
            }
        }
    }

    fun setThemedIconStyle(style: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { themeEngineProxy.setThemedIconStyle(style) }
            _uiState.update { it.copy(themedIconStyle = style) }
        }
    }

    fun setThemedIconsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val (liveEnabled, liveIconPack) = withContext(Dispatchers.IO) {
                themeEngineProxy.setThemedIconsEnabled(enabled)
                val nowEnabled = themeEngineProxy.isThemedIconsEnabled()
                if (nowEnabled) {
                    themeEngineProxy.clearIconPack()
                }
                nowEnabled to themeEngineProxy.getIconPack()
            }
            _uiState.update {
                it.copy(
                    themedIconsEnabled = liveEnabled,
                    currentIconPack = if (liveEnabled) null else liveIconPack,
                )
            }
        }
    }

    private fun loadSearchHistory() {
        viewModelScope.launch {
            val history = withContext(Dispatchers.IO) {
                val historyJson = sharedPrefs.getString(KEY_SEARCH_HISTORY, null)
                    ?: return@withContext null
                runCatching {
                    val jsonArray = JSONArray(historyJson)
                    val list = mutableListOf<String>()
                    for (i in 0 until jsonArray.length()) {
                        list.add(jsonArray.getString(i))
                    }
                    list
                }.onFailure { Log.e(TAG, "Failed to load search history", it) }
                    .getOrDefault(emptyList())
            }
            if (history != null) _searchHistory.value = history
        }
    }

    private fun saveSearchQuery(query: String) {
        val currentHistory = _searchHistory.value.toMutableList()

        currentHistory.remove(query)
        currentHistory.add(0, query)

        if (currentHistory.size > MAX_SEARCH_HISTORY) {
            currentHistory.removeAt(currentHistory.size - 1)
        }

        _searchHistory.value = currentHistory

        try {
            val jsonArray = JSONArray(currentHistory)
            sharedPrefs.edit()
                .putString(KEY_SEARCH_HISTORY, jsonArray.toString())
                .apply()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save search history", e)
        }
    }

    fun removeSearchHistoryItem(query: String) {
        val currentHistory = _searchHistory.value.toMutableList()
        currentHistory.remove(query)
        _searchHistory.value = currentHistory

        try {
            val jsonArray = JSONArray(currentHistory)
            sharedPrefs.edit()
                .putString(KEY_SEARCH_HISTORY, jsonArray.toString())
                .apply()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to update search history", e)
        }
    }

    fun getThemeEngineProxy(): ThemeEngineProxy = themeEngineProxy

    fun clearSearchHistory() {
        _searchHistory.value = emptyList()
        sharedPrefs.edit()
            .remove(KEY_SEARCH_HISTORY)
            .apply()
    }
}

data class ThemeStoreUiState(
    val isLoading: Boolean = true,
    val isOffline: Boolean = false,
    val themes: List<Theme> = emptyList(),
    val categories: List<ThemeCategory> = emptyList(),
    val selectedCategory: String? = null,
    val searchQuery: String = "",
    val error: String? = null,
    val iconPacks: List<IconPack> = emptyList(),
    val currentIconPack: String? = null,
    val themedIconStyle: String = ThemeEngineProxy.Companion.ThemedIconStyle.AXION,
    val themedIconsEnabled: Boolean = false,
)
