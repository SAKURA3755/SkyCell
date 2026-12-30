package com.signalmonitor.app.telephony

import com.signalmonitor.app.model.ImsiStatus
import com.signalmonitor.app.model.SimIdentityInfo
import java.util.Locale

/**
 * Sanitizes, formats, masks, and decodes SIM phone numbers (MSISDN) and IMSI / HPLMN prefixes.
 */
object SimIdentityDecoder {

    // MCCs that primarily use 3-digit MNCs (North America, etc.)
    private val threeDigitMncMccs = setOf("302", "310", "311", "312", "313", "316", "334")

    private val isoCountryFlags = mapOf(
        "CN" to "🇨🇳 CN",
        "JP" to "🇯🇵 JP",
        "TW" to "🇹🇼 TW",
        "HK" to "🇭🇰 HK",
        "MO" to "🇲🇴 MO",
        "KR" to "🇰🇷 KR",
        "SG" to "🇸🇬 SG",
        "US" to "🇺🇸 US",
        "GB" to "🇬🇧 GB",
        "DE" to "🇩🇪 DE",
        "FR" to "🇫🇷 FR",
        "AU" to "🇦🇺 AU",
        "CA" to "🇨🇦 CA"
    )

    private val mccToIso = mapOf(
        "460" to "CN",
        "440" to "JP",
        "441" to "JP",
        "466" to "TW",
        "454" to "HK",
        "455" to "MO",
        "450" to "KR",
        "525" to "SG",
        "310" to "US",
        "311" to "US",
        "312" to "US",
        "313" to "US",
        "234" to "GB",
        "262" to "DE",
        "208" to "FR",
        "505" to "AU",
        "302" to "CA"
    )

    /**
     * Cleans raw phone numbers from Android Telephony APIs, rejecting blanks or placeholder strings.
     */
    fun sanitizePhoneNumber(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim()
        if (trimmed.equals("unknown", ignoreCase = true) || trimmed.equals("null", ignoreCase = true)) {
            return null
        }
        val cleaned = buildString {
            trimmed.forEachIndexed { idx, ch ->
                if (ch.isDigit() || (ch == '+' && idx == 0)) append(ch)
            }
        }
        val digitsOnly = cleaned.filter { it.isDigit() }
        if (digitsOnly.length < 4 || digitsOnly.all { it == '0' }) return null
        return cleaned
    }

    /**
     * Formats phone numbers cleanly with readable grouping for CN/JP/TW/US/international numbers.
     */
    fun formatPhoneNumber(raw: String?): String? {
        val cleaned = sanitizePhoneNumber(raw) ?: return null
        return when {
            // +86 138 0013 8000
            cleaned.startsWith("+86") && cleaned.length == 14 -> {
                val n = cleaned.substring(3)
                "+86 ${n.substring(0, 3)} ${n.substring(3, 7)} ${n.substring(7)}"
            }
            // Domestic Mainland China 11-digit mobile: 138 0013 8000
            !cleaned.startsWith("+") && cleaned.length == 11 && cleaned.startsWith("1") -> {
                "${cleaned.substring(0, 3)} ${cleaned.substring(3, 7)} ${cleaned.substring(7)}"
            }
            // +81 90 1234 5678
            cleaned.startsWith("+81") && cleaned.length in 12..13 -> {
                val n = cleaned.substring(3)
                if (n.length == 10) {
                    "+81 ${n.substring(0, 2)} ${n.substring(2, 6)} ${n.substring(6)}"
                } else {
                    "+81 ${n.substring(0, 2)} ${n.substring(2, 5)} ${n.substring(5)}"
                }
            }
            // Domestic Japan 11-digit mobile: 090 1234 5678
            !cleaned.startsWith("+") && cleaned.length == 11 && cleaned.startsWith("0") -> {
                "${cleaned.substring(0, 3)} ${cleaned.substring(3, 7)} ${cleaned.substring(7)}"
            }
            // +886 912 345 678
            cleaned.startsWith("+886") && cleaned.length == 13 -> {
                val n = cleaned.substring(4)
                "+886 ${n.substring(0, 3)} ${n.substring(3, 6)} ${n.substring(6)}"
            }
            // +1 415 555 0199
            cleaned.startsWith("+1") && cleaned.length == 12 -> {
                val n = cleaned.substring(2)
                "+1 ${n.substring(0, 3)} ${n.substring(3, 6)} ${n.substring(6)}"
            }
            else -> cleaned
        }
    }

