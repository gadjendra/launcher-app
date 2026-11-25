package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.TrafficStats
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.telephony.PhoneStateListener
import android.telephony.ServiceState
import android.telephony.SignalStrength
import android.telephony.TelephonyCallback
import android.telephony.TelephonyDisplayInfo
import android.telephony.TelephonyManager
import androidx.annotation.RequiresApi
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
class DeviceStatusStreams(
    initial: DeviceStatus = DeviceStatus(),
    initialIsScreenOn: Boolean = true,
) {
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

    private val _isScreenOn = MutableStateFlow(initialIsScreenOn)
    val isScreenOn: StateFlow<Boolean> = _isScreenOn.asStateFlow()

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

    fun updateScreenOn(screenOn: Boolean) {
        if (_isScreenOn.value != screenOn) {
            _isScreenOn.value = screenOn
        }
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

    private val powerManager: PowerManager? by lazy {
        appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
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

    private val _status = MutableStateFlow(readInitialSnapshot())
    val status: StateFlow<DeviceStatus> = _status.asStateFlow()
    val streams: DeviceStatusStreams = DeviceStatusStreams(
        initial = _status.value,
        initialIsScreenOn = isScreenInteractive(),
    )

    private var isStarted = false
    private var isPollingRequested = false
    private var isPollingLoopRunning = false

    @Volatile
    private var latestCellularBars = 0

    @Volatile
    private var latestCallbackNetworkType = TelephonyManager.NETWORK_TYPE_UNKNOWN

    @Volatile
    private var latestOverrideNetworkType = TelephonyManager.NETWORK_TYPE_UNKNOWN

    @Volatile
    private var pendingWifiRssiHint: Int? = null

    private var lastMobileRxBytes: Long? = null
    private var lastMobileTxBytes: Long? = null

    private var registeredDefaultNetworkCallback: ConnectivityManager.NetworkCallback? = null
    private var registeredWifiNetworkCallback: ConnectivityManager.NetworkCallback? = null
    private var registeredCellularNetworkCallback: ConnectivityManager.NetworkCallback? = null
    private var registeredTelephonyCallback: Any? = null
    private var isPhoneStateListenerRegistered = false

    private val connectivityRefreshRunnable = Runnable {
        if (!isStarted) return@Runnable
        val rssiHint = pendingWifiRssiHint
        pendingWifiRssiHint = null
        updateConnectivity(rssiOverride = rssiHint)
    }

    private val pollRunnable = object : Runnable {
        override fun run() {
            if (!isPollingRequested || !isScreenInteractive()) {
                pausePollingLoop()
                return
            }
            sampleMobileTrafficOnce()
            updateConnectivity()
            mainHandler.postDelayed(this, ACTIVE_POLL_INTERVAL_MS)
        }
    }

    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_TIME_TICK,
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED -> updateClockAndDate()

                Intent.ACTION_BATTERY_CHANGED -> updateBatteryFromIntent(intent)

                Intent.ACTION_SCREEN_ON -> {
                    streams.updateScreenOn(true)
                    if (isStarted) {
                        refreshNow()
                        if (isPollingRequested) {
                            resumePollingLoop()
                        }
                    }
                }

                Intent.ACTION_SCREEN_OFF -> {
                    streams.updateScreenOn(false)
                    pausePollingLoop()
                }

                WifiManager.RSSI_CHANGED_ACTION -> {
                    val newRssi = intent.getIntExtra(WifiManager.EXTRA_NEW_RSSI, Int.MIN_VALUE)
                    val validRssi = newRssi.takeIf { it != Int.MIN_VALUE && it > -127 && it <= 0 }
                    pendingWifiRssiHint = null
                    updateConnectivity(rssiOverride = validRssi)
                }

                WifiManager.WIFI_STATE_CHANGED_ACTION,
                WifiManager.NETWORK_STATE_CHANGED_ACTION -> {
                    pendingWifiRssiHint = null
                    updateConnectivity()
                }

                @Suppress("DEPRECATION")
                ConnectivityManager.CONNECTIVITY_ACTION -> {
                    pendingWifiRssiHint = null
                    updateConnectivity()
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private val phoneStateListener = object : PhoneStateListener() {
        override fun onSignalStrengthsChanged(signalStrength: SignalStrength?) {
            super.onSignalStrengthsChanged(signalStrength)
            latestCellularBars = extractSignalBars(signalStrength)
            scheduleConnectivityRefresh()
        }

        override fun onDataConnectionStateChanged(state: Int, networkType: Int) {
            super.onDataConnectionStateChanged(state, networkType)
            latestCallbackNetworkType = if (state == TelephonyManager.DATA_DISCONNECTED) {
                TelephonyManager.NETWORK_TYPE_UNKNOWN
            } else {
                networkType
            }
            scheduleConnectivityRefresh()
        }

        override fun onServiceStateChanged(serviceState: ServiceState?) {
            super.onServiceStateChanged(serviceState)
            scheduleConnectivityRefresh()
        }
    }

    fun isScreenInteractive(): Boolean {
        val pm = powerManager ?: return true
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT_WATCH) {
                pm.isInteractive
            } else {
                @Suppress("DEPRECATION")
                pm.isScreenOn
            }
        }.getOrDefault(true)
    }

    fun start() {
        streams.updateScreenOn(isScreenInteractive())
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
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(WifiManager.RSSI_CHANGED_ACTION)
            addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
            addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION)
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
                @Suppress("DEPRECATION")
                addAction(ConnectivityManager.CONNECTIVITY_ACTION)
            }
        }
        val stickyBattery = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appContext.registerReceiver(systemReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                appContext.registerReceiver(systemReceiver, filter)
            }
        }.getOrNull()
        stickyBattery?.let { updateBatteryFromIntent(it) }

        registerConnectivityCallbacks()
        registerTelephonyListeners()
        refreshNow()
    }

    fun stop() {
        stopTrafficPolling()
        mainHandler.removeCallbacks(connectivityRefreshRunnable)
        pendingWifiRssiHint = null
        if (!isStarted) return
        isStarted = false
        runCatching { appContext.unregisterReceiver(systemReceiver) }
        unregisterConnectivityCallbacks()
        unregisterTelephonyListeners()
    }

    fun startTrafficPolling() {
        isPollingRequested = true
        val screenInteractive = isScreenInteractive()
        streams.updateScreenOn(screenInteractive)
        if (!screenInteractive) {
            pausePollingLoop()
            return
        }
        resumePollingLoop()
    }

    fun stopTrafficPolling() {
        isPollingRequested = false
        pausePollingLoop()
    }

    private fun resumePollingLoop() {
        if (isPollingLoopRunning) return
        isPollingLoopRunning = true
        lastMobileRxBytes = null
        lastMobileTxBytes = null
        sampleMobileTrafficOnce()
        if (isStarted) {
            updateConnectivity()
        }
        mainHandler.removeCallbacks(pollRunnable)
        mainHandler.postDelayed(pollRunnable, ACTIVE_POLL_INTERVAL_MS)
    }

    private fun pausePollingLoop() {
        isPollingLoopRunning = false
        mainHandler.removeCallbacks(pollRunnable)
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
        streams.updateScreenOn(isScreenInteractive())
        updateClockAndDate()
        updateConnectivity()
        val batteryIntent = runCatching {
            appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        if (batteryIntent != null) {
            updateBatteryFromIntent(batteryIntent)
        }
    }

    private fun registerConnectivityCallbacks() {
        val cm = connectivityManager ?: return
        if (!hasPermission(Manifest.permission.ACCESS_NETWORK_STATE)) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val defaultCb = createConnectivityCallback()
            val registered = runCatching {
                cm.registerDefaultNetworkCallback(defaultCb)
            }.isSuccess
            if (registered) {
                registeredDefaultNetworkCallback = defaultCb
            }
        }

        val wifiRequest = runCatching {
            NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .build()
        }.getOrNull()
        if (wifiRequest != null) {
            val wifiCb = createConnectivityCallback()
            val registered = runCatching {
                cm.registerNetworkCallback(wifiRequest, wifiCb)
            }.isSuccess
            if (registered) {
                registeredWifiNetworkCallback = wifiCb
            }
        }

        val cellularRequest = runCatching {
            NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
                .build()
        }.getOrNull()
        if (cellularRequest != null) {
            val cellCb = createConnectivityCallback()
            val registered = runCatching {
                cm.registerNetworkCallback(cellularRequest, cellCb)
            }.isSuccess
            if (registered) {
                registeredCellularNetworkCallback = cellCb
            }
        }
    }

    private fun unregisterConnectivityCallbacks() {
        val cm = connectivityManager ?: return
        registeredDefaultNetworkCallback?.let { cb ->
            runCatching { cm.unregisterNetworkCallback(cb) }
        }
        registeredDefaultNetworkCallback = null

        registeredWifiNetworkCallback?.let { cb ->
            runCatching { cm.unregisterNetworkCallback(cb) }
        }
        registeredWifiNetworkCallback = null

        registeredCellularNetworkCallback?.let { cb ->
            runCatching { cm.unregisterNetworkCallback(cb) }
        }
        registeredCellularNetworkCallback = null
    }

    private fun createConnectivityCallback(): ConnectivityManager.NetworkCallback {
        return object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                scheduleConnectivityRefresh()
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                var rssiHint: Int? = null
                if (networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                    rssiHint = extractWifiRssiFromCapabilities(networkCapabilities)
                }
                scheduleConnectivityRefresh(wifiRssiHint = rssiHint)
            }

            override fun onLost(network: Network) {
                pendingWifiRssiHint = null
                scheduleConnectivityRefresh()
            }

            override fun onUnavailable() {
                pendingWifiRssiHint = null
                scheduleConnectivityRefresh()
            }
        }
    }

    private fun extractWifiRssiFromCapabilities(capabilities: NetworkCapabilities): Int? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val infoRssi = runCatching {
                (capabilities.transportInfo as? WifiInfo)?.rssi
            }.getOrNull()
            if (infoRssi != null && infoRssi > -127 && infoRssi <= 0) {
                return infoRssi
            }
            val capRssi = runCatching { capabilities.signalStrength }.getOrNull()
            if (capRssi != null && capRssi != Int.MIN_VALUE && capRssi > -127 && capRssi <= 0) {
                return capRssi
            }
        }
        return null
    }

    private fun registerTelephonyListeners() {
        val tm = telephonyManager ?: return
        val hasPhoneState = hasReadPhoneStateOrBasic()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val registeredFull = if (hasPhoneState) {
                runCatching {
                    val fullCb = TelephonyCallbackBridge.createFull(
                        onSignalChanged = { signal ->
                            latestCellularBars = extractSignalBars(signal)
                            scheduleConnectivityRefresh()
                        },
                        onDataTypeChanged = { state, networkType ->
                            latestCallbackNetworkType = if (state == TelephonyManager.DATA_DISCONNECTED) {
                                TelephonyManager.NETWORK_TYPE_UNKNOWN
                            } else {
                                networkType
                            }
                            scheduleConnectivityRefresh()
                        },
                        onDisplayChanged = { networkType, overrideType ->
                            latestCallbackNetworkType = networkType
                            latestOverrideNetworkType = overrideType
                            scheduleConnectivityRefresh()
                        },
                        onServiceChanged = {
                            scheduleConnectivityRefresh()
                        },
                    )
                    tm.registerTelephonyCallback(appContext.mainExecutor, fullCb)
                    registeredTelephonyCallback = fullCb
                }.isSuccess
            } else {
                false
            }
            if (!registeredFull) {
                runCatching {
                    val signalOnlyCb = TelephonyCallbackBridge.createSignalOnly(
                        onSignalChanged = { signal ->
                            latestCellularBars = extractSignalBars(signal)
                            scheduleConnectivityRefresh()
                        },
                    )
                    tm.registerTelephonyCallback(appContext.mainExecutor, signalOnlyCb)
                    registeredTelephonyCallback = signalOnlyCb
                }
            }
        } else {
            @Suppress("DEPRECATION")
            val desiredEvents = if (hasPhoneState || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                PhoneStateListener.LISTEN_SIGNAL_STRENGTHS or
                    PhoneStateListener.LISTEN_DATA_CONNECTION_STATE or
                    PhoneStateListener.LISTEN_SERVICE_STATE
            } else {
                PhoneStateListener.LISTEN_SIGNAL_STRENGTHS
            }
            @Suppress("DEPRECATION")
            val registered = runCatching {
                tm.listen(phoneStateListener, desiredEvents)
            }.isSuccess
            if (registered) {
                isPhoneStateListenerRegistered = true
            } else {
                @Suppress("DEPRECATION")
                val fallbackRegistered = runCatching {
                    tm.listen(phoneStateListener, PhoneStateListener.LISTEN_SIGNAL_STRENGTHS)
                }.isSuccess
                isPhoneStateListenerRegistered = fallbackRegistered
            }
        }
    }

    private fun unregisterTelephonyListeners() {
        val tm = telephonyManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val cb = registeredTelephonyCallback
            if (cb != null) {
                runCatching { TelephonyCallbackBridge.unregister(tm, cb) }
                registeredTelephonyCallback = null
            }
        }
        if (isPhoneStateListenerRegistered) {
            @Suppress("DEPRECATION")
            runCatching { tm.listen(phoneStateListener, PhoneStateListener.LISTEN_NONE) }
            isPhoneStateListenerRegistered = false
        }
    }

    private fun scheduleConnectivityRefresh(wifiRssiHint: Int? = null) {
        if (!isStarted) return
        if (wifiRssiHint != null) {
            pendingWifiRssiHint = wifiRssiHint
        }
        mainHandler.removeCallbacks(connectivityRefreshRunnable)
        mainHandler.post(connectivityRefreshRunnable)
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

    private fun updateConnectivity(rssiOverride: Int? = null) {
        val operator = readOperatorName()
        val networkType = readMobileNetworkType()
        val (wifiConnected, wifiPct) = readWifiSignal(rssiOverride = rssiOverride)
        val bars = readCellularSignalBars()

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

    private fun readCellularSignalBars(): Int {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val currentSignal = runCatching { telephonyManager?.signalStrength }.getOrNull()
            if (currentSignal != null) {
                val parsed = extractSignalBars(currentSignal)
                latestCellularBars = parsed
                return parsed
            }
        }
        return latestCellularBars
    }

    private fun readOperatorName(): String {
        val tm = telephonyManager ?: return ""
        val networkOp = runCatching { tm.networkOperatorName?.trim() }.getOrNull().orEmpty()
        if (networkOp.isNotEmpty()) return networkOp
        return runCatching { tm.simOperatorName?.trim() }.getOrNull().orEmpty()
    }

    private fun readMobileNetworkType(): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val overrideLabel = mapOverrideNetworkType(latestOverrideNetworkType)
            if (overrideLabel.isNotEmpty()) return overrideLabel
        }

        val tm = telephonyManager
        val canReadTelephonyType = hasReadPhoneStateOrBasic() || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
        if (tm != null && canReadTelephonyType) {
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

        val callbackMapped = mapTelephonyType(latestCallbackNetworkType)
        if (callbackMapped.isNotEmpty()) return callbackMapped

        val cm = connectivityManager ?: return ""
        if (hasPermission(Manifest.permission.ACCESS_NETWORK_STATE)) {
            @Suppress("DEPRECATION")
            val mobileInfo = runCatching {
                cm.getNetworkInfo(ConnectivityManager.TYPE_MOBILE)
            }.getOrNull()
            if (mobileInfo != null && mobileInfo.isConnectedOrConnecting) {
                val mapped = mapTelephonyType(mobileInfo.subtype)
                if (mapped.isNotEmpty()) return mapped
            }
        }
        return ""
    }

    private fun mapOverrideNetworkType(overrideType: Int): String {
        return when (overrideType) {
            3, // TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_NSA
            4, // OVERRIDE_NETWORK_TYPE_NR_NSA_MMWAVE
            5 -> "5G" // OVERRIDE_NETWORK_TYPE_NR_ADVANCED
            2 -> "4G+" // OVERRIDE_NETWORK_TYPE_LTE_ADVANCED_PRO
            1 -> "4G+" // OVERRIDE_NETWORK_TYPE_LTE_CA
            else -> ""
        }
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

    private fun readWifiSignal(rssiOverride: Int? = null): Pair<Boolean, Int> {
        val wm = wifiManager ?: return false to 0
        val isEnabled = runCatching { wm.isWifiEnabled }.getOrDefault(false)
        if (!isEnabled) return false to 0

        val cm = connectivityManager
        val hasNetworkState = hasPermission(Manifest.permission.ACCESS_NETWORK_STATE)
        val hasWifiState = hasPermission(Manifest.permission.ACCESS_WIFI_STATE)

        val caps = if (hasNetworkState && cm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                val active = cm.activeNetwork
                active?.let { cm.getNetworkCapabilities(it) }
            }.getOrNull()
        } else {
            null
        }

        val isConnectedOnWifi = if (caps != null) {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        } else if (hasNetworkState && cm != null) {
            @Suppress("DEPRECATION")
            runCatching {
                cm.getNetworkInfo(ConnectivityManager.TYPE_WIFI)?.isConnected == true
            }.getOrDefault(false)
        } else {
            false
        }

        @Suppress("DEPRECATION")
        val wifiInfo = if (hasWifiState) {
            runCatching { wm.connectionInfo }.getOrNull()
        } else {
            null
        }
        val infoRssi = wifiInfo?.rssi
        val rssi = rssiOverride
            ?: infoRssi
            ?: caps?.let { extractWifiRssiFromCapabilities(it) }
            ?: Int.MIN_VALUE

        @Suppress("DEPRECATION")
        val hasNetwork = isConnectedOnWifi || (wifiInfo != null && wifiInfo.networkId != -1)
        if (!hasNetwork || rssi <= -127) return false to 0

        val percent = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val maxLevel = wm.maxSignalLevel.coerceAtLeast(1)
                val level = wm.calculateSignalLevel(rssi).coerceIn(0, maxLevel)
                ((level * 100f) / maxLevel).roundToInt().coerceIn(0, 100)
            } else {
                @Suppress("DEPRECATION")
                WifiManager.calculateSignalLevel(rssi, 101).coerceIn(0, 100)
            }
        }.getOrDefault(0)
        return true to percent
    }

    private fun hasReadPhoneStateOrBasic(): Boolean {
        if (hasPermission(Manifest.permission.READ_PHONE_STATE)) return true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return hasPermission("android.permission.READ_BASIC_PHONE_STATE")
        }
        return false
    }

    private fun hasPermission(permission: String): Boolean {
        return runCatching {
            ContextCompat.checkSelfPermission(appContext, permission) == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private object TelephonyCallbackBridge {
        fun createFull(
            onSignalChanged: (SignalStrength) -> Unit,
            onDataTypeChanged: (Int, Int) -> Unit,
            onDisplayChanged: (Int, Int) -> Unit,
            onServiceChanged: () -> Unit,
        ): TelephonyCallback = FullCallback(
            onSignalChanged = onSignalChanged,
            onDataTypeChanged = onDataTypeChanged,
            onDisplayChanged = onDisplayChanged,
            onServiceChanged = onServiceChanged,
        )

        fun createSignalOnly(
            onSignalChanged: (SignalStrength) -> Unit,
        ): TelephonyCallback = SignalOnlyCallback(onSignalChanged = onSignalChanged)

        fun unregister(tm: TelephonyManager, callback: Any) {
            (callback as? TelephonyCallback)?.let { tm.unregisterTelephonyCallback(it) }
        }

        @SuppressLint("MissingPermission")
        private class FullCallback(
            private val onSignalChanged: (SignalStrength) -> Unit,
            private val onDataTypeChanged: (Int, Int) -> Unit,
            private val onDisplayChanged: (Int, Int) -> Unit,
            private val onServiceChanged: () -> Unit,
        ) : TelephonyCallback(),
            TelephonyCallback.SignalStrengthsListener,
            TelephonyCallback.DataConnectionStateListener,
            TelephonyCallback.DisplayInfoListener,
            TelephonyCallback.ServiceStateListener {

            override fun onSignalStrengthsChanged(signalStrength: SignalStrength) {
                onSignalChanged(signalStrength)
            }

            override fun onDataConnectionStateChanged(state: Int, networkType: Int) {
                onDataTypeChanged(state, networkType)
            }

            override fun onDisplayInfoChanged(telephonyDisplayInfo: TelephonyDisplayInfo) {
                onDisplayChanged(
                    telephonyDisplayInfo.networkType,
                    telephonyDisplayInfo.overrideNetworkType,
                )
            }

            override fun onServiceStateChanged(serviceState: ServiceState) {
                onServiceChanged()
            }
        }

        private class SignalOnlyCallback(
            private val onSignalChanged: (SignalStrength) -> Unit,
        ) : TelephonyCallback(), TelephonyCallback.SignalStrengthsListener {
            override fun onSignalStrengthsChanged(signalStrength: SignalStrength) {
                onSignalChanged(signalStrength)
            }
        }
    }

    private companion object {
        const val ACTIVE_POLL_INTERVAL_MS = 1_000L
    }
}
