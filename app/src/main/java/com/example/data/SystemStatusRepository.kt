package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.TrafficStats
import android.net.Uri
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.telephony.AccessNetworkConstants
import android.telephony.SubscriptionManager
import android.telephony.CellInfo
import android.telephony.CellSignalStrengthGsm
import android.telephony.CellSignalStrengthLte
import android.telephony.CellSignalStrengthNr
import android.telephony.CellSignalStrengthTdscdma
import android.telephony.CellSignalStrengthWcdma
import android.telephony.NetworkRegistrationInfo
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

enum class MobileDataIndicatorState {
    OFFLINE_OR_DISABLED,
    ENABLED_IDLE,
    TRAFFIC_ACTIVE,
}

internal const val MOBILE_TRAFFIC_HOLD_MS = 3_000L

internal fun resolveMobileDataIndicatorState(
    isRegistered: Boolean,
    isMobileDataEnabled: Boolean,
    hasActiveTraffic: Boolean,
): MobileDataIndicatorState {
    if (!isRegistered || !isMobileDataEnabled) {
        return MobileDataIndicatorState.OFFLINE_OR_DISABLED
    }
    return if (hasActiveTraffic) {
        MobileDataIndicatorState.TRAFFIC_ACTIVE
    } else {
        MobileDataIndicatorState.ENABLED_IDLE
    }
}

internal fun resolveActiveDataSubscriptionId(
    @Suppress("UNUSED_PARAMETER") context: Context? = null,
): Int {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val activeId = runCatching { SubscriptionManager.getActiveDataSubscriptionId() }
            .getOrDefault(SubscriptionManager.INVALID_SUBSCRIPTION_ID)
        if (activeId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
            return activeId
        }
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val activeId = runCatching {
            SubscriptionManager::class.java.getMethod("getActiveDataSubscriptionId").invoke(null) as? Int
        }.getOrNull() ?: SubscriptionManager.INVALID_SUBSCRIPTION_ID
        if (activeId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
            return activeId
        }
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        val defaultDataId = runCatching { SubscriptionManager.getDefaultDataSubscriptionId() }
            .getOrDefault(SubscriptionManager.INVALID_SUBSCRIPTION_ID)
        if (defaultDataId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
            return defaultDataId
        }
    }
    return SubscriptionManager.INVALID_SUBSCRIPTION_ID
}

internal fun resolveMobileDataEnabledFromSources(
    activeSubscriptionId: Int,
    activeSubscriptionDataEnabled: Boolean?,
    activeSubscriptionSetting: Int?,
    globalSetting: Int?,
    activeSubscriptionDataState: Int,
): Boolean {
    if (activeSubscriptionId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
        if (activeSubscriptionSetting == 0) {
            return false
        }
        if (activeSubscriptionDataEnabled != null) {
            return activeSubscriptionDataEnabled
        }
        if (activeSubscriptionSetting == 1) {
            return true
        }
        if (
            activeSubscriptionDataState == TelephonyManager.DATA_CONNECTED ||
            activeSubscriptionDataState == TelephonyManager.DATA_CONNECTING ||
            activeSubscriptionDataState == TelephonyManager.DATA_SUSPENDED
        ) {
            return true
        }
        return globalSetting == 1
    }
    if (globalSetting == 0) {
        return false
    }
    if (activeSubscriptionDataEnabled == true) {
        return true
    }
    if (
        activeSubscriptionDataState == TelephonyManager.DATA_CONNECTED ||
        activeSubscriptionDataState == TelephonyManager.DATA_CONNECTING ||
        activeSubscriptionDataState == TelephonyManager.DATA_SUSPENDED
    ) {
        return true
    }
    if (activeSubscriptionDataEnabled != null) {
        return false
    }
    return globalSetting == 1
}

@Immutable
data class DeviceStatus(
    val timeText: String = "00:00",
    val dateText: String = "",
    val operatorName: String = "",
    val networkType: String = "",
    val cellularBars: Int = 0,
    val cellularPercent: Int? = null,
    val isCellularRegistered: Boolean? = null,
    val isMobileDataEnabled: Boolean = false,
    val isMobileDataActive: Boolean = false,
    val wifiPercent: Int = 0,
    val isWifiConnected: Boolean = false,
    val batteryPercent: Int = 100,
    val isBatteryCharging: Boolean = false,
)

internal fun DeviceStatus.resolvedMobileDataIndicatorState(): MobileDataIndicatorState {
    val isRegistered = isCellularRegistered ?: (networkType.isNotEmpty() || cellularBars > 0)
    return resolveMobileDataIndicatorState(
        isRegistered = isRegistered,
        isMobileDataEnabled = isMobileDataEnabled,
        hasActiveTraffic = isMobileDataActive,
    )
}

