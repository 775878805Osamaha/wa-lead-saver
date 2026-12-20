package com.example.util

import com.example.data.database.entity.LeadEntity

internal object CustomerNumbers {
    private val formatted = Regex("""\+?[0-9][0-9 ()\u00a0.-]*""")

    fun manual(raw: String, country: String): String? {
        val value = PhoneNumberHelper.cleanText(raw).trim()
        if (value.length > 24 || !formatted.matches(value) || value.count(Char::isDigit) < 7) return null
        return PhoneNumberHelper.normalize(value, country).takeIf(PhoneNumberHelper::isValidPhoneNumber)
    }

    fun queryDigits(raw: String): String? {
        val value = PhoneNumberHelper.cleanText(raw).trim()
        if (!formatted.matches(value)) return null
        val digits = value.filter(Char::isDigit)
        return if (digits.startsWith("00") && digits.length > 2) digits.drop(2) else digits
    }

    fun matches(lead: LeadEntity, digits: String): Boolean =
        digits.isNotEmpty() && (lead.normalizedNumber.contains(digits) ||
            PhoneNumberHelper.cleanText(lead.phoneNumber).filter(Char::isDigit).contains(digits))

    fun bulkCandidates(rows: List<LeadEntity>): List<LeadEntity> {
        val blocked = rows.filter { it.isSaved || it.tags.contains("NEEDS_REVIEW", true) }
            .mapTo(hashSetOf()) { it.normalizedNumber }
        return rows.filter { it.normalizedNumber !in blocked &&
            PhoneNumberHelper.isValidPhoneNumber(it.normalizedNumber) }
            .distinctBy { it.normalizedNumber }
    }
}
