package com.example

import com.example.bluetooth.VendorAtEventParser
import com.example.ota.VersionComparator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
}