@Immutable
data class CellularIndicatorStatus(
    val bars: Int = 0,
    val networkType: String = "",
    val percent: Int? = null,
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
        CellularIndicatorStatus(
            bars = initial.cellularBars,
            networkType = initial.networkType,
            percent = initial.cellularPercent,
        ),
    )
    val cellular: StateFlow<CellularIndicatorStatus> = _cellular.asStateFlow()

    private val _isMobileDataActive = MutableStateFlow(initial.isMobileDataActive)
    val isMobileDataActive: StateFlow<Boolean> = _isMobileDataActive.asStateFlow()

    private val _mobileDataState = MutableStateFlow(initial.resolvedMobileDataIndicatorState())
    val mobileDataState: StateFlow<MobileDataIndicatorState> = _mobileDataState.asStateFlow()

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

    private val _isScrubbing = MutableStateFlow(false)
    val isScrubbing: StateFlow<Boolean> = _isScrubbing.asStateFlow()

    private val pendingLock = Any()
    private var pendingStatus: DeviceStatus? = null
    private var pendingScreenOn: Boolean? = null

    @Volatile
    internal var onScrubbingEnded: (() -> Unit)? = null

    fun update(status: DeviceStatus) {
        synchronized(pendingLock) {
            if (_isScrubbing.value) {
                pendingStatus = status
                return
            }
        }
        applyStatus(status)
    }

    fun updateScreenOn(screenOn: Boolean) {
        synchronized(pendingLock) {
            if (_isScrubbing.value) {
                pendingScreenOn = screenOn
                return
            }
        }
        applyScreenOn(screenOn)
    }

    fun setScrubbing(scrubbing: Boolean) {
        var flushedStatus: DeviceStatus? = null
        var flushedScreenOn: Boolean? = null
        var ended = false
        synchronized(pendingLock) {
            if (_isScrubbing.value == scrubbing) return
            _isScrubbing.value = scrubbing
            if (!scrubbing) {
                flushedScreenOn = pendingScreenOn
                pendingScreenOn = null
                flushedStatus = pendingStatus
                pendingStatus = null
                ended = true
            }
        }
        if (ended) {
            flushedScreenOn?.let(::applyScreenOn)
            flushedStatus?.let(::applyStatus)
            onScrubbingEnded?.invoke()
        }
    }

    private fun applyStatus(status: DeviceStatus) {
        if (_clockText.value != status.timeText) _clockText.value = status.timeText
        if (_dateText.value != status.dateText) _dateText.value = status.dateText
        if (_operatorName.value != status.operatorName) _operatorName.value = status.operatorName
        val nextCellular = CellularIndicatorStatus(
            bars = status.cellularBars,
            networkType = status.networkType,
            percent = status.cellularPercent,
        )
        if (_cellular.value != nextCellular) _cellular.value = nextCellular
        if (_isMobileDataActive.value != status.isMobileDataActive) {
            _isMobileDataActive.value = status.isMobileDataActive
        }
        val nextMobileDataState = status.resolvedMobileDataIndicatorState()
        if (_mobileDataState.value != nextMobileDataState) {
            _mobileDataState.value = nextMobileDataState
        }
        val nextWifi = WifiIndicatorStatus(isConnected = status.isWifiConnected, percent = status.wifiPercent)
        if (_wifi.value != nextWifi) _wifi.value = nextWifi
        val nextBattery = BatteryIndicatorStatus(percent = status.batteryPercent, isCharging = status.isBatteryCharging)
        if (_battery.value != nextBattery) _battery.value = nextBattery
    }

    private fun applyScreenOn(screenOn: Boolean) {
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
    private val elapsedRealtimeMs: () -> Long = { SystemClock.elapsedRealtime() },
    initialLanguage: AppLanguage? = null,
    private val activeDataSubIdProvider: () -> Int = { resolveActiveDataSubscriptionId(context.applicationContext) },
    private val activeDataEnabledProvider: ((TelephonyManager, Int) -> Boolean?)? = null,
) {
    private val appContext = context.applicationContext
    private val dateFormatLock = Any()

    @Volatile
    private var activeLanguage: AppLanguage = initialLanguage
        ?: DefaultLanguageRepository(appContext).getResolvedLanguageBlocking()
    private var activeLocale: Locale = activeLanguage.locale
    private var clockFormat = SimpleDateFormat("HH:mm", activeLocale)
    private var dayShortFormat = SimpleDateFormat("EEE", activeLocale)
    private var dayNumFormat = SimpleDateFormat("d", activeLocale)
    private var monthShortFormat = SimpleDateFormat("MMM", activeLocale)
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
    ).apply {
        onScrubbingEnded = { handleScrubbingEnded() }
    }

    private var isStarted = false
    private var isPollingRequested = false
    private var isPollingLoopRunning = false
    private var pollTickCount = 0

    @Volatile
    private var latestCellularBars = 0

    @Volatile
    private var latestSignalStrength: SignalStrength? = null

    @Volatile
    private var latestServiceState: ServiceState? = null

    @Volatile
    private var lastPolledServiceState: ServiceState? = null

    @Volatile
    private var latestDisplayNetworkType = TelephonyManager.NETWORK_TYPE_UNKNOWN

    @Volatile
    private var latestDisplayOverrideType = TelephonyManager.NETWORK_TYPE_UNKNOWN

    @Volatile
    private var latestDataConnectionNetworkType = TelephonyManager.NETWORK_TYPE_UNKNOWN

    @Volatile
    private var pendingWifiRssiHint: Int? = null

    @Volatile
    private var isWifiForceDisconnected = false

    private val activeWifiNetworks = java.util.Collections.synchronizedSet(HashSet<Network>())

    private var lastMobileRxBytes: Long? = null
    private var lastMobileTxBytes: Long? = null
    private var lastMobileTrafficDetectedAtMs: Long? = null

    private var registeredDefaultNetworkCallback: ConnectivityManager.NetworkCallback? = null
    private var registeredWifiNetworkCallback: ConnectivityManager.NetworkCallback? = null
    private var registeredCellularNetworkCallback: ConnectivityManager.NetworkCallback? = null
    private var registeredTelephonyCallback: Any? = null
    private var registeredMobileDataObserver: ContentObserver? = null
    private var isPhoneStateListenerRegistered = false

    private val trafficHoldExpiryRunnable = Runnable {
        refreshTrafficHoldState()
    }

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
            if (streams.isScrubbing.value) {
                return
            }
            pollTickCount += 1
            if (isStarted) {
                if (pollTickCount % 2 == 0) {
                    reconcileMobileDataState()
                }
                updateConnectivity()
            }
            if (pollTickCount % 2 == 0) {
                sampleMobileTrafficOnce()
            }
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
                    if (validRssi != null) {
                        isWifiForceDisconnected = false
                    }
                    pendingWifiRssiHint = null
                    updateConnectivity(rssiOverride = validRssi)
                }

                WifiManager.WIFI_STATE_CHANGED_ACTION -> {
                    val wifiState = intent.getIntExtra(
                        WifiManager.EXTRA_WIFI_STATE,
                        WifiManager.WIFI_STATE_UNKNOWN,
                    )
                    if (
                        wifiState == WifiManager.WIFI_STATE_DISABLED ||
                        wifiState == WifiManager.WIFI_STATE_DISABLING
                    ) {
                        activeWifiNetworks.clear()
                        forceWifiDisconnected()
                    } else {
                        if (wifiState == WifiManager.WIFI_STATE_ENABLED) {
                            isWifiForceDisconnected = false
                        }
                        pendingWifiRssiHint = null
                        updateConnectivity()
                    }
                }

                WifiManager.NETWORK_STATE_CHANGED_ACTION -> {
                    val networkInfo = readNetworkInfoExtra(intent)
                    @Suppress("DEPRECATION")
                    val disconnected = networkInfo != null && (
                        networkInfo.state == android.net.NetworkInfo.State.DISCONNECTED ||
                            networkInfo.detailedState == android.net.NetworkInfo.DetailedState.DISCONNECTED ||
                            networkInfo.detailedState == android.net.NetworkInfo.DetailedState.DISCONNECTING ||
                            !networkInfo.isConnectedOrConnecting
                        )
                    if (disconnected) {
                        activeWifiNetworks.clear()
                        forceWifiDisconnected()
                    } else {
                        @Suppress("DEPRECATION")
                        if (networkInfo?.isConnected == true) {
                            isWifiForceDisconnected = false
                        }
                        pendingWifiRssiHint = null
                        updateConnectivity()
                    }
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
    private open inner class LegacyPhoneStateListener : PhoneStateListener() {
        override fun onSignalStrengthsChanged(signalStrength: SignalStrength?) {
            super.onSignalStrengthsChanged(signalStrength)
            handleSignalStrengthChanged(signalStrength)
            scheduleConnectivityRefresh()
        }

        override fun onDataConnectionStateChanged(state: Int, networkType: Int) {
            super.onDataConnectionStateChanged(state, networkType)
            latestDataConnectionNetworkType = if (state == TelephonyManager.DATA_DISCONNECTED) {
                TelephonyManager.NETWORK_TYPE_UNKNOWN
            } else {
                networkType
            }
            scheduleConnectivityRefresh()
        }

        override fun onServiceStateChanged(serviceState: ServiceState?) {
            super.onServiceStateChanged(serviceState)
            handleServiceStateChanged(serviceState)
            scheduleConnectivityRefresh()
        }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    @Suppress("DEPRECATION")
    private inner class Api30PhoneStateListener : LegacyPhoneStateListener() {
        override fun onDisplayInfoChanged(telephonyDisplayInfo: TelephonyDisplayInfo) {
            super.onDisplayInfoChanged(telephonyDisplayInfo)
            latestDisplayNetworkType = telephonyDisplayInfo.networkType
            latestDisplayOverrideType = telephonyDisplayInfo.overrideNetworkType
            scheduleConnectivityRefresh()
        }
    }

    @Suppress("DEPRECATION")
    private val phoneStateListener: PhoneStateListener by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Api30PhoneStateListener()
        } else {
            LegacyPhoneStateListener()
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
        registerMobileDataObserver()
        refreshNow()
    }

    fun stop() {
        stopTrafficPolling()
        mainHandler.removeCallbacks(connectivityRefreshRunnable)
        pendingWifiRssiHint = null
        if (!isStarted) return
        isStarted = false
        runCatching { appContext.unregisterReceiver(systemReceiver) }
        unregisterMobileDataObserver()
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

    private fun handleScrubbingEnded() {
        if (!isStarted) return
        val runOnMain = Runnable {
            if (!isStarted || streams.isScrubbing.value) return@Runnable
            if (isPollingRequested && isScreenInteractive()) {
                isPollingLoopRunning = true
                pollTickCount = 0
                sampleMobileTrafficOnce()
                updateConnectivity()
                mainHandler.removeCallbacks(pollRunnable)
                mainHandler.postDelayed(pollRunnable, ACTIVE_POLL_INTERVAL_MS)
            } else {
                updateConnectivity()
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            runOnMain.run()
        } else {
            mainHandler.post(runOnMain)
        }
    }

    private fun resumePollingLoop() {
        if (isPollingLoopRunning) return
        isPollingLoopRunning = true
        pollTickCount = 0
        lastMobileRxBytes = null
        lastMobileTxBytes = null
        lastMobileTrafficDetectedAtMs = null
        sampleMobileTrafficOnce()
        if (isStarted) {
            updateConnectivity()
        }
        mainHandler.removeCallbacks(pollRunnable)
        if (!streams.isScrubbing.value) {
            mainHandler.postDelayed(pollRunnable, ACTIVE_POLL_INTERVAL_MS)
        }
    }

    private fun pausePollingLoop() {
        isPollingLoopRunning = false
        pollTickCount = 0
        mainHandler.removeCallbacks(pollRunnable)
        mainHandler.removeCallbacks(trafficHoldExpiryRunnable)
        lastMobileRxBytes = null
        lastMobileTxBytes = null
        lastMobileTrafficDetectedAtMs = null
        if (_status.value.isMobileDataActive) {
            updateStatus { it.copy(isMobileDataActive = false) }
        }
    }

    internal fun sampleMobileTrafficOnce() {
        val (rx, tx) = runCatching { readMobileBytes() }.getOrDefault(-1L to -1L)
        if (rx < 0L || tx < 0L) {
            lastMobileRxBytes = null
            lastMobileTxBytes = null
            lastMobileTrafficDetectedAtMs = null
            mainHandler.removeCallbacks(trafficHoldExpiryRunnable)
            if (_status.value.isMobileDataActive) {
                updateStatus { it.copy(isMobileDataActive = false) }
            }
            return
        }
        val nowMs = elapsedRealtimeMs()
        val prevRx = lastMobileRxBytes
        val prevTx = lastMobileTxBytes
        val grew = prevRx != null && prevTx != null && (rx > prevRx || tx > prevTx)
        lastMobileRxBytes = rx
        lastMobileTxBytes = tx
        if (grew) {
            lastMobileTrafficDetectedAtMs = nowMs
            mainHandler.removeCallbacks(trafficHoldExpiryRunnable)
            mainHandler.postDelayed(trafficHoldExpiryRunnable, MOBILE_TRAFFIC_HOLD_MS)
        }
        refreshTrafficHoldState(nowMs = nowMs)
    }

    private fun refreshTrafficHoldState(nowMs: Long = elapsedRealtimeMs()) {
        val lastTrafficMs = lastMobileTrafficDetectedAtMs
        val activeWithinHold = lastTrafficMs != null && (nowMs - lastTrafficMs) < MOBILE_TRAFFIC_HOLD_MS
        if (!activeWithinHold) {
            lastMobileTrafficDetectedAtMs = null
            mainHandler.removeCallbacks(trafficHoldExpiryRunnable)
        }
        if (_status.value.isMobileDataActive != activeWithinHold) {
            updateStatus { it.copy(isMobileDataActive = activeWithinHold) }
        }
    }

    internal fun reconcileMobileDataState() {
        val isMobileDataEnabled = readIsMobileDataEnabled(telephonyManager)
        val currentRegistered = _status.value.isCellularRegistered ?: (
            _status.value.networkType.isNotEmpty() || _status.value.cellularBars > 0
        )
        if (!isMobileDataEnabled || !currentRegistered) {
            lastMobileTrafficDetectedAtMs = null
            mainHandler.removeCallbacks(trafficHoldExpiryRunnable)
            updateStatus { current ->
                if (current.isMobileDataEnabled == isMobileDataEnabled && !current.isMobileDataActive) {
                    current
                } else {
                    current.copy(
                        isMobileDataEnabled = isMobileDataEnabled,
                        isMobileDataActive = false,
                    )
                }
            }
            return
        }
        if (_status.value.isMobileDataEnabled != isMobileDataEnabled) {
            updateStatus { it.copy(isMobileDataEnabled = isMobileDataEnabled) }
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
            val wifiCb = createWifiNetworkCallback()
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
        activeWifiNetworks.clear()
        isWifiForceDisconnected = false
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
                    isWifiForceDisconnected = false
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

    private fun createWifiNetworkCallback(): ConnectivityManager.NetworkCallback {
        return object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                activeWifiNetworks.add(network)
                isWifiForceDisconnected = false
                scheduleConnectivityRefresh()
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                activeWifiNetworks.add(network)
                isWifiForceDisconnected = false
                val rssiHint = extractWifiRssiFromCapabilities(networkCapabilities)
                scheduleConnectivityRefresh(wifiRssiHint = rssiHint)
            }

            override fun onLost(network: Network) {
                activeWifiNetworks.remove(network)
                if (activeWifiNetworks.isEmpty()) {
                    forceWifiDisconnected()
                } else {
                    pendingWifiRssiHint = null
                    scheduleConnectivityRefresh()
                }
            }

            override fun onUnavailable() {
                activeWifiNetworks.clear()
                forceWifiDisconnected()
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
                            handleSignalStrengthChanged(signal)
                            scheduleConnectivityRefresh()
                        },
                        onDataTypeChanged = { state, networkType ->
                            latestDataConnectionNetworkType = if (state == TelephonyManager.DATA_DISCONNECTED) {
                                TelephonyManager.NETWORK_TYPE_UNKNOWN
                            } else {
                                networkType
                            }
                            scheduleConnectivityRefresh()
                        },
                        onDisplayChanged = { networkType, overrideType ->
                            latestDisplayNetworkType = networkType
                            latestDisplayOverrideType = overrideType
                            scheduleConnectivityRefresh()
                        },
                        onServiceChanged = { serviceState ->
                            handleServiceStateChanged(serviceState)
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
                val registeredSignalAndService = runCatching {
                    val serviceCb = TelephonyCallbackBridge.createSignalAndService(
                        onSignalChanged = { signal ->
                            handleSignalStrengthChanged(signal)
                            scheduleConnectivityRefresh()
                        },
                        onServiceChanged = { serviceState ->
                            handleServiceStateChanged(serviceState)
                            scheduleConnectivityRefresh()
                        },
                    )
                    tm.registerTelephonyCallback(appContext.mainExecutor, serviceCb)
                    registeredTelephonyCallback = serviceCb
                }.isSuccess
                if (!registeredSignalAndService) {
                    runCatching {
                        val signalOnlyCb = TelephonyCallbackBridge.createSignalOnly(
                            onSignalChanged = { signal ->
                                handleSignalStrengthChanged(signal)
                                scheduleConnectivityRefresh()
                            },
                        )
                        tm.registerTelephonyCallback(appContext.mainExecutor, signalOnlyCb)
                        registeredTelephonyCallback = signalOnlyCb
                    }
                }
            }
        } else {
            @Suppress("DEPRECATION")
            val desiredEvents = if (hasPhoneState || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                var flags = PhoneStateListener.LISTEN_SIGNAL_STRENGTHS or
                    PhoneStateListener.LISTEN_DATA_CONNECTION_STATE or
                    PhoneStateListener.LISTEN_SERVICE_STATE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && hasPhoneState) {
                    flags = flags or PhoneStateListener.LISTEN_DISPLAY_INFO_CHANGED
                }
                flags
            } else {
                PhoneStateListener.LISTEN_SIGNAL_STRENGTHS or PhoneStateListener.LISTEN_SERVICE_STATE
            }
            @Suppress("DEPRECATION")
            val registered = runCatching {
                tm.listen(phoneStateListener, desiredEvents)
            }.isSuccess
            if (registered) {
                isPhoneStateListenerRegistered = true
            } else {
                @Suppress("DEPRECATION")
                val serviceAndSignal = PhoneStateListener.LISTEN_SIGNAL_STRENGTHS or PhoneStateListener.LISTEN_SERVICE_STATE
                @Suppress("DEPRECATION")
                val secondaryOk = desiredEvents != serviceAndSignal && runCatching {
                    tm.listen(phoneStateListener, serviceAndSignal)
                }.isSuccess
                if (secondaryOk) {
                    isPhoneStateListenerRegistered = true
                } else {
                    @Suppress("DEPRECATION")
                    val serviceOnlyOk = runCatching {
                        tm.listen(phoneStateListener, PhoneStateListener.LISTEN_SERVICE_STATE)
                    }.isSuccess
                    if (serviceOnlyOk) {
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
        }
    }

    private fun unregisterTelephonyListeners() {
        val tm = telephonyManager
        if (tm != null) {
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
        latestSignalStrength = null
        latestServiceState = null
        lastPolledServiceState = null
        latestDisplayNetworkType = TelephonyManager.NETWORK_TYPE_UNKNOWN
        latestDisplayOverrideType = TelephonyManager.NETWORK_TYPE_UNKNOWN
        latestDataConnectionNetworkType = TelephonyManager.NETWORK_TYPE_UNKNOWN
    }

    private fun scheduleConnectivityRefresh(wifiRssiHint: Int? = null) {
        if (!isStarted) return
        if (Looper.myLooper() == Looper.getMainLooper()) {
            val effectiveHint = wifiRssiHint ?: pendingWifiRssiHint
            pendingWifiRssiHint = null
            mainHandler.removeCallbacks(connectivityRefreshRunnable)
            updateConnectivity(rssiOverride = effectiveHint)
            return
        }
        if (wifiRssiHint != null) {
            pendingWifiRssiHint = wifiRssiHint
        }
        mainHandler.removeCallbacks(connectivityRefreshRunnable)
        mainHandler.post(connectivityRefreshRunnable)
    }

    private fun forceWifiDisconnected() {
        isWifiForceDisconnected = true
        pendingWifiRssiHint = null
        val apply = {
            if (isStarted) {
                updateStatus { current ->
                    if (!current.isWifiConnected && current.wifiPercent == 0) {
                        current
                    } else {
                        current.copy(isWifiConnected = false, wifiPercent = 0)
                    }
                }
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            apply()
        } else {
            mainHandler.postAtFrontOfQueue(apply)
        }
    }

    @Suppress("DEPRECATION")
    private fun readNetworkInfoExtra(intent: Intent): android.net.NetworkInfo? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(WifiManager.EXTRA_NETWORK_INFO, android.net.NetworkInfo::class.java)
        } else {
            intent.getParcelableExtra(WifiManager.EXTRA_NETWORK_INFO)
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

    fun setAppLanguage(language: AppLanguage) {
        var changed = false
        synchronized(dateFormatLock) {
            if (activeLanguage != language) {
                activeLanguage = language
                val nextLocale = language.locale
                activeLocale = nextLocale
                clockFormat = SimpleDateFormat("HH:mm", nextLocale)
                dayShortFormat = SimpleDateFormat("EEE", nextLocale)
                dayNumFormat = SimpleDateFormat("d", nextLocale)
                monthShortFormat = SimpleDateFormat("MMM", nextLocale)
                changed = true
            }
        }
        if (changed) {
            updateClockAndDate()
        }
    }

    private fun readInitialSnapshot(): DeviceStatus {
        val now = Date()
        return DeviceStatus(
            timeText = formatClock(now),
            dateText = formatLocalizedDate(now),
        )
    }

    private fun updateClockAndDate() {
        val now = Date()
        val timeText = formatClock(now)
        val dateText = formatLocalizedDate(now)
        updateStatus { current ->
            if (current.timeText == timeText && current.dateText == dateText) {
                current
            } else {
                current.copy(timeText = timeText, dateText = dateText)
            }
        }
    }

    private fun formatClock(date: Date): String = synchronized(dateFormatLock) {
        clockFormat.format(date)
    }

    private fun formatLocalizedDate(date: Date): String = synchronized(dateFormatLock) {
        val locale = activeLocale
        val dayShort = dayShortFormat.format(date)
            .replace(".", "")
            .trim()
            .uppercase(locale)
        val dayNum = dayNumFormat.format(date)
        val monthShort = monthShortFormat.format(date)
            .replace(".", "")
            .trim()
            .take(3)
            .uppercase(locale)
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
        val (serviceStateSnapshot, networkType) = readMobileNetworkState()
        val (wifiConnected, wifiPct) = readWifiSignal(rssiOverride = rssiOverride)
        val rawBars = readCellularSignalBars()
        val isExplicitOutOfService =
            serviceStateSnapshot.registrationStatus == CellularRegistrationStatus.OUT_OF_SERVICE &&
                networkType.isEmpty()
        val bars = if (isExplicitOutOfService) 0 else rawBars
        val cellularPercent = if (isExplicitOutOfService) {
            0
        } else {
            readCellularSignalPercent(bars = bars, networkTypeLabel = networkType)
        }
        val isCellularRegistered = when (serviceStateSnapshot.registrationStatus) {
            CellularRegistrationStatus.IN_SERVICE -> true
            CellularRegistrationStatus.OUT_OF_SERVICE -> networkType.isNotEmpty()
            CellularRegistrationStatus.UNKNOWN -> networkType.isNotEmpty() || rawBars > 0
        }
        val isMobileDataEnabled = readIsMobileDataEnabled(telephonyManager)
        val clearTraffic = !isCellularRegistered || !isMobileDataEnabled
        if (clearTraffic) {
            lastMobileTrafficDetectedAtMs = null
            mainHandler.removeCallbacks(trafficHoldExpiryRunnable)
        }

        updateStatus { current ->
            val nextMobileActive = if (clearTraffic) false else current.isMobileDataActive
            if (
                current.operatorName == operator &&
                current.networkType == networkType &&
                current.cellularBars == bars &&
                current.cellularPercent == cellularPercent &&
                current.isCellularRegistered == isCellularRegistered &&
                current.isMobileDataEnabled == isMobileDataEnabled &&
                current.isMobileDataActive == nextMobileActive &&
                current.isWifiConnected == wifiConnected &&
                current.wifiPercent == wifiPct
            ) {
                current
            } else {
                current.copy(
                    operatorName = operator,
                    networkType = networkType,
                    cellularBars = bars,
                    cellularPercent = cellularPercent,
                    isCellularRegistered = isCellularRegistered,
                    isMobileDataEnabled = isMobileDataEnabled,
                    isMobileDataActive = nextMobileActive,
                    isWifiConnected = wifiConnected,
                    wifiPercent = wifiPct,
                )
            }
        }
    }

    private fun registerMobileDataObserver() {
        if (registeredMobileDataObserver != null) return
        val observer = object : ContentObserver(mainHandler) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                val key = uri?.lastPathSegment
                if (key == null || key.startsWith("mobile_data")) {
                    scheduleConnectivityRefresh()
                }
            }
        }
        val registered = runCatching {
            appContext.contentResolver.registerContentObserver(
                Settings.Global.CONTENT_URI,
                true,
                observer,
            )
        }.isSuccess
        if (registered) {
            registeredMobileDataObserver = observer
        }
    }

    private fun unregisterMobileDataObserver() {
        val observer = registeredMobileDataObserver ?: return
        registeredMobileDataObserver = null
        runCatching {
            appContext.contentResolver.unregisterContentObserver(observer)
        }
    }

    private fun readIsMobileDataEnabled(tm: TelephonyManager?): Boolean {
        val activeSubId = runCatching { activeDataSubIdProvider() }
            .getOrDefault(SubscriptionManager.INVALID_SUBSCRIPTION_ID)
        val dataSubTm = tm?.let { resolveTelephonyManagerForSubscription(it, activeSubId) }
        val activeSubEnabled = if (dataSubTm != null) {
            val overrideValue = activeDataEnabledProvider?.invoke(dataSubTm, activeSubId)
            overrideValue ?: readTelephonyDataEnabled(dataSubTm)
        } else {
            null
        }
        val cr = appContext.contentResolver
        val activeSubSetting = if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
            activeSubId != SubscriptionManager.INVALID_SUBSCRIPTION_ID
        ) {
            runCatching { Settings.Global.getInt(cr, "mobile_data$activeSubId", -1) }
                .getOrDefault(-1)
                .takeIf { it == 0 || it == 1 }
        } else {
            null
        }
        val globalSetting = runCatching { Settings.Global.getInt(cr, "mobile_data", -1) }
            .getOrDefault(-1)
            .takeIf { it == 0 || it == 1 }
        val dataState = dataSubTm?.let {
            runCatching { it.dataState }.getOrDefault(TelephonyManager.DATA_DISCONNECTED)
        } ?: TelephonyManager.DATA_DISCONNECTED

        return resolveMobileDataEnabledFromSources(
            activeSubscriptionId = activeSubId,
            activeSubscriptionDataEnabled = activeSubEnabled,
            activeSubscriptionSetting = activeSubSetting,
            globalSetting = globalSetting,
            activeSubscriptionDataState = dataState,
        )
    }

    private fun readTelephonyDataEnabled(dataSubTm: TelephonyManager): Boolean? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { dataSubTm.isDataEnabled }.getOrNull()
        } else {
            runCatching {
                TelephonyManager::class.java.getMethod("getDataEnabled").invoke(dataSubTm) as? Boolean
            }.getOrNull()
        }
    }

    private fun resolveTelephonyManagerForSubscription(
        fallback: TelephonyManager,
        subId: Int,
    ): TelephonyManager {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return fallback
        if (subId == SubscriptionManager.INVALID_SUBSCRIPTION_ID) return fallback
        return runCatching { fallback.createForSubscriptionId(subId) }.getOrDefault(fallback)
    }

    private fun handleSignalStrengthChanged(signalStrength: SignalStrength?) {
        latestSignalStrength = signalStrength
        latestCellularBars = extractSignalBars(signalStrength)
    }

    private fun readCellularSignalBars(): Int {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val currentSignal = runCatching { telephonyManager?.signalStrength }.getOrNull()
            if (currentSignal != null) {
                handleSignalStrengthChanged(currentSignal)
                return latestCellularBars
            }
        }
        return latestCellularBars
    }

    private fun readCellularSignalPercent(bars: Int, networkTypeLabel: String): Int {
        val currentSignal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { telephonyManager?.signalStrength }.getOrNull() ?: latestSignalStrength
        } else {
            latestSignalStrength
        }
        val preferredTech = preferredCellularTechnologyForLabel(networkTypeLabel)
        return extractCellularSignalPercent(
            signalStrength = currentSignal,
            bars = bars,
            preferredTechnology = preferredTech,
        )
    }

    private fun readOperatorName(): String {
        val tm = telephonyManager ?: return ""
        val networkOp = runCatching { tm.networkOperatorName?.trim() }.getOrNull().orEmpty()
        if (networkOp.isNotEmpty()) return networkOp
        return runCatching { tm.simOperatorName?.trim() }.getOrNull().orEmpty()
    }

    private fun handleServiceStateChanged(serviceState: ServiceState?) {
        latestServiceState = serviceState
        if (
            serviceState != null &&
            extractServiceStateSnapshot(serviceState).registrationStatus == CellularRegistrationStatus.OUT_OF_SERVICE
        ) {
            latestDisplayNetworkType = TelephonyManager.NETWORK_TYPE_UNKNOWN
            latestDisplayOverrideType = TelephonyManager.NETWORK_TYPE_UNKNOWN
            latestDataConnectionNetworkType = TelephonyManager.NETWORK_TYPE_UNKNOWN
        }
    }

    private fun readEffectiveServiceState(tm: TelephonyManager?): ServiceState? {
        if (tm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val polled = runCatching { tm.serviceState }.getOrNull()
            if (polled != null && polled != lastPolledServiceState) {
                lastPolledServiceState = polled
                handleServiceStateChanged(polled)
            }
        }
        return latestServiceState
    }

    private fun readMobileNetworkType(): String = readMobileNetworkState().second

    private fun readMobileNetworkState(): Pair<CellularServiceStateSnapshot, String> {
        val tm = telephonyManager
        val effectiveServiceState = readEffectiveServiceState(tm)
        val serviceStateSnapshot = extractServiceStateSnapshot(effectiveServiceState)

        val hasSnapshotTech = firstKnownTelephonyType(
            serviceStateSnapshot.dataNetworkType,
            serviceStateSnapshot.voiceNetworkType,
            serviceStateSnapshot.fallbackNetworkType,
        ) != TelephonyManager.NETWORK_TYPE_UNKNOWN
        val canReadTelephonyType = hasReadPhoneStateOrBasic() ||
            Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            !hasSnapshotTech
        var tmDataType = TelephonyManager.NETWORK_TYPE_UNKNOWN
        var tmVoiceType = TelephonyManager.NETWORK_TYPE_UNKNOWN
        if (tm != null && canReadTelephonyType) {
            tmDataType = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    tm.dataNetworkType
                } else {
                    @Suppress("DEPRECATION")
                    tm.networkType
                }
            }.getOrDefault(TelephonyManager.NETWORK_TYPE_UNKNOWN)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                tmVoiceType = runCatching { tm.voiceNetworkType }
                    .getOrDefault(TelephonyManager.NETWORK_TYPE_UNKNOWN)
            }
        }

        val isDataDisconnected = tm != null && runCatching {
            tm.dataState == TelephonyManager.DATA_DISCONNECTED
        }.getOrDefault(false)
        var cmMobileConnected = false
        var cmMobileType = TelephonyManager.NETWORK_TYPE_UNKNOWN
        val cm = connectivityManager
        if (!isDataDisconnected && cm != null && hasPermission(Manifest.permission.ACCESS_NETWORK_STATE)) {
            @Suppress("DEPRECATION")
            val mobileInfo = runCatching {
                cm.getNetworkInfo(ConnectivityManager.TYPE_MOBILE)
            }.getOrNull()
            if (mobileInfo != null && mobileInfo.isConnectedOrConnecting) {
                cmMobileConnected = true
                cmMobileType = mobileInfo.subtype
            }
        }

        val networkType = resolveMobileNetworkType(
            serviceStateSnapshot = serviceStateSnapshot,
            displayNetworkType = latestDisplayNetworkType,
            displayOverrideNetworkType = latestDisplayOverrideType,
            tmDataNetworkType = tmDataType,
            tmVoiceNetworkType = tmVoiceType,
            dataConnectionNetworkType = latestDataConnectionNetworkType,
            cmMobileConnected = cmMobileConnected,
            cmMobileNetworkType = cmMobileType,
        )
        return serviceStateSnapshot to networkType
    }

    private fun mapOverrideNetworkType(overrideType: Int): String =
        mapOverrideTelephonyNetworkType(overrideType)

    private fun mapTelephonyType(type: Int): String =
        mapTelephonyNetworkType(type)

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

        if (isWifiForceDisconnected && !isConnectedOnWifi && rssiOverride == null) {
            return false to 0
        }
        if (isConnectedOnWifi) {
            isWifiForceDisconnected = false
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
        val hasNetwork = isConnectedOnWifi ||
            (!isWifiForceDisconnected && wifiInfo != null && wifiInfo.networkId != -1)
        if (!hasNetwork || rssi <= -127) return false to 0

        return true to wifiPercentFromRssi(rssi)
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
            onServiceChanged: (ServiceState) -> Unit,
        ): TelephonyCallback = FullCallback(
            onSignalChanged = onSignalChanged,
            onDataTypeChanged = onDataTypeChanged,
            onDisplayChanged = onDisplayChanged,
            onServiceChanged = onServiceChanged,
        )

        fun createSignalAndService(
            onSignalChanged: (SignalStrength) -> Unit,
            onServiceChanged: (ServiceState) -> Unit,
        ): TelephonyCallback = SignalAndServiceCallback(
            onSignalChanged = onSignalChanged,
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
            private val onServiceChanged: (ServiceState) -> Unit,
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
                onServiceChanged(serviceState)
            }
        }

        private class SignalAndServiceCallback(
            private val onSignalChanged: (SignalStrength) -> Unit,
            private val onServiceChanged: (ServiceState) -> Unit,
        ) : TelephonyCallback(),
            TelephonyCallback.SignalStrengthsListener,
            TelephonyCallback.ServiceStateListener {

            override fun onSignalStrengthsChanged(signalStrength: SignalStrength) {
                onSignalChanged(signalStrength)
            }

            override fun onServiceStateChanged(serviceState: ServiceState) {
                onServiceChanged(serviceState)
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
        const val ACTIVE_POLL_INTERVAL_MS = 500L
    }
}

