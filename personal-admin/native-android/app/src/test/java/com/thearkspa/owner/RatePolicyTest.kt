package com.thearkspa.owner

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RatePolicyTest {
    @Test fun defaultModeUsesPermanentRate() {
        assertEquals("₹1200", effectiveRate("₹1200", "₹900", "Default"))
    }

    @Test fun manualModeUsesTemporaryOverride() {
        assertEquals("₹900", effectiveRate("₹1200", "₹900", "Manual"))
    }

    @Test fun emptyManualOverrideFallsBackToPermanentRate() {
        assertEquals("₹1200", effectiveRate("₹1200", "", "Manual"))
    }

    @Test fun editingPermanentDefaultDoesNotOverwriteActiveManualRate() {
        val service = JSONObject().put("rate", "₹900").put("defaultRate", "₹1200")
            .put("manualRate", "₹900").put("rateMode", "Manual")
        savePermanentDefault(service, "₹1500")
        assertEquals("₹1500", service.getString("defaultRate"))
        assertEquals("₹900", service.getString("rate"))
        assertEquals("₹900", service.getString("manualRate"))
    }

    @Test fun editingPermanentDefaultUpdatesEffectiveRateInDefaultMode() {
        val service = JSONObject().put("rate", "₹1200").put("rateMode", "Default")
        savePermanentDefault(service, "₹1500")
        assertEquals("₹1500", service.getString("defaultRate"))
        assertEquals("₹1500", service.getString("rate"))
    }

    @Test fun manualRateEditOnlyChangesEffectiveRateWhenManualModeIsActive() {
        val service = JSONObject().put("rate", "₹1200").put("defaultRate", "₹1200")
            .put("rateMode", "Default")
        saveManualRate(service, "₹900")
        assertEquals("₹1200", service.getString("rate"))
        assertEquals("₹900", service.getString("manualRate"))
        setRateMode(service, manual = true)
        assertEquals("₹900", service.getString("rate"))
        assertEquals("₹1200", service.getString("defaultRate"))
    }

    @Test fun switchingBackToDefaultRestoresSavedBaselineAndClearsOverride() {
        val service = JSONObject().put("rate", "₹900").put("defaultRate", "₹1200")
            .put("manualRate", "₹900").put("rateMode", "Manual")
        setRateMode(service, manual = false)
        assertEquals("₹1200", service.getString("rate"))
        assertEquals("₹1200", service.getString("defaultRate"))
        assertEquals("Default", service.getString("rateMode"))
        assertFalse(service.has("manualRate"))
    }

    @Test fun cannotEnableManualModeWithoutManualRate() {
        val service = JSONObject().put("rate", "₹1200").put("defaultRate", "₹1200")
        try {
            setRateMode(service, manual = true)
            throw AssertionError("Expected missing Manual Rate to be rejected.")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message!!.contains("Manual Rate"))
        }
    }
}
