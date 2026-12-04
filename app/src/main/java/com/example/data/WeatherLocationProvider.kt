package com.example.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.coroutines.resume

data class GeoCoordinates(
    val latitude: Double,
    val longitude: Double,
)

sealed interface LocationResolutionResult {
    data class Success(val coordinates: GeoCoordinates) : LocationResolutionResult
    data object PermissionDenied : LocationResolutionResult
    data object Unavailable : LocationResolutionResult
}

interface WeatherLocationProvider {
    fun hasLocationPermission(): Boolean
    suspend fun getCurrentCoordinates(): LocationResolutionResult
    suspend fun resolveCityName(latitude: Double, longitude: Double): SavedCity
}

class AndroidWeatherLocationProvider(
    private val context: Context,
    private val languageProvider: () -> AppLanguage = {
        DefaultLanguageRepository(context).getResolvedLanguageBlocking()
    },
) : WeatherLocationProvider {

    private val appContext = context.applicationContext

    override fun hasLocationPermission(): Boolean {
        val coarse = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val fine = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        return coarse || fine
    }

    override suspend fun getCurrentCoordinates(): LocationResolutionResult {
        if (!hasLocationPermission()) {
            return LocationResolutionResult.PermissionDenied
        }
        val lm = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return LocationResolutionResult.Unavailable
        if (!LocationManagerCompat.isLocationEnabled(lm)) {
            return LocationResolutionResult.Unavailable
        }

        val networkLast = runCatching {
            @Suppress("MissingPermission")
            lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
        }.getOrNull()
        if (networkLast != null) {
            return LocationResolutionResult.Success(
                GeoCoordinates(networkLast.latitude, networkLast.longitude),
            )
        }

        val passiveLast = runCatching {
            @Suppress("MissingPermission")
            lm.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
        }.getOrNull()
        if (passiveLast != null) {
            return LocationResolutionResult.Success(
                GeoCoordinates(passiveLast.latitude, passiveLast.longitude),
            )
        }

        val networkEnabled = runCatching {
            lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }.getOrDefault(false)
        if (!networkEnabled) {
            return LocationResolutionResult.Unavailable
        }

        val singleShot = withTimeoutOrNull(4_000L) {
            requestSingleNetworkLocation(lm)
        } ?: return LocationResolutionResult.Unavailable

        return LocationResolutionResult.Success(
            GeoCoordinates(singleShot.latitude, singleShot.longitude),
        )
    }

    private suspend fun requestSingleNetworkLocation(lm: LocationManager): Location? =
        withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val signal = CancellationSignal()
                    cont.invokeOnCancellation { signal.cancel() }
                    runCatching {
                        @Suppress("MissingPermission")
                        lm.getCurrentLocation(
                            LocationManager.NETWORK_PROVIDER,
                            signal,
                            appContext.mainExecutor,
                        ) { location ->
                            if (cont.isActive) {
                                cont.resume(location)
                            }
                        }
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                } else {
                    val listener = object : LocationListener {
                        override fun onLocationChanged(location: Location) {
                            runCatching { lm.removeUpdates(this) }
                            if (cont.isActive) {
                                cont.resume(location)
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                        override fun onProviderEnabled(provider: String) {}
                        override fun onProviderDisabled(provider: String) {
                            runCatching { lm.removeUpdates(this) }
                            if (cont.isActive) {
                                cont.resume(null)
                            }
                        }
                    }
                    cont.invokeOnCancellation {
                        runCatching { lm.removeUpdates(listener) }
                    }
                    runCatching {
                        @Suppress("MissingPermission", "DEPRECATION")
                        lm.requestSingleUpdate(
                            LocationManager.NETWORK_PROVIDER,
                            listener,
                            Looper.getMainLooper(),
                        )
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
        }

    override suspend fun resolveCityName(latitude: Double, longitude: Double): SavedCity {
        val fromGeocoder = reverseGeocodeWithAndroid(latitude, longitude)
        if (fromGeocoder != null) {
            return fromGeocoder
        }
        val fromNominatim = reverseGeocodeWithNominatim(latitude, longitude)
        if (fromNominatim != null) {
            return fromNominatim
        }
        return SavedCity(
            name = formatCoordinatesFallback(latitude, longitude),
            admin1 = "",
            country = "",
            latitude = latitude,
            longitude = longitude,
        )
    }

    private suspend fun reverseGeocodeWithAndroid(latitude: Double, longitude: Double): SavedCity? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(appContext, languageProvider().locale)
        val address: Address? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            withTimeoutOrNull(3_000L) {
                suspendCancellableCoroutine { cont ->
                    runCatching {
                        geocoder.getFromLocation(
                            latitude,
                            longitude,
                            1,
                            object : Geocoder.GeocodeListener {
                                override fun onGeocode(addresses: MutableList<Address>) {
                                    if (cont.isActive) cont.resume(addresses.firstOrNull())
                                }

                                override fun onError(errorMessage: String?) {
                                    if (cont.isActive) cont.resume(null)
                                }
                            },
                        )
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()
                }.getOrNull()
            }
        }
        if (address == null) return null
        val city = listOf(address.locality, address.subAdminArea, address.adminArea)
            .firstOrNull { !it.isNullOrBlank() }
            ?.trim()
            ?: return null
        val admin1 = address.adminArea?.trim().orEmpty()
        val country = address.countryName?.trim().orEmpty()
        return SavedCity(
            name = city,
            admin1 = admin1,
            country = country,
            latitude = latitude,
            longitude = longitude,
        )
    }

    private suspend fun reverseGeocodeWithNominatim(latitude: Double, longitude: Double): SavedCity? =
        withContext(Dispatchers.IO) {
            runCatching {
                val langTag = languageProvider().tag
                val url = String.format(
                    Locale.US,
                    "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=%.6f&lon=%.6f&zoom=10&accept-language=%s",
                    latitude,
                    longitude,
                    langTag,
                )
                val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 5_000
                    readTimeout = 5_000
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("User-Agent", "VoidHomeLauncher/1.0")
                }
                val body = try {
                    if (connection.responseCode !in 200..299) return@runCatching null
                    BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use {
                        it.readText()
                    }
                } finally {
                    connection.disconnect()
                }
                parseNominatimReverseJson(body, latitude, longitude)
            }.getOrNull()
        }
}

internal fun parseNominatimReverseJson(
    json: String,
    latitude: Double,
    longitude: Double,
): SavedCity? {
    val root = JSONObject(json)
    val address = root.optJSONObject("address") ?: return null
    val city = listOf("city", "town", "village", "municipality", "county", "state")
        .firstNotNullOfOrNull { key ->
            address.optString(key, "").trim().takeIf { it.isNotEmpty() }
        }
        ?: return null
    val admin1 = address.optString("state", "").trim()
    val country = address.optString("country", "").trim()
    return SavedCity(
        name = city,
        admin1 = admin1,
        country = country,
        latitude = latitude,
        longitude = longitude,
    )
}

internal fun formatCoordinatesFallback(latitude: Double, longitude: Double): String {
    return String.format(Locale.US, "%.2f, %.2f", latitude, longitude)
}
