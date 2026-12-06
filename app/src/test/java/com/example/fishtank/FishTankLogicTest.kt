package com.example.fishtank

import com.example.fishtank.bluetooth.BluetoothUtils
import com.example.fishtank.data.CapsuleColorDefaults
import com.example.fishtank.data.EarbudState
import com.example.fishtank.notification.LiveCapsuleNotifications
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FishTankLogicTest {

    @Test
    fun parseIphoneAccevBattery_parsesSingleBatteryPair() {
        assertEquals(80, BluetoothUtils.parseIphoneAccevBattery(arrayOf(1, 1, 7)))
        assertEquals(10, BluetoothUtils.parseIphoneAccevBattery(arrayOf(1, 1, 0)))
        assertEquals(100, BluetoothUtils.parseIphoneAccevBattery(arrayOf(1, 1, 9)))
    }

    @Test
    fun parseIphoneAccevBattery_ignoresDockStateOnly() {
        assertNull(BluetoothUtils.parseIphoneAccevBattery(arrayOf(1, 2, 0)))
        assertNull(BluetoothUtils.parseIphoneAccevBattery(arrayOf(1, 2, 1)))
    }

    @Test
    fun parseIphoneAccevBattery_findsBatteryWhenSecondPair() {
        assertEquals(90, BluetoothUtils.parseIphoneAccevBattery(arrayOf(2, 2, 0, 1, 8)))
        assertEquals(100, BluetoothUtils.parseIphoneAccevBattery(arrayOf("2", "2", "1", "1", "9")))
    }

    @Test
    fun parseIphoneAccevBattery_rejectsInvalidArgs() {
        assertNull(BluetoothUtils.parseIphoneAccevBattery(null))
        assertNull(BluetoothUtils.parseIphoneAccevBattery(emptyArray<Any>()))
        assertNull(BluetoothUtils.parseIphoneAccevBattery(arrayOf(1, 1)))
        assertNull(BluetoothUtils.parseIphoneAccevBattery(arrayOf(1, 1, 10)))
        assertNull(BluetoothUtils.parseIphoneAccevBattery(arrayOf(1, 1, -1)))
    }

    @Test
    fun formatCapsuleShortText_trimsAndTruncatesCleanly() {
        assertEquals("买牛奶", LiveCapsuleNotifications.formatCapsuleShortText("  买牛奶  "))
        assertEquals("下午三点开会..", LiveCapsuleNotifications.formatCapsuleShortText("下午三点开会记得带电脑"))
        assertEquals("A B", LiveCapsuleNotifications.formatCapsuleShortText("A\n\tB"))
    }

    @Test
    fun earbudState_displayHelpersReflectConnectionAndBattery() {
        val disconnected = EarbudState()
        assertFalse(disconnected.hasBatteryLevel)
        assertEquals("未连接设备", disconnected.displayDeviceName)
        assertEquals("未连接", disconnected.widgetDeviceName)

        val connectedLoading = EarbudState(isConnected = true, deviceName = "Galaxy Buds", batteryLevel = -1)
        assertFalse(connectedLoading.hasBatteryLevel)
        assertEquals("Galaxy Buds", connectedLoading.displayDeviceName)
        assertEquals("Galaxy Buds", connectedLoading.widgetDeviceName)

        val connectedReady = EarbudState(isConnected = true, deviceName = "Galaxy Buds", batteryLevel = 85)
        assertTrue(connectedReady.hasBatteryLevel)
        assertEquals("Galaxy Buds", connectedReady.displayDeviceName)
    }

    @Test
    fun capsuleColorDefaults_parsesValidHexColors() {
        assertEquals(0xFF5DADE2.toInt(), CapsuleColorDefaults.parseHexColorOrNull("#5DADE2"))
        assertEquals(0xFFFFD700.toInt(), CapsuleColorDefaults.parseHexColorOrNull("ffd700"))
        assertEquals(0xFF00C7BE.toInt(), CapsuleColorDefaults.parseHexColorOrNull(" #00c7be "))
        assertEquals(0xFF000000.toInt(), CapsuleColorDefaults.parseHexColorOrNull("000000"))
    }

    @Test
    fun capsuleColorDefaults_rejectsInvalidHexColors() {
        assertNull(CapsuleColorDefaults.parseHexColorOrNull(""))
        assertNull(CapsuleColorDefaults.parseHexColorOrNull("#12345"))
        assertNull(CapsuleColorDefaults.parseHexColorOrNull("#1234567"))
        assertNull(CapsuleColorDefaults.parseHexColorOrNull("#GGGGGG"))
        assertNull(CapsuleColorDefaults.parseHexColorOrNull("-12345"))
        assertNull(CapsuleColorDefaults.parseHexColorOrNull("+12345"))
    }

    @Test
    fun capsuleColorDefaults_formatsHexUppercaseWithHash() {
        assertEquals("#5DADE2", CapsuleColorDefaults.formatHexColor(0xFF5DADE2.toInt()))
        assertEquals("#FFD700", CapsuleColorDefaults.formatHexColor(0xFFFFD700.toInt()))
        assertEquals("#000000", CapsuleColorDefaults.formatHexColor(0xFF000000.toInt()))
        assertEquals("#0A0B0C", CapsuleColorDefaults.formatHexColor(0x000A0B0C))
    }
}
