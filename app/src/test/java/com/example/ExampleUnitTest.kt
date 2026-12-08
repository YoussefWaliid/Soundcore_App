package com.example

import com.example.bluetooth.BleBatteryPayloadParser
import com.example.bluetooth.VendorAtEventParser
import com.example.data.CompanionSettings
import com.example.data.EarbudChannel
import com.example.data.GestureSlot
import com.example.data.GestureTrigger
import com.example.data.ShortcutAction
import com.example.ota.VersionComparator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun versionComparator_detectsNewerVersions() {
        assertTrue(VersionComparator.isNewerVersion("v1.1.0", "1.0.0"))
        assertTrue(VersionComparator.isNewerVersion("v2.0.0", "1.9.9"))
        assertFalse(VersionComparator.isNewerVersion("v1.1.0", "1.1.0"))
        assertFalse(VersionComparator.isNewerVersion("v0.9.5", "1.0.0"))
        assertTrue(VersionComparator.isSameVersion("v1.3.0", "1.3.0"))
        assertFalse(VersionComparator.isSameVersion("v1.3.1", "1.3.0"))
    }

    @Test
    fun vendorAtEventParser_parsesIphoneAccevBattery() {
        val battery = VendorAtEventParser.parseBatteryPercentage(
            cmd = "+IPHONEACCEV",
            args = arrayOf(2, 1, 7, 2, 0)
        )
        assertEquals(80, battery)
    }

    @Test
    fun vendorAtEventParser_parsesXEventBattery() {
        val battery = VendorAtEventParser.parseBatteryPercentage(
            cmd = "+XEVENT",
            args = arrayOf<Any>("BATTERY", 3, 5)
        )
        assertEquals(60, battery)
        assertNull(VendorAtEventParser.parseBatteryPercentage("+UNKNOWN", arrayOf(1)))
    }

    @Test
    fun blePayloadParser_parsesFastPairBatteryBlock() {
        // Header 0x43 (show UI + length 3), Left=90% (not charging), Right=80% + charging (0x80|80=0xD0), Case=65%
        val bytes = byteArrayOf(0x00, 0x43, 90.toByte(), (0x80 or 80).toByte(), 65.toByte())
        val parsed = BleBatteryPayloadParser.parseFastPairServiceData(bytes, "AA:BB:CC:11:22:33", "Soundcore Life P2i")
        assertNotNull(parsed)
        assertEquals(90, parsed?.leftLevel)
        assertEquals(80, parsed?.rightLevel)
        assertEquals(65, parsed?.caseLevel)
        assertFalse(parsed?.isLeftCharging ?: true)
        assertTrue(parsed?.isRightCharging ?: false)
    }

    @Test
    fun blePayloadParser_parsesSoundcoreManufacturerPayload() {
        val bytes = byteArrayOf(0x08, 0xEE.toByte(), 0x01, 0x00, 85.toByte(), 95.toByte(), (0x80 or 70).toByte())
        val parsed = BleBatteryPayloadParser.parseAnkerSoundcoreManufacturerData(
            manufacturerId = 0x058E,
            data = bytes,
            deviceAddress = "AA:BB:CC:11:22:33",
            deviceName = "Soundcore Life P2i"
        )
        assertNotNull(parsed)
        assertEquals(85, parsed?.leftLevel)
        assertEquals(95, parsed?.rightLevel)
        assertEquals(70, parsed?.caseLevel)
        assertTrue(parsed?.isCaseCharging ?: false)
    }

    @Test
    fun gestureMappings_resolveSpecificChannelBeforeAnyFallback() {
        val settings = CompanionSettings(
            gestureMappings = mapOf(
                GestureSlot(EarbudChannel.ANY, GestureTrigger.DOUBLE_TAP) to ShortcutAction.TOGGLE_FLASHLIGHT,
                GestureSlot(EarbudChannel.LEFT, GestureTrigger.DOUBLE_TAP) to ShortcutAction.PREVIOUS_TRACK,
                GestureSlot(EarbudChannel.RIGHT, GestureTrigger.LONG_PRESS) to ShortcutAction.VOLUME_UP
            )
        )
        assertEquals(ShortcutAction.PREVIOUS_TRACK, settings.resolveAction(EarbudChannel.LEFT, GestureTrigger.DOUBLE_TAP))
        assertEquals(ShortcutAction.TOGGLE_FLASHLIGHT, settings.resolveAction(EarbudChannel.RIGHT, GestureTrigger.DOUBLE_TAP))
        assertEquals(ShortcutAction.VOLUME_UP, settings.resolveAction(EarbudChannel.RIGHT, GestureTrigger.LONG_PRESS))
        assertEquals(ShortcutAction.NONE, settings.resolveAction(EarbudChannel.LEFT, GestureTrigger.TRIPLE_TAP))
    }
}