internal enum class CellularRegistrationStatus {
    IN_SERVICE,
    OUT_OF_SERVICE,
    UNKNOWN,
}

internal data class CellularServiceStateSnapshot(
    val registrationStatus: CellularRegistrationStatus,
    val dataNetworkType: Int = TelephonyManager.NETWORK_TYPE_UNKNOWN,
    val voiceNetworkType: Int = TelephonyManager.NETWORK_TYPE_UNKNOWN,
    val fallbackNetworkType: Int = TelephonyManager.NETWORK_TYPE_UNKNOWN,
    val hasWwanRegistrationInfo: Boolean = false,
)

private const val DOMAIN_CS_COMPAT = 1
private const val DOMAIN_PS_COMPAT = 2
private const val TRANSPORT_TYPE_WWAN_COMPAT = 1

internal fun extractServiceStateSnapshot(serviceState: ServiceState?): CellularServiceStateSnapshot {
    if (serviceState == null) {
        return CellularServiceStateSnapshot(registrationStatus = CellularRegistrationStatus.UNKNOWN)
    }
    val voiceInService = serviceState.state == ServiceState.STATE_IN_SERVICE
    val rawToString by lazy(LazyThreadSafetyMode.NONE) {
        runCatching { serviceState.toString() }.getOrNull().orEmpty()
    }
    val dataRegState = readServiceStateIntMethod(serviceState, "getDataRegState")
        ?: parseDataRegStateFromToString(rawToString)
    val dataInService = dataRegState == ServiceState.STATE_IN_SERVICE

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val wwanInfos = runCatching {
            serviceState.networkRegistrationInfoList.filter {
                it.transportType == AccessNetworkConstants.TRANSPORT_TYPE_WWAN
            }
        }.getOrNull().orEmpty()
        if (wwanInfos.isNotEmpty()) {
            val registered = wwanInfos.filter { it.isRegistered }
            val dataTech = registered.firstOrNull {
                (it.domain and NetworkRegistrationInfo.DOMAIN_PS) != 0 &&
                    mapTelephonyNetworkType(it.accessNetworkTechnology).isNotEmpty()
            }?.accessNetworkTechnology ?: TelephonyManager.NETWORK_TYPE_UNKNOWN
            val voiceTech = registered.firstOrNull {
                (it.domain and NetworkRegistrationInfo.DOMAIN_CS) != 0 &&
                    mapTelephonyNetworkType(it.accessNetworkTechnology).isNotEmpty()
            }?.accessNetworkTechnology ?: TelephonyManager.NETWORK_TYPE_UNKNOWN
            val fallbackTech = registered.firstOrNull {
                mapTelephonyNetworkType(it.accessNetworkTechnology).isNotEmpty()
            }?.accessNetworkTechnology ?: TelephonyManager.NETWORK_TYPE_UNKNOWN
            val isInService = registered.isNotEmpty() || voiceInService || dataInService
            if (!isInService || firstKnownTelephonyType(dataTech, voiceTech, fallbackTech) != TelephonyManager.NETWORK_TYPE_UNKNOWN) {
                return CellularServiceStateSnapshot(
                    registrationStatus = if (isInService) {
                        CellularRegistrationStatus.IN_SERVICE
                    } else {
                        CellularRegistrationStatus.OUT_OF_SERVICE
                    },
                    dataNetworkType = dataTech,
                    voiceNetworkType = voiceTech,
                    fallbackNetworkType = fallbackTech,
                    hasWwanRegistrationInfo = true,
                )
            }
        }
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val compatSnapshot = extractLegacyNetworkRegistrationSnapshot(
            serviceState = serviceState,
            voiceInService = voiceInService,
            dataInService = dataInService,
        )
        if (compatSnapshot != null) {
            return compatSnapshot
        }
    }

    val rilDataTech = readServiceStateIntMethod(serviceState, "getRilDataRadioTechnology")
        ?.let(::rilRadioTechnologyToTelephonyNetworkType)
        ?: TelephonyManager.NETWORK_TYPE_UNKNOWN
    val rilVoiceTech = readServiceStateIntMethod(serviceState, "getRilVoiceRadioTechnology")
        ?.let(::rilRadioTechnologyToTelephonyNetworkType)
        ?: TelephonyManager.NETWORK_TYPE_UNKNOWN
    val directDataTech = readServiceStateIntMethod(serviceState, "getDataNetworkType")
        ?: TelephonyManager.NETWORK_TYPE_UNKNOWN
    val directVoiceTech = readServiceStateIntMethod(serviceState, "getVoiceNetworkType")
        ?: TelephonyManager.NETWORK_TYPE_UNKNOWN

    val isDataRegisteredOrAssumed = dataInService || (dataRegState == null && voiceInService)
    var resolvedDataTech = if (isDataRegisteredOrAssumed) {
        firstKnownTelephonyType(rilDataTech, directDataTech)
    } else {
        TelephonyManager.NETWORK_TYPE_UNKNOWN
    }
    var resolvedVoiceTech = if (voiceInService) {
        firstKnownTelephonyType(rilVoiceTech, directVoiceTech)
    } else {
        TelephonyManager.NETWORK_TYPE_UNKNOWN
    }
    var isInService = voiceInService || dataInService
    var resolvedFallbackTech = if (isInService) {
        firstKnownTelephonyType(resolvedDataTech, resolvedVoiceTech)
    } else {
        TelephonyManager.NETWORK_TYPE_UNKNOWN
    }
    var hasWwanInfo = false

    if (firstKnownTelephonyType(resolvedDataTech, resolvedVoiceTech, resolvedFallbackTech) == TelephonyManager.NETWORK_TYPE_UNKNOWN) {
        val parsed = parseServiceStateToStringSnapshot(
            serviceStateString = rawToString,
            voiceInService = voiceInService,
            dataInService = isDataRegisteredOrAssumed,
        )
        if (parsed != null) {
            if (resolvedDataTech == TelephonyManager.NETWORK_TYPE_UNKNOWN) {
                resolvedDataTech = parsed.dataNetworkType
            }
            if (resolvedVoiceTech == TelephonyManager.NETWORK_TYPE_UNKNOWN) {
                resolvedVoiceTech = parsed.voiceNetworkType
            }
            if (parsed.registrationStatus == CellularRegistrationStatus.IN_SERVICE) {
                isInService = true
            }
            resolvedFallbackTech = firstKnownTelephonyType(
                resolvedDataTech,
                resolvedVoiceTech,
                parsed.fallbackNetworkType,
            )
            hasWwanInfo = parsed.hasWwanRegistrationInfo
        }
    }

    return CellularServiceStateSnapshot(
        registrationStatus = if (isInService) {
            CellularRegistrationStatus.IN_SERVICE
        } else {
            CellularRegistrationStatus.OUT_OF_SERVICE
        },
        dataNetworkType = resolvedDataTech,
        voiceNetworkType = resolvedVoiceTech,
        fallbackNetworkType = resolvedFallbackTech,
        hasWwanRegistrationInfo = hasWwanInfo,
    )
}

