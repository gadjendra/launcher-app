package com.example.data

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

const val WEATHER_REFRESH_INTERVAL_MS: Long = 30L * 60L * 1000L

enum class WeatherCondition {
    CLEAR,
    CLOUDY,
    RAIN,
    SNOW,
    THUNDERSTORM,
    FOG,
    ;

    companion object {
        fun fromWmoCode(code: Int): WeatherCondition = when (code) {
            0 -> CLEAR
            1, 2, 3 -> CLOUDY
            45, 48 -> FOG
            51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> RAIN
            71, 73, 75, 77, 85, 86 -> SNOW
            95, 96, 99 -> THUNDERSTORM
            else -> CLOUDY
        }
    }
}

@Immutable
data class SavedCity(
    val name: String,
    val admin1: String,
    val country: String,
    val latitude: Double,
    val longitude: Double,
) {
    fun subtitle(): String = listOf(admin1, country)
        .filter { it.isNotBlank() }
        .joinToString(", ")
}

@Immutable
data class CitySearchResult(
    val id: Long,
    val name: String,
    val admin1: String,
    val country: String,
    val latitude: Double,
    val longitude: Double,
) {
    fun subtitle(): String = listOf(admin1, country)
        .filter { it.isNotBlank() }
        .joinToString(", ")

    fun toSavedCity(): SavedCity = SavedCity(
        name = name,
        admin1 = admin1,
        country = country,
        latitude = latitude,
        longitude = longitude,
    )
}

@Immutable
data class WeatherSnapshot(
    val temperatureC: Int,
    val weatherCode: Int,
    val fetchedAtMs: Long,
    val latitude: Double,
    val longitude: Double,
) {
    val condition: WeatherCondition
        get() = WeatherCondition.fromWmoCode(weatherCode)
}

enum class WeatherLocationMode {
    MANUAL,
    AUTO,
}

enum class AutoLocationStatus {
    IDLE,
    ACTIVE,
    PERMISSION_DENIED,
    UNAVAILABLE,
}

@Immutable
data class StoredWeatherState(
    val mode: WeatherLocationMode = WeatherLocationMode.MANUAL,
    val selectedCity: SavedCity? = null,
    val manualCity: SavedCity? = null,
    val autoCity: SavedCity? = null,
    val autoStatus: AutoLocationStatus = AutoLocationStatus.IDLE,
    val isUsingManualFallback: Boolean = false,
    val snapshot: WeatherSnapshot? = null,
)

data class CurrentWeatherResponse(
    val temperatureC: Int,
    val weatherCode: Int,
)

interface WeatherApiClient {
    suspend fun searchCities(query: String): List<CitySearchResult>
    suspend fun fetchCurrentWeather(latitude: Double, longitude: Double): CurrentWeatherResponse
}

interface WeatherRepository {
    val weatherState: Flow<StoredWeatherState>
    suspend fun searchCities(query: String): Result<List<CitySearchResult>>
    suspend fun selectCity(city: CitySearchResult)
    suspend fun setLocationMode(mode: WeatherLocationMode)
    suspend fun refreshIfNeeded(force: Boolean = false)
}

object NoOpWeatherRepository : WeatherRepository {
    override val weatherState: Flow<StoredWeatherState> = MutableStateFlow(StoredWeatherState())
    override suspend fun searchCities(query: String): Result<List<CitySearchResult>> = Result.success(emptyList())
    override suspend fun selectCity(city: CitySearchResult) {}
    override suspend fun setLocationMode(mode: WeatherLocationMode) {}
    override suspend fun refreshIfNeeded(force: Boolean) {}
}

class OpenMeteoApiClient(
    private val languageTagProvider: () -> String = { AppLanguage.ENGLISH.tag },
) : WeatherApiClient {

    override suspend fun searchCities(query: String): List<CitySearchResult> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext emptyList()
        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        val langTag = if (languageTagProvider().equals(AppLanguage.RUSSIAN.tag, ignoreCase = true)) {
            AppLanguage.RUSSIAN.tag
        } else {
            AppLanguage.ENGLISH.tag
        }
        val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=10&language=$langTag&format=json"
        val body = executeGet(url)
        parseGeocodingJson(body)
    }

    override suspend fun fetchCurrentWeather(
        latitude: Double,
        longitude: Double,
    ): CurrentWeatherResponse = withContext(Dispatchers.IO) {
        val url = String.format(
            Locale.US,
            "https://api.open-meteo.com/v1/forecast?latitude=%.6f&longitude=%.6f&current=temperature_2m,weather_code",
            latitude,
            longitude,
        )
        val body = executeGet(url)
        parseCurrentWeatherJson(body)
    }

    private fun executeGet(urlString: String): String {
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("Accept", "application/json")
        }
        return try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IOException("HTTP $code from Open-Meteo")
            }
            BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use { reader ->
                reader.readText()
            }
        } finally {
            connection.disconnect()
        }
    }
}

