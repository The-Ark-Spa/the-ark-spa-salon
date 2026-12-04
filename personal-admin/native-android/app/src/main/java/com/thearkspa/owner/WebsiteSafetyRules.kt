package com.thearkspa.owner

import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure data guards shared by publishing, backup import and restore.
 * Keep this class free of Android APIs so its rules run in local JVM tests.
 */
internal object WebsiteSafetyRules {
    const val BACKUP_FORMAT = "the-ark-spa-owner-backup"
    const val BACKUP_SCHEMA_VERSION = 1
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
        if (data.has("openingTime") || data.has("closingTime")) {
            val opening = data.optString("openingTime")
            val closing = data.optString("closingTime")
            require(opening.isNotBlank() && closing.isNotBlank() && isValidTimeRange(opening, closing)) {
                "Opening and closing times must both be valid, and closing time must be later."
            }
        }

        val menu = data.getJSONArray("menu")
        for (index in 0 until menu.length()) {
            val service = menu.optJSONObject(index)
                ?: throw IllegalArgumentException("Menu entries must be valid service objects.")
            require(service.optString("name").isNotBlank()) { "Menu service name is missing." }
            require(service.optString("category").isNotBlank()) { "Menu service category is missing." }
            if (service.has("rateMode")) {
                val mode = service.optString("rateMode")
                require(mode == "Default" || mode == "Manual") { "Service rate mode must be Default or Manual." }
                require(service.optString("defaultRate").isNotBlank()) { "Permanent Default Rate cannot be empty." }
                if (mode == "Manual") {
                    require(service.optString("manualRate").isNotBlank()) { "Manual mode requires a Manual Rate." }
                    require(service.optString("rate") == service.optString("manualRate")) {
                        "Published service rate must match the active Manual Rate."
                    }
                } else {
                    require(service.optString("rate") == service.optString("defaultRate")) {
                        "Published service rate must match the permanent Default Rate."
                    }
                }
            }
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

    fun createBackupDocument(content: JSONObject, createdAt: String, sourceSha: String): JSONObject {
        validateWebsiteContent(content)
        require(createdAt.isNotBlank()) { "Backup timestamp is missing." }
        require(sourceSha.isNotBlank()) { "Backup source SHA is missing." }
        return JSONObject()
            .put("format", BACKUP_FORMAT)
            .put("schemaVersion", BACKUP_SCHEMA_VERSION)
            .put("createdAt", createdAt)
            .put("repository", REPOSITORY)
            .put("path", WEBSITE_CONTENT_PATH)
            .put("sourceSha", sourceSha)
            .put("websiteContent", JSONObject(content.toString()))
    }

    fun parseBackupDocument(backup: JSONObject): JSONObject {
        require(backup.optString("format") == BACKUP_FORMAT) {
            "This is not a The Ark Spa owner backup."
        }
        require(backup.optInt("schemaVersion", -1) == BACKUP_SCHEMA_VERSION) {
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
        return JSONObject(content.toString())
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
