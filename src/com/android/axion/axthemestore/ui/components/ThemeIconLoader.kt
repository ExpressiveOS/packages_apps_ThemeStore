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

package com.android.axion.axthemestore.ui.components

import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.Log
import android.util.LruCache
import android.util.TypedValue
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

object ThemeIconLoader {
    private const val TAG = "ThemeIconLoader"
    private const val MAX_ICONS = 6
    private const val MAX_CACHE_BYTES = 12 * 1024 * 1024 // 12 MiB

    private val previewCache = object : LruCache<String, List<ImageBitmap>>(MAX_CACHE_BYTES) {
        override fun sizeOf(key: String, value: List<ImageBitmap>): Int {
            return value.sumOf { (it.width * it.height * 4).coerceAtLeast(1) }
        }
    }

    private fun calculateInSampleSize(outWidth: Int, outHeight: Int, reqSizePx: Int): Int {
        var inSampleSize = 1
        if (outHeight > reqSizePx || outWidth > reqSizePx) {
            val halfHeight = outHeight / 2
            val halfWidth = outWidth / 2
            while (halfHeight / inSampleSize >= reqSizePx && halfWidth / inSampleSize >= reqSizePx) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    private fun scaleAndRecycleIfNeeded(source: Bitmap, maxSizePx: Int): ImageBitmap {
        val targetSize = maxSizePx.coerceAtLeast(1)
        val finalBitmap = if (source.width > targetSize || source.height > targetSize) {
            val ratio = minOf(
                targetSize.toFloat() / source.width.toFloat(),
                targetSize.toFloat() / source.height.toFloat(),
            )
            val targetW = (source.width * ratio).toInt().coerceAtLeast(1)
            val targetH = (source.height * ratio).toInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(source, targetW, targetH, true)
            if (scaled !== source) {
                source.recycle()
            }
            scaled
        } else {
            source
        }
        return finalBitmap.asImageBitmap()
    }

    private fun decodeResourceToImageBitmap(
        resources: Resources,
        resId: Int,
        reqSizePx: Int,
    ): ImageBitmap? {
        val targetPx = reqSizePx.coerceAtLeast(1)
        val typedValue = TypedValue()
        resources.getValue(resId, typedValue, true)
        val path = typedValue.string?.toString()

        if (path != null && path.endsWith(".xml", ignoreCase = true)) {
            val drawable = resources.getXml(resId).use { parser ->
                Drawable.createFromXml(resources, parser)
            }
            val bitmap = drawable.toBitmap(width = targetPx, height = targetPx, config = Bitmap.Config.ARGB_8888)
            return bitmap.asImageBitmap()
        }

        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resources.openRawResource(resId).use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }

        if (boundsOpts.outWidth > 0 && boundsOpts.outHeight > 0) {
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, targetPx)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = resources.openRawResource(resId).use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
            if (decoded != null) {
                return scaleAndRecycleIfNeeded(decoded, targetPx)
            }
        }

        val fallbackDrawable = resources.getDrawable(resId, null) ?: return null
        return drawableToImageBitmap(fallbackDrawable, targetPx)
    }

    private fun drawableToImageBitmap(drawable: Drawable, reqSizePx: Int): ImageBitmap? {
        val targetPx = reqSizePx.coerceAtLeast(1)
        if (drawable is BitmapDrawable) {
            val bmp = drawable.bitmap
            if (bmp != null && !bmp.isRecycled) {
                if (bmp.width > targetPx || bmp.height > targetPx) {
                    val ratio = minOf(
                        targetPx.toFloat() / bmp.width.toFloat(),
                        targetPx.toFloat() / bmp.height.toFloat(),
                    )
                    val targetW = (bmp.width * ratio).toInt().coerceAtLeast(1)
                    val targetH = (bmp.height * ratio).toInt().coerceAtLeast(1)
                    return Bitmap.createScaledBitmap(bmp, targetW, targetH, true).asImageBitmap()
                }
                return bmp.asImageBitmap()
            }
        }
        return drawable.toBitmap(width = targetPx, height = targetPx, config = Bitmap.Config.ARGB_8888)
            .asImageBitmap()
    }

