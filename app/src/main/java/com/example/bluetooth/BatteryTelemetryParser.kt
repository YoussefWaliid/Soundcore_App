package com.example.bluetooth

import android.bluetooth.BluetoothDevice
import com.example.data.BatteryTelemetry

/**
 * Extensible parser contract so device-specific BLE/GATT or vendor protocols
 * can be plugged in cleanly alongside standard Android metadata & HFP parsers.
 */
interface BatteryTelemetryParser {
    fun parse(device: BluetoothDevice, cachedVendorBattery: Int?): BatteryTelemetry?
}

class AndroidMetadataBatteryParser : BatteryTelemetryParser {

    override fun parse(device: BluetoothDevice, cachedVendorBattery: Int?): BatteryTelemetry? {
        val left = readIntMetadata(device, METADATA_UNTETHERED_LEFT_BATTERY)
        val right = readIntMetadata(device, METADATA_UNTETHERED_RIGHT_BATTERY)
        val caseBat = readIntMetadata(device, METADATA_UNTETHERED_CASE_BATTERY)

        val leftCharging = readBooleanMetadata(device, METADATA_UNTETHERED_LEFT_CHARGING)
        val rightCharging = readBooleanMetadata(device, METADATA_UNTETHERED_RIGHT_CHARGING)
        val caseCharging = readBooleanMetadata(device, METADATA_UNTETHERED_CASE_CHARGING)

        val main = readIntMetadata(device, METADATA_MAIN_BATTERY)
            ?: readIntMetadata(device, LEGACY_METADATA_MAIN_BATTERY)

        if (left == null && right == null && caseBat == null && main == null) {
            return null
        }

        val computedOverall = main ?: listOfNotNull(left, right)
            .takeIf { it.isNotEmpty() }
            ?.average()
            ?.toInt()

        return BatteryTelemetry(
            leftLevel = left,
            rightLevel = right,
            caseLevel = caseBat,
            overallLevel = computedOverall,
            isLeftCharging = leftCharging,
            isRightCharging = rightCharging,
            isCaseCharging = caseCharging,
            source = if (left != null || right != null || caseBat != null) {
                "Android TWS Metadata"
            } else {
                "Bluetooth Metadata"
            }
        )
    }

    private fun readIntMetadata(device: BluetoothDevice, key: Int): Int? {
        return runCatching {
            val method = BluetoothDevice::class.java.getMethod("getMetadata", Int::class.javaPrimitiveType)
            val bytes = method.invoke(device, key) as? ByteArray ?: return null
            val parsed = bytes.toString(Charsets.UTF_8).trim().toIntOrNull()
            parsed?.takeIf { it in 0..100 }
        }.getOrNull()
    }

    private fun readBooleanMetadata(device: BluetoothDevice, key: Int): Boolean {
        return runCatching {
            val method = BluetoothDevice::class.java.getMethod("getMetadata", Int::class.javaPrimitiveType)
            val bytes = method.invoke(device, key) as? ByteArray ?: return false
            val text = bytes.toString(Charsets.UTF_8).trim()
            text.equals("true", ignoreCase = true) || text == "1"
        }.getOrDefault(false)
    }

    companion object {
        const val METADATA_UNTETHERED_LEFT_BATTERY = 10
        const val METADATA_UNTETHERED_RIGHT_BATTERY = 11
        const val METADATA_UNTETHERED_CASE_BATTERY = 12
        const val METADATA_UNTETHERED_LEFT_CHARGING = 13
        const val METADATA_UNTETHERED_RIGHT_CHARGING = 14
        const val METADATA_UNTETHERED_CASE_CHARGING = 15
        const val METADATA_MAIN_BATTERY = 18
        private const val LEGACY_METADATA_MAIN_BATTERY = 5
    }
}

class StandardHfpBatteryParser : BatteryTelemetryParser {

    override fun parse(device: BluetoothDevice, cachedVendorBattery: Int?): BatteryTelemetry? {
        val hfpLevel = runCatching {
            val method = BluetoothDevice::class.java.getMethod("getBatteryLevel")
            (method.invoke(device) as? Int)?.takeIf { it in 0..100 }
        }.getOrNull()

        val resolved = hfpLevel ?: cachedVendorBattery?.takeIf { it in 0..100 } ?: return null
        val sourceLabel = if (hfpLevel != null) "HFP Battery Profile" else "Vendor AT (+IPHONEACCEV)"

        return BatteryTelemetry(
            overallLevel = resolved,
            source = sourceLabel
        )
    }
}

object VendorAtEventParser {

    fun parseBatteryPercentage(cmd: String?, args: Array<*>?): Int? {
        if (cmd == null || args == null) return null

        // Apple / Anker / TWS standard: +IPHONEACCEV=count,key1,val1,key2,val2,...
        if (cmd.contains("IPHONEACCEV", ignoreCase = true) && args.size >= 3) {
            val count = args[0]?.toString()?.toIntOrNull() ?: return null
            var idx = 1
            repeat(count) {
                if (idx + 1 < args.size) {
                    val key = args[idx]?.toString()?.toIntOrNull()
                    val value = args[idx + 1]?.toString()?.toIntOrNull()
                    if (key == 1 && value != null) {
                        return when {
                            value in 0..9 -> ((value + 1) * 10).coerceIn(0, 100)
                            value in 10..100 -> value
                            else -> null
                        }
                    }
                    idx += 2
                }
            }
        }

        // Plantronics / generic headset: +XEVENT=BATTERY,level,max,...
        if (cmd.contains("XEVENT", ignoreCase = true) && args.size >= 3) {
            val type = args[0]?.toString().orEmpty()
            if (type.equals("BATTERY", ignoreCase = true)) {
                val level = args[1]?.toString()?.toIntOrNull()
                val max = args[2]?.toString()?.toIntOrNull()
                if (level != null && max != null && max > 0) {
                    return ((level.toFloat() / max.toFloat()) * 100f).toInt().coerceIn(0, 100)
                }
            }
        }
        return null
    }
}
