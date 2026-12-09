package com.example.fishtank

import android.bluetooth.BluetoothProfile
import com.example.fishtank.bluetooth.BluetoothUtils
import com.example.fishtank.data.CapsuleColorDefaults
import com.example.fishtank.data.EarbudState
import com.example.fishtank.data.NoteHistoryCodec
import com.example.fishtank.data.NoteHistoryEntry
import com.example.fishtank.notification.LiveCapsuleNotifications
import com.example.fishtank.ui.components.AdaptiveLayoutSpec
import com.example.fishtank.ui.components.WindowWidthClass
import java.time.ZoneId
import java.time.ZonedDateTime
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

    @Test
    fun noteHistoryCodec_encodesAndDecodesMultilineAndSpecialCharacters() {
        val entries = listOf(
            NoteHistoryEntry("买牛奶\n顺路取快递\t🎯", 1_700_000_000_000L),
            NoteHistoryEntry("下午三点开会", 1_699_990_000_000L)
        )
        val encoded = NoteHistoryCodec.encode(entries)
        val decoded = NoteHistoryCodec.decode("$encoded\ninvalid_line\n123\tnot-base64!!!")
        assertEquals(entries, decoded)
    }

    @Test
    fun noteHistoryCodec_recordsDeduplicatedAndCapsAtMaxSize() {
        var history = emptyList<NoteHistoryEntry>()
        for (i in 1..15) {
            history = NoteHistoryCodec.record(history, "便签 $i", nowMillis = i * 1000L)
        }
        assertEquals(NoteHistoryCodec.MAX_HISTORY_SIZE, history.size)
        assertEquals("便签 15", history.first().text)
        assertEquals("便签 4", history.last().text)

        // Recording an existing note moves it to the front without duplicating
        history = NoteHistoryCodec.record(history, "  便签 10  ", nowMillis = 99_000L)
        assertEquals(NoteHistoryCodec.MAX_HISTORY_SIZE, history.size)
        assertEquals("便签 10", history.first().text)
        assertEquals(99_000L, history.first().timestampMillis)
        assertEquals(1, history.count { it.text == "便签 10" })

        // Blank note does not modify history
        assertEquals(history, NoteHistoryCodec.record(history, "   ", nowMillis = 100_000L))
    }

    @Test
    fun noteHistoryCodec_formatsRelativeAndCalendarTimestamps() {
        val zone = ZoneId.of("Asia/Shanghai")
        val now = ZonedDateTime.of(2026, 12, 6, 14, 30, 0, 0, zone).toInstant().toEpochMilli()
        val sameDay = ZonedDateTime.of(2026, 12, 6, 9, 5, 0, 0, zone).toInstant().toEpochMilli()
        val yesterday = ZonedDateTime.of(2026, 12, 5, 21, 15, 0, 0, zone).toInstant().toEpochMilli()
        val earlier = ZonedDateTime.of(2026, 11, 28, 8, 0, 0, 0, zone).toInstant().toEpochMilli()

        assertEquals("09:05", NoteHistoryCodec.formatTimestamp(sameDay, now, zone))
        assertEquals("昨天 21:15", NoteHistoryCodec.formatTimestamp(yesterday, now, zone))
        assertEquals("11/28 08:00", NoteHistoryCodec.formatTimestamp(earlier, now, zone))
    }

    @Test
    fun isAnyAudioProfileConnected_checksA2dpHeadsetAndLeAudio() {
        val off = BluetoothProfile.STATE_DISCONNECTED
        val connecting = BluetoothProfile.STATE_CONNECTING
        val on = BluetoothProfile.STATE_CONNECTED

        assertFalse(BluetoothUtils.isAnyAudioProfileConnected(off, off, off))
        assertFalse(BluetoothUtils.isAnyAudioProfileConnected(connecting, off, off))
        assertTrue(BluetoothUtils.isAnyAudioProfileConnected(on, off, off))
        assertTrue(BluetoothUtils.isAnyAudioProfileConnected(off, on, off))
        assertTrue(BluetoothUtils.isAnyAudioProfileConnected(off, off, on))

        // Handshake grace helper must treat STATE_CONNECTING as active so ACL_CONNECTED never suicides
        assertFalse(BluetoothUtils.isAnyAudioProfileActiveOrConnecting(off, off, off))
        assertTrue(BluetoothUtils.isAnyAudioProfileActiveOrConnecting(connecting, off, off))
        assertTrue(BluetoothUtils.isAnyAudioProfileActiveOrConnecting(off, connecting, off))
        assertTrue(BluetoothUtils.isAnyAudioProfileActiveOrConnecting(off, off, connecting))
        assertTrue(BluetoothUtils.isAnyAudioProfileActiveOrConnecting(on, off, off))
    }

    @Test
    fun adaptiveLayoutSpec_resolvesPhoneTabletAndFoldableBreakpoints() {
        // Phone portrait: compact bottom bar, single pane
        val phonePortrait = AdaptiveLayoutSpec.fromDimensions(widthDp = 411, heightDp = 915)
        assertEquals(WindowWidthClass.COMPACT, phonePortrait.widthClass)
        assertFalse(phonePortrait.useSideRail)
        assertFalse(phonePortrait.useTwoPaneLayout)

        // Portrait tablet / unfolded foldable: medium side rail, centered single pane
        val tabletPortrait = AdaptiveLayoutSpec.fromDimensions(widthDp = 768, heightDp = 1024)
        assertEquals(WindowWidthClass.MEDIUM, tabletPortrait.widthClass)
        assertTrue(tabletPortrait.useSideRail)
        assertFalse(tabletPortrait.useTwoPaneLayout)

        // Phone landscape: side rail + two-pane to avoid vertical clipping
        val phoneLandscape = AdaptiveLayoutSpec.fromDimensions(widthDp = 820, heightDp = 411)
        assertEquals(WindowWidthClass.MEDIUM, phoneLandscape.widthClass)
        assertTrue(phoneLandscape.useSideRail)
        assertTrue(phoneLandscape.useTwoPaneLayout)
        assertTrue(phoneLandscape.isCompactHeight)

        // Landscape tablet: expanded side rail + full two-pane layout
        val tabletLandscape = AdaptiveLayoutSpec.fromDimensions(widthDp = 1280, heightDp = 800)
        assertEquals(WindowWidthClass.EXPANDED, tabletLandscape.widthClass)
        assertTrue(tabletLandscape.useSideRail)
        assertTrue(tabletLandscape.useTwoPaneLayout)
        assertFalse(tabletLandscape.isCompactHeight)
    }
}
