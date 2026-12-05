package com.thearkspa.owner

import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure data guards shared by publishing, backup import and restore.
 * Keep this class free of Android APIs so its rules run in local JVM tests.
 */
internal object WebsiteSafetyRules {
    const val BACKUP_FORMAT = "the-ark-spa-owner-backup"
    const val BACKUP_SCHEMA_VERSION = 2
    const val REPOSITORY = "The-Ark-Spa/the-ark-spa-salon"
    const val WEBSITE_CONTENT_PATH = "data/site-content.json"

    private val requiredFields = listOf("menu", "offers", "gallery", "brand", "hero", "bookingMode")
    private val bookingSafetyFields = listOf(
        "bookingMode",
        "bookingEnabled",
        "websiteAppointmentsEnabled",
        "websiteBookingEnabled"
    )

    fun validateWebsiteContent(data: JSONObject) {
        requiredFields.forEach { key ->
            require(data.has(key) && !data.isNull(key)) { "Required website field is missing: $key" }
        }
        listOf("menu", "offers", "gallery").forEach { key ->
            require(data.opt(key) is JSONArray) { "Website field must remain an array: $key" }
        }
        require(data.optJSONObject("brand") != null) { "Website brand must be an object." }
        require(data.optJSONObject("hero") != null) { "Website hero must be an object." }
        require(data.optString("bookingMode").isNotBlank()) { "Website booking mode is missing." }

        val menu = data.getJSONArray("menu")
        for (index in 0 until menu.length()) {
            val service = menu.optJSONObject(index)
                ?: throw IllegalArgumentException("Menu entries must be valid service objects.")
            require(service.optString("name").isNotBlank()) { "Menu service name is missing." }
            require(service.optString("category").isNotBlank()) { "Menu service category is missing." }
            if (service.has("defaultRate") || service.has("manualRate") || service.has("manualEnabled")) {
                val defaultRate = service.optString("defaultRate")
                val manualRate = service.optString("manualRate")
                val manualEnabled = service.optBoolean("manualEnabled", false)
                require(defaultRate.isNotBlank()) { "Every managed service must retain its permanent Default Rate." }
                if (manualEnabled) {
                    require(manualRate.isNotBlank()) { "An enabled Manual Rate must contain a value." }
                    require(service.optString("rate") == manualRate) { "The website rate must match the active Manual Rate." }
                } else {
                    require(service.optString("rate") == defaultRate) { "A disabled Manual Rate must restore the permanent Default Rate." }
                }
            }
        }
        val hours = data.optJSONObject("hours")
        if (hours != null) {
            require(hours.optString("open").isNotBlank()) { "Opening time is required." }
            require(hours.optString("close").isNotBlank()) { "Closing time is required." }
        }
        val gallery = data.getJSONArray("gallery")
        for (index in 0 until gallery.length()) {
            require(gallery.opt(index) is String && gallery.optString(index).isNotBlank()) {
                "Gallery entries must be non-empty image paths or URLs."
            }
        }

        listOf("phone", "whatsapp").forEach { key ->
            val number = data.optString(key, "")
            require(number.matches(Regex("[0-9]{10}"))) {
                "Website $key number must contain exactly 10 digits."
            }
        }

        val offers = data.getJSONArray("offers")
        for (index in 0 until offers.length()) {
            val offer = offers.optJSONObject(index)
                ?: throw IllegalArgumentException("Offer entries must be valid objects.")
            val type = offer.optString("type")
            require(type == "percentage" || type == "special") { "Unsupported offer type." }

            val scope = offer.optString("scopeType", "all")
            require(scope in listOf("all", "category", "services")) {
                "Offer scope must be all, category or services."
            }

            if (type == "percentage") {
                val percent = offer.optDouble("percent", Double.NaN)
                require(percent.isFinite() && percent in 1.0..100.0 && percent % 1.0 == 0.0) {
                    "Percentage discounts must be whole numbers between 1 and 100."
                }
            } else {
                val rate = offer.optDouble("rate", Double.NaN)
                require(rate.isFinite() && rate > 0.0) {
                    "Special offer price must be greater than zero."
                }
            }

            if (scope == "services") {
                require((offer.optJSONArray("serviceNames")?.length() ?: 0) > 0) {
                    "Select at least one service for a services-only offer."
                }
            }
            if (scope == "category") {
                require(offer.optString("category").isNotBlank()) {
                    "Select a category for a category-only offer."
                }
            }
        }
    }

