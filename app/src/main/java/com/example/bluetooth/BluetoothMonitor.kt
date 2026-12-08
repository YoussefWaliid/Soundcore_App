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
import com.example.data.PairedAudioDevice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class BluetoothMonitor(
    private val context: Context,
    private val batteryParsers: List<BatteryTelemetryParser> = listOf(
        AndroidMetadataBatteryParser(),
        StandardHfpBatteryParser()
    )
) {

    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter

    private val _state = MutableStateFlow(BluetoothDeviceState())
    val state: StateFlow<BluetoothDeviceState> = _state.asStateFlow()

    private var a2dpProxy: BluetoothA2dp? = null
    private var headsetProxy: BluetoothHeadset? = null
    private var preferredAddress: String = ""
    private val vendorBatteryByAddress = mutableMapOf<String, Int>()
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
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            when (action) {
                ACTION_BATTERY_LEVEL_CHANGED -> {
                    val device = extractDevice(intent)
                    val level = intent.getIntExtra(EXTRA_BATTERY_LEVEL, -1)
                    if (device != null && level in 0..100) {
                        vendorBatteryByAddress[device.address] = level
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
                        }
                    }
                    refreshState()
                }
                ACTION_METADATA_CHANGED,
                BluetoothDevice.ACTION_ACL_CONNECTED,
                BluetoothDevice.ACTION_ACL_DISCONNECTED,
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
        refreshState()
    }

    fun stopMonitoring() {
        if (isRegistered) {
            runCatching { context.unregisterReceiver(bluetoothReceiver) }
            isRegistered = false
        }
        a2dpProxy?.let { bluetoothAdapter?.closeProfileProxy(BluetoothProfile.A2DP, it) }
        headsetProxy?.let { bluetoothAdapter?.closeProfileProxy(BluetoothProfile.HEADSET, it) }
        a2dpProxy = null
        headsetProxy = null
    }

    fun setPreferredDeviceAddress(address: String) {
        preferredAddress = address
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

        val connectedA2dp = runCatching { a2dpProxy?.connectedDevices.orEmpty() }.getOrDefault(emptyList())
        val connectedHfp = runCatching { headsetProxy?.connectedDevices.orEmpty() }.getOrDefault(emptyList())
        val connectedAll = (connectedA2dp + connectedHfp).distinctBy { it.address }
        val connectedAddresses = connectedAll.map { it.address }.toSet()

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

        val batteryTelemetry = if (activeDevice != null) {
            resolveBatteryTelemetry(activeDevice)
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

    private fun resolveBatteryTelemetry(device: BluetoothDevice): BatteryTelemetry {
        val cachedVendor = vendorBatteryByAddress[device.address]
        val parsedResults = batteryParsers.mapNotNull { it.parse(device, cachedVendor) }
        if (parsedResults.isEmpty()) {
            return BatteryTelemetry(source = "Not reported by device")
        }

        val primary = parsedResults.first()
        val fallback = parsedResults.drop(1).firstOrNull()

        val left = primary.leftLevel ?: fallback?.leftLevel
        val right = primary.rightLevel ?: fallback?.rightLevel
        val caseBat = primary.caseLevel ?: fallback?.caseLevel
        val overall = primary.overallLevel ?: fallback?.overallLevel

        return BatteryTelemetry(
            leftLevel = left,
            rightLevel = right,
            caseLevel = caseBat,
            overallLevel = overall,
            isLeftCharging = primary.isLeftCharging || (fallback?.isLeftCharging == true),
            isRightCharging = primary.isRightCharging || (fallback?.isRightCharging == true),
            isCaseCharging = primary.isCaseCharging || (fallback?.isCaseCharging == true),
            source = primary.source
        )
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