internal fun parseGeocodingJson(json: String): List<CitySearchResult> {
    val root = JSONObject(json)
    val results = root.optJSONArray("results") ?: return emptyList()
    val list = ArrayList<CitySearchResult>(results.length())
    for (i in 0 until results.length()) {
        val item = results.optJSONObject(i) ?: continue
        val name = item.optString("name", "").trim()
        if (name.isEmpty()) continue
        if (!item.has("latitude") || !item.has("longitude")) continue
        val lat = item.optDouble("latitude", Double.NaN)
        val lon = item.optDouble("longitude", Double.NaN)
        if (lat.isNaN() || lon.isNaN()) continue
        val id = item.optLong("id", i.toLong())
        val admin1 = item.optString("admin1", "").trim()
        val country = item.optString("country", "").trim()
        list.add(
            CitySearchResult(
                id = id,
                name = name,
                admin1 = admin1,
                country = country,
                latitude = lat,
                longitude = lon,
            ),
        )
    }
    return list
}

internal fun parseCurrentWeatherJson(json: String): CurrentWeatherResponse {
    val root = JSONObject(json)
    val current = root.getJSONObject("current")
    val rawTemp = current.getDouble("temperature_2m")
    if (rawTemp.isNaN()) throw IOException("Missing temperature_2m")
    val rounded = rawTemp.roundToInt().let { if (it == 0) 0 else it }
    val weatherCode = when {
        current.has("weather_code") -> current.getInt("weather_code")
        current.has("weathercode") -> current.getInt("weathercode")
        else -> throw IOException("Missing weather_code")
    }
    return CurrentWeatherResponse(
        temperatureC = rounded,
        weatherCode = weatherCode,
    )
}

