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

package com.android.axion.axthemestore.data.repository

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import com.android.axion.axthemestore.R
import com.android.axion.axthemestore.data.model.CatalogFetchResult
import com.android.axion.axthemestore.data.model.IconPack
import com.android.axion.axthemestore.data.model.Theme
import com.android.axion.axthemestore.data.model.ThemeCategory
import com.android.axion.axthemestore.data.model.ThemeComponent
import com.android.axion.axthemestore.data.model.ThemeOverlay
import com.android.axion.axthemestore.data.model.ThemesResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class ThemeRepository(private val context: Context) {

    companion object {
        private const val TAG = "ThemeRepository"
        private const val THEMES_JSON_URL =
            "https://raw.githubusercontent.com/ExpressiveOS/vendor_themes/expressiveos-2.0/themes_v2.json"
        private const val CACHE_DURATION_MS = 5 * 60 * 1000L
        private const val CACHE_FILE_NAME = "themes_cache.json"
        private val WIFI_WORD_REGEX = Regex("\\bWiFi\\b", RegexOption.IGNORE_CASE)

        private val ICON_PACK_INTENT_ACTIONS = listOf(
            "org.adw.launcher.THEMES",
            "com.teslacoilsw.launcher.THEME",
            "com.novalauncher.THEME",
            "com.anddoes.launcher.THEME",
            "com.gau.go.launcherex.theme",
            "com.dlto.atom.launcher.THEME",
            "com.fede.launcher.THEME_ICONPACK",
            "app.lawnchair.icons.THEMED_ICON",
        )

        private val THEMEPICKER_CATEGORIES = setOf(
            "android.theme.customization.font",
            "android.theme.customization.adaptive_icon_shape",
            "android.theme.customization.icon_pack.android",
            "android.theme.customization.icon_pack.systemui",
            "android.theme.customization.icon_pack.settings",
            "android.theme.customization.icon_pack.launcher",
            "android.theme.customization.icon_pack.themepicker",
            "android.theme.customization.system_palette",
            "android.theme.customization.accent_color",
            "android.theme.customization.color_source",
            "android.theme.customization.lockscreen_clock_font",
            "android.theme.customization.settings",
            "android.theme.customization.qs_panel",
            "android.theme.customization.navbar",
            "android.theme.customization.hideclock",
            "android.theme.customization.smartspace",
            "android.theme.customization.smartspace_offset",
            "android.theme.customization.wallpaper",
        )
    }

    @Volatile
    private var cachedResponse: ThemesResponse? = null

    @Volatile
    private var lastFetchTime: Long = 0

    private val cacheFile: File
        get() = File(context.filesDir, CACHE_FILE_NAME)

    fun normalizeCategoryName(categoryId: String, rawName: String): String {
        if (categoryId == "wifi_icons" || categoryId == "wifi" || categoryId == "statusbar_wifi") {
            return context.getString(R.string.component_wifi_icons)
        }
        return rawName.replace(WIFI_WORD_REGEX, "Wi-Fi")
    }

    suspend fun fetchThemes(forceRefresh: Boolean = false): Result<CatalogFetchResult> {
        return withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val currentCache = cachedResponse
            if (!forceRefresh && currentCache != null &&
                (now - lastFetchTime) < CACHE_DURATION_MS) {
                return@withContext Result.success(
                    CatalogFetchResult(
                        response = currentCache,
                        isFromCache = true,
                        isOffline = false,
                    )
                )
            }

            var connection: HttpURLConnection? = null
            try {
                val urlWithCacheBust = "$THEMES_JSON_URL?t=$now"
                val url = URL(urlWithCacheBust)
                connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10000
                    readTimeout = 10000
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("Cache-Control", "no-cache")
                }

                val responseCode = connection.responseCode
                if (responseCode != HttpURLConnection.HTTP_OK) {
                    Log.w(TAG, "Themes catalog fetch returned HTTP $responseCode")
                    return@withContext loadDiskCache()
                        ?.let {
                            Result.success(
                                CatalogFetchResult(
                                    response = it,
                                    isFromCache = true,
                                    isOffline = true,
                                )
                            )
                        }
                        ?: Result.failure(Exception("HTTP error: $responseCode"))
                }

                val jsonResponse = connection.inputStream.bufferedReader().use { it.readText() }

                val response = parseThemesResponse(jsonResponse)
                cachedResponse = response
                lastFetchTime = now

                runCatching { cacheFile.writeText(jsonResponse) }
                    .onFailure { Log.w(TAG, "Failed to persist themes cache", it) }

                Log.d(TAG, "Fetched ${response.themes.size} themes")

                Result.success(
                    CatalogFetchResult(
                        response = response,
                        isFromCache = false,
                        isOffline = false,
                    )
                )
            } catch (e: Exception) {
                Log.e(TAG, "Failed to fetch themes, trying disk cache", e)
                loadDiskCache()
                    ?.let {
                        Result.success(
                            CatalogFetchResult(
                                response = it,
                                isFromCache = true,
                                isOffline = true,
                            )
                        )
                    }
                    ?: Result.failure(e)
            } finally {
                connection?.disconnect()
            }
        }
    }

    fun getCachedCatalogResponse(): ThemesResponse? = loadDiskCache()

    private fun loadDiskCache(): ThemesResponse? {
        cachedResponse?.let { return it }
        val file = cacheFile
        if (!file.exists()) return null
        return runCatching {
            val response = parseThemesResponse(file.readText())
            cachedResponse = response
            Log.d(TAG, "Loaded ${response.themes.size} themes from disk cache")
            response
        }.onFailure {
            Log.w(TAG, "Failed to read themes disk cache", it)
        }.getOrNull()
    }

    fun hasDiskCache(): Boolean = cachedResponse != null || cacheFile.exists()

    private fun parseThemesResponse(jsonStr: String): ThemesResponse {
        val json = JSONObject(jsonStr)
        val version = json.optInt("version", 0)
        val lastUpdated = json.optString("lastUpdated", "")

        val themes = mutableListOf<Theme>()
        val themesArr = json.optJSONArray("themes")
        if (themesArr != null) {
            for (i in 0 until themesArr.length()) {
                val themeObj = themesArr.getJSONObject(i)
                themes.add(parseTheme(themeObj))
            }
        }

        val categories = mutableListOf<ThemeCategory>()
        val catArr = json.optJSONArray("categories")
        if (catArr != null) {
            for (i in 0 until catArr.length()) {
                val catObj = catArr.getJSONObject(i)
                val catId = catObj.optString("id")
                val catName = normalizeCategoryName(catId, catObj.optString("name"))
                categories.add(
                    ThemeCategory(
                        id = catId,
                        name = catName,
                        icon = catObj.optString("icon", "palette")
                    )
                )
            }
        }

        val components = mutableListOf<ThemeComponent>()
        val compArr = json.optJSONArray("components")
        if (compArr != null) {
            for (i in 0 until compArr.length()) {
                val compObj = compArr.getJSONObject(i)
                val compId = compObj.optString("id")
                components.add(
                    ThemeComponent(
                        id = compId,
                        name = normalizeCategoryName(compId, compObj.optString("name")),
                        description = compObj.optString("description").replace(WIFI_WORD_REGEX, "Wi-Fi"),
                        targetPackage = compObj.optString("targetPackage"),
                        icon = compObj.optString("icon", "palette")
                    )
                )
            }
        }

        return ThemesResponse(version, lastUpdated, themes, categories, components)
    }

    private fun parseTheme(json: JSONObject): Theme {
        val overlays = mutableListOf<ThemeOverlay>()
        val overlayArr = json.optJSONArray("overlays")
        if (overlayArr != null) {
            for (i in 0 until overlayArr.length()) {
                val obj = overlayArr.getJSONObject(i)

                val targets = mutableListOf<String>()
                val targetsArr = obj.optJSONArray("targets")
                if (targetsArr != null) {
                    for (j in 0 until targetsArr.length()) {
                        targets.add(targetsArr.getString(j))
                    }
                }

                overlays.add(
                    ThemeOverlay(
                        componentId = obj.optString("componentId"),
                        packageName = obj.optString("packageName"),
                        targetPackage = obj.optString("targetPackage"),
                        targets = targets,
                        downloadUrl = obj.optString("downloadUrl"),
                        fileSize = obj.optLong("fileSize", 0),
                        sha256 = obj.optString("sha256").takeIf { it.isNotBlank() },
                        enabled = obj.optBoolean("enabled", true)
                    )
                )
            }
        }

        val tags = mutableListOf<String>()
        val tagsArr = json.optJSONArray("tags")
        if (tagsArr != null) {
            for (i in 0 until tagsArr.length()) {
                tags.add(tagsArr.getString(i))
            }
        }

        val previews = mutableListOf<String>()
        val prevArr = json.optJSONArray("previewImages")
        if (prevArr != null) {
            for (i in 0 until prevArr.length()) {
                previews.add(prevArr.getString(i))
            }
        }

        return Theme(
            id = json.optString("id"),
            name = json.optString("name").replace(WIFI_WORD_REGEX, "Wi-Fi"),
            description = json.optString("description").replace(WIFI_WORD_REGEX, "Wi-Fi"),
            author = json.optString("author"),
            version = json.optString("version"),
            versionCode = json.optInt("versionCode"),
            minSdk = json.optInt("minSdk", 31),
            previewImages = previews,
            category = json.optString("category"),
            pack = json.optString("pack").takeIf { it.isNotEmpty() },
            tags = tags,
            overlays = overlays,
            isUnified = json.optBoolean("isUnified", false),
            supportsRegionSampling = json.optBoolean("supportsRegionSampling", false)
        )
    }

    suspend fun getThemes(forceRefresh: Boolean = false): Result<List<Theme>> {
        return fetchThemes(forceRefresh).map { it.response.themes }
    }

    suspend fun getCategories(forceRefresh: Boolean = false): Result<List<ThemeCategory>> {
        return fetchThemes(forceRefresh).map { it.response.categories }
    }

    suspend fun getThemesByCategory(
        categoryId: String,
        forceRefresh: Boolean = false
    ): Result<List<Theme>> {
        return getThemes(forceRefresh).map { themes ->
            themes.filter { it.category == categoryId }
        }
    }

    suspend fun searchThemes(
        query: String,
        forceRefresh: Boolean = false
    ): Result<List<Theme>> {
        return getThemes(forceRefresh).map { themes ->
            val lowerQuery = query.lowercase()
            themes.filter { theme ->
                theme.name.lowercase().contains(lowerQuery) ||
                theme.description.lowercase().contains(lowerQuery) ||
                theme.author.lowercase().contains(lowerQuery) ||
                theme.tags.any { it.lowercase().contains(lowerQuery) }
            }
        }
    }

    fun getInstalledVersionCode(packageName: String): Int? {
        return try {
            val packageInfo = context.packageManager.getPackageInfo(packageName, 0)
            packageInfo.longVersionCode.toInt()
        } catch (e: PackageManager.NameNotFoundException) {
            null
        }
    }

    fun isThemeInstalled(packageName: String): Boolean {
        return getInstalledVersionCode(packageName) != null
    }

    fun isRelevantThemeOrIconPackPackage(packageName: String): Boolean {
        val pm = context.packageManager
        try {
            val packageInfo = pm.getPackageInfo(packageName, PackageManager.GET_META_DATA)
            val overlayCategory = packageInfo.overlayCategory
            if (packageInfo.isOverlayPackage() &&
                overlayCategory != null &&
                overlayCategory.startsWith("android.theme.customization.")
            ) {
                return true
            }
            if (isThemePackage(packageInfo.applicationInfo?.metaData)) {
                return true
            }
            for (action in ICON_PACK_INTENT_ACTIONS) {
                val intent = Intent(action).setPackage(packageName)
                if (pm.queryIntentActivities(intent, 0).isNotEmpty()) {
                    return true
                }
            }
        } catch (e: PackageManager.NameNotFoundException) {
            Log.d(TAG, "Package $packageName not installed when checking relevance")
        } catch (e: Exception) {
            Log.w(TAG, "Failed to inspect package $packageName for theme relevance", e)
        }
        return false
    }

    fun clearCache() {
        cachedResponse = null
        lastFetchTime = 0
    }

    fun getInstalledThirdPartyThemes(storeThemePackages: Set<String>): List<Theme> {
        val themes = mutableListOf<Theme>()
        val localOverlayDesc = context.getString(R.string.local_theme_overlay_desc)
        val manualPkgDesc = context.getString(R.string.manual_theme_package_desc)
        val thirdPartyAuthor = context.getString(R.string.third_party_author)

        try {
            val pm = context.packageManager
            val installedPackages = pm.getInstalledPackages(PackageManager.GET_META_DATA)

            for (packageInfo in installedPackages) {
                val packageName = packageInfo.packageName

                if (storeThemePackages.contains(packageName)) continue

                if (packageInfo.applicationInfo?.enabled == false) continue

                val overlayCategory = packageInfo.overlayCategory
                val isRroTheme = packageInfo.isOverlayPackage() &&
                        overlayCategory != null &&
                        overlayCategory.startsWith("android.theme.customization.") &&
                        overlayCategory !in THEMEPICKER_CATEGORIES
                val isAxionTheme = isThemePackage(packageInfo.applicationInfo?.metaData)

                if (isRroTheme || isAxionTheme) {
                    val appInfo = packageInfo.applicationInfo
                    val appLabel = appInfo?.let {
                        pm.getApplicationLabel(it).toString()
                    } ?: packageName

                    val theme = if (isRroTheme) {
                        val componentId = overlayCategory!!.removePrefix("android.theme.customization.")
                        val uiCategory = overlayCategory.removePrefix("android.theme.customization.")
                        Theme(
                            id = "local_$packageName",
                            name = appLabel,
                            description = localOverlayDesc,
                            author = thirdPartyAuthor,
                            version = packageInfo.versionName ?: "1.0",
                            versionCode = packageInfo.longVersionCode.toInt(),
                            minSdk = packageInfo.applicationInfo?.minSdkVersion ?: 31,
                            previewImages = emptyList(),
                            category = uiCategory,
                            tags = listOf(uiCategory, "local"),
                            overlays = listOf(
                                ThemeOverlay(
                                    componentId = componentId,
                                    packageName = packageName,
                                    targetPackage = packageInfo.overlayTarget ?: "",
                                    targets = listOf(overlayCategory),
                                    downloadUrl = "",
                                    fileSize = 0,
                                    enabled = true
                                )
                            ),
                            isUnified = true
                        )
                    } else {
                        val targets = getThemeTargets(packageInfo.applicationInfo?.metaData)
                        val iconThemeTargets = setOf(
                            "wifi", "signal",
                            "android", "systemui", "systemui_icons",
                            "settings", "com.android.settings",
                            "framework", "framework-res"
                        )
                        val isIconTheme = targets.isNotEmpty() && targets.all { target ->
                            iconThemeTargets.any { it.equals(target, ignoreCase = true) }
                        }
                        val category = if (isIconTheme) "icon_themes" else "local"
                        Theme(
                            id = "local_$packageName",
                            name = appLabel,
                            description = manualPkgDesc,
                            author = thirdPartyAuthor,
                            version = packageInfo.versionName ?: "1.0",
                            versionCode = packageInfo.longVersionCode.toInt(),
                            minSdk = packageInfo.applicationInfo?.minSdkVersion ?: 31,
                            previewImages = emptyList(),
                            category = category,
                            tags = if (isIconTheme) listOf("icons", "local", "third-party") else listOf("local", "third-party"),
                            overlays = listOf(
                                ThemeOverlay(
                                    componentId = "unified",
                                    packageName = packageName,
                                    targetPackage = "",
                                    targets = targets,
                                    downloadUrl = "",
                                    fileSize = 0,
                                    enabled = true
                                )
                            ),
                            isUnified = true
                        )
                    }
                    themes.add(theme)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to scan for third-party themes", e)
        }

        return themes
    }

    private fun isThemePackage(metaData: android.os.Bundle?): Boolean {
        return metaData?.containsKey("axion_theme") == true
    }

    private fun getThemeTargets(metaData: android.os.Bundle?): List<String> {
        if (metaData == null) return listOf("android", "systemui")

        val targetsString = metaData.getString("axion_theme")
        if (!targetsString.isNullOrBlank()) {
            return targetsString.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        }

        return listOf("android", "systemui")
    }

    suspend fun getInstalledIconPacks(): List<IconPack> = withContext(Dispatchers.IO) {
        val iconPacks = mutableListOf<IconPack>()
        val pm = context.packageManager

        val seenPackages = mutableSetOf<String>()

        for (action in ICON_PACK_INTENT_ACTIONS) {
            val intent = Intent(action)
            val formatList = pm.queryIntentActivities(intent, PackageManager.GET_META_DATA)

            Log.d(TAG, "Icon pack query for action $action found ${formatList.size} packages")

            for (resolveInfo in formatList) {
                val packageName = resolveInfo.activityInfo.packageName
                if (packageName !in seenPackages) {
                    try {
                        val appInfo = pm.getApplicationInfo(packageName, 0)
                        val label = pm.getApplicationLabel(appInfo).toString()
                        val icon = pm.getApplicationIcon(appInfo)

                        iconPacks.add(IconPack(packageName, label, icon))
                        seenPackages.add(packageName)
                        Log.d(TAG, "Added icon pack: $label ($packageName)")
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to load icon pack $packageName", e)
                    }
                }
            }
        }

        Log.d(TAG, "Total icon packs found: ${iconPacks.size}")

        val sortedPacks = iconPacks.sortedBy { it.label }

        listOf(IconPack("", context.getString(R.string.system_default_icon_pack_label), null)) + sortedPacks
    }
}
