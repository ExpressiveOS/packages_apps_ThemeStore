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

package com.android.axion.axthemestore.engine

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.om.OverlayManager
import android.content.pm.PackageManager
import android.content.res.ThemeEngine
import android.net.Uri
import android.os.UserHandle
import android.provider.Settings
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject

class ThemeEngineProxy(private val context: Context) {

    companion object {
        private const val TAG = "ThemeEngineProxy"

        private val transactionLock = Any()

        const val SETTINGS_THEME_ENGINE_DATA = "theme_engine_data"
        private const val OVERLAY_CATEGORY_PREFIX = "android.theme.customization."

        private const val LAUNCHER_THEMED_ICON_META_KEY = "com.android.launcher3.themedicon.option"
        private const val LAUNCHER_GRID_CONTROL_META_KEY = "com.android.launcher3.grid.control"
        private const val LAUNCHER_ICON_THEMED_PATH = "icon_themed"
        private const val LAUNCHER_SET_ICON_THEMED_PATH = "set_icon_themed"
        private const val LAUNCHER_COL_BOOLEAN_VALUE = "boolean_value"

        private val KNOWN_CONFIG_KEYS = setOf(
            "version",
            "systemThemeIcons",
            "systemThemeIconTargets",
            "categoryThemes",
            "themes",
            "perAppIconPacks",
        )

        private val CATEGORY_ALIASES = mapOf(
            "back_gesture" to "android.theme.customization.back_gesture",
            "charging_animation" to "android.theme.customization.charging_animation",
            "battery_style" to "android.theme.customization.battery_style",
        )

        private val SIGNAL_KEYS = setOf(
            "android.theme.customization.signal_icon",
            "signal",
            "statusbar_signal",
        )

        private val WIFI_KEYS = setOf(
            "android.theme.customization.wifi_icon",
            "wifi",
            "statusbar_wifi",
        )

        private val SYNCED_OVERLAY_CATEGORIES = setOf(
            "android.theme.customization.icon_pack.android",
            "android.theme.customization.icon_pack.systemui",
            "android.theme.customization.back_gesture",
            "android.theme.customization.charging_animation",
            "android.theme.customization.battery_style",
            "android.theme.customization.signal_icon",
            "android.theme.customization.wifi_icon",
        )

        object Category {
            const val STATUSBAR_WIFI = "statusbar_wifi"
            const val STATUSBAR_SIGNAL = "statusbar_signal"
            const val ANDROID = "android"
            const val SYSTEMUI = "systemui"
            const val UI_QS = "ui_qs"
            const val UI_VOLUME = "ui_volume"
            const val UI_STYLE = "ui_style"
            const val ICON_PACK = "icon_pack"
        }

        object UiStyle {
            const val AXION = "axion"
            const val MATERIAL3_EXPRESSIVE = "material3_expressive"
            const val MINIMAL = "minimal"
        }

        object ThemedIconStyle {
            const val AXION = "axion"
            const val AOSP = "aosp"
        }

        const val THEMED_ICON_STYLE_SETTING = "themed_icon_style"
        const val THEMED_ICONS_ENABLED_SETTING = "themed_icons"
    }

    fun getThemeConfig(): ThemeEngineConfig {
        return try {
            val json = Settings.Secure.getStringForUser(
                context.contentResolver,
                SETTINGS_THEME_ENGINE_DATA,
                UserHandle.myUserId()
            )
            if (json.isNullOrBlank()) ThemeEngineConfig() else parseConfig(json)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to read theme config", e)
            ThemeEngineConfig()
        }
    }

    private fun saveThemeConfig(config: ThemeEngineConfig): Boolean {
        return try {
            val json = serializeConfig(config)
            val updated = Settings.Secure.putStringForUser(
                context.contentResolver,
                SETTINGS_THEME_ENGINE_DATA,
                json,
                UserHandle.myUserId()
            )
            if (updated) {
                Log.d(TAG, "Saved theme config: $json")
            } else {
                Log.e(TAG, "Settings.Secure.putStringForUser returned false for $SETTINGS_THEME_ENGINE_DATA")
            }
            updated
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save theme config", e)
            false
        }
    }

