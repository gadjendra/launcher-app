package com.example.data

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import java.util.Locale

enum class AppLanguage(
    val tag: String,
    val nativeName: String,
) {
    RUSSIAN(tag = "ru", nativeName = "Русский"),
    ENGLISH(tag = "en", nativeName = "English");

    val locale: Locale
        get() = when (this) {
            RUSSIAN -> Locale("ru", "RU")
            ENGLISH -> Locale.ENGLISH
        }

    companion object {
        fun fromTag(tag: String?): AppLanguage? = when (tag?.trim()?.lowercase(Locale.US)) {
            "ru" -> RUSSIAN
            "en" -> ENGLISH
            else -> null
        }
    }
}

fun resolveEffectiveLanguage(
    savedTag: String?,
    systemLanguageCode: String?,
): AppLanguage {
    AppLanguage.fromTag(savedTag)?.let { return it }
    val normalizedSystem = systemLanguageCode?.trim()?.lowercase(Locale.US)
    return if (normalizedSystem == AppLanguage.RUSSIAN.tag) {
        AppLanguage.RUSSIAN
    } else {
        AppLanguage.ENGLISH
    }
}

fun resolveEffectiveLanguage(
    savedTag: String?,
    systemLocale: Locale,
): AppLanguage = resolveEffectiveLanguage(savedTag, systemLocale.language)

@Suppress("DEPRECATION")
fun readSystemLocale(fallbackContext: Context? = null): Locale {
    val systemConfig = runCatching { Resources.getSystem()?.configuration }.getOrNull()
    val systemLocale = extractLocaleFromConfiguration(systemConfig)
    if (systemLocale != null && systemLocale.language.isNotBlank()) {
        return systemLocale
    }
    val contextLocale = extractLocaleFromConfiguration(fallbackContext?.resources?.configuration)
    if (contextLocale != null && contextLocale.language.isNotBlank()) {
        return contextLocale
    }
    return Locale.getDefault()
}

@Suppress("DEPRECATION")
private fun extractLocaleFromConfiguration(configuration: Configuration?): Locale? {
    if (configuration == null) return null
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        if (!configuration.locales.isEmpty) configuration.locales[0] else null
    } else {
        configuration.locale
    }
}

fun createLocalizedContext(
    base: Context,
    language: AppLanguage,
): Context {
    val targetLocale = language.locale
    Locale.setDefault(targetLocale)
    val updatedConfig = Configuration(base.resources.configuration).apply {
        setLocale(targetLocale)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            setLocales(LocaleList(targetLocale))
        }
    }
    return base.createConfigurationContext(updatedConfig)
}

interface LanguageRepository {
    val language: Flow<AppLanguage>
    suspend fun setLanguage(language: AppLanguage)
    fun getResolvedLanguageBlocking(): AppLanguage
}

object NoOpLanguageRepository : LanguageRepository {
    override val language: Flow<AppLanguage> = flowOf(AppLanguage.ENGLISH)
    override suspend fun setLanguage(language: AppLanguage) {}
    override fun getResolvedLanguageBlocking(): AppLanguage = AppLanguage.ENGLISH
}

class DefaultLanguageRepository(
    private val context: Context,
    private val systemLocaleProvider: () -> Locale = { readSystemLocale(context) },
) : LanguageRepository {

    private val appLanguageKey = stringPreferencesKey("app_language")

    private fun resolveDataStoreContext(): Context? = context.applicationContext ?: runCatching {
        // Ensure DataStore delegate never sees null applicationContext during attachBaseContext
        if (context.applicationContext != null) context.applicationContext else null
    }.getOrNull()

    override val language: Flow<AppLanguage>
        get() {
            val dsContext = resolveDataStoreContext()
                ?: return flowOf(resolveEffectiveLanguage(null, systemLocaleProvider()))
            return dsContext.launcherDataStore.data.map { prefs ->
                resolveEffectiveLanguage(
                    savedTag = prefs[appLanguageKey],
                    systemLocale = systemLocaleProvider(),
                )
            }
        }

    override suspend fun setLanguage(language: AppLanguage) {
        val dsContext = resolveDataStoreContext() ?: return
        dsContext.launcherDataStore.edit { prefs ->
            prefs[appLanguageKey] = language.tag
        }
    }

    override fun getResolvedLanguageBlocking(): AppLanguage {
        val systemLocale = systemLocaleProvider()
        val dsContext = resolveDataStoreContext()
            ?: return resolveEffectiveLanguage(null, systemLocale)
        val savedTag = runCatching {
            runBlocking { dsContext.launcherDataStore.data.first()[appLanguageKey] }
        }.getOrNull()
        return resolveEffectiveLanguage(savedTag = savedTag, systemLocale = systemLocale)
    }
}