    /**
     * Masks middle digits of a phone number for privacy-safe screenshots (keeps prefix + last 4 digits).
     */
    fun maskPhoneNumber(formattedOrRaw: String): String {
        val digitIndices = formattedOrRaw.indices.filter { formattedOrRaw[it].isDigit() }
        if (digitIndices.size <= 6) return formattedOrRaw
        // Keep country code (if +XX) + 3 prefix digits, and last 4 digits
        val keepStart = if (formattedOrRaw.startsWith("+")) 5 else 3
        val keepEnd = 4
        if (digitIndices.size <= keepStart + keepEnd) return formattedOrRaw
        val maskSet = digitIndices.subList(keepStart, digitIndices.size - keepEnd).toSet()
        return buildString(formattedOrRaw.length) {
            formattedOrRaw.forEachIndexed { idx, ch ->
                append(if (idx in maskSet) '*' else ch)
            }
        }
    }

    /**
     * Parses a 5-6 digit HPLMN or 14-15 digit IMSI into "MCC-MNC" format (e.g., "460-11", "310-260").
     */
    fun parseHomePlmn(imsiOrOperator: String?): String? {
        if (imsiOrOperator.isNullOrBlank()) return null
        val digits = imsiOrOperator.filter { it.isDigit() }
        if (digits.length < 5) return null
        val mcc = digits.substring(0, 3)
        val mncLen = when {
            digits.length == 5 -> 2
            digits.length == 6 -> 3
            mcc in threeDigitMncMccs -> 3
            else -> 2
        }
        val mnc = digits.substring(3, (3 + mncLen).coerceAtMost(digits.length))
        return "$mcc-$mnc"
    }

    /**
     * Extracts the 5-6 digit HPLMN prefix from a full IMSI or operator string.
     */
    fun extractImsiPrefix(imsiOrOperator: String?): String? {
        val plmn = parseHomePlmn(imsiOrOperator) ?: return null
        return plmn.replace("-", "")
    }

    /**
     * Formats full or prefix-only IMSI cleanly, with optional privacy masking for screenshots.
     */
    fun formatImsiDisplay(identity: SimIdentityInfo, masked: Boolean): String {
        return when (identity.imsiStatus) {
            ImsiStatus.FULL -> {
                val raw = identity.imsi ?: return "--"
                if (masked && raw.length >= 10) {
                    val prefixLen = (identity.imsiPrefix?.length ?: 5).coerceAtMost(6)
                    val prefix = raw.take(prefixLen)
                    val tail = raw.takeLast(4)
                    "$prefix •••••• $tail"
                } else if (raw.length == 15) {
                    "${raw.substring(0, 5)} ${raw.substring(5, 10)} ${raw.substring(10)}"
                } else {
                    raw
                }
            }
            ImsiStatus.PREFIX_ONLY -> {
                val prefix = identity.imsiPrefix ?: return "--"
                "$prefix ••••••••••"
            }
            ImsiStatus.UNAVAILABLE -> "--"
        }
    }

    /**
     * Resolves a compact flag + ISO country badge from SIM country ISO or MCC.
     */
    fun formatCountryBadge(countryIso: String?, homePlmn: String?): String? {
        val iso = countryIso?.trim()?.uppercase(Locale.ROOT)?.takeIf { it.length == 2 }
            ?: homePlmn?.take(3)?.let { mccToIso[it] }
            ?: return null
        return isoCountryFlags[iso] ?: iso
    }
}