    private fun parseConfig(jsonStr: String): ThemeEngineConfig {
        return try {
            val json = JSONObject(jsonStr)
            val version = json.optInt("version", 1)
            val iconTheme = if (json.has("systemThemeIcons") && !json.isNull("systemThemeIcons"))
                json.getString("systemThemeIcons") else null
            val iconThemeTargets = mutableListOf<String>()
            val targetsArr = json.optJSONArray("systemThemeIconTargets")
            if (targetsArr != null) {
                for (i in 0 until targetsArr.length()) {
                    iconThemeTargets.add(targetsArr.getString(i))
                }
            }

            val categoryThemes = mutableMapOf<String, String>()
            val catThemesObj = json.optJSONObject("categoryThemes")
            catThemesObj?.keys()?.forEach { key ->
                val pkgName = catThemesObj.optString(key)
                if (pkgName.isNotBlank()) categoryThemes[normalizeOverlayCategory(key)] = pkgName
            }

            val themesMap = mutableMapOf<String, ThemeCategoryConfig>()
            val themesObj = json.optJSONObject("themes")
            themesObj?.keys()?.forEach { key ->
                val catObj = themesObj.getJSONObject(key)
                val enabled = catObj.optBoolean("enabled", false)
                val pkgName = if (catObj.has("packageName") && !catObj.isNull("packageName"))
                    catObj.getString("packageName") else null
                val styleId = if (catObj.has("styleId") && !catObj.isNull("styleId"))
                    catObj.getString("styleId") else null
                themesMap[key] = ThemeCategoryConfig(enabled, pkgName, styleId)
            }

            val perAppIconPacks = mutableMapOf<String, String>()
            val perAppObj = json.optJSONObject("perAppIconPacks")
            perAppObj?.keys()?.forEach { appPkg ->
                val packPkg = perAppObj.optString(appPkg)
                if (packPkg.isNotBlank()) {
                    perAppIconPacks[appPkg] = packPkg
                }
            }

            val unknownFields = mutableMapOf<String, Any>()
            json.keys().forEach { key ->
                if (key !in KNOWN_CONFIG_KEYS && !json.isNull(key)) {
                    json.opt(key)?.let { value ->
                        unknownFields[key] = value
                    }
                }
            }

            ThemeEngineConfig(
                version = version,
                themes = themesMap,
                iconTheme = iconTheme,
                iconThemeTargets = iconThemeTargets,
                categoryThemes = categoryThemes,
                perAppIconPacks = perAppIconPacks,
                unknownFields = unknownFields,
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing config JSON", e)
            ThemeEngineConfig()
        }
    }

    private fun serializeConfig(config: ThemeEngineConfig): String {
        val json = JSONObject()
        config.unknownFields.forEach { (key, value) ->
            json.put(key, value)
        }

        json.put("version", config.version)
        json.put("systemThemeIcons", config.iconTheme)

        val targetsArr = JSONArray()
        config.iconThemeTargets.forEach { targetsArr.put(it) }
        json.put("systemThemeIconTargets", targetsArr)

        val catThemesObj = JSONObject()
        config.categoryThemes.forEach { (key, value) -> catThemesObj.put(key, value) }
        json.put("categoryThemes", catThemesObj)

        val themesObj = JSONObject()
        config.themes.forEach { (key, value) ->
            val catObj = JSONObject()
            catObj.put("enabled", value.enabled)
            catObj.put("packageName", value.packageName)
            catObj.put("styleId", value.styleId)
            themesObj.put(key, catObj)
        }
        json.put("themes", themesObj)

        val perAppObj = JSONObject()
        config.perAppIconPacks.forEach { (appPkg, packPkg) ->
            perAppObj.put(appPkg, packPkg)
        }
        json.put("perAppIconPacks", perAppObj)

        return json.toString()
    }

    fun setUiStyle(styleId: String): Boolean = synchronized(transactionLock) {
        val config = getThemeConfig()
        val updatedThemes = config.themes.toMutableMap().apply {
            put(Category.UI_STYLE, ThemeCategoryConfig(enabled = true, packageName = null, styleId = styleId))
            put(Category.UI_QS, ThemeCategoryConfig(enabled = true, packageName = null, styleId = styleId))
        }
        val saved = saveThemeConfig(config.copy(themes = updatedThemes))
        if (saved) notifyThemeChanged()
        saved
    }

    fun getUiStyle(): String {
        val themes = getThemeConfig().themes
        return themes[Category.UI_QS]?.styleId
            ?: themes[Category.UI_STYLE]?.styleId
            ?: UiStyle.AXION
    }

    fun setIconPack(packageName: String): Boolean = synchronized(transactionLock) {
        if (packageName.isBlank()) {
            return clearIconPack()
        }
        val config = getThemeConfig()
        val updatedThemes = config.themes.toMutableMap().apply {
            put(Category.ICON_PACK, ThemeCategoryConfig(enabled = true, packageName = packageName))
        }
        saveThemeConfig(config.copy(themes = updatedThemes))
    }

    fun getIconPack(): String? {
        val entry = getThemeConfig().themes[Category.ICON_PACK]
        return if (entry?.enabled == true && !entry.packageName.isNullOrBlank()) entry.packageName else null
    }

    fun clearIconPack(): Boolean = synchronized(transactionLock) {
        val config = getThemeConfig()
        val updatedThemes = config.themes.toMutableMap().apply {
            put(Category.ICON_PACK, ThemeCategoryConfig(enabled = false, packageName = null))
        }
        saveThemeConfig(config.copy(themes = updatedThemes))
    }

    fun getEnabledThemes(): Map<String, String> {
        return getThemeConfig().themes
            .filter { it.value.enabled && !it.value.packageName.isNullOrBlank() }
            .mapValues { it.value.packageName!! }
    }

    fun disableThemeOverlays(categories: List<String>): Boolean =
        clearThemeOverlays(categories = categories, packages = emptySet())

    fun clearThemeOverlays(
        categories: List<String>,
        packages: Set<String> = emptySet(),
    ): Boolean = synchronized(transactionLock) {
        val config = getThemeConfig()
        val updatedThemes = config.themes.toMutableMap().apply {
            categories.forEach { put(it, ThemeCategoryConfig(enabled = false, packageName = null)) }
        }
        val normalizedCats = categories.flatMap { pairedKeysFor(normalizeOverlayCategory(it)) }.toSet()
        val removedPackages = mutableSetOf<String>()
        val newCategoryThemes = config.categoryThemes.filter { (key, pkg) ->
            val remove = key in normalizedCats || pkg in packages
            if (remove) removedPackages.add(pkg)
            !remove
        }
        val packagesToDisable = (removedPackages + packages)
            .filter { it !in newCategoryThemes.values }
            .toSet()
        val updated = buildUpdatedCategoryConfig(
            config = config.copy(themes = updatedThemes),
            newCategoryThemes = newCategoryThemes,
        )
        executeOverlayAndPersist(
            updated = updated,
            enablePackages = emptyList(),
            disablePackages = packagesToDisable,
        )
    }

    fun setIconThemeWithTargets(packageName: String, targets: List<String>): Boolean =
        synchronized(transactionLock) {
            val config = getThemeConfig()
            val normalizedTargets = targets.map(::normalizeOverlayCategory).distinct()
            val newCategoryThemes = config.categoryThemes.toMutableMap().apply {
                normalizedTargets.forEach { put(it, packageName) }
            }
            val updated = buildUpdatedCategoryConfig(config, newCategoryThemes)
            val saved = saveThemeConfig(updated)
            if (saved) syncOverlayPackagesSettings(updated.categoryThemes)
            saved
        }

    fun applySystemOverlayPack(
        category: String,
        targetKey: String,
        packageName: String,
    ): Boolean = synchronized(transactionLock) {
        val overlayCategory = normalizeOverlayCategory(category)
        val config = getThemeConfig()
        val pairedKeys = pairedKeysFor(overlayCategory) + pairedKeysFor(targetKey)
        val oldPackages = pairedKeys
            .mapNotNull { config.categoryThemes[it] }
            .filter { it != packageName }
            .toSet()
        val newCategoryThemes = config.categoryThemes.toMutableMap().apply {
            // Clear only conflicting keys belonging to this specific system overlay family (signal OR wifi),
            // leaving every other category untouched.
            pairedKeys.forEach { remove(it) }
            put(overlayCategory, packageName)
            put(targetKey, packageName)
        }
        val packagesToDisable = oldPackages.filter { it !in newCategoryThemes.values }.toSet()
        val updated = buildUpdatedCategoryConfig(config, newCategoryThemes)
        executeOverlayAndPersist(
            updated = updated,
            enablePackages = listOf(packageName),
            disablePackages = packagesToDisable,
        )
    }

    fun disableSystemOverlayPack(
        category: String,
        targetKey: String? = null,
    ): Boolean = synchronized(transactionLock) {
        val overlayCategory = normalizeOverlayCategory(category)
        val keysToRemove = buildSet {
            addAll(pairedKeysFor(overlayCategory))
            if (!targetKey.isNullOrBlank()) {
                addAll(pairedKeysFor(targetKey))
            }
        }
        val config = getThemeConfig()
        val removedPackages = keysToRemove.mapNotNull { config.categoryThemes[it] }.toSet()
        val newCategoryThemes = config.categoryThemes - keysToRemove
        val packagesToDisable = removedPackages.filter { it !in newCategoryThemes.values }.toSet()
        val updated = buildUpdatedCategoryConfig(config, newCategoryThemes)
        executeOverlayAndPersist(
            updated = updated,
            enablePackages = emptyList(),
            disablePackages = packagesToDisable,
        )
    }

    fun getIconTheme(): String? = getThemeConfig().iconTheme

    fun getIconThemeTargets(): List<String> = getThemeConfig().iconThemeTargets

    fun clearIconTheme(): Boolean = synchronized(transactionLock) {
        val config = getThemeConfig()
        saveThemeConfig(config.copy(iconTheme = null, iconThemeTargets = emptyList()))
    }

    fun setCategoryTheme(category: String, packageName: String): Boolean =
        applyCategoryThemes(mapOf(category to packageName))

    fun applyCategoryThemes(entries: Map<String, String>): Boolean = synchronized(transactionLock) {
        if (entries.isEmpty()) return true
        val config = getThemeConfig()
        val normalizedEntries = entries.mapKeys { normalizeOverlayCategory(it.key) }
        val newCategoryThemes = config.categoryThemes.toMutableMap()
        val oldPackages = mutableSetOf<String>()

        normalizedEntries.forEach { (overlayCategory, packageName) ->
            val paired = pairedKeysFor(overlayCategory)
            paired.forEach { key ->
                config.categoryThemes[key]?.let { prevPkg ->
                    if (prevPkg != packageName) oldPackages.add(prevPkg)
                }
                if (key != overlayCategory) {
                    newCategoryThemes.remove(key)
                }
            }
            newCategoryThemes[overlayCategory] = packageName
        }

        val enablePackages = normalizedEntries.values.distinct()
        val packagesToDisable = oldPackages
            .filter { it !in enablePackages && it !in newCategoryThemes.values }
            .toSet()
        val updated = buildUpdatedCategoryConfig(config, newCategoryThemes)
        executeOverlayAndPersist(
            updated = updated,
            enablePackages = enablePackages,
            disablePackages = packagesToDisable,
        )
    }

    fun clearCategoryTheme(category: String): Boolean = synchronized(transactionLock) {
        val overlayCategory = normalizeOverlayCategory(category)
        val keysToRemove = pairedKeysFor(overlayCategory)
        val config = getThemeConfig()
        val removedPackages = keysToRemove.mapNotNull { config.categoryThemes[it] }.toSet()
        val newCategoryThemes = config.categoryThemes - keysToRemove
        val packagesToDisable = removedPackages.filter { it !in newCategoryThemes.values }.toSet()
        val updated = buildUpdatedCategoryConfig(config, newCategoryThemes)
        executeOverlayAndPersist(
            updated = updated,
            enablePackages = emptyList(),
            disablePackages = packagesToDisable,
        )
    }

    fun applyThemeComponents(packageName: String, categories: List<String>): Boolean =
        synchronized(transactionLock) {
            val overlayCategories = categories.map(::normalizeOverlayCategory)
            val config = getThemeConfig()
            val oldPackages = mutableSetOf<String>()
            val newCategoryThemes = config.categoryThemes.toMutableMap().apply {
                entries.removeAll { it.value == packageName && it.key !in overlayCategories }
                overlayCategories.forEach { cat ->
                    val paired = pairedKeysFor(cat)
                    paired.forEach { key ->
                        config.categoryThemes[key]?.let { prevPkg ->
                            if (prevPkg != packageName) oldPackages.add(prevPkg)
                        }
                        if (key != cat) remove(key)
                    }
                    put(cat, packageName)
                }
            }
            val enablePackages = if (overlayCategories.isNotEmpty()) listOf(packageName) else emptyList()
            val disableSet = buildSet {
                addAll(oldPackages.filter { it !in newCategoryThemes.values })
                if (overlayCategories.isEmpty() && packageName !in newCategoryThemes.values) {
                    add(packageName)
                }
            }
            val updated = buildUpdatedCategoryConfig(config, newCategoryThemes)
            executeOverlayAndPersist(
                updated = updated,
                enablePackages = enablePackages,
                disablePackages = disableSet,
            )
        }

    fun clearCategoryThemesForPackage(packageName: String): Boolean = synchronized(transactionLock) {
        val config = getThemeConfig()
        val newCategoryThemes = config.categoryThemes.filterValues { it != packageName }
        val updated = buildUpdatedCategoryConfig(config, newCategoryThemes)
        executeOverlayAndPersist(
            updated = updated,
            enablePackages = emptyList(),
            disablePackages = setOf(packageName),
        )
    }

    fun getCategoryTheme(category: String): String? {
        val map = getThemeConfig().categoryThemes
        val normalized = normalizeOverlayCategory(category)
        return map[normalized] ?: pairedKeysFor(normalized).firstNotNullOfOrNull { map[it] }
    }

    fun getCategoryThemes(): Map<String, String> = getThemeConfig().categoryThemes.withAliases()

    private fun pairedKeysFor(category: String): Set<String> = when (category) {
        in SIGNAL_KEYS -> SIGNAL_KEYS
        in WIFI_KEYS -> WIFI_KEYS
        else -> setOf(category)
    }

    private fun buildUpdatedCategoryConfig(
        config: ThemeEngineConfig,
        newCategoryThemes: Map<String, String>,
    ): ThemeEngineConfig {
        val uniquePackages = newCategoryThemes.values.toSet()
        return config.copy(
            iconTheme = if (uniquePackages.size == 1) uniquePackages.first() else null,
            iconThemeTargets = newCategoryThemes.keys.toList(),
            categoryThemes = newCategoryThemes,
        )
    }

    private fun executeOverlayAndPersist(
        updated: ThemeEngineConfig,
        enablePackages: List<String>,
        disablePackages: Set<String>,
    ): Boolean {
        val om = context.getSystemService(OverlayManager::class.java)
        val userHandle = UserHandle.of(UserHandle.myUserId())
        val disabledPreviouslyEnabled = LinkedHashSet<String>()
        val newlyEnabled = mutableListOf<String>()

        if (enablePackages.isNotEmpty() || disablePackages.isNotEmpty()) {
            if (om == null) {
                Log.e(TAG, "OverlayManager service unavailable")
                return false
            }

            // 1. Disable outgoing RRO overlays sequentially for the active user.
            for (oldPkg in disablePackages) {
                if (oldPkg in enablePackages) continue
                val info = try {
                    om.getOverlayInfo(oldPkg, userHandle)
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to inspect overlay info for $oldPkg", e)
                    null
                }
                if (info != null && info.isEnabled) {
                    try {
                        om.setEnabled(oldPkg, false, userHandle)
                        disabledPreviouslyEnabled.add(oldPkg)
                        Log.d(TAG, "Disabled overlay: $oldPkg (user ${userHandle.identifier})")
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to disable overlay $oldPkg; rolling back", e)
                        rollbackOverlays(om, newlyEnabled, disabledPreviouslyEnabled, userHandle)
                        return false
                    }
                }
            }

            // 2. Enable incoming RRO overlays sequentially for the active user.
            for (pkg in enablePackages) {
                val targetInfo = try {
                    om.getOverlayInfo(pkg, userHandle)
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to inspect overlay info for $pkg", e)
                    null
                }
                if (targetInfo != null) {
                    val wasEnabled = targetInfo.isEnabled
                    val priorCategoryEnabled = if (!targetInfo.category.isNullOrEmpty()) {
                        try {
                            om.getOverlayInfosForTarget(targetInfo.targetPackageName, userHandle)
                                .filter {
                                    it.category == targetInfo.category &&
                                        it.isEnabled &&
                                        it.packageName != pkg
                                }
                                .map { it.packageName }
                        } catch (e: Exception) {
                            Log.w(TAG, "Failed to query category peers for $pkg", e)
                            emptyList()
                        }
                    } else {
                        emptyList()
                    }

                    try {
                        if (!targetInfo.category.isNullOrEmpty()) {
                            om.setEnabledExclusiveInCategory(pkg, userHandle)
                        } else {
                            om.setEnabled(pkg, true, userHandle)
                        }
                        if (!wasEnabled) {
                            newlyEnabled.add(pkg)
                        }
                        disabledPreviouslyEnabled.addAll(priorCategoryEnabled)
                        Log.d(TAG, "Enabled overlay: $pkg (user ${userHandle.identifier})")
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to enable overlay $pkg; rolling back", e)
                        rollbackOverlays(om, newlyEnabled, disabledPreviouslyEnabled, userHandle)
                        return false
                    }
                }
            }
        }

        // 3. Persist Settings.Secure only after OverlayManager succeeded; roll back on write failure.
        val saved = saveThemeConfig(updated)
        if (!saved) {
            if (om != null) {
                rollbackOverlays(om, newlyEnabled, disabledPreviouslyEnabled, userHandle)
            }
            return false
        }

        syncOverlayPackagesSettings(updated.categoryThemes)
        return true
    }

    private fun rollbackOverlays(
        om: OverlayManager,
        newlyEnabled: List<String>,
        previouslyEnabled: Collection<String>,
        userHandle: UserHandle,
    ) {
        for (pkg in newlyEnabled.asReversed()) {
            try {
                om.setEnabled(pkg, false, userHandle)
                Log.d(TAG, "Rollback disabled overlay: $pkg")
            } catch (e: Exception) {
                Log.w(TAG, "Rollback failed to disable overlay: $pkg", e)
            }
        }
        for (pkg in previouslyEnabled) {
            try {
                om.setEnabled(pkg, true, userHandle)
                Log.d(TAG, "Rollback re-enabled overlay: $pkg")
            } catch (e: Exception) {
                Log.w(TAG, "Rollback failed to re-enable overlay: $pkg", e)
            }
        }
    }

    private fun syncOverlayPackagesSettings(categoryThemes: Map<String, String>) {
        try {
            val resolver = context.contentResolver
            val current = Settings.Secure.getStringForUser(
                resolver,
                Settings.Secure.THEME_CUSTOMIZATION_OVERLAY_PACKAGES,
                UserHandle.myUserId()
            )
            val json = if (current.isNullOrBlank()) JSONObject() else JSONObject(current)

            SYNCED_OVERLAY_CATEGORIES.forEach { category ->
                json.remove(category)
                json.remove(category.removePrefix(OVERLAY_CATEGORY_PREFIX))
            }
            categoryThemes.forEach { (category, packageName) ->
                val overlayCategory = normalizeOverlayCategory(category)
                if (overlayCategory in SYNCED_OVERLAY_CATEGORIES) {
                    json.put(overlayCategory, packageName)
                }
            }

            Settings.Secure.putStringForUser(
                resolver,
                Settings.Secure.THEME_CUSTOMIZATION_OVERLAY_PACKAGES,
                json.toString(),
                UserHandle.myUserId()
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to sync overlay packages settings", e)
        }
    }

    private fun normalizeOverlayCategory(category: String): String =
        if (category.startsWith(OVERLAY_CATEGORY_PREFIX)) category else CATEGORY_ALIASES[category] ?: category

    private fun Map<String, String>.withAliases(): Map<String, String> {
        val result = toMutableMap()
        CATEGORY_ALIASES.forEach { (alias, category) ->
            result[category]?.let { result[alias] = it }
        }
        return result
    }

    private fun resolveLauncherGridControlAuthority(): String? {
        return try {
            val pm = context.packageManager
            val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolveInfo = pm.resolveActivity(
                homeIntent,
                PackageManager.MATCH_DEFAULT_ONLY or PackageManager.GET_META_DATA
            ) ?: return null
            val activityInfo = resolveInfo.activityInfo ?: return null
            val metaData = activityInfo.metaData
            val candidates = listOfNotNull(
                metaData?.getString(LAUNCHER_THEMED_ICON_META_KEY)?.takeIf { it.isNotBlank() },
                metaData?.getString(LAUNCHER_GRID_CONTROL_META_KEY)?.takeIf { it.isNotBlank() },
                "${activityInfo.packageName}.grid_control",
            ).distinct()
            candidates.firstOrNull { authority ->
                pm.resolveContentProvider(authority, 0) != null
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to resolve launcher grid_control authority", e)
            null
        }
    }

    private fun buildLauncherProviderUri(authority: String, path: String): Uri =
        Uri.Builder()
            .scheme(ContentResolver.SCHEME_CONTENT)
            .authority(authority)
            .appendPath(path)
            .build()

    fun getThemedIconsProviderUris(): List<Uri> {
        val authority = resolveLauncherGridControlAuthority() ?: return emptyList()
        return listOf(
            buildLauncherProviderUri(authority, LAUNCHER_ICON_THEMED_PATH),
            buildLauncherProviderUri(authority, LAUNCHER_SET_ICON_THEMED_PATH),
        )
    }

    private fun queryLauncherThemedIconsState(): Boolean? {
        val authority = resolveLauncherGridControlAuthority() ?: return null
        val uri = buildLauncherProviderUri(authority, LAUNCHER_ICON_THEMED_PATH)
        return try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val colIndex = cursor.getColumnIndex(LAUNCHER_COL_BOOLEAN_VALUE)
                    if (colIndex >= 0) {
                        return@use cursor.getInt(colIndex) == 1
                    }
                }
                null
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "No permission to query launcher themed icons at $uri", e)
            null
        } catch (e: Exception) {
            Log.w(TAG, "Failed to query launcher themed icons at $uri", e)
            null
        }
    }