private fun extractLegacyNetworkRegistrationSnapshot(
    serviceState: ServiceState,
    voiceInService: Boolean,
    dataInService: Boolean,
): CellularServiceStateSnapshot? {
    val wwanInfos = ArrayList<Any>()
    val listResult = runCatching {
        @Suppress("UNCHECKED_CAST")
        ServiceState::class.java.getMethod("getNetworkRegistrationInfoList").invoke(serviceState) as? List<*>
    }.getOrNull()
    if (listResult != null) {
        for (item in listResult) {
            if (item != null && readIntMethod(item, "getTransportType") == TRANSPORT_TYPE_WWAN_COMPAT) {
                wwanInfos.add(item)
            }
        }
    }
    if (wwanInfos.isEmpty()) {
        val regByDomainMethod = runCatching {
            ServiceState::class.java.getMethod(
                "getNetworkRegistrationInfo",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
            )
        }.getOrNull()
        if (regByDomainMethod != null) {
            runCatching { regByDomainMethod.invoke(serviceState, DOMAIN_PS_COMPAT, TRANSPORT_TYPE_WWAN_COMPAT) }
                .getOrNull()?.let(wwanInfos::add)
            runCatching { regByDomainMethod.invoke(serviceState, DOMAIN_CS_COMPAT, TRANSPORT_TYPE_WWAN_COMPAT) }
                .getOrNull()?.let(wwanInfos::add)
        }
    }
    if (wwanInfos.isEmpty()) return null

    var anyRegistered = false
    var dataTech = TelephonyManager.NETWORK_TYPE_UNKNOWN
    var voiceTech = TelephonyManager.NETWORK_TYPE_UNKNOWN
    var fallbackTech = TelephonyManager.NETWORK_TYPE_UNKNOWN
    for (info in wwanInfos) {
        val isRegistered = readBooleanMethod(info, "isRegistered") ?: false
        if (!isRegistered) continue
        anyRegistered = true
        val domain = readIntMethod(info, "getDomain") ?: 0
        val rawTech = readIntMethod(info, "getAccessNetworkTechnology") ?: TelephonyManager.NETWORK_TYPE_UNKNOWN
        if (mapTelephonyNetworkType(rawTech).isEmpty()) continue
        if ((domain and DOMAIN_PS_COMPAT) != 0 && dataTech == TelephonyManager.NETWORK_TYPE_UNKNOWN) {
            dataTech = rawTech
        }
        if ((domain and DOMAIN_CS_COMPAT) != 0 && voiceTech == TelephonyManager.NETWORK_TYPE_UNKNOWN) {
            voiceTech = rawTech
        }
        if (fallbackTech == TelephonyManager.NETWORK_TYPE_UNKNOWN) {
            fallbackTech = rawTech
        }
    }

    val isInService = anyRegistered || voiceInService || dataInService
    if (isInService && firstKnownTelephonyType(dataTech, voiceTech, fallbackTech) == TelephonyManager.NETWORK_TYPE_UNKNOWN) {
        return null
    }
    return CellularServiceStateSnapshot(
        registrationStatus = if (isInService) {
            CellularRegistrationStatus.IN_SERVICE
        } else {
            CellularRegistrationStatus.OUT_OF_SERVICE
        },
        dataNetworkType = dataTech,
        voiceNetworkType = voiceTech,
        fallbackNetworkType = fallbackTech,
        hasWwanRegistrationInfo = true,
    )
}

