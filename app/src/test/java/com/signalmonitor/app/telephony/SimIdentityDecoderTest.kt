package com.signalmonitor.app.telephony

import com.signalmonitor.app.model.ImsiStatus
import com.signalmonitor.app.model.SimIdentityInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SimIdentityDecoderTest {

    @Test
    fun sanitizeAndFormatInternationalPhoneNumbers() {
        assertNull(SimIdentityDecoder.sanitizePhoneNumber(null))
        assertNull(SimIdentityDecoder.sanitizePhoneNumber("   "))
        assertNull(SimIdentityDecoder.sanitizePhoneNumber("unknown"))
        assertNull(SimIdentityDecoder.sanitizePhoneNumber("00000000"))

        assertEquals("+86 189 0108 6628", SimIdentityDecoder.formatPhoneNumber("+8618901086628"))
        assertEquals("138 0013 8000", SimIdentityDecoder.formatPhoneNumber("138-0013-8000"))
        assertEquals("+81 90 1234 5678", SimIdentityDecoder.formatPhoneNumber("+819012345678"))
        assertEquals("090 1234 5678", SimIdentityDecoder.formatPhoneNumber("090-1234-5678"))
        assertEquals("+886 912 345 678", SimIdentityDecoder.formatPhoneNumber("+886912345678"))
        assertEquals("+1 415 555 0199", SimIdentityDecoder.formatPhoneNumber("+14155550199"))
    }

    @Test
    fun maskPhoneNumberPreservesPrefixAndLastFour() {
        assertEquals("+86 189 **** 6628", SimIdentityDecoder.maskPhoneNumber("+86 189 0108 6628"))
        assertEquals("138 **** 8000", SimIdentityDecoder.maskPhoneNumber("138 0013 8000"))
        assertEquals("090 **** 5678", SimIdentityDecoder.maskPhoneNumber("090 1234 5678"))
    }

    @Test
    fun parseHomePlmnHandlesTwoAndThreeDigitMnc() {
        assertEquals("460-11", SimIdentityDecoder.parseHomePlmn("460110482910537"))
        assertEquals("440-10", SimIdentityDecoder.parseHomePlmn("44010"))
        assertEquals("310-260", SimIdentityDecoder.parseHomePlmn("310260123456789"))
        assertEquals("46011", SimIdentityDecoder.extractImsiPrefix("460110482910537"))
        assertEquals("310260", SimIdentityDecoder.extractImsiPrefix("310260123456789"))
    }

    @Test
    fun formatImsiDisplayHandlesFullPrefixAndMasking() {
        val full = SimIdentityInfo(
            imsi = "460110482910537",
            imsiPrefix = "46011",
            imsiStatus = ImsiStatus.FULL
        )
        assertEquals("46011 04829 10537", SimIdentityDecoder.formatImsiDisplay(full, masked = false))
        assertEquals("46011 •••••• 0537", SimIdentityDecoder.formatImsiDisplay(full, masked = true))

        val prefixOnly = SimIdentityInfo(
            imsiPrefix = "44010",
            imsiStatus = ImsiStatus.PREFIX_ONLY
        )
        assertEquals("44010 ••••••••••", SimIdentityDecoder.formatImsiDisplay(prefixOnly, masked = false))
        assertEquals("44010 ••••••••••", SimIdentityDecoder.formatImsiDisplay(prefixOnly, masked = true))

        assertEquals("--", SimIdentityDecoder.formatImsiDisplay(SimIdentityInfo(), masked = false))
    }

    @Test
    fun formatCountryBadgeResolvesFromIsoOrMcc() {
        assertEquals("🇨🇳 CN", SimIdentityDecoder.formatCountryBadge("cn", null))
        assertEquals("🇯🇵 JP", SimIdentityDecoder.formatCountryBadge(null, "440-10"))
        assertEquals("🇺🇸 US", SimIdentityDecoder.formatCountryBadge(null, "310-260"))
    }
}