    private fun parseAppFilterDrawables(
        resources: Resources,
        packageName: String,
        limit: Int,
    ): List<String> {
        val names = LinkedHashSet<String>()

        fun consumeParser(parser: XmlPullParser) {
            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT && names.size < limit * 4) {
                if (eventType == XmlPullParser.START_TAG && parser.name == "item") {
                    val drawableName = parser.getAttributeValue(null, "drawable")?.trim()
                    if (!drawableName.isNullOrEmpty() && isCandidateAppIconName(drawableName)) {
                        names.add(drawableName)
                    }
                }
                eventType = parser.next()
            }
        }

        val xmlResId = resources.getIdentifier("appfilter", "xml", packageName)
        if (xmlResId != 0) {
            try {
                resources.getXml(xmlResId).use { parser ->
                    consumeParser(parser)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to parse res/xml/appfilter.xml for $packageName", e)
            }
        }

        if (names.isEmpty()) {
            try {
                resources.assets.open("appfilter.xml").use { inputStream ->
                    val factory = XmlPullParserFactory.newInstance()
                    factory.isNamespaceAware = false
                    val parser = factory.newPullParser()
                    parser.setInput(inputStream, "UTF-8")
                    consumeParser(parser)
                }
            } catch (e: Exception) {
                Log.d(TAG, "No readable assets/appfilter.xml for $packageName: ${e.message}")
            }
        }

        return names.toList()
    }

    private fun isCandidateAppIconName(rawName: String): Boolean {
        val name = rawName.lowercase()
        return !name.startsWith("ic_launcher") &&
            !name.startsWith("abc_") &&
            !name.startsWith("notification_") &&
            !name.contains("background") &&
            !name.contains("foreground")
    }

    suspend fun loadThemeIcons(
        context: Context,
        packageName: String,
        reqSizePx: Int,
    ): List<ImageBitmap> = withContext(Dispatchers.IO) {
        val cacheKey = "theme:$packageName:$reqSizePx"
        previewCache.get(cacheKey)?.let { return@withContext it }

        val icons = mutableListOf<ImageBitmap>()
        val loadedResIds = mutableSetOf<Int>()

        try {
            val pm = context.packageManager
            val resources = pm.getResourcesForApplication(packageName)

            val commonIconNames = listOf(
                "stat_sys_wifi_signal_4",
                "ic_wifi_signal_4",
                "stat_sys_signal_cellular_4_4_bar",
                "ic_signal_cellular_4_4_bar",
                "ic_qs_bluetooth",
                "ic_qs_flashlight",
                "ic_qs_airplane",
                "ic_settings",
                "ic_launcher",
            )

            for (iconName in commonIconNames) {
                if (icons.size >= MAX_ICONS) break
                try {
                    val resId = resources.getIdentifier(iconName, "drawable", packageName)
                    if (resId != 0 && loadedResIds.add(resId)) {
                        decodeResourceToImageBitmap(resources, resId, reqSizePx)?.let { icons.add(it) }
                    }
                } catch (e: Exception) {
                    Log.d(TAG, "Skipping theme drawable $iconName in $packageName: ${e.message}")
                }
            }

            if (icons.size < MAX_ICONS) {
                val arrayNames = listOf(
                    "target_android",
                    "target_systemui",
                    "target_wifi",
                    "target_signal",
                )

                for (arrayName in arrayNames) {
                    if (icons.size >= MAX_ICONS) break
                    try {
                        val arrayId = resources.getIdentifier(arrayName, "array", packageName)
                        if (arrayId != 0) {
                            val drawableNames = resources.getStringArray(arrayId)
                            for (drawableName in drawableNames) {
                                if (icons.size >= MAX_ICONS) break
                                try {
                                    val resId = resources.getIdentifier(drawableName, "drawable", packageName)
                                    if (resId != 0 && loadedResIds.add(resId)) {
                                        decodeResourceToImageBitmap(resources, resId, reqSizePx)?.let {
                                            icons.add(it)
                                        }
                                    }
                                } catch (e: Exception) {
                                    Log.d(TAG, "Skipping target drawable $drawableName in $packageName: ${e.message}")
                                }
                            }
                        }
                    } catch (e: Exception) {
                        Log.d(TAG, "Skipping target array $arrayName in $packageName: ${e.message}")
                    }
                }
            }

            if (icons.isEmpty()) {
                try {
                    val appInfo = pm.getApplicationInfo(packageName, 0)
                    val appIcon = pm.getApplicationIcon(appInfo)
                    drawableToImageBitmap(appIcon, reqSizePx)?.let { icons.add(it) }
                } catch (e: Exception) {
                    Log.d(TAG, "Could not load app icon for $packageName", e)
                }
            }

            Log.d(TAG, "Loaded ${icons.size} cached theme icons for $packageName")
        } catch (e: PackageManager.NameNotFoundException) {
            Log.d(TAG, "Package not installed: $packageName")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load icons from $packageName", e)
        }

        val immutable = icons.toList()
        if (immutable.isNotEmpty()) {
            previewCache.put(cacheKey, immutable)
        }
        immutable
    }

