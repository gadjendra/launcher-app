package com.example.data

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.LruCache
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.HomeIconStyle
import com.example.model.InstalledApp
import com.example.ui.AppIconMapper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale
import kotlin.math.roundToInt

internal val Context.launcherDataStore: DataStore<Preferences> by preferencesDataStore(name = "void_home_prefs")

const val MIN_HOME_APPS_LIMIT = 3
const val DEFAULT_HOME_APPS_LIMIT = 8
const val MAX_HOME_APPS = DEFAULT_HOME_APPS_LIMIT

@Immutable
data class OtherLauncher(
    val packageName: String,
    val activityName: String,
    val label: String,
)

interface AppsRepository {
    val homeAppKeys: Flow<List<String>>
    val homeIconStyle: Flow<HomeIconStyle>
        get() = flowOf(HomeIconStyle.SYSTEM)
    suspend fun loadInstalledApps(): List<InstalledApp>
    suspend fun preloadAppIcons(apps: List<InstalledApp>) {}
    suspend fun preloadAppIconsChanged(apps: List<InstalledApp>): Boolean {
        preloadAppIcons(apps)
        return false
    }
    fun getCachedAppIcon(app: InstalledApp): ImageBitmap? = null
    fun getCachedAppColor(app: InstalledApp): Color? = null
    suspend fun addHomeApp(componentKey: String): Boolean
    suspend fun addHomeApp(componentKey: String, maxHomeApps: Int): Boolean = addHomeApp(componentKey)
    suspend fun removeHomeApp(componentKey: String)
    suspend fun saveHomeAppOrder(orderedKeys: List<String>)
    suspend fun setHomeIconStyle(style: HomeIconStyle) {}
    fun launchApp(app: InstalledApp): Boolean
    fun openAppInfo(packageName: String)
    fun uninstallApp(packageName: String)
    fun isDefaultLauncher(): Boolean
    fun openHomeSettings()
    fun findOtherLaunchers(): List<OtherLauncher> = emptyList()
    fun launchOtherLauncher(launcher: OtherLauncher): Boolean = false
}

