package com.example.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.ParcelUuid
import android.util.SparseArray
import androidx.core.content.ContextCompat
import java.util.UUID

data class BleBatteryReading(
    val deviceAddress: String,
    val deviceName: String,
    val leftLevel: Int? = null,
    val rightLevel: Int? = null,
    val caseLevel: Int? = null,
    val isLeftCharging: Boolean = false,
    val isRightCharging: Boolean = false,
    val isCaseCharging: Boolean = false,
    val sourceLabel: String = "BLE Advertising"
)

object BleBatteryPayloadParser {

    val FAST_PAIR_SERVICE_UUID: UUID = UUID.fromString("0000FE2C-0000-1000-8000-00805F9B34FB")

    private val ANKER_SOUNDCORE_MANUFACTURER_IDS = setOf(
        0x02D1, 0x058E, 0x093B, 0x08A9, 0x0528, 0x0059
    )

    fun parseFastPairServiceData(
        data: ByteArray,
        deviceAddress: String = "",
        deviceName: String = ""
    ): BleBatteryReading? {
        if (data.size < 4) return null
        // Scan LTV fields for Fast Pair battery block:
        // header nibble high = 0x03 (hide UI) or 0x04 (show UI), nibble low = 0x03 (length 3 bytes: L, R, Case)
        for (i in 0..(data.size - 4)) {
            val header = data[i].toInt() and 0xFF
            val type = (header ushr 4) and 0x0F
            val length = header and 0x0F
            if ((type == 0x03 || type == 0x04) && length == 0x03) {
                val bLeft = data[i + 1].toInt() and 0xFF
                val bRight = data[i + 2].toInt() and 0xFF
                val bCase = data[i + 3].toInt() and 0xFF

                val leftParsed = decodeFastPairByte(bLeft)
                val rightParsed = decodeFastPairByte(bRight)
                val caseParsed = decodeFastPairByte(bCase)

                val allValidOrUnknown = isFastPairByteShapeValid(bLeft) &&
                    isFastPairByteShapeValid(bRight) &&
                    isFastPairByteShapeValid(bCase)

                if (allValidOrUnknown && (leftParsed.first != null || rightParsed.first != null || caseParsed.first != null)) {
                    return BleBatteryReading(
                        deviceAddress = deviceAddress,
                        deviceName = deviceName,
                        leftLevel = leftParsed.first,
                        rightLevel = rightParsed.first,
                        caseLevel = caseParsed.first,
                        isLeftCharging = leftParsed.second,
                        isRightCharging = rightParsed.second,
                        isCaseCharging = caseParsed.second,
                        sourceLabel = "BLE Fast Pair"
                    )
                }
            }
        }
        return null
    }

    fun parseAnkerSoundcoreManufacturerData(
        manufacturerId: Int,
        data: ByteArray,
        deviceAddress: String = "",
        deviceName: String = ""
    ): BleBatteryReading? {
        if (data.size < 5) return null

        val isAnkerSignatureHeader = (data[0].toInt() and 0xFF) == 0x08 && (data[1].toInt() and 0xFF) == 0xEE
        val isAltAnkerHeader = (data[0].toInt() and 0xFF) == 0x09 &&
            ((data[1].toInt() and 0xFF) == 0xFF || (data[1].toInt() and 0xFF) == 0xEE)
        val isKnownId = manufacturerId in ANKER_SOUNDCORE_MANUFACTURER_IDS
        val isSoundcoreNamed = deviceName.contains("soundcore", ignoreCase = true) ||
            deviceName.contains("anker", ignoreCase = true)

        if (!isAnkerSignatureHeader && !isAltAnkerHeader && !isKnownId && !isSoundcoreNamed) {
            return null
        }

        // Standard Soundcore BLE frame: [0x08, 0xEE, cmd, ..., L, R, Case] or [L, R, chgL, chgR, Case]
        // Check candidate offsets starting after header
        val candidateOffsets = if (isAnkerSignatureHeader || isAltAnkerHeader) {
            listOf(4, 5, 3, 2)
        } else {
            listOf(2, 3, 4, 0)
        }

        for (offset in candidateOffsets) {
            if (offset + 2 >= data.size) continue
            val b0 = data[offset].toInt() and 0xFF
            val b1 = data[offset + 1].toInt() and 0xFF
            val b2 = data[offset + 2].toInt() and 0xFF

            val l = decodePackedBatteryByte(b0)
            val r = decodePackedBatteryByte(b1)
            val c = decodePackedBatteryByte(b2)

            val nonNullCount = listOfNotNull(l.first, r.first, c.first).size
            val allInBatteryOrUnknown = isPackedByteShapeValid(b0) &&
                isPackedByteShapeValid(b1) &&
                isPackedByteShapeValid(b2)

            if (allInBatteryOrUnknown && nonNullCount >= 2) {
                return BleBatteryReading(
                    deviceAddress = deviceAddress,
                    deviceName = deviceName,
                    leftLevel = l.first,
                    rightLevel = r.first,
                    caseLevel = c.first,
                    isLeftCharging = l.second,
                    isRightCharging = r.second,
                    isCaseCharging = c.second,
                    sourceLabel = "BLE Soundcore Payload"
                )
            }
        }
        return null
    }

