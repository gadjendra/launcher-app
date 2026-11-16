package com.example.data

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.telephony.PhoneStateListener
import android.telephony.SignalStrength
import android.telephony.TelephonyManager
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Immutable
data class DeviceStatus(
    val timeText: String = "00:00",
    val dateText: String = "",
    val operatorName: String = "",
    val networkType: String = "",
    val cellularBars: Int = 0,
    val isMobileDataActive: Boolean = false,
    val wifiPercent: Int = 0,
    val isWifiConnected: Boolean = false,
    val batteryPercent: Int = 100,
    val isBatteryCharging: Boolean = false,
)

@Immutable
data class CellularIndicatorStatus(
    val bars: Int = 0,
    val networkType: String = "",
)

@Immutable
data class WifiIndicatorStatus(
    val isConnected: Boolean = false,
    val percent: Int = 0,
)

@Immutable
data class BatteryIndicatorStatus(
    val percent: Int = 100,
    val isCharging: Boolean = false,
)

@Stable
class DeviceStatusStreams(initial: DeviceStatus = DeviceStatus()) {
    private val _clockText = MutableStateFlow(initial.timeText)
    val clockText: StateFlow<String> = _clockText.asStateFlow()

    private val _dateText = MutableStateFlow(initial.dateText)
    val dateText: StateFlow<String> = _dateText.asStateFlow()

    private val _operatorName = MutableStateFlow(initial.operatorName)
    val operatorName: StateFlow<String> = _operatorName.asStateFlow()

    private val _cellular = MutableStateFlow(
        CellularIndicatorStatus(bars = initial.cellularBars, networkType = initial.networkType),
    )
    val cellular: StateFlow<CellularIndicatorStatus> = _cellular.asStateFlow()

    private val _isMobileDataActive = MutableStateFlow(initial.isMobileDataActive)
    val isMobileDataActive: StateFlow<Boolean> = _isMobileDataActive.asStateFlow()

    private val _wifi = MutableStateFlow(
        WifiIndicatorStatus(isConnected = initial.isWifiConnected, percent = initial.wifiPercent),
    )
    val wifi: StateFlow<WifiIndicatorStatus> = _wifi.asStateFlow()

    private val _battery = MutableStateFlow(
        BatteryIndicatorStatus(percent = initial.batteryPercent, isCharging = initial.isBatteryCharging),
    )
    val battery: StateFlow<BatteryIndicatorStatus> = _battery.asStateFlow()

    fun update(status: DeviceStatus) {
        if (_clockText.value != status.timeText) _clockText.value = status.timeText
        if (_dateText.value != status.dateText) _dateText.value = status.dateText
        if (_operatorName.value != status.operatorName) _operatorName.value = status.operatorName
        val nextCellular = CellularIndicatorStatus(bars = status.cellularBars, networkType = status.networkType)
        if (_cellular.value != nextCellular) _cellular.value = nextCellular
        if (_isMobileDataActive.value != status.isMobileDataActive) {
            _isMobileDataActive.value = status.isMobileDataActive
        }
        val nextWifi = WifiIndicatorStatus(isConnected = status.isWifiConnected, percent = status.wifiPercent)
        if (_wifi.value != nextWifi) _wifi.value = nextWifi
        val nextBattery = BatteryIndicatorStatus(percent = status.batteryPercent, isCharging = status.isBatteryCharging)
        if (_battery.value != nextBattery) _battery.value = nextBattery
    }
}