class AndroidAppsRepository(
    private val context: Context,
) : AppsRepository {

    private val homeOrderKey = stringPreferencesKey("home_apps_order")
    private val homeIconStyleKey = stringPreferencesKey("home_icon_style")

    // Bounded caches keyed by package name sized to display pixels (32dp) so neither icons nor colors are computed during scrolling
    private val iconCache = LruCache<String, ImageBitmap>(320)
    private val iconColorCache = LruCache<String, Int>(320)
    private val iconSizePx: Int by lazy {
        val density = context.resources.displayMetrics.density
        (32f * density).roundToInt().coerceIn(32, 64)
    }
    private val collator: Collator by lazy {
        Collator.getInstance(Locale("ru", "RU")).apply {
            strength = Collator.PRIMARY
        }
    }

    override val homeAppKeys: Flow<List<String>> =
        context.launcherDataStore.data.map { prefs ->
            val raw = prefs[homeOrderKey].orEmpty()
            if (raw.isEmpty()) {
                emptyList()
            } else {
                raw.split('\n')
                    .filter { it.isNotBlank() }
                    .distinct()
            }
        }

    override val homeIconStyle: Flow<HomeIconStyle> =
        context.launcherDataStore.data.map { prefs ->
            HomeIconStyle.fromStorage(prefs[homeIconStyleKey])
        }

    override suspend fun loadInstalledApps(): List<InstalledApp> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolvedList = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(
                mainIntent,
                PackageManager.ResolveInfoFlags.of(0L),
            )
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        val selfPackage = context.packageName
        val seenKeys = HashSet<String>(resolvedList.size)
        val apps = ArrayList<InstalledApp>(resolvedList.size)

        for (resolveInfo in resolvedList) {
            val activityInfo = resolveInfo.activityInfo ?: continue
            val pkg = activityInfo.packageName ?: continue
            if (pkg == selfPackage) continue

            val act = activityInfo.name ?: continue
            val key = "$pkg/$act"
            if (!seenKeys.add(key)) continue

            val label = resolveInfo.loadLabel(pm)?.toString()?.trim()
                ?.takeIf { it.isNotEmpty() } ?: pkg
            val flags = activityInfo.applicationInfo?.flags ?: 0
            val isSystem = (flags and ApplicationInfo.FLAG_SYSTEM) != 0

            apps.add(
                InstalledApp(
                    label = label,
                    packageName = pkg,
                    activityName = act,
                    isSystemApp = isSystem,
                ),
            )
        }

        apps.sortWith { a, b -> collator.compare(a.label, b.label) }
        apps
    }

    override suspend fun preloadAppIcons(apps: List<InstalledApp>) {
        preloadAppIconsChanged(apps)
    }

    override suspend fun preloadAppIconsChanged(apps: List<InstalledApp>): Boolean = withContext(Dispatchers.IO) {
        AppIconMapper.preload(apps)

        val pm = context.packageManager
        val targetPx = iconSizePx
        var addedAny = false
        for (app in apps) {
            val cacheKey = app.packageName
            val hasIcon = iconCache.get(cacheKey) != null
            val hasColor = iconColorCache.get(cacheKey) != null
            if (hasIcon && hasColor) continue
            runCatching {
                val drawable = runCatching {
                    pm.getActivityIcon(ComponentName(app.packageName, app.activityName))
                }.getOrElse {
                    pm.getApplicationIcon(app.packageName)
                }
                val rawBitmap = drawable.toBitmap(width = targetPx, height = targetPx)
                if (!hasIcon) {
                    iconCache.put(cacheKey, rawBitmap.asImageBitmap())
                    addedAny = true
                }
                if (!hasColor) {
                    val primaryArgb = extractPrimaryIconColorArgb(rawBitmap)
                    iconColorCache.put(cacheKey, primaryArgb)
                    addedAny = true
                }
            }
        }
        addedAny
    }

    override fun getCachedAppIcon(app: InstalledApp): ImageBitmap? {
        return iconCache.get(app.packageName)
    }

    override fun getCachedAppColor(app: InstalledApp): Color? {
        val argb = iconColorCache.get(app.packageName) ?: return null
        return if (argb == NO_EXTRACTED_COLOR_SENTINEL) null else Color(argb)
    }

    override suspend fun addHomeApp(componentKey: String): Boolean =
        addHomeApp(componentKey, DEFAULT_HOME_APPS_LIMIT)

    override suspend fun addHomeApp(componentKey: String, maxHomeApps: Int): Boolean {
        val effectiveLimit = maxHomeApps.coerceAtLeast(MIN_HOME_APPS_LIMIT)
        var added = false
        context.launcherDataStore.edit { prefs ->
            val current = prefs[homeOrderKey].orEmpty()
                .split('\n')
                .filter { it.isNotBlank() }
                .distinct()
                .toMutableList()
            if (componentKey in current) {
                added = true
            } else if (current.size < effectiveLimit) {
                current.add(componentKey)
                prefs[homeOrderKey] = current.joinToString("\n")
                added = true
            }
        }
        return added
    }

    override suspend fun removeHomeApp(componentKey: String) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[homeOrderKey].orEmpty()
                .split('\n')
                .filter { it.isNotBlank() && it != componentKey }
                .distinct()
            prefs[homeOrderKey] = current.joinToString("\n")
        }
    }

    override suspend fun saveHomeAppOrder(orderedKeys: List<String>) {
        val normalized = orderedKeys
            .asSequence()
            .filter { it.isNotBlank() }
            .distinct()
            .toList()
        context.launcherDataStore.edit { prefs ->
            prefs[homeOrderKey] = normalized.joinToString("\n")
        }
    }

    override suspend fun setHomeIconStyle(style: HomeIconStyle) {
        context.launcherDataStore.edit { prefs ->
            prefs[homeIconStyleKey] = style.storageValue
        }
    }

    override fun launchApp(app: InstalledApp): Boolean {
        val explicitIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            component = ComponentName(app.packageName, app.activityName)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        }
        return try {
            context.startActivity(explicitIntent)
            true
        } catch (_: Exception) {
            val fallbackIntent = context.packageManager.getLaunchIntentForPackage(app.packageName)
                ?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                } ?: return false
            try {
                context.startActivity(fallbackIntent)
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    override fun openAppInfo(packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    override fun uninstallApp(packageName: String) {
        val intent = Intent(Intent.ACTION_DELETE).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    override fun isDefaultLauncher(): Boolean {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
        }
        val resolveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.resolveActivity(
                homeIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        return resolveInfo?.activityInfo?.packageName == context.packageName
    }

    override fun openHomeSettings() {
        val homeSettingsIntent = Intent(Settings.ACTION_HOME_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(homeSettingsIntent)
        } catch (_: Exception) {
            val fallback = Intent(Settings.ACTION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(fallback) }
        }
    }

    override fun findOtherLaunchers(): List<OtherLauncher> {
        val pm = context.packageManager
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
        }
        val resolvedList = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(
                homeIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }

        val selfPackage = context.packageName
        val seenComponents = HashSet<String>(resolvedList.size)
        val result = ArrayList<OtherLauncher>(resolvedList.size)

        for (resolveInfo in resolvedList) {
            val activityInfo = resolveInfo.activityInfo ?: continue
            val pkg = activityInfo.packageName ?: continue
            val act = activityInfo.name ?: continue
            if (pkg == selfPackage || pkg == SELF_LAUNCHER_PACKAGE) continue
            if (pkg == "android" || act.endsWith("ResolverActivity")) continue
            if (!activityInfo.exported) continue
            val isAppEnabled = activityInfo.applicationInfo?.enabled ?: true
            if (!isAppEnabled) continue
            val componentEnabled = when (pm.getComponentEnabledSetting(ComponentName(pkg, act))) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED,
                -> false
                else -> activityInfo.enabled
            }
            if (!componentEnabled) continue

            val key = "$pkg/$act"
            if (!seenComponents.add(key)) continue

            val label = resolveInfo.loadLabel(pm)?.toString()?.trim()
                ?.takeIf { it.isNotEmpty() } ?: pkg
            result.add(
                OtherLauncher(
                    packageName = pkg,
                    activityName = act,
                    label = label,
                ),
            )
        }

        result.sortWith { a, b ->
            val cmp = collator.compare(a.label, b.label)
            if (cmp != 0) cmp else compareValuesBy(a, b, { it.packageName }, { it.activityName })
        }
        return filterOtherLaunchers(result)
    }

    override fun launchOtherLauncher(launcher: OtherLauncher): Boolean {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            component = ComponentName(launcher.packageName, launcher.activityName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}

private const val SELF_LAUNCHER_PACKAGE = "io.github.gadjendra.voidhome"
private const val SETTINGS_PACKAGE_NAME = "com.android.settings"

internal fun filterOtherLaunchers(launchers: List<OtherLauncher>): List<OtherLauncher> =
    launchers.filterNot { launcher ->
        launcher.packageName == SETTINGS_PACKAGE_NAME ||
            launcher.activityName.endsWith("FallbackHome") ||
            launcher.activityName.endsWith("NullHome")
    }

private const val NO_EXTRACTED_COLOR_SENTINEL = 0

private class ColorBucketAccum(
    var weightSum: Float = 0f,
    var redSum: Float = 0f,
    var greenSum: Float = 0f,
    var blueSum: Float = 0f,
)

internal fun extractPrimaryIconColor(bitmap: Bitmap): Color? {
    val argb = extractPrimaryIconColorArgb(bitmap)
    return if (argb == NO_EXTRACTED_COLOR_SENTINEL) null else Color(argb)
}

internal fun extractPrimaryIconColorArgb(bitmap: Bitmap): Int {
    val width = bitmap.width
    val height = bitmap.height
    if (width <= 0 || height <= 0) return NO_EXTRACTED_COLOR_SENTINEL

    val pixels = IntArray(width * height)
    bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

    val buckets = HashMap<Int, ColorBucketAccum>(64)
    for (pixel in pixels) {
        val alpha = (pixel ushr 24) and 0xFF
        if (alpha < 96) continue

        val r = (pixel ushr 16) and 0xFF
        val g = (pixel ushr 8) and 0xFF
        val b = pixel and 0xFF

        val maxC = maxOf(r, maxOf(g, b))
        val minC = minOf(r, minOf(g, b))
        val sat = if (maxC == 0) 0f else (maxC - minC).toFloat() / maxC.toFloat()
        val brightness = maxC / 255f
        val alphaWeight = alpha / 255f
        val weight = if (sat >= 0.22f && brightness >= 0.15f) {
            alphaWeight * (1f + 4f * sat)
        } else {
            alphaWeight * 0.35f
        }

        val bucketKey = ((r ushr 4) shl 8) or ((g ushr 4) shl 4) or (b ushr 4)
        val bucket = buckets.getOrPut(bucketKey) { ColorBucketAccum() }
        bucket.weightSum += weight
        bucket.redSum += r * weight
        bucket.greenSum += g * weight
        bucket.blueSum += b * weight
    }

    if (buckets.isEmpty()) return NO_EXTRACTED_COLOR_SENTINEL

    var bestBucket: ColorBucketAccum? = null
    for (bucket in buckets.values) {
        if (bestBucket == null || bucket.weightSum > bestBucket.weightSum) {
            bestBucket = bucket
        }
    }
    val winner = bestBucket ?: return NO_EXTRACTED_COLOR_SENTINEL
    val w = winner.weightSum.coerceAtLeast(0.0001f)
    val avgR = (winner.redSum / w).roundToInt().coerceIn(0, 255)
    val avgG = (winner.greenSum / w).roundToInt().coerceIn(0, 255)
    val avgB = (winner.blueSum / w).roundToInt().coerceIn(0, 255)
    return android.graphics.Color.argb(255, avgR, avgG, avgB)
}
