package com.thearkspa.owner

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WebsiteSafetyRulesTest {
    private fun validWebsite(): JSONObject = JSONObject()
        .put("phone", "9584885121")
        .put("whatsapp", "9584885121")
        .put("menu", JSONArray())
        .put("offers", JSONArray())
        .put("gallery", JSONArray())
        .put("brand", JSONObject().put("name", "The Ark Spa"))
        .put("hero", JSONObject())
        .put("bookingMode", "whatsapp")
        .put("bookingEnabled", true)
        .put("websiteAppointmentsEnabled", false)
        .put("websiteBookingEnabled", false)

    @Test
    fun acceptsCurrentWebsiteContentShape() {
        WebsiteSafetyRules.validateWebsiteContent(validWebsite())
    }

    @Test
    fun acceptsExistingServiceAndGalleryEntryShapes() {
        val data = validWebsite()
            .put("menu", JSONArray().put(JSONObject()
                .put("name", "Deep Tissue Massage")
                .put("category", "Full Body Massage")
                .put("duration", "60/90 minutes")
                .put("rate", "₹3499/4499")))
            .put("gallery", JSONArray().put("assets/spa-gallery-01.jpg"))
        WebsiteSafetyRules.validateWebsiteContent(data)
    }

    @Test
    fun acceptsManualRateOnlyWhenPermanentDefaultIsPreserved() {
        val service = JSONObject()
            .put("name", "Deep Tissue Massage")
            .put("category", "Full Body Massage")
            .put("rate", "₹900")
            .put("defaultRate", "₹1200")
            .put("manualRate", "₹900")
            .put("rateMode", "Manual")
        WebsiteSafetyRules.validateWebsiteContent(validWebsite().put("menu", JSONArray().put(service)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsManualRateWithoutPermanentDefault() {
        val service = JSONObject()
            .put("name", "Deep Tissue Massage")
            .put("category", "Full Body Massage")
            .put("rate", "₹900")
            .put("manualRate", "₹900")
            .put("rateMode", "Manual")
        WebsiteSafetyRules.validateWebsiteContent(validWebsite().put("menu", JSONArray().put(service)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsManualModeWhenPublishedRateDoesNotMatchOverride() {
        val service = JSONObject()
            .put("name", "Deep Tissue Massage")
            .put("category", "Full Body Massage")
            .put("rate", "₹1200")
            .put("defaultRate", "₹1200")
            .put("manualRate", "₹900")
            .put("rateMode", "Manual")
        WebsiteSafetyRules.validateWebsiteContent(validWebsite().put("menu", JSONArray().put(service)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsDefaultModeWhenPublishedRateDoesNotMatchBaseline() {
        val service = JSONObject()
            .put("name", "Deep Tissue Massage")
            .put("category", "Full Body Massage")
            .put("rate", "₹900")
            .put("defaultRate", "₹1200")
            .put("rateMode", "Default")
        WebsiteSafetyRules.validateWebsiteContent(validWebsite().put("menu", JSONArray().put(service)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsMissingRequiredField() {
        WebsiteSafetyRules.validateWebsiteContent(validWebsite().apply { remove("hero") })
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonArrayMenu() {
        WebsiteSafetyRules.validateWebsiteContent(validWebsite().put("menu", JSONObject()))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsMenuEntriesWithoutServiceObjects() {
        WebsiteSafetyRules.validateWebsiteContent(validWebsite().put("menu", JSONArray().put("bad-entry")))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsBrandWithWrongType() {
        WebsiteSafetyRules.validateWebsiteContent(validWebsite().put("brand", "not-an-object"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsGalleryEntriesThatAreNotImagePaths() {
        WebsiteSafetyRules.validateWebsiteContent(validWebsite().put("gallery", JSONArray().put(JSONObject())))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsPhoneWithFewerThanTenDigits() {
        WebsiteSafetyRules.validateWebsiteContent(validWebsite().put("phone", "958488512"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonNumericPhone() {
        WebsiteSafetyRules.validateWebsiteContent(validWebsite().put("whatsapp", "95848A5121"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonObjectOfferEntry() {
        WebsiteSafetyRules.validateWebsiteContent(validWebsite().put("offers", JSONArray().put("not-an-object")))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnknownOfferType() {
        val offer = JSONObject().put("type", "unknown").put("scopeType", "all")
        WebsiteSafetyRules.validateWebsiteContent(validWebsite().put("offers", JSONArray().put(offer)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsPercentageAboveOneHundred() {
        val offer = JSONObject().put("type", "percentage").put("percent", 101).put("scopeType", "all")
        WebsiteSafetyRules.validateWebsiteContent(validWebsite().put("offers", JSONArray().put(offer)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsFractionalPercentage() {
        val offer = JSONObject().put("type", "percentage").put("percent", 10.5).put("scopeType", "all")
        WebsiteSafetyRules.validateWebsiteContent(validWebsite().put("offers", JSONArray().put(offer)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsSpecialOfferWithZeroPrice() {
        val offer = JSONObject().put("type", "special").put("rate", 0).put("scopeType", "all")
        WebsiteSafetyRules.validateWebsiteContent(validWebsite().put("offers", JSONArray().put(offer)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsServicesScopeWithoutServices() {
        val offer = JSONObject().put("type", "special").put("rate", 999)
            .put("scopeType", "services").put("serviceNames", JSONArray())
        WebsiteSafetyRules.validateWebsiteContent(validWebsite().put("offers", JSONArray().put(offer)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsCategoryScopeWithoutCategory() {
        val offer = JSONObject().put("type", "special").put("rate", 999)
            .put("scopeType", "category").put("category", " ")
        WebsiteSafetyRules.validateWebsiteContent(validWebsite().put("offers", JSONArray().put(offer)))
    }

    @Test
    fun backupRoundTripContainsOnlyVersionedWebsiteContent() {
        val source = validWebsite()
        val backup = WebsiteSafetyRules.createBackupDocument(source, "2026-12-03T12:00:00Z", "abc123")
        val restored = WebsiteSafetyRules.parseBackupDocument(JSONObject(backup.toString()))
        assertEquals(source.toString(), restored.toString())
        assertEquals(1, backup.getInt("schemaVersion"))
        assertEquals(WebsiteSafetyRules.REPOSITORY, backup.getString("repository"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsBackupFromAnotherRepository() {
        val backup = WebsiteSafetyRules.createBackupDocument(validWebsite(), "2026-12-03T12:00:00Z", "abc123")
        backup.put("repository", "someone/else")
        WebsiteSafetyRules.parseBackupDocument(backup)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnsupportedBackupVersion() {
        val backup = WebsiteSafetyRules.createBackupDocument(validWebsite(), "2026-12-03T12:00:00Z", "abc123")
        backup.put("schemaVersion", 2)
        WebsiteSafetyRules.parseBackupDocument(backup)
    }

    @Test
    fun restorePreservesCurrentBookingSafetyFlags() {
        val backup = validWebsite()
            .put("bookingMode", "appointment")
            .put("bookingEnabled", false)
            .put("websiteAppointmentsEnabled", true)
            .put("websiteBookingEnabled", true)
            .put("address", "Old address")
        val live = validWebsite()
            .put("bookingMode", "whatsapp")
            .put("bookingEnabled", true)
            .put("websiteAppointmentsEnabled", false)
            .put("websiteBookingEnabled", false)
            .put("address", "Current address")

        val restored = WebsiteSafetyRules.prepareRestore(backup, live)

        assertEquals("whatsapp", restored.getString("bookingMode"))
        assertTrue(restored.getBoolean("bookingEnabled"))
        assertFalse(restored.getBoolean("websiteAppointmentsEnabled"))
        assertFalse(restored.getBoolean("websiteBookingEnabled"))
        assertEquals("Old address", restored.getString("address"))
    }

    @Test
    fun restoreRemovesBookingFlagsMissingFromCurrentLiveData() {
        val backup = validWebsite().put("websiteAppointmentsEnabled", true)
        val live = validWebsite().apply { remove("websiteAppointmentsEnabled") }
        val restored = WebsiteSafetyRules.prepareRestore(backup, live)
        assertFalse(restored.has("websiteAppointmentsEnabled"))
    }

    @Test
    fun acceptsConfiguredTwelveHourBusinessHours() {
        WebsiteSafetyRules.validateWebsiteContent(validWebsite()
            .put("openingTime", "11:00 AM")
            .put("closingTime", "9:00 PM"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsClosingTimeBeforeOpeningTime() {
        WebsiteSafetyRules.validateWebsiteContent(validWebsite()
            .put("openingTime", "9:00 PM")
            .put("closingTime", "11:00 AM"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsOnlyOneBusinessHourField() {
        WebsiteSafetyRules.validateWebsiteContent(validWebsite().put("openingTime", "11:00 AM"))
    }
}