private fun readServiceStateIntMethod(serviceState: ServiceState, methodName: String): Int? =
    readIntMethod(serviceState, methodName)

private fun readIntMethod(target: Any, methodName: String): Int? = runCatching {
    target.javaClass.getMethod(methodName).invoke(target) as? Int
}.getOrNull()

private fun readBooleanMethod(target: Any, methodName: String): Boolean? = runCatching {
    target.javaClass.getMethod(methodName).invoke(target) as? Boolean
}.getOrNull()

private val DATA_REG_STATE_REGEX = Regex("""mDataRegState=(\d+)""")
private val RIL_DATA_TECH_REGEX = Regex("""getRilDataRadioTechnology=(\d+)""")
private val RIL_VOICE_TECH_REGEX = Regex("""getRilVoiceRadioTechnology=(\d+)""")
private val NR_INFO_BLOCK_REGEX = Regex("""NetworkRegistrationInfo\{([^}]*)\}""")
private val NR_TRANSPORT_REGEX = Regex("""transportType=(WWAN|\d+)""")
private val NR_DOMAIN_REGEX = Regex("""domain=([A-Z_|]+|\d+)""")
private val NR_REG_STATE_REGEX = Regex("""(?:registrationState|regState)=([A-Z0-9_]+)""")
private val NR_TECH_REGEX = Regex("""accessNetworkTechnology=([A-Za-z0-9_+-]+)""")