class SystemStatusMonitor(
    private val context: Context,
    private val readMobileBytes: () -> Pair<Long, Long> = {
        TrafficStats.getMobileRxBytes() to TrafficStats.getMobileTxBytes()
    },
) {
    private val appContext = context.applicationContext
    private val ruLocale = Locale("ru", "RU")
    private val clockFormat = SimpleDateFormat("HH:mm", ruLocale)
    private val dayShortFormat = SimpleDateFormat("EEE", ruLocale)
    private val dayNumFormat = SimpleDateFormat("d", ruLocale)
    private val monthShortFormat = SimpleDateFormat("MMM", ruLocale)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _status = MutableStateFlow(readInitialSnapshot())
    val status: StateFlow<DeviceStatus> = _status.asStateFlow()
    val streams: DeviceStatusStreams = DeviceStatusStreams(_status.value)

    private var isStarted = false
    private var isPollingTraffic = false
    private var latestCellularBars = 0
    private var lastMobileRxBytes: Long? = null
    private var lastMobileTxBytes: Long? = null

    private val trafficPollRunnable = object : Runnable {
        override fun run() {
            if (!isPollingTraffic) return
            sampleMobileTrafficOnce()
            mainHandler.postDelayed(this, 1_000L)
        }
    }

    private val telephonyManager: TelephonyManager? by lazy {
        appContext.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
    }

    private val wifiManager: WifiManager? by lazy {
        appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    }

    private val connectivityManager: ConnectivityManager? by lazy {
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    }

    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_TIME_TICK,
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED -> updateClockAndDate()

                Intent.ACTION_BATTERY_CHANGED -> updateBatteryFromIntent(intent)

                WifiManager.RSSI_CHANGED_ACTION,
                WifiManager.WIFI_STATE_CHANGED_ACTION,
                WifiManager.NETWORK_STATE_CHANGED_ACTION,
                ConnectivityManager.CONNECTIVITY_ACTION -> updateConnectivity()
            }
        }
    }

    @Suppress("DEPRECATION")
    private val phoneStateListener = object : PhoneStateListener() {
        override fun onSignalStrengthsChanged(signalStrength: SignalStrength?) {
            super.onSignalStrengthsChanged(signalStrength)
            latestCellularBars = extractSignalBars(signalStrength)
            updateConnectivity()
        }

        override fun onDataConnectionStateChanged(state: Int, networkType: Int) {
            super.onDataConnectionStateChanged(state, networkType)
            updateConnectivity()
        }
    }

    fun start() {
        if (isStarted) {
            refreshNow()
            return
        }
        isStarted = true

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(WifiManager.RSSI_CHANGED_ACTION)
            addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
            addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION)
            @Suppress("DEPRECATION")
            addAction(ConnectivityManager.CONNECTIVITY_ACTION)
        }
        val stickyBattery = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appContext.registerReceiver(systemReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            appContext.registerReceiver(systemReceiver, filter)
        }
        stickyBattery?.let { updateBatteryFromIntent(it) }

        @Suppress("DEPRECATION")
        runCatching {
            telephonyManager?.listen(
                phoneStateListener,
                PhoneStateListener.LISTEN_SIGNAL_STRENGTHS or
                    PhoneStateListener.LISTEN_DATA_CONNECTION_STATE,
            )
        }

        refreshNow()
    }

    fun stop() {
        stopTrafficPolling()
        if (!isStarted) return
        isStarted = false
        runCatching { appContext.unregisterReceiver(systemReceiver) }
        @Suppress("DEPRECATION")
        runCatching { telephonyManager?.listen(phoneStateListener, PhoneStateListener.LISTEN_NONE) }
    }

    fun startTrafficPolling() {
        if (isPollingTraffic) return
        isPollingTraffic = true
        lastMobileRxBytes = null
        lastMobileTxBytes = null
        sampleMobileTrafficOnce()
        mainHandler.removeCallbacks(trafficPollRunnable)
        mainHandler.postDelayed(trafficPollRunnable, 1_000L)
    }

    fun stopTrafficPolling() {
        isPollingTraffic = false
        mainHandler.removeCallbacks(trafficPollRunnable)
        lastMobileRxBytes = null
        lastMobileTxBytes = null
        if (_status.value.isMobileDataActive) {
            updateStatus { it.copy(isMobileDataActive = false) }
        }
    }

    internal fun sampleMobileTrafficOnce() {
        val (rx, tx) = runCatching { readMobileBytes() }.getOrDefault(-1L to -1L)
        if (rx < 0L || tx < 0L) {
            lastMobileRxBytes = null
            lastMobileTxBytes = null
            if (_status.value.isMobileDataActive) {
                updateStatus { it.copy(isMobileDataActive = false) }
            }
            return
        }
        val prevRx = lastMobileRxBytes
        val prevTx = lastMobileTxBytes
        val grew = prevRx != null && prevTx != null && (rx > prevRx || tx > prevTx)
        lastMobileRxBytes = rx
        lastMobileTxBytes = tx
        if (_status.value.isMobileDataActive != grew) {
            updateStatus { it.copy(isMobileDataActive = grew) }
        }
    }

    fun refreshNow() {
        updateClockAndDate()
        updateConnectivity()
        val batteryIntent = appContext.registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
        )
        if (batteryIntent != null) {
            updateBatteryFromIntent(batteryIntent)
        }
    }

    private inline fun updateStatus(transform: (DeviceStatus) -> DeviceStatus) {
        var updated: DeviceStatus? = null
        _status.update { current ->
            val next = transform(current)
            if (next != current) {
                updated = next
            }
            next
        }
        updated?.let(streams::update)
    }

    private fun readInitialSnapshot(): DeviceStatus {
        val now = Date()
        return DeviceStatus(
            timeText = formatClock(now),
            dateText = formatRussianDate(now),
        )
    }

    private fun updateClockAndDate() {
        val now = Date()
        val timeText = formatClock(now)
        val dateText = formatRussianDate(now)
        updateStatus { current ->
            if (current.timeText == timeText && current.dateText == dateText) {
                current
            } else {
                current.copy(timeText = timeText, dateText = dateText)
            }
        }
    }

    private fun formatClock(date: Date): String = synchronized(clockFormat) {
        clockFormat.format(date)
    }

    private fun formatRussianDate(date: Date): String = synchronized(clockFormat) {
        val dayShort = dayShortFormat.format(date)
            .replace(".", "")
            .trim()
            .uppercase(ruLocale)
        val dayNum = dayNumFormat.format(date)
        val monthShort = monthShortFormat.format(date)
            .replace(".", "")
            .trim()
            .take(3)
            .uppercase(ruLocale)
        "$dayShort, $dayNum $monthShort"
    }

    private fun updateBatteryFromIntent(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val percent = if (level >= 0) ((level * 100f) / scale).roundToInt().coerceIn(0, 100) else 0
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            (status == BatteryManager.BATTERY_STATUS_FULL && plugged != 0)

        updateStatus { current ->
            if (current.batteryPercent == percent && current.isBatteryCharging == isCharging) {
                current
            } else {
                current.copy(
                    batteryPercent = percent,
                    isBatteryCharging = isCharging,
                )
            }
        }
    }

    private fun updateConnectivity() {
        val operator = readOperatorName()
        val networkType = readMobileNetworkType()
        val (wifiConnected, wifiPct) = readWifiSignal()
        val bars = latestCellularBars

        updateStatus { current ->
            if (
                current.operatorName == operator &&
                current.networkType == networkType &&
                current.cellularBars == bars &&
                current.isWifiConnected == wifiConnected &&
                current.wifiPercent == wifiPct
            ) {
                current
            } else {
                current.copy(
                    operatorName = operator,
                    networkType = networkType,
                    cellularBars = bars,
                    isWifiConnected = wifiConnected,
                    wifiPercent = wifiPct,
                )
            }
        }
    }

    private fun readOperatorName(): String {
        val tm = telephonyManager ?: return ""
        val networkOp = runCatching { tm.networkOperatorName?.trim() }.getOrNull().orEmpty()
        if (networkOp.isNotEmpty()) return networkOp
        return runCatching { tm.simOperatorName?.trim() }.getOrNull().orEmpty()
    }

    private fun readMobileNetworkType(): String {
        val tm = telephonyManager
        val hasPhoneState = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.READ_PHONE_STATE,
        ) == PackageManager.PERMISSION_GRANTED

        if (tm != null && (hasPhoneState || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q)) {
            val rawType = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    tm.dataNetworkType
                } else {
                    @Suppress("DEPRECATION")
                    tm.networkType
                }
            }.getOrDefault(TelephonyManager.NETWORK_TYPE_UNKNOWN)

            val mapped = mapTelephonyType(rawType)
            if (mapped.isNotEmpty()) return mapped
        }

        val cm = connectivityManager ?: return ""
        @Suppress("DEPRECATION")
        val mobileInfo = runCatching {
            cm.getNetworkInfo(ConnectivityManager.TYPE_MOBILE)
        }.getOrNull()
        if (mobileInfo != null) {
            return mapTelephonyType(mobileInfo.subtype)
        }
        return ""
    }

    private fun mapTelephonyType(type: Int): String {
        return when (type) {
            20 -> "5G" // TelephonyManager.NETWORK_TYPE_NR
            TelephonyManager.NETWORK_TYPE_LTE,
            19 -> "4G" // LTE_CA
            TelephonyManager.NETWORK_TYPE_HSPAP -> "H+"
            TelephonyManager.NETWORK_TYPE_HSDPA,
            TelephonyManager.NETWORK_TYPE_HSUPA,
            TelephonyManager.NETWORK_TYPE_HSPA,
            TelephonyManager.NETWORK_TYPE_UMTS,
            TelephonyManager.NETWORK_TYPE_EVDO_0,
            TelephonyManager.NETWORK_TYPE_EVDO_A,
            TelephonyManager.NETWORK_TYPE_EVDO_B,
            TelephonyManager.NETWORK_TYPE_EHRPD -> "3G"
            TelephonyManager.NETWORK_TYPE_EDGE,
            TelephonyManager.NETWORK_TYPE_GPRS,
            TelephonyManager.NETWORK_TYPE_CDMA,
            TelephonyManager.NETWORK_TYPE_1xRTT,
            TelephonyManager.NETWORK_TYPE_IDEN -> "2G"
            else -> ""
        }
    }

    private fun extractSignalBars(signalStrength: SignalStrength?): Int {
        if (signalStrength == null) return 0
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            return runCatching { signalStrength.level.coerceIn(0, 4) }.getOrDefault(0)
        }
        @Suppress("DEPRECATION")
        val asu = signalStrength.gsmSignalStrength
        if (asu == 99 || asu <= 0) return 0
        return when {
            asu >= 12 -> 4
            asu >= 8 -> 3
            asu >= 5 -> 2
            else -> 1
        }
    }

    private fun readWifiSignal(): Pair<Boolean, Int> {
        val wm = wifiManager ?: return false to 0
        val isEnabled = runCatching { wm.isWifiEnabled }.getOrDefault(false)
        if (!isEnabled) return false to 0

        val cm = connectivityManager
        val isConnectedOnWifi = if (cm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val active = cm.activeNetwork
            val caps = active?.let { cm.getNetworkCapabilities(it) }
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        } else {
            @Suppress("DEPRECATION")
            cm?.getNetworkInfo(ConnectivityManager.TYPE_WIFI)?.isConnected == true
        }

        @Suppress("DEPRECATION")
        val wifiInfo = runCatching { wm.connectionInfo }.getOrNull() ?: return false to 0
        val rssi = wifiInfo.rssi
        @Suppress("DEPRECATION")
        val hasNetwork = isConnectedOnWifi || wifiInfo.networkId != -1
        if (!hasNetwork || rssi <= -127) return false to 0

        val percent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val maxLevel = wm.maxSignalLevel.coerceAtLeast(1)
            val level = wm.calculateSignalLevel(rssi).coerceIn(0, maxLevel)
            ((level * 100f) / maxLevel).roundToInt().coerceIn(0, 100)
        } else {
            @Suppress("DEPRECATION")
            WifiManager.calculateSignalLevel(rssi, 101).coerceIn(0, 100)
        }
        return true to percent
    }
}