    suspend fun loadAppIconPackIcons(
        context: Context,
        packageName: String,
        reqSizePx: Int,
    ): List<ImageBitmap> = withContext(Dispatchers.IO) {
        val cacheKey = "iconpack:$packageName:$reqSizePx"
        previewCache.get(cacheKey)?.let { return@withContext it }

        val icons = mutableListOf<ImageBitmap>()
        val loadedResIds = mutableSetOf<Int>()

        try {
            val pm = context.packageManager
            val resources = pm.getResourcesForApplication(packageName)

            val commonApps = listOf(
                listOf("com_android_chrome", "chrome", "browser"),
                listOf("com_google_android_gm", "gmail", "email"),
                listOf("com_android_settings", "settings"),
                listOf("com_android_dialer", "com_google_android_dialer", "phone", "dialer"),
                listOf("com_android_mms", "com_google_android_apps_messaging", "messages", "sms"),
                listOf("com_android_camera2", "com_google_android_GoogleCamera", "camera"),
                listOf("com_android_vending", "playstore", "play"),
                listOf("com_google_android_calendar", "com_android_calendar", "calendar"),
                listOf("com_google_android_deskclock", "com_android_deskclock", "clock"),
                listOf("com_google_android_apps_nbu_files", "com_android_documentsui", "files"),
                listOf("com_google_android_apps_maps", "maps"),
                listOf("com_google_android_youtube", "youtube"),
            )

            for (appNames in commonApps) {
                if (icons.size >= MAX_ICONS) break
                for (iconName in appNames) {
                    try {
                        val resId = resources.getIdentifier(iconName, "drawable", packageName)
                        if (resId != 0 && loadedResIds.add(resId)) {
                            val bmp = decodeResourceToImageBitmap(resources, resId, reqSizePx)
                            if (bmp != null) {
                                icons.add(bmp)
                                break
                            }
                        }
                    } catch (e: Exception) {
                        Log.d(TAG, "Skipping icon pack drawable $iconName in $packageName: ${e.message}")
                    }
                }
            }

            if (icons.size < MAX_ICONS) {
                val appFilterNames = parseAppFilterDrawables(resources, packageName, MAX_ICONS)
                for (drawableName in appFilterNames) {
                    if (icons.size >= MAX_ICONS) break
                    try {
                        val resId = resources.getIdentifier(drawableName, "drawable", packageName)
                        if (resId != 0 && loadedResIds.add(resId)) {
                            decodeResourceToImageBitmap(resources, resId, reqSizePx)?.let {
                                icons.add(it)
                            }
                        }
                    } catch (e: Exception) {
                        Log.d(TAG, "Skipping appfilter drawable $drawableName in $packageName: ${e.message}")
                    }
                }
            }

            if (icons.isEmpty()) {
                try {
                    val appInfo = pm.getApplicationInfo(packageName, 0)
                    val appIcon = pm.getApplicationIcon(appInfo)
                    drawableToImageBitmap(appIcon, reqSizePx)?.let { icons.add(it) }
                } catch (e: Exception) {
                    Log.d(TAG, "Could not load app icon for $packageName", e)
                }
            }

            Log.d(TAG, "Loaded ${icons.size} cached app icons from icon pack $packageName")
        } catch (e: PackageManager.NameNotFoundException) {
            Log.d(TAG, "Icon pack not installed: $packageName")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load app icons from $packageName", e)
        }

        val immutable = icons.toList()
        if (immutable.isNotEmpty()) {
            previewCache.put(cacheKey, immutable)
        }
        immutable
    }