internal fun parseDataRegStateFromToString(serviceStateString: String): Int? {
    if (serviceStateString.isBlank()) return null
    return DATA_REG_STATE_REGEX.find(serviceStateString)?.groupValues?.getOrNull(1)?.toIntOrNull()
}

internal fun parseServiceStateToStringSnapshot(
    serviceStateString: String,
    voiceInService: Boolean,
    dataInService: Boolean,
): CellularServiceStateSnapshot? {
    if (serviceStateString.isBlank()) return null

    var anyRegisteredWwan = false
    var infoDataTech = TelephonyManager.NETWORK_TYPE_UNKNOWN
    var infoVoiceTech = TelephonyManager.NETWORK_TYPE_UNKNOWN
    var infoFallbackTech = TelephonyManager.NETWORK_TYPE_UNKNOWN

    for (match in NR_INFO_BLOCK_REGEX.findAll(serviceStateString)) {
        val block = match.groupValues[1]
        val transport = NR_TRANSPORT_REGEX.find(block)?.groupValues?.getOrNull(1)
        if (transport != "WWAN" && transport != TRANSPORT_TYPE_WWAN_COMPAT.toString()) continue
        val regState = NR_REG_STATE_REGEX.find(block)?.groupValues?.getOrNull(1).orEmpty()
        if (regState != "HOME" && regState != "ROAMING") continue
        anyRegisteredWwan = true

        val techToken = NR_TECH_REGEX.find(block)?.groupValues?.getOrNull(1)
        val parsedTech = telephonyNetworkTypeFromNameOrCode(techToken)
        if (mapTelephonyNetworkType(parsedTech).isEmpty()) continue

        val domain = NR_DOMAIN_REGEX.find(block)?.groupValues?.getOrNull(1).orEmpty()
        val isPs = domain.contains("PS") || (domain.toIntOrNull()?.let { (it and DOMAIN_PS_COMPAT) != 0 } == true)
        val isCs = domain.contains("CS") || (domain.toIntOrNull()?.let { (it and DOMAIN_CS_COMPAT) != 0 } == true)
        if (isPs && infoDataTech == TelephonyManager.NETWORK_TYPE_UNKNOWN) {
            infoDataTech = parsedTech
        }
        if (isCs && infoVoiceTech == TelephonyManager.NETWORK_TYPE_UNKNOWN) {
            infoVoiceTech = parsedTech
        }
        if (infoFallbackTech == TelephonyManager.NETWORK_TYPE_UNKNOWN) {
            infoFallbackTech = parsedTech
        }
    }

    val rilDataTech = if (dataInService || anyRegisteredWwan) {
        RIL_DATA_TECH_REGEX.find(serviceStateString)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?.let(::rilRadioTechnologyToTelephonyNetworkType)
            ?: TelephonyManager.NETWORK_TYPE_UNKNOWN
    } else {
        TelephonyManager.NETWORK_TYPE_UNKNOWN
    }
    val rilVoiceTech = if (voiceInService || anyRegisteredWwan) {
        RIL_VOICE_TECH_REGEX.find(serviceStateString)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?.let(::rilRadioTechnologyToTelephonyNetworkType)
            ?: TelephonyManager.NETWORK_TYPE_UNKNOWN
    } else {
        TelephonyManager.NETWORK_TYPE_UNKNOWN
    }

    val resolvedData = firstKnownTelephonyType(infoDataTech, rilDataTech)
    val resolvedVoice = firstKnownTelephonyType(infoVoiceTech, rilVoiceTech)
    val isInService = anyRegisteredWwan || voiceInService || dataInService
    val resolvedFallback = if (isInService) {
        firstKnownTelephonyType(resolvedData, resolvedVoice, infoFallbackTech)
    } else {
        TelephonyManager.NETWORK_TYPE_UNKNOWN
    }

    if (!isInService && !anyRegisteredWwan) return null
    if (resolvedFallback == TelephonyManager.NETWORK_TYPE_UNKNOWN && !anyRegisteredWwan) return null

    return CellularServiceStateSnapshot(
        registrationStatus = if (isInService) {
            CellularRegistrationStatus.IN_SERVICE
        } else {
            CellularRegistrationStatus.OUT_OF_SERVICE
        },
        dataNetworkType = resolvedData,
        voiceNetworkType = resolvedVoice,
        fallbackNetworkType = resolvedFallback,
        hasWwanRegistrationInfo = anyRegisteredWwan,
    )
}

