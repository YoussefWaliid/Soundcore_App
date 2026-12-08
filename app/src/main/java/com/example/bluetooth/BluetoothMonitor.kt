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
import com.example.data.BluetoothDeviceState
import com.example.data.ConnectionStatus
import com.example.data.PairedAudioDevice
import com.example.util.Constants
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class BluetoothMonitor(private val context: Context) {

    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter

    private val _state = MutableStateFlow(BluetoothDeviceState())
    val state: StateFlow<BluetoothDeviceState> = _state.asStateFlow()

    private var a2dpProxy: BluetoothA2dp? = null
    private var headsetProxy: BluetoothHeadset? = null
    private var preferredAddress: String = ""
    private var cachedVendorBattery: Pair<String, Int>? = null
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
                        cachedVendorBattery = device.address to level
                    }
                    refreshState()
                }
                BluetoothHeadset.ACTION_VENDOR_SPECIFIC_HEADSET_EVENT -> {
                    val device = extractDevice(intent)
                    val cmd = intent.getStringExtra(BluetoothHeadset.EXTRA_VENDOR_SPECIFIC_HEADSET_EVENT_CMD)
                    val args = intent.getSerializableExtra(BluetoothHeadset.EXTRA_VENDOR_SPECIFIC_HEADSET_EVENT_ARGS) as? Array<*>
                    parseVendorBattery(cmd, args)?.let { battery ->
                        if (device != null) {
                            cachedVendorBattery = device.address to battery
                        }
                    }
                    refreshState()
                }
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
                    codecInfo = if (!hasPerm) "Permission required" else "Bluetooth unavailable"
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
            val name = runCatching { device.name }.getOrNull().orEmpty().ifBlank { "Unknown Device" }
            PairedAudioDevice(
                name = name,
                address = device.address,
                isTargetSoundcore = isTargetSoundcoreName(name),
                isConnected = device.address in connectedAddresses
            )
        }.sortedWith(
            compareByDescending<PairedAudioDevice> { it.isConnected }
                .thenByDescending { it.isTargetSoundcore }
                .thenBy { it.name }
        )

        val activeDevice = selectTargetDevice(connectedAll, bonded.toList())
        val isDeviceConnected = activeDevice != null && activeDevice.address in connectedAddresses
        val activeName = activeDevice?.let { runCatching { it.name }.getOrNull() }
            ?.takeIf { it.isNotBlank() }
            ?: "Soundcore Life P2i"

        val (battery, source) = if (activeDevice != null && isDeviceConnected) {
            readBatteryLevel(activeDevice)
        } else {
            null to "Waiting for connection"
        }

        val codecText = if (activeDevice != null && isDeviceConnected) {
            readCodecLabel(activeDevice)
        } else if (!btEnabled) {
            "Bluetooth Off"
        } else {
            "A2DP Standby"
        }

        _state.value = BluetoothDeviceState(
            status = if (isDeviceConnected) ConnectionStatus.CONNECTED else ConnectionStatus.DISCONNECTED,
            deviceName = activeName,
            deviceAddress = activeDevice?.address ?: "",
            batteryLevel = battery,
            batterySource = source,
            codecInfo = codecText,
            isBluetoothEnabled = btEnabled,
            hasPermissions = true,
            pairedDevices = pairedList
        )
    }

    @SuppressLint("MissingPermission")
    private fun selectTargetDevice(
        connected: List<BluetoothDevice>,
        bonded: List<BluetoothDevice>
    ): BluetoothDevice? {
        if (preferredAddress.isNotBlank()) {
            connected.firstOrNull { it.address == preferredAddress }?.let { return it }
            bonded.firstOrNull { it.address == preferredAddress }?.let { return it }
        }
        connected.firstOrNull { isTargetSoundcoreName(runCatching { it.name }.getOrNull()) }?.let { return it }
        connected.firstOrNull()?.let { return it }
        return bonded.firstOrNull { isTargetSoundcoreName(runCatching { it.name }.getOrNull()) }
    }

    private fun isTargetSoundcoreName(name: String?): Boolean {
        if (name.isNullOrBlank()) return false
        return Constants.TARGET_DEVICE_KEYWORDS.any { keyword ->
            name.contains(keyword, ignoreCase = true)
        }
    }

    private fun readBatteryLevel(device: BluetoothDevice): Pair<Int?, String> {
        // 1. Android BluetoothDevice.getMetadata(METADATA_MAIN_BATTERY = 5) reflection
        runCatching {
            val method = BluetoothDevice::class.java.getMethod("getMetadata", Int::class.javaPrimitiveType)
            val bytes = method.invoke(device, METADATA_MAIN_BATTERY) as? ByteArray
            val parsed = bytes?.toString(Charsets.UTF_8)?.trim()?.toIntOrNull()
            if (parsed != null && parsed in 0..100) {
                return parsed to "Bluetooth Metadata"
            }
        }

        // 2. Hidden BluetoothDevice.getBatteryLevel() reflection
        runCatching {
            val method = BluetoothDevice::class.java.getMethod("getBatteryLevel")
            val level = (method.invoke(device) as? Int) ?: -1
            if (level in 0..100) {
                return level to "HFP Battery Profile"
            }
        }

        // 3. Cached broadcast / vendor AT event fallback
        cachedVendorBattery?.let { (addr, lvl) ->
            if (addr == device.address && lvl in 0..100) {
                return lvl to "Headset AT Event"
            }
        }

        return null to "Not reported by device"
    }

    private fun readCodecLabel(device: BluetoothDevice): String {
        val proxy = a2dpProxy ?: return "Connected (A2DP)"
        return runCatching {
            val getCodecStatus = BluetoothA2dp::class.java.getMethod("getCodecStatus", BluetoothDevice::class.java)
            val status = getCodecStatus.invoke(proxy, device) ?: return "Connected (A2DP)"
            val getCodecConfig = status.javaClass.getMethod("getCodecConfig")
            val config = getCodecConfig.invoke(status) ?: return "Connected (A2DP)"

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
        }.getOrDefault("Connected (A2DP)")
    }

    private fun parseVendorBattery(cmd: String?, args: Array<*>?): Int? {
        if (cmd == null || args == null) return null
        if (cmd.contains("IPHONEACCEV", ignoreCase = true) && args.size >= 3) {
            val count = args[0]?.toString()?.toIntOrNull() ?: return null
            var idx = 1
            repeat(count) {
                if (idx + 1 < args.size) {
                    val key = args[idx]?.toString()?.toIntOrNull()
                    val value = args[idx + 1]?.toString()?.toIntOrNull()
                    if (key == 1 && value != null && value in 0..9) {
                        return ((value + 1) * 10).coerceIn(0, 100)
                    }
                    idx += 2
                }
            }
        }
        return null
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
        private const val METADATA_MAIN_BATTERY = 5
        private const val ACTION_BATTERY_LEVEL_CHANGED = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
        private const val EXTRA_BATTERY_LEVEL = "android.bluetooth.device.extra.BATTERY_LEVEL"
    }
}
