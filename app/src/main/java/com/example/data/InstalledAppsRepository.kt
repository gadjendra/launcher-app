package com.example.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.LruCache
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
import com.example.ui.preloadGeometryGlyphSpecs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale
import kotlin.math.roundToInt

internal val Context.launcherDataStore: DataStore<Preferences> by preferencesDataStore(name = "void_home_prefs")

const val MAX_HOME_APPS = 8

interface AppsRepository {
    val homeAppKeys: Flow<List<String>>
    val homeIconStyle: Flow<HomeIconStyle>
        get() = flowOf(HomeIconStyle.GEOMETRY)
    suspend fun loadInstalledApps(): List<InstalledApp>
    suspend fun preloadAppIcons(apps: List<InstalledApp>) {}
    suspend fun preloadAppIconsChanged(apps: List<InstalledApp>): Boolean {
        preloadAppIcons(apps)
        return false
    }
    fun getCachedAppIcon(app: InstalledApp): ImageBitmap? = null
    suspend fun addHomeApp(componentKey: String): Boolean
    suspend fun removeHomeApp(componentKey: String)
    suspend fun saveHomeAppOrder(orderedKeys: List<String>)
    suspend fun setHomeIconStyle(style: HomeIconStyle) {}
    fun launchApp(app: InstalledApp): Boolean
    fun openAppInfo(packageName: String)
    fun uninstallApp(packageName: String)
    fun isDefaultLauncher(): Boolean
    fun openHomeSettings()
}

class AndroidAppsRepository(
    private val context: Context,
) : AppsRepository {

    private val homeOrderKey = stringPreferencesKey("home_apps_order")
    private val homeIconStyleKey = stringPreferencesKey("home_icon_style")

    // Bounded cache keyed by package name sized to exact display pixels (32dp) so icons are never decoded during scrolling
    private val iconCache = LruCache<String, ImageBitmap>(256)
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
                    .take(MAX_HOME_APPS)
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
        preloadGeometryGlyphSpecs(apps)

        val pm = context.packageManager
        val targetPx = iconSizePx
        var addedAny = false
        for (app in apps) {
            val cacheKey = app.packageName
            if (iconCache.get(cacheKey) != null) continue
            runCatching {
                val drawable = runCatching {
                    pm.getActivityIcon(ComponentName(app.packageName, app.activityName))
                }.getOrElse {
                    pm.getApplicationIcon(app.packageName)
                }
                val bitmap = drawable.toBitmap(width = targetPx, height = targetPx).asImageBitmap()
                iconCache.put(cacheKey, bitmap)
                addedAny = true
            }
        }
        addedAny
    }

    override fun getCachedAppIcon(app: InstalledApp): ImageBitmap? {
        return iconCache.get(app.packageName)
    }

    override suspend fun addHomeApp(componentKey: String): Boolean {
        var added = false
        context.launcherDataStore.edit { prefs ->
            val current = prefs[homeOrderKey].orEmpty()
                .split('\n')
                .filter { it.isNotBlank() }
                .distinct()
                .toMutableList()
            if (componentKey in current) {
                added = true
            } else if (current.size < MAX_HOME_APPS) {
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
            .take(MAX_HOME_APPS)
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
}