    private fun isFastPairByteShapeValid(raw: Int): Boolean {
        val level = raw and 0x7F
        return level in 0..100 || level == 0x7F
    }

    private fun decodeFastPairByte(raw: Int): Pair<Int?, Boolean> {
        val charging = (raw and 0x80) != 0
        val level = raw and 0x7F
        return if (level in 0..100) level to charging else null to false
    }

    private fun isPackedByteShapeValid(raw: Int): Boolean {
        if (raw == 0xFF || raw == 0x7F) return true
        val level = raw and 0x7F
        return level in 0..100
    }

    private fun decodePackedBatteryByte(raw: Int): Pair<Int?, Boolean> {
        if (raw == 0xFF || raw == 0x7F) return null to false
        val charging = (raw and 0x80) != 0
        val level = raw and 0x7F
        return if (level in 0..100) level to charging else null to false
    }
}

class BleBatteryScanner(
    private val context: Context,
    private val adapter: BluetoothAdapter?,
    private val onReadingDetected: (BleBatteryReading) -> Unit
) {

    private var leScanner: BluetoothLeScanner? = null
    private var isScanning = false
    private var targetDeviceName: String = ""
    private var targetMacPrefix: String = ""

    private val scanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val scanRecord = result.scanRecord ?: return
            val deviceAddress = result.device?.address.orEmpty()
            val scanName = scanRecord.deviceName ?: runCatching { result.device?.name }.getOrNull().orEmpty()

            if (!matchesTargetAudioDevice(deviceAddress, scanName)) {
                return
            }

            // 1. Check Google Fast Pair Service Data (0xFE2C)
            val fastPairBytes = scanRecord.getServiceData(ParcelUuid(BleBatteryPayloadParser.FAST_PAIR_SERVICE_UUID))
            if (fastPairBytes != null) {
                BleBatteryPayloadParser.parseFastPairServiceData(
                    data = fastPairBytes,
                    deviceAddress = deviceAddress,
                    deviceName = scanName
                )?.let {
                    onReadingDetected(it)
                    return
                }
            }

            // 2. Check Manufacturer Specific Data (Anker / Soundcore BLE frames)
            val mfgData: SparseArray<ByteArray> = scanRecord.manufacturerSpecificData ?: return
            for (i in 0 until mfgData.size()) {
                val mfgId = mfgData.keyAt(i)
                val payload = mfgData.valueAt(i) ?: continue
                BleBatteryPayloadParser.parseAnkerSoundcoreManufacturerData(
                    manufacturerId = mfgId,
                    data = payload,
                    deviceAddress = deviceAddress,
                    deviceName = scanName
                )?.let {
                    onReadingDetected(it)
                    return
                }
            }
        }
    }

    fun updateTargetDevice(deviceName: String, deviceAddress: String) {
        targetDeviceName = deviceName
        targetMacPrefix = extractMacPrefix(deviceAddress)
    }

    fun hasScanPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    @SuppressLint("MissingPermission")
    fun startScanning() {
        if (isScanning) return
        val btAdapter = adapter ?: return
        if (!btAdapter.isEnabled || !hasScanPermission()) return

        val scanner = btAdapter.bluetoothLeScanner ?: return
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_POWER)
            .build()

        runCatching {
            scanner.startScan(emptyList<ScanFilter>(), settings, scanCallback)
            leScanner = scanner
            isScanning = true
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScanning() {
        if (!isScanning) return
        runCatching {
            leScanner?.stopScan(scanCallback)
        }
        isScanning = false
    }

    private fun matchesTargetAudioDevice(address: String, scanName: String): Boolean {
        val isSoundcoreOrAnker = scanName.contains("soundcore", ignoreCase = true) ||
            scanName.contains("anker", ignoreCase = true) ||
            scanName.contains("life p2", ignoreCase = true)
        if (isSoundcoreOrAnker) return true

        if (targetMacPrefix.isNotBlank() && extractMacPrefix(address) == targetMacPrefix) {
            return true
        }
        if (targetDeviceName.isNotBlank() && scanName.isNotBlank()) {
            val cleanTarget = targetDeviceName.lowercase()
            val cleanScan = scanName.lowercase()
            if (cleanScan.contains(cleanTarget) || cleanTarget.contains(cleanScan)) {
                return true
            }
        }
        return false
    }

    private fun extractMacPrefix(address: String): String {
        val parts = address.uppercase().split(":")
        return if (parts.size >= 3) parts.take(3).joinToString(":") else ""
    }
}
