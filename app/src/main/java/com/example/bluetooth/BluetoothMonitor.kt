package com.example.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.data.BatteryTelemetry
import com.example.data.BluetoothDeviceState
import com.example.data.ConnectionStatus
import com.example.data.EarbudChannel
import com.example.data.PairedAudioDevice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

private data class CachedDeviceGroupBattery(
    var leftLevel: Int? = null,
    var rightLevel: Int? = null,
    var caseLevel: Int? = null,
    var overallLevel: Int? = null,
    var isLeftCharging: Boolean = false,
    var isRightCharging: Boolean = false,
    var isCaseCharging: Boolean = false,
    var isCaseLastSeen: Boolean = false,
    var source: String = "Waiting for telemetry",
    val slotByMac: MutableMap<String, EarbudChannel> = mutableMapOf(),
    var lastHfpLevelByMac: MutableMap<String, Int> = mutableMapOf(),
    var lastHfpTimestampByMac: MutableMap<String, Long> = mutableMapOf()
)

class BluetoothMonitor(
    private val context: Context,
    private val batteryParsers: List<BatteryTelemetryParser> = listOf(
        AndroidMetadataBatteryParser(),
        StandardHfpBatteryParser()
    ),
    private val onCaseBatteryObserved: ((deviceKey: String, level: Int) -> Unit)? = null
) {

    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter

    private val bleBatteryScanner = BleBatteryScanner(
        context = context,
        adapter = bluetoothAdapter,
        onReadingDetected = { reading ->
            handleBleReading(reading)
        }
    )

    private val _state = MutableStateFlow(BluetoothDeviceState())
    val state: StateFlow<BluetoothDeviceState> = _state.asStateFlow()

    private var a2dpProxy: BluetoothA2dp? = null
    private var headsetProxy: BluetoothHeadset? = null
    private var preferredAddress: String = ""
    private val vendorBatteryByAddress = mutableMapOf<String, Int>()
    private val groupBatteryCache = mutableMapOf<String, CachedDeviceGroupBattery>()
    private var persistedCaseCache: Map<String, Int> = emptyMap()
    private var isRegistered = false

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            when (profile) {
                BluetoothProfile.A2DP -> a2dpProxy = proxy as? BluetoothA2dp
                BluetoothProfile.HEADSET -> headsetProxy = proxy as? BluetoothHeadset
            }
            refreshState()
        }

        override fun onServiceDisconnected(profile: Int) {
            when (profile) {
                BluetoothProfile.A2DP -> a2dpProxy = null
                BluetoothProfile.HEADSET -> headsetProxy = null
            }
            refreshState()
        }
    }

    private val bluetoothReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            when (action) {
                ACTION_BATTERY_LEVEL_CHANGED -> {
                    val device = extractDevice(intent)
                    val level = intent.getIntExtra(EXTRA_BATTERY_LEVEL, -1)
                    if (device != null && level in 0..100) {
                        vendorBatteryByAddress[device.address] = level
                        recordHfpSequentialReading(device, level, "HFP Battery Event")
                    }
                    refreshState()
                }
                BluetoothHeadset.ACTION_VENDOR_SPECIFIC_HEADSET_EVENT -> {
                    val device = extractDevice(intent)
                    val cmd = intent.getStringExtra(BluetoothHeadset.EXTRA_VENDOR_SPECIFIC_HEADSET_EVENT_CMD)
                    @Suppress("DEPRECATION")
                    val args = intent.getSerializableExtra(BluetoothHeadset.EXTRA_VENDOR_SPECIFIC_HEADSET_EVENT_ARGS) as? Array<*>
                    VendorAtEventParser.parseBatteryPercentage(cmd, args)?.let { battery ->
                        if (device != null) {
                            vendorBatteryByAddress[device.address] = battery
                            recordHfpSequentialReading(device, battery, "Vendor AT (+IPHONEACCEV)")
                        }
                    }
                    refreshState()
                }
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    val device = extractDevice(intent)
                    if (device != null) {
                        vendorBatteryByAddress.remove(device.address)
                    }
                    refreshState()
                }
                ACTION_METADATA_CHANGED,
                BluetoothDevice.ACTION_ACL_CONNECTED,
                BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED,
                BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED,
                BluetoothAdapter.ACTION_STATE_CHANGED -> refreshState()
            }
        }
    }

    fun startMonitoring() {
        if (!isRegistered) {
            val filter = IntentFilter().apply {
                addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
                addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
                addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED)
                addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
                addAction(ACTION_BATTERY_LEVEL_CHANGED)
                addAction(ACTION_METADATA_CHANGED)
                addAction(BluetoothHeadset.ACTION_VENDOR_SPECIFIC_HEADSET_EVENT)
            }
            ContextCompat.registerReceiver(
                context,
                bluetoothReceiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED
            )
            isRegistered = true
        }
        bluetoothAdapter?.getProfileProxy(context, profileListener, BluetoothProfile.A2DP)
        bluetoothAdapter?.getProfileProxy(context, profileListener, BluetoothProfile.HEADSET)
        bleBatteryScanner.startScanning()
        refreshState()
    }

    fun stopMonitoring() {
        if (isRegistered) {
            runCatching { context.unregisterReceiver(bluetoothReceiver) }
            isRegistered = false
        }
        bleBatteryScanner.stopScanning()
        a2dpProxy?.let { bluetoothAdapter?.closeProfileProxy(BluetoothProfile.A2DP, it) }
        headsetProxy?.let { bluetoothAdapter?.closeProfileProxy(BluetoothProfile.HEADSET, it) }
        a2dpProxy = null
        headsetProxy = null
    }

    fun setPreferredDeviceAddress(address: String) {
        preferredAddress = address
        refreshState()
    }

    fun updatePersistedCaseCache(cache: Map<String, Int>) {
        persistedCaseCache = cache
        refreshState()
    }

    fun hasBluetoothPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH) ==
                PackageManager.PERMISSION_GRANTED
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshState() {
        val adapter = bluetoothAdapter
        val hasPerm = hasBluetoothPermission()
        val btEnabled = adapter?.isEnabled == true

        if (!hasPerm || adapter == null) {
            bleBatteryScanner.stopScanning()
            _state.update {
                it.copy(
                    hasPermissions = hasPerm,
                    isBluetoothEnabled = btEnabled,
                    status = ConnectionStatus.DISCONNECTED,
                    codecInfo = if (!hasPerm) "Permission needed" else "Bluetooth unavailable"
                )
            }
            return
        }

        if (btEnabled) {
            bleBatteryScanner.startScanning()
        } else {
            bleBatteryScanner.stopScanning()
        }

        val connectedA2dp = runCatching { a2dpProxy?.connectedDevices.orEmpty() }.getOrDefault(emptyList())
        val connectedHfp = runCatching { headsetProxy?.connectedDevices.orEmpty() }.getOrDefault(emptyList())
        val connectedAll = (connectedA2dp + connectedHfp).distinctBy { it.address }
        val connectedAddresses = connectedAll.map { it.address }.toSet()

        if (connectedAll.isEmpty()) {
            // Clear transient active bud readings when completely disconnected while preserving case cache
            groupBatteryCache.values.forEach { cache ->
                cache.leftLevel = null
                cache.rightLevel = null
                cache.overallLevel = null
                cache.isLeftCharging = false
                cache.isRightCharging = false
                cache.isCaseCharging = false
                cache.slotByMac.clear()
                cache.lastHfpLevelByMac.clear()
                cache.lastHfpTimestampByMac.clear()
            }
        }

        val bonded = runCatching { adapter.bondedDevices.orEmpty() }.getOrDefault(emptySet())
        val pairedList = bonded.map { device ->
            PairedAudioDevice(
                name = resolveDeviceDisplayName(device),
                address = device.address,
                isConnected = device.address in connectedAddresses
            )
        }.sortedWith(
            compareByDescending<PairedAudioDevice> { it.isConnected }
                .thenBy { it.name.lowercase() }
        )

        val activeDevice = selectActiveDevice(connectedAll)
        val isDeviceConnected = activeDevice != null
        val activeName = activeDevice?.let { resolveDeviceDisplayName(it) } ?: ""

        if (activeDevice != null) {
            bleBatteryScanner.updateTargetDevice(activeName, activeDevice.address)
        } else {
            bleBatteryScanner.updateTargetDevice("", "")
        }

        val batteryTelemetry = if (activeDevice != null) {
            val groupMembers = connectedAll.filter {
                computeGroupKey(it) == computeGroupKey(activeDevice)
            }
            resolveGroupBatteryTelemetry(activeDevice, groupMembers)
        } else {
            BatteryTelemetry(source = "Waiting for connection")
        }

        val codecText = if (activeDevice != null) {
            readCodecLabel(activeDevice)
        } else if (!btEnabled) {
            "Bluetooth Off"
        } else {
            "Standby"
        }

        _state.value = BluetoothDeviceState(
            status = if (isDeviceConnected) ConnectionStatus.CONNECTED else ConnectionStatus.DISCONNECTED,
            deviceName = activeName,
            deviceAddress = activeDevice?.address ?: "",
            battery = batteryTelemetry,
            codecInfo = codecText,
            isBluetoothEnabled = btEnabled,
            hasPermissions = true,
            pairedDevices = pairedList
        )
    }

    @SuppressLint("MissingPermission")
    private fun handleBleReading(reading: BleBatteryReading) {
        val currentState = _state.value
        val activeAddr = currentState.deviceAddress
        val activeName = currentState.deviceName
        val key = if (activeAddr.isNotBlank()) {
            computeGroupKeyFromValues(activeName, activeAddr)
        } else if (reading.deviceName.isNotBlank()) {
            normalizeGroupName(reading.deviceName)
        } else {
            reading.deviceAddress
        }
        if (key.isBlank()) return

        val cache = groupBatteryCache.getOrPut(key) { CachedDeviceGroupBattery() }
        reading.leftLevel?.let { cache.leftLevel = it }
        reading.rightLevel?.let { cache.rightLevel = it }
        reading.caseLevel?.let { casePct ->
            cache.caseLevel = casePct
            cache.isCaseLastSeen = false
            onCaseBatteryObserved?.invoke(key, casePct)
        }
        cache.isLeftCharging = reading.isLeftCharging
        cache.isRightCharging = reading.isRightCharging
        cache.isCaseCharging = reading.isCaseCharging
        cache.source = reading.sourceLabel

        val avg = listOfNotNull(cache.leftLevel, cache.rightLevel)
            .takeIf { it.isNotEmpty() }
            ?.average()
            ?.toInt()
        if (avg != null) {
            cache.overallLevel = avg
        }
        refreshState()
    }

    @SuppressLint("MissingPermission")
    private fun recordHfpSequentialReading(
        device: BluetoothDevice,
        level: Int,
        sourceLabel: String
    ) {
        val key = computeGroupKey(device)
        val cache = groupBatteryCache.getOrPut(key) { CachedDeviceGroupBattery() }
        val address = device.address
        val displayName = resolveDeviceDisplayName(device)
        val now = System.currentTimeMillis()

        val nameHint = detectEarbudChannelHint(displayName)
        val assignedSlot = when {
            nameHint != null -> {
                cache.slotByMac[address] = nameHint
                nameHint
            }
            address in cache.slotByMac -> cache.slotByMac.getValue(address)
            cache.slotByMac.isEmpty() && cache.leftLevel == null -> {
                cache.slotByMac[address] = EarbudChannel.LEFT
                EarbudChannel.LEFT
            }
            address !in cache.slotByMac -> {
                val target = if (cache.leftLevel == null) EarbudChannel.LEFT else EarbudChannel.RIGHT
                cache.slotByMac[address] = target
                target
            }
            else -> EarbudChannel.LEFT
        }

        // Handle single-MAC dual-bud earbuds where second bud joins sequentially with a new HFP reading:
        val prevLevelForMac = cache.lastHfpLevelByMac[address]
        val prevTimeForMac = cache.lastHfpTimestampByMac[address] ?: 0L
        val isSingleMacSecondBudJoin = cache.slotByMac.size == 1 &&
            cache.leftLevel != null &&
            cache.rightLevel == null &&
            prevLevelForMac != null &&
            (level != prevLevelForMac || (now - prevTimeForMac) > 2500L)

        if (isSingleMacSecondBudJoin) {
            // Preserve Left bud reading and populate Right bud slot side-by-side
            cache.rightLevel = level
        } else {
            when (assignedSlot) {
                EarbudChannel.LEFT -> cache.leftLevel = level
                EarbudChannel.RIGHT -> cache.rightLevel = level
                EarbudChannel.ANY -> cache.leftLevel = level
            }
        }

        cache.lastHfpLevelByMac[address] = level
        cache.lastHfpTimestampByMac[address] = now
        cache.overallLevel = listOfNotNull(cache.leftLevel, cache.rightLevel)
            .takeIf { it.isNotEmpty() }
            ?.average()
            ?.toInt() ?: level
        cache.source = sourceLabel
    }

    @SuppressLint("MissingPermission")
    private fun resolveDeviceDisplayName(device: BluetoothDevice): String {
        val alias = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { device.alias }.getOrNull()
        } else {
            null
        }
        val name = runCatching { device.name }.getOrNull()
        return alias?.takeIf { it.isNotBlank() }
            ?: name?.takeIf { it.isNotBlank() }
            ?: "Bluetooth Audio Device"
    }

    private fun selectActiveDevice(connected: List<BluetoothDevice>): BluetoothDevice? {
        if (connected.isEmpty()) return null
        if (preferredAddress.isNotBlank()) {
            connected.firstOrNull { it.address == preferredAddress }?.let { return it }
        }
        return connected.first()
    }

    private fun resolveGroupBatteryTelemetry(
        primaryDevice: BluetoothDevice,
        groupDevices: List<BluetoothDevice>
    ): BatteryTelemetry {
        val key = computeGroupKey(primaryDevice)
        val cache = groupBatteryCache.getOrPut(key) { CachedDeviceGroupBattery() }

        var anyActiveCaseReported = false
        var activeSource: String? = null

        groupDevices.forEach { device ->
            val cachedVendor = vendorBatteryByAddress[device.address]
            val parsedResults = batteryParsers.mapNotNull { it.parse(device, cachedVendor) }

            parsedResults.forEach { parsed ->
                if (parsed.leftLevel != null) {
                    cache.leftLevel = parsed.leftLevel
                    cache.isLeftCharging = parsed.isLeftCharging
                    activeSource = parsed.source
                }
                if (parsed.rightLevel != null) {
                    cache.rightLevel = parsed.rightLevel
                    cache.isRightCharging = parsed.isRightCharging
                    activeSource = parsed.source
                }
                if (parsed.caseLevel != null) {
                    cache.caseLevel = parsed.caseLevel
                    cache.isCaseCharging = parsed.isCaseCharging
                    cache.isCaseLastSeen = false
                    anyActiveCaseReported = true
                    onCaseBatteryObserved?.invoke(key, parsed.caseLevel)
                    activeSource = parsed.source
                }

                // Single-unit HFP reading when metadata L/R wasn't supplied
                if (parsed.leftLevel == null && parsed.rightLevel == null && parsed.overallLevel != null) {
                    val hint = detectEarbudChannelHint(resolveDeviceDisplayName(device))
                    val mapped = hint ?: cache.slotByMac[device.address]
                    when {
                        mapped == EarbudChannel.LEFT -> cache.leftLevel = parsed.overallLevel
                        mapped == EarbudChannel.RIGHT -> cache.rightLevel = parsed.overallLevel
                        cache.leftLevel == null -> {
                            cache.slotByMac[device.address] = EarbudChannel.LEFT
                            cache.leftLevel = parsed.overallLevel
                        }
                        device.address !in cache.slotByMac && cache.rightLevel == null -> {
                            cache.slotByMac[device.address] = EarbudChannel.RIGHT
                            cache.rightLevel = parsed.overallLevel
                        }
                    }
                    if (cache.overallLevel == null) {
                        cache.overallLevel = parsed.overallLevel
                    }
                    if (activeSource == null) {
                        activeSource = parsed.source
                    }
                } else if (parsed.overallLevel != null) {
                    cache.overallLevel = parsed.overallLevel
                }
            }
        }

        // Restore persisted last-known Case battery if not currently broadcast
        if (cache.caseLevel == null) {
            val savedCase = persistedCaseCache[key] ?: persistedCaseCache[primaryDevice.address]
            if (savedCase != null) {
                cache.caseLevel = savedCase
                cache.isCaseLastSeen = true
            }
        } else if (!anyActiveCaseReported && cache.source != "BLE Fast Pair" && cache.source != "BLE Soundcore Payload") {
            cache.isCaseLastSeen = true
        }

        val resolvedOverall = cache.overallLevel ?: listOfNotNull(cache.leftLevel, cache.rightLevel)
            .takeIf { it.isNotEmpty() }
            ?.average()
            ?.toInt()

        if (activeSource != null) {
            cache.source = activeSource!!
        } else if (cache.leftLevel == null && cache.rightLevel == null && cache.caseLevel == null && resolvedOverall == null) {
            cache.source = "Not reported by device"
        }

        return BatteryTelemetry(
            leftLevel = cache.leftLevel,
            rightLevel = cache.rightLevel,
            caseLevel = cache.caseLevel,
            overallLevel = resolvedOverall,
            isLeftCharging = cache.isLeftCharging,
            isRightCharging = cache.isRightCharging,
            isCaseCharging = cache.isCaseCharging,
            isCaseLastSeen = cache.isCaseLastSeen,
            source = cache.source
        )
    }

    @SuppressLint("MissingPermission")
    private fun computeGroupKey(device: BluetoothDevice): String {
        return computeGroupKeyFromValues(resolveDeviceDisplayName(device), device.address)
    }

    private fun computeGroupKeyFromValues(name: String, address: String): String {
        val cleanName = normalizeGroupName(name)
        val oui = address.uppercase().split(":").take(3).joinToString(":")
        return if (cleanName.isNotBlank() && cleanName != "bluetooth audio device") {
            "$cleanName@$oui"
        } else {
            address.uppercase()
        }
    }

    private fun normalizeGroupName(name: String): String {
        return name.lowercase()
            .replace(Regex("\\((left|right|l|r)\\)"), "")
            .replace(Regex("[_-](left|right|l|r)$"), "")
            .trim()
    }

    private fun detectEarbudChannelHint(name: String): EarbudChannel? {
        val lower = name.lowercase()
        return when {
            lower.contains("(l)") || lower.contains(" left") || lower.endsWith("-l") || lower.endsWith("_l") ->
                EarbudChannel.LEFT
            lower.contains("(r)") || lower.contains(" right") || lower.endsWith("-r") || lower.endsWith("_r") ->
                EarbudChannel.RIGHT
            else -> null
        }
    }

    private fun readCodecLabel(device: BluetoothDevice): String {
        val proxy = a2dpProxy ?: return "A2DP Connected"
        return runCatching {
            val getCodecStatus = BluetoothA2dp::class.java.getMethod("getCodecStatus", BluetoothDevice::class.java)
            val status = getCodecStatus.invoke(proxy, device) ?: return "A2DP Connected"
            val config = status.javaClass.getMethod("getCodecConfig").invoke(status) ?: return "A2DP Connected"

            val codecType = config.javaClass.getMethod("getCodecType").invoke(config) as? Int ?: -1
            val sampleRate = config.javaClass.getMethod("getSampleRate").invoke(config) as? Int ?: 0

            val codecName = when (codecType) {
                0 -> "SBC"
                1 -> "AAC"
                2 -> "aptX"
                3 -> "aptX HD"
                4 -> "LDAC"
                else -> "A2DP"
            }
            val rateLabel = when {
                (sampleRate and 0x01) != 0 -> "44.1 kHz"
                (sampleRate and 0x02) != 0 -> "48 kHz"
                (sampleRate and 0x04) != 0 -> "88.2 kHz"
                (sampleRate and 0x08) != 0 -> "96 kHz"
                else -> ""
            }
            if (rateLabel.isNotEmpty()) "$codecName · $rateLabel" else codecName
        }.getOrDefault("A2DP Connected")
    }

    @Suppress("DEPRECATION")
    private fun extractDevice(intent: Intent): BluetoothDevice? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
    }

    companion object {
        private const val ACTION_BATTERY_LEVEL_CHANGED = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
        private const val ACTION_METADATA_CHANGED = "android.bluetooth.device.action.METADATA_CHANGED"
        private const val EXTRA_BATTERY_LEVEL = "android.bluetooth.device.extra.BATTERY_LEVEL"
    }
}
