package com.thearkspa.owner

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BookingValidationTest {
    @Test fun acceptsValidPhoneDateAndTime() {
        assertTrue(BookingValidation.validPhone("+91 9876543210"))
        assertTrue(BookingValidation.validDate("2026-12-22"))
        assertTrue(BookingValidation.validTime("14:30"))
    }

    @Test fun rejectsInvalidPhoneDateAndTime() {
        assertFalse(BookingValidation.validPhone("12"))
        assertFalse(BookingValidation.validDate("2026-02-30"))
        assertFalse(BookingValidation.validTime("25:90"))
    }
}