class DefaultWeatherRepository(
    private val context: Context,
    private val apiClient: WeatherApiClient = OpenMeteoApiClient {
        DefaultLanguageRepository(context).getResolvedLanguageBlocking().tag
    },
    private val locationProvider: WeatherLocationProvider = AndroidWeatherLocationProvider(context),
    private val nowMs: () -> Long = { System.currentTimeMillis() },
) : WeatherRepository {

    private val locationModeKey = stringPreferencesKey("weather_location_mode")

    private val cityNameKey = stringPreferencesKey("weather_city_name")
    private val cityAdmin1Key = stringPreferencesKey("weather_city_admin1")
    private val cityCountryKey = stringPreferencesKey("weather_city_country")
    private val cityLatKey = doublePreferencesKey("weather_city_lat")
    private val cityLonKey = doublePreferencesKey("weather_city_lon")

    private val autoCityNameKey = stringPreferencesKey("weather_auto_city_name")
    private val autoCityAdmin1Key = stringPreferencesKey("weather_auto_city_admin1")
    private val autoCityCountryKey = stringPreferencesKey("weather_auto_city_country")
    private val autoCityLatKey = doublePreferencesKey("weather_auto_city_lat")
    private val autoCityLonKey = doublePreferencesKey("weather_auto_city_lon")
    private val autoFallbackKey = booleanPreferencesKey("weather_auto_fallback")
    private val autoStatusKey = stringPreferencesKey("weather_auto_status")

    private val tempCKey = intPreferencesKey("weather_temp_c")
    private val weatherCodeKey = intPreferencesKey("weather_code")
    private val fetchedAtMsKey = longPreferencesKey("weather_fetched_at_ms")
    private val snapshotLatKey = doublePreferencesKey("weather_snapshot_lat")
    private val snapshotLonKey = doublePreferencesKey("weather_snapshot_lon")

    private val refreshMutex = Mutex()

    override val weatherState: Flow<StoredWeatherState> =
        context.launcherDataStore.data.map { prefs ->
            val mode = when (prefs[locationModeKey]) {
                WeatherLocationMode.AUTO.name -> WeatherLocationMode.AUTO
                else -> WeatherLocationMode.MANUAL
            }

            val manualCityName = prefs[cityNameKey].orEmpty()
            val manualLat = prefs[cityLatKey]
            val manualLon = prefs[cityLonKey]
            val manualCity = if (manualCityName.isNotEmpty() && manualLat != null && manualLon != null) {
                SavedCity(
                    name = manualCityName,
                    admin1 = prefs[cityAdmin1Key].orEmpty(),
                    country = prefs[cityCountryKey].orEmpty(),
                    latitude = manualLat,
                    longitude = manualLon,
                )
            } else {
                null
            }

            val autoCityName = prefs[autoCityNameKey].orEmpty()
            val autoLat = prefs[autoCityLatKey]
            val autoLon = prefs[autoCityLonKey]
            val autoCity = if (autoCityName.isNotEmpty() && autoLat != null && autoLon != null) {
                SavedCity(
                    name = autoCityName,
                    admin1 = prefs[autoCityAdmin1Key].orEmpty(),
                    country = prefs[autoCityCountryKey].orEmpty(),
                    latitude = autoLat,
                    longitude = autoLon,
                )
            } else {
                null
            }

            val isFallback = prefs[autoFallbackKey] ?: false
            val autoStatus = when (prefs[autoStatusKey]) {
                AutoLocationStatus.ACTIVE.name -> AutoLocationStatus.ACTIVE
                AutoLocationStatus.PERMISSION_DENIED.name -> AutoLocationStatus.PERMISSION_DENIED
                AutoLocationStatus.UNAVAILABLE.name -> AutoLocationStatus.UNAVAILABLE
                else -> AutoLocationStatus.IDLE
            }

            val activeCity = when (mode) {
                WeatherLocationMode.MANUAL -> manualCity
                WeatherLocationMode.AUTO -> {
                    if (!isFallback && autoCity != null) autoCity else manualCity
                }
            }
            val usingManualFallback = mode == WeatherLocationMode.AUTO && (isFallback || autoCity == null)

            val temp = prefs[tempCKey]
            val code = prefs[weatherCodeKey]
            val fetchedAt = prefs[fetchedAtMsKey]
            val snapLat = prefs[snapshotLatKey]
            val snapLon = prefs[snapshotLonKey]
            val tolerance = if (mode == WeatherLocationMode.AUTO && !usingManualFallback) 0.05 else 0.0005
            val snapshot = if (
                activeCity != null &&
                temp != null &&
                code != null &&
                fetchedAt != null &&
                snapLat != null &&
                snapLon != null &&
                coordinatesMatch(activeCity.latitude, activeCity.longitude, snapLat, snapLon, tolerance)
            ) {
                WeatherSnapshot(
                    temperatureC = temp,
                    weatherCode = code,
                    fetchedAtMs = fetchedAt,
                    latitude = snapLat,
                    longitude = snapLon,
                )
            } else {
                null
            }

            StoredWeatherState(
                mode = mode,
                selectedCity = activeCity,
                manualCity = manualCity,
                autoCity = autoCity,
                autoStatus = autoStatus,
                isUsingManualFallback = usingManualFallback,
                snapshot = snapshot,
            )
        }

    override suspend fun searchCities(query: String): Result<List<CitySearchResult>> = runCatching {
        apiClient.searchCities(query)
    }

    override suspend fun selectCity(city: CitySearchResult) {
        context.launcherDataStore.edit { prefs ->
            prefs[locationModeKey] = WeatherLocationMode.MANUAL.name
            prefs[cityNameKey] = city.name
            prefs[cityAdmin1Key] = city.admin1
            prefs[cityCountryKey] = city.country
            prefs[cityLatKey] = city.latitude
            prefs[cityLonKey] = city.longitude

            val snapLat = prefs[snapshotLatKey]
            val snapLon = prefs[snapshotLonKey]
            if (snapLat == null || snapLon == null || !coordinatesMatch(city.latitude, city.longitude, snapLat, snapLon)) {
                prefs.remove(tempCKey)
                prefs.remove(weatherCodeKey)
                prefs.remove(fetchedAtMsKey)
                prefs.remove(snapshotLatKey)
                prefs.remove(snapshotLonKey)
            }
        }
        refreshIfNeeded(force = true)
    }

    override suspend fun setLocationMode(mode: WeatherLocationMode) {
        val currentMode = weatherState.first().mode
        context.launcherDataStore.edit { prefs ->
            prefs[locationModeKey] = mode.name
        }
        if (currentMode != mode || mode == WeatherLocationMode.AUTO) {
            refreshIfNeeded(force = true)
        }
    }

    override suspend fun refreshIfNeeded(force: Boolean) {
        refreshMutex.withLock {
            val stored = weatherState.first()
            val existing = stored.snapshot
            val currentMs = nowMs()

            // Respect 30-minute interval BEFORE querying LocationManager or network
            if (!force && existing != null) {
                val ageMs = currentMs - existing.fetchedAtMs
                if (ageMs in 0 until WEATHER_REFRESH_INTERVAL_MS) {
                    return
                }
            }

            when (stored.mode) {
                WeatherLocationMode.MANUAL -> {
                    val city = stored.manualCity ?: return
                    fetchAndStoreWeather(
                        latitude = city.latitude,
                        longitude = city.longitude,
                        expectedMode = WeatherLocationMode.MANUAL,
                    )
                }

                WeatherLocationMode.AUTO -> {
                    when (val locResult = locationProvider.getCurrentCoordinates()) {
                        is LocationResolutionResult.Success -> {
                            val coords = locResult.coordinates
                            val cachedAuto = stored.autoCity
                            val resolvedCity = if (
                                cachedAuto != null &&
                                coordinatesMatch(
                                    cachedAuto.latitude,
                                    cachedAuto.longitude,
                                    coords.latitude,
                                    coords.longitude,
                                    tolerance = 0.02,
                                ) &&
                                !looksLikeRawCoordinates(cachedAuto.name)
                            ) {
                                cachedAuto.copy(latitude = coords.latitude, longitude = coords.longitude)
                            } else {
                                locationProvider.resolveCityName(coords.latitude, coords.longitude)
                            }

                            context.launcherDataStore.edit { prefs ->
                                if (prefs[locationModeKey] != WeatherLocationMode.AUTO.name) return@edit
                                prefs[autoCityNameKey] = resolvedCity.name
                                prefs[autoCityAdmin1Key] = resolvedCity.admin1
                                prefs[autoCityCountryKey] = resolvedCity.country
                                prefs[autoCityLatKey] = resolvedCity.latitude
                                prefs[autoCityLonKey] = resolvedCity.longitude
                                prefs[autoFallbackKey] = false
                                prefs[autoStatusKey] = AutoLocationStatus.ACTIVE.name
                            }

                            fetchAndStoreWeather(
                                latitude = coords.latitude,
                                longitude = coords.longitude,
                                expectedMode = WeatherLocationMode.AUTO,
                            )
                        }

                        is LocationResolutionResult.PermissionDenied,
                        is LocationResolutionResult.Unavailable -> {
                            val newStatus = if (locResult is LocationResolutionResult.PermissionDenied) {
                                AutoLocationStatus.PERMISSION_DENIED
                            } else {
                                AutoLocationStatus.UNAVAILABLE
                            }
                            context.launcherDataStore.edit { prefs ->
                                if (prefs[locationModeKey] != WeatherLocationMode.AUTO.name) return@edit
                                prefs[autoFallbackKey] = true
                                prefs[autoStatusKey] = newStatus.name
                            }

                            val fallbackCity = stored.manualCity ?: return
                            val fallbackFresh = stored.isUsingManualFallback &&
                                existing != null &&
                                (currentMs - existing.fetchedAtMs) in 0 until WEATHER_REFRESH_INTERVAL_MS
                            if (!force && fallbackFresh) {
                                return
                            }
                            fetchAndStoreWeather(
                                latitude = fallbackCity.latitude,
                                longitude = fallbackCity.longitude,
                                expectedMode = WeatherLocationMode.AUTO,
                            )
                        }
                    }
                }
            }
        }
    }

    private suspend fun fetchAndStoreWeather(
        latitude: Double,
        longitude: Double,
        expectedMode: WeatherLocationMode,
    ) {
        val response = runCatching {
            apiClient.fetchCurrentWeather(latitude, longitude)
        }.getOrNull() ?: return

        val savedTimeMs = nowMs()
        context.launcherDataStore.edit { prefs ->
            val currentMode = when (prefs[locationModeKey]) {
                WeatherLocationMode.AUTO.name -> WeatherLocationMode.AUTO
                else -> WeatherLocationMode.MANUAL
            }
            if (currentMode != expectedMode) return@edit
            prefs[tempCKey] = response.temperatureC
            prefs[weatherCodeKey] = response.weatherCode
            prefs[fetchedAtMsKey] = savedTimeMs
            prefs[snapshotLatKey] = latitude
            prefs[snapshotLonKey] = longitude
        }
    }

    private fun looksLikeRawCoordinates(name: String): Boolean {
        return name.contains(',') && name.any { it.isDigit() }
    }

    private fun coordinatesMatch(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double,
        tolerance: Double = 0.0005,
    ): Boolean {
        return abs(lat1 - lat2) < tolerance && abs(lon1 - lon2) < tolerance
    }
}