    private fun updateLauncherThemedIconsState(enabled: Boolean): Boolean {
        val authority = resolveLauncherGridControlAuthority() ?: return false
        val values = ContentValues().apply {
            put(LAUNCHER_COL_BOOLEAN_VALUE, enabled)
        }
        val paths = listOf(LAUNCHER_ICON_THEMED_PATH, LAUNCHER_SET_ICON_THEMED_PATH)
        for (path in paths) {
            val uri = buildLauncherProviderUri(authority, path)
            try {
                if (context.contentResolver.update(uri, values, null, null) > 0) {
                    return true
                }
            } catch (e: SecurityException) {
                Log.w(TAG, "No permission to update launcher themed icons at $uri", e)
                return false
            } catch (e: Exception) {
                Log.w(TAG, "Failed to update launcher themed icons at $uri", e)
            }
        }
        return false
    }

    fun setThemedIconStyle(style: String) {
        Settings.Secure.putStringForUser(
            context.contentResolver,
            THEMED_ICON_STYLE_SETTING,
            style,
            UserHandle.myUserId()
        )
    }

    fun getThemedIconStyle(): String {
        return Settings.Secure.getStringForUser(
            context.contentResolver,
            THEMED_ICON_STYLE_SETTING,
            UserHandle.myUserId()
        ) ?: ThemedIconStyle.AXION
    }