internal fun telephonyNetworkTypeFromNameOrCode(token: String?): Int {
    val clean = token?.trim()?.uppercase(Locale.US).orEmpty()
    if (clean.isEmpty()) return TelephonyManager.NETWORK_TYPE_UNKNOWN
    clean.toIntOrNull()?.let { return it }
    return when (clean) {
        "NR", "NR_SA", "5G" -> 20
        "LTE_CA", "LTE-CA", "LTE+" -> 19
        "LTE" -> TelephonyManager.NETWORK_TYPE_LTE
        "HSPAP", "HSPA+" -> TelephonyManager.NETWORK_TYPE_HSPAP
        "HSDPA" -> TelephonyManager.NETWORK_TYPE_HSDPA
        "HSUPA" -> TelephonyManager.NETWORK_TYPE_HSUPA
        "HSPA" -> TelephonyManager.NETWORK_TYPE_HSPA
        "UMTS" -> TelephonyManager.NETWORK_TYPE_UMTS
        "TD_SCDMA", "TDSCDMA" -> 17
        "EVDO_0" -> TelephonyManager.NETWORK_TYPE_EVDO_0
        "EVDO_A" -> TelephonyManager.NETWORK_TYPE_EVDO_A
        "EVDO_B" -> TelephonyManager.NETWORK_TYPE_EVDO_B
        "EHRPD" -> TelephonyManager.NETWORK_TYPE_EHRPD
        "GSM" -> 16
        "EDGE" -> TelephonyManager.NETWORK_TYPE_EDGE
        "GPRS" -> TelephonyManager.NETWORK_TYPE_GPRS
        "CDMA" -> TelephonyManager.NETWORK_TYPE_CDMA
        "1XRTT", "CDMA2000_1XRTT" -> TelephonyManager.NETWORK_TYPE_1xRTT
        "IDEN" -> TelephonyManager.NETWORK_TYPE_IDEN
        else -> TelephonyManager.NETWORK_TYPE_UNKNOWN
    }
}

internal fun rilRadioTechnologyToTelephonyNetworkType(rilRadioTechnology: Int): Int {
    return when (rilRadioTechnology) {
        1 -> TelephonyManager.NETWORK_TYPE_GPRS
        2 -> TelephonyManager.NETWORK_TYPE_EDGE
        3 -> TelephonyManager.NETWORK_TYPE_UMTS
        4, 5 -> TelephonyManager.NETWORK_TYPE_CDMA // IS95A / IS95B
        6 -> TelephonyManager.NETWORK_TYPE_1xRTT
        7 -> TelephonyManager.NETWORK_TYPE_EVDO_0
        8 -> TelephonyManager.NETWORK_TYPE_EVDO_A
        9 -> TelephonyManager.NETWORK_TYPE_HSDPA
        10 -> TelephonyManager.NETWORK_TYPE_HSUPA
        11 -> TelephonyManager.NETWORK_TYPE_HSPA
        12 -> TelephonyManager.NETWORK_TYPE_EVDO_B
        13 -> TelephonyManager.NETWORK_TYPE_EHRPD
        14 -> TelephonyManager.NETWORK_TYPE_LTE
        15 -> TelephonyManager.NETWORK_TYPE_HSPAP
        16 -> 16 // TelephonyManager.NETWORK_TYPE_GSM
        17 -> 17 // TelephonyManager.NETWORK_TYPE_TD_SCDMA
        18 -> 18 // TelephonyManager.NETWORK_TYPE_IWLAN
        19 -> 19 // TelephonyManager.NETWORK_TYPE_LTE_CA
        20 -> 20 // TelephonyManager.NETWORK_TYPE_NR
        else -> TelephonyManager.NETWORK_TYPE_UNKNOWN
    }
}