    suspend fun loadSystemDefaultIcons(
        context: Context,
        reqSizePx: Int,
    ): List<ImageBitmap> = withContext(Dispatchers.IO) {
        val cacheKey = "sysdefault:$reqSizePx"
        previewCache.get(cacheKey)?.let { return@withContext it }

        val icons = mutableListOf<ImageBitmap>()
        val pm = context.packageManager

        val commonPackages = listOf(
            "com.android.chrome",
            "com.google.android.gm",
            "com.android.settings",
            "com.android.dialer",
            "com.google.android.dialer",
            "com.android.mms",
            "com.google.android.apps.messaging",
            "com.android.camera2",
            "com.google.android.GoogleCamera",
            "com.android.vending",
            "com.google.android.calendar",
            "com.android.calendar",
            "com.google.android.deskclock",
            "com.android.deskclock",
            "com.google.android.apps.nbu.files",
            "com.android.documentsui",
            "com.google.android.apps.maps",
            "com.google.android.youtube",
        )

        for (pkg in commonPackages) {
            if (icons.size >= MAX_ICONS) break
            try {
                val appInfo = pm.getApplicationInfo(pkg, 0)
                val appIcon = pm.getApplicationIcon(appInfo)
                drawableToImageBitmap(appIcon, reqSizePx)?.let { icons.add(it) }
            } catch (e: PackageManager.NameNotFoundException) {
                // Expected when a particular system/Google app variant is absent on device.
            } catch (e: Exception) {
                Log.d(TAG, "Failed to load system default icon for $pkg", e)
            }
        }

        Log.d(TAG, "Loaded ${icons.size} cached system default icons")
        val immutable = icons.toList()
        if (immutable.isNotEmpty()) {
            previewCache.put(cacheKey, immutable)
        }
        immutable
    }
}

@Composable
fun ThemePackagePreview(
    packageName: String,
    modifier: Modifier = Modifier,
    showSingleIcon: Boolean = false,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val iconDp = if (showSingleIcon) 36.dp else 48.dp
    val iconPx = with(density) { iconDp.roundToPx() }
    var icons by remember(packageName, iconPx) { mutableStateOf<List<ImageBitmap>>(emptyList()) }

    LaunchedEffect(packageName, iconPx) {
        icons = ThemeIconLoader.loadThemeIcons(context, packageName, iconPx)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                        MaterialTheme.colorScheme.primaryContainer,
                    )
                )
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (icons.isNotEmpty()) {
            val tint = MaterialTheme.colorScheme.primary
            if (showSingleIcon) {
                TintedIconBitmap(
                    bitmap = icons.first(),
                    size = 36.dp,
                    tint = tint,
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    icons.take(6).forEach { bmp ->
                        TintedIconBitmap(
                            bitmap = bmp,
                            size = 48.dp,
                            tint = tint,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TintedIconBitmap(
    bitmap: ImageBitmap,
    size: Dp,
    tint: Color,
) {
    Image(
        bitmap = bitmap,
        contentDescription = null,
        colorFilter = ColorFilter.tint(tint),
        modifier = Modifier.size(size),
    )
}

@Composable
fun AppIconPackPreview(
    packageName: String,
    modifier: Modifier = Modifier,
    showSingleIcon: Boolean = false,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val iconDp = if (showSingleIcon) 36.dp else 48.dp
    val iconPx = with(density) { iconDp.roundToPx() }
    var icons by remember(packageName, iconPx) { mutableStateOf<List<ImageBitmap>>(emptyList()) }

    LaunchedEffect(packageName, iconPx) {
        icons = if (packageName.isEmpty()) {
            ThemeIconLoader.loadSystemDefaultIcons(context, iconPx)
        } else {
            ThemeIconLoader.loadAppIconPackIcons(context, packageName, iconPx)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                        MaterialTheme.colorScheme.primaryContainer,
                    )
                )
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (icons.isNotEmpty()) {
            if (showSingleIcon) {
                CachedAppIcon(
                    bitmap = icons.first(),
                    size = 36.dp,
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    icons.take(6).forEach { bmp ->
                        CachedAppIcon(
                            bitmap = bmp,
                            size = 48.dp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CachedAppIcon(
    bitmap: ImageBitmap,
    size: Dp,
) {
    Image(
        bitmap = bitmap,
        contentDescription = null,
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp)),
    )
}
