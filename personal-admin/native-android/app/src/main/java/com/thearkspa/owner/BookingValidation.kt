package com.thearkspa.owner

import java.time.LocalDate
import java.time.LocalTime

internal object BookingValidation {
    fun validPhone(value: String): Boolean = Regex("^[0-9+() -]{7,20}$").matches(value.trim())
    fun validDate(value: String): Boolean = try { LocalDate.parse(value).toString() == value } catch (_: Exception) { false }
    fun validTime(value: String): Boolean = Regex("^(?:[01][0-9]|2[0-3]):[0-5][0-9]$").matches(value)
}