internal fun resolveMobileNetworkType(
    serviceStateSnapshot: CellularServiceStateSnapshot,
    displayNetworkType: Int = TelephonyManager.NETWORK_TYPE_UNKNOWN,
    displayOverrideNetworkType: Int = TelephonyManager.NETWORK_TYPE_UNKNOWN,
    tmDataNetworkType: Int = TelephonyManager.NETWORK_TYPE_UNKNOWN,
    tmVoiceNetworkType: Int = TelephonyManager.NETWORK_TYPE_UNKNOWN,
    dataConnectionNetworkType: Int = TelephonyManager.NETWORK_TYPE_UNKNOWN,
    cmMobileConnected: Boolean = false,
    cmMobileNetworkType: Int = TelephonyManager.NETWORK_TYPE_UNKNOWN,
): String {
    if (serviceStateSnapshot.registrationStatus == CellularRegistrationStatus.OUT_OF_SERVICE) {
        return ""
    }

    val overrideLabel = mapOverrideTelephonyNetworkType(displayOverrideNetworkType)
    if (overrideLabel.isNotEmpty()) {
        val underlyingTech = firstKnownTelephonyType(
            serviceStateSnapshot.dataNetworkType,
            displayNetworkType,
            tmDataNetworkType,
            serviceStateSnapshot.fallbackNetworkType,
            serviceStateSnapshot.voiceNetworkType,
            tmVoiceNetworkType,
        )
        if (underlyingTech == TelephonyManager.NETWORK_TYPE_UNKNOWN || isLteOrNrNetworkType(underlyingTech)) {
            return overrideLabel
        }
    }

    val resolvedTech = firstKnownTelephonyType(
        serviceStateSnapshot.dataNetworkType,
        displayNetworkType,
        serviceStateSnapshot.voiceNetworkType,
        serviceStateSnapshot.fallbackNetworkType,
        tmDataNetworkType,
        tmVoiceNetworkType,
        dataConnectionNetworkType,
        if (cmMobileConnected) cmMobileNetworkType else TelephonyManager.NETWORK_TYPE_UNKNOWN,
    )
    return mapTelephonyNetworkType(resolvedTech)
}

private fun firstKnownTelephonyType(vararg candidates: Int): Int {
    for (candidate in candidates) {
        if (mapTelephonyNetworkType(candidate).isNotEmpty()) {
            return candidate
        }
    }
    return TelephonyManager.NETWORK_TYPE_UNKNOWN
}

private fun isLteOrNrNetworkType(type: Int): Boolean =
    type == TelephonyManager.NETWORK_TYPE_LTE || type == 19 || type == 20

internal fun mapOverrideTelephonyNetworkType(overrideType: Int): String {
    return when (overrideType) {
        3, // TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_NSA
        4, // OVERRIDE_NETWORK_TYPE_NR_NSA_MMWAVE
        5 -> "5G" // OVERRIDE_NETWORK_TYPE_NR_ADVANCED
        2 -> "4G+" // OVERRIDE_NETWORK_TYPE_LTE_ADVANCED_PRO
        1 -> "4G+" // OVERRIDE_NETWORK_TYPE_LTE_CA
        else -> ""
    }
}

internal fun mapTelephonyNetworkType(type: Int): String {
    return when (type) {
        20 -> "5G" // TelephonyManager.NETWORK_TYPE_NR
        TelephonyManager.NETWORK_TYPE_LTE,
        19 -> "4G" // TelephonyManager.NETWORK_TYPE_LTE_CA (LTE-A)
        TelephonyManager.NETWORK_TYPE_HSPAP, // HSPA+
        TelephonyManager.NETWORK_TYPE_HSDPA,
        TelephonyManager.NETWORK_TYPE_HSUPA,
        TelephonyManager.NETWORK_TYPE_HSPA,
        TelephonyManager.NETWORK_TYPE_UMTS,
        17, // TelephonyManager.NETWORK_TYPE_TD_SCDMA
        TelephonyManager.NETWORK_TYPE_EVDO_0,
        TelephonyManager.NETWORK_TYPE_EVDO_A,
        TelephonyManager.NETWORK_TYPE_EVDO_B,
        TelephonyManager.NETWORK_TYPE_EHRPD -> "3G"
        16, // TelephonyManager.NETWORK_TYPE_GSM
        TelephonyManager.NETWORK_TYPE_EDGE,
        TelephonyManager.NETWORK_TYPE_GPRS,
        TelephonyManager.NETWORK_TYPE_CDMA,
        TelephonyManager.NETWORK_TYPE_1xRTT,
        TelephonyManager.NETWORK_TYPE_IDEN -> "2G"
        else -> ""
    }
}

internal const val WIFI_MIN_RSSI_DBM = -100
internal const val WIFI_MAX_RSSI_DBM = -50

internal fun wifiPercentFromRssi(rssi: Int): Int {
    if (rssi <= -127) return 0
    return (((rssi - WIFI_MIN_RSSI_DBM) * 100f) / (WIFI_MAX_RSSI_DBM - WIFI_MIN_RSSI_DBM))
        .roundToInt()
        .coerceIn(0, 100)
}

internal enum class CellularSignalTechnology(
    val minDbm: Int,
    val maxDbm: Int,
) {
    NR(minDbm = -140, maxDbm = -44),
    LTE(minDbm = -140, maxDbm = -44),
    WCDMA(minDbm = -120, maxDbm = -24),
    GSM(minDbm = -113, maxDbm = -51),
}

internal data class CellularDbmCandidate(
    val technology: CellularSignalTechnology,
    val dbm: Int,
)

internal fun preferredCellularTechnologyForLabel(networkTypeLabel: String): CellularSignalTechnology? {
    return when (networkTypeLabel) {
        "5G" -> CellularSignalTechnology.NR
        "4G+", "4G" -> CellularSignalTechnology.LTE
        "3G", "H+" -> CellularSignalTechnology.WCDMA
        "2G" -> CellularSignalTechnology.GSM
        else -> null
    }
}

internal fun cellularPercentFromDbm(
    dbm: Int,
    technology: CellularSignalTechnology,
): Int? {
    if (dbm == Int.MAX_VALUE || dbm == Int.MIN_VALUE || dbm >= 0) {
        return null
    }
    return (((dbm - technology.minDbm) * 100f) / (technology.maxDbm - technology.minDbm))
        .roundToInt()
        .coerceIn(0, 100)
}

internal fun resolveCellularSignalPercent(
    candidates: List<CellularDbmCandidate>,
    bars: Int,
    preferredTechnology: CellularSignalTechnology? = null,
): Int {
    val orderedCandidates = if (preferredTechnology != null) {
        candidates.sortedBy { candidate ->
            if (candidate.technology == preferredTechnology) 0 else 1
        }
    } else {
        candidates
    }
    for (candidate in orderedCandidates) {
        val mapped = cellularPercentFromDbm(candidate.dbm, candidate.technology)
        if (mapped != null) return mapped
    }
    return bars.coerceIn(0, 4) * 25
}

@RequiresApi(Build.VERSION_CODES.Q)
internal fun extractCellularDbmCandidates(signalStrength: SignalStrength): List<CellularDbmCandidate> {
    val strengths = runCatching { signalStrength.cellSignalStrengths }.getOrNull().orEmpty()
    val candidates = ArrayList<CellularDbmCandidate>(strengths.size)
    for (strength in strengths) {
        val tech = when (strength) {
            is CellSignalStrengthNr -> CellularSignalTechnology.NR
            is CellSignalStrengthLte -> CellularSignalTechnology.LTE
            is CellSignalStrengthWcdma -> CellularSignalTechnology.WCDMA
            is CellSignalStrengthTdscdma -> CellularSignalTechnology.WCDMA
            is CellSignalStrengthGsm -> CellularSignalTechnology.GSM
            else -> null
        } ?: continue
        val dbm = runCatching { strength.dbm }.getOrDefault(CellInfo.UNAVAILABLE)
        if (dbm != CellInfo.UNAVAILABLE) {
            candidates.add(CellularDbmCandidate(technology = tech, dbm = dbm))
        }
    }
    return candidates
}

internal fun extractCellularSignalPercent(
    signalStrength: SignalStrength?,
    bars: Int,
    preferredTechnology: CellularSignalTechnology? = null,
): Int {
    val fallback = bars.coerceIn(0, 4) * 25
    if (signalStrength == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
        return fallback
    }
    val candidates = extractCellularDbmCandidates(signalStrength)
    return resolveCellularSignalPercent(
        candidates = candidates,
        bars = bars,
        preferredTechnology = preferredTechnology,
    )
}