    fun createBackupDocument(
        content: JSONObject,
        createdAt: String,
        sourceSha: String,
        privateAppointments: JSONObject? = null,
        privateSourceSha: String? = null
    ): JSONObject {
        validateWebsiteContent(content)
        require(createdAt.isNotBlank()) { "Backup timestamp is missing." }
        require(sourceSha.isNotBlank()) { "Backup source SHA is missing." }
        val backup = JSONObject()
            .put("format", BACKUP_FORMAT)
            .put("schemaVersion", BACKUP_SCHEMA_VERSION)
            .put("createdAt", createdAt)
            .put("repository", REPOSITORY)
            .put("path", WEBSITE_CONTENT_PATH)
            .put("sourceSha", sourceSha)
            .put("websiteContent", JSONObject(content.toString()))
        if (privateAppointments != null) {
            validatePrivateAppointments(privateAppointments)
            require(!privateSourceSha.isNullOrBlank()) { "Private inbox backup SHA is missing." }
            backup.put("privateAppointments", JSONObject(privateAppointments.toString()))
                .put("privateSourceSha", privateSourceSha)
                .put("privateRepository", "The-Ark-Spa/the-ark-spa-private-data")
                .put("privatePath", "data/appointments.json")
        }
        return backup
    }

    fun parseBackupDocument(backup: JSONObject): JSONObject {
        require(backup.optString("format") == BACKUP_FORMAT) {
            "This is not a The Ark Spa owner backup."
        }
        require(backup.optInt("schemaVersion", -1) in 1..BACKUP_SCHEMA_VERSION) {
            "Unsupported backup version."
        }
        require(
            backup.optString("repository") == REPOSITORY &&
                backup.optString("path") == WEBSITE_CONTENT_PATH
        ) { "Backup belongs to a different repository or file." }
        require(backup.optString("createdAt").isNotBlank()) { "Backup timestamp is missing." }
        require(backup.optString("sourceSha").isNotBlank()) { "Backup source SHA is missing." }

        val content = backup.optJSONObject("websiteContent")
            ?: throw IllegalArgumentException("Backup does not contain website content.")
        validateWebsiteContent(content)
        if (backup.has("privateAppointments")) {
            require(backup.optString("privateRepository") == "The-Ark-Spa/the-ark-spa-private-data") {
                "Backup private repository does not match the owner data repository."
            }
            require(backup.optString("privatePath") == "data/appointments.json") {
                "Backup private inbox path does not match."
            }
            require(backup.optString("privateSourceSha").isNotBlank()) { "Private inbox source SHA is missing." }
            validatePrivateAppointments(backup.optJSONObject("privateAppointments")
                ?: throw IllegalArgumentException("Private inbox backup is invalid."))
        }
        return JSONObject(content.toString())
    }

    fun parsePrivateAppointmentsBackup(backup: JSONObject): JSONObject? {
        val privateData = backup.optJSONObject("privateAppointments") ?: return null
        validatePrivateAppointments(privateData)
        return JSONObject(privateData.toString())
    }

    private fun validatePrivateAppointments(data: JSONObject) {
        val appointments = data.optJSONArray("appointments")
            ?: throw IllegalArgumentException("Private inbox backup must contain an appointments array.")
        for (index in 0 until appointments.length()) {
            val appointment = appointments.optJSONObject(index)
                ?: throw IllegalArgumentException("Private appointment entries must be objects.")
            require(appointment.optString("id").isNotBlank()) { "Private appointment ID is missing." }
        }
    }

    /** Restore business content but never roll booking controls back from a backup. */
    fun prepareRestore(backupContent: JSONObject, currentLiveContent: JSONObject): JSONObject {
        validateWebsiteContent(backupContent)
        validateWebsiteContent(currentLiveContent)
        val restored = JSONObject(backupContent.toString())
        bookingSafetyFields.forEach { key ->
            if (currentLiveContent.has(key)) {
                restored.put(key, currentLiveContent.get(key))
            } else {
                restored.remove(key)
            }
        }
        validateWebsiteContent(restored)
        return restored
    }
}