    fun setThemedIconsEnabled(enabled: Boolean): Boolean {
        val secureUpdated = runCatching {
            Settings.Secure.putIntForUser(
                context.contentResolver,
                THEMED_ICONS_ENABLED_SETTING,
                if (enabled) 1 else 0,
                UserHandle.myUserId()
            )
        }.onFailure {
            Log.w(TAG, "Failed to update Settings.Secure.$THEMED_ICONS_ENABLED_SETTING", it)
        }.getOrDefault(false)
        val launcherUpdated = updateLauncherThemedIconsState(enabled)
        return secureUpdated || launcherUpdated
    }

    fun isThemedIconsEnabled(): Boolean {
        val launcherState = queryLauncherThemedIconsState()
        if (launcherState != null) {
            val secureState = Settings.Secure.getIntForUser(
                context.contentResolver,
                THEMED_ICONS_ENABLED_SETTING,
                0,
                UserHandle.myUserId()
            ) == 1
            if (secureState != launcherState) {
                runCatching {
                    Settings.Secure.putIntForUser(
                        context.contentResolver,
                        THEMED_ICONS_ENABLED_SETTING,
                        if (launcherState) 1 else 0,
                        UserHandle.myUserId()
                    )
                }.onFailure {
                    Log.w(TAG, "Failed to sync themed_icons setting with launcher", it)
                }
            }
            return launcherState
        }
        return Settings.Secure.getIntForUser(
            context.contentResolver,
            THEMED_ICONS_ENABLED_SETTING,
            0,
            UserHandle.myUserId()
        ) == 1
    }

    fun getAvailableOverlays(category: String): List<String> {
        return try {
            ThemeEngine.getInstance(context)?.getAvailableOverlays(category) ?: emptyList()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get available overlays", e)
            emptyList()
        }
    }

    fun notifyThemeChanged(category: String? = null) {
        try {
            ThemeEngine.getInstance(context)?.notifyThemeChanged(category)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to notify theme changed", e)
        }
    }
}

data class ThemeEngineConfig(
    val version: Int = 1,
    val themes: Map<String, ThemeCategoryConfig> = emptyMap(),
    val iconTheme: String? = null,
    val iconThemeTargets: List<String> = emptyList(),
    val categoryThemes: Map<String, String> = emptyMap(),
    val perAppIconPacks: Map<String, String> = emptyMap(),
    val unknownFields: Map<String, Any> = emptyMap(),
)

data class ThemeCategoryConfig(
    val enabled: Boolean = false,
    val packageName: String? = null,
    val styleId: String? = null,
)
