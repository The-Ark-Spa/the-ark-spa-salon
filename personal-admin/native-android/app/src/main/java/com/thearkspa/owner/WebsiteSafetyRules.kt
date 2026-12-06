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
        "whatsappBookingEnabled",
        "websiteAppointmentsEnabled",
        "websiteBookingEnabled",
        "appBookingEnabled"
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
        if (data.has("businessHours")) {
            val hours = data.optJSONObject("businessHours")
                ?: throw IllegalArgumentException("Business hours must be an object.")
            require(hours.optString("days").isNotBlank() && hours.optString("days").length <= 60) { "Business opening days are invalid." }
            val timePattern = Regex("^(0?[1-9]|1[0-2]):[0-5][0-9] ?([AaPp][Mm])$")
            require(timePattern.matches(hours.optString("openingTime")) && timePattern.matches(hours.optString("closingTime"))) {
                "Business opening and closing times must use a valid 12-hour time such as 11:00 AM."
            }
        }

        if (data.has("businessHours")) {
            val brand = data.optJSONObject("brand")
        if (brand != null) {
            val logo = brand.optString("logoUrl").trim()
            require(logo.isEmpty() || logo.startsWith("https://") || logo.startsWith("assets/")) { "Logo must use an HTTPS URL or an assets path." }
        }
        val hero = data.optJSONObject("hero")
        if (hero != null) {
            val image = hero.optString("imageUrl").trim()
            require(image.isEmpty() || image.startsWith("https://") || image.startsWith("assets/")) { "Hero image must use an HTTPS URL or an assets path." }
        }
        val hours = data.getJSONObject("businessHours")
            if (hours.has("isOpen")) require(hours.opt("isOpen") is Boolean) { "Business open status must be true or false." }
            require(hours.optString("specialHours").length <= 500) { "Special-hours notice is too long." }
        }
        if (data.has("email")) {
            val email = data.optString("email").trim()
            require(email.isEmpty() || (email.length <= 254 && Regex("^[^\\\\s@]+@[^\\\\s@]+\\\\.[^\\\\s@]+$").matches(email))) { "Contact email address is invalid." }
        }
        if (data.has("mapUrl")) {
            val mapUrl = data.optString("mapUrl").trim()
            require(mapUrl.isEmpty() || mapUrl.startsWith("https://") || mapUrl.startsWith("http://")) { "Google Maps link must be an HTTP or HTTPS URL." }
        }
        if (data.has("websiteContent")) {
            val pages = data.optJSONObject("websiteContent") ?: throw IllegalArgumentException("Website Content must be an object.")
            val allowedPages = setOf("home", "aboutus", "therapies", "services", "offers", "contact", "other")
            val keys = pages.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                require(key in allowedPages) { "Unsupported website content section: $key" }
                val section = pages.optJSONObject(key) ?: throw IllegalArgumentException("Website content section is invalid.")
                listOf("heading", "subheading", "description", "paragraphs", "buttonText", "buttonLink", "imageUrl").forEach { field ->
                    require(section.optString(field).length <= 5000) { "Website content $field is too long." }
                }
                val buttonLink = section.optString("buttonLink").trim()
                require(buttonLink.isEmpty() || isSafeLink(buttonLink)) { "Website content button link is not a safe URL." }
                val imageUrl = section.optString("imageUrl").trim()
                require(imageUrl.isEmpty() || imageUrl.startsWith("https://") || imageUrl.startsWith("assets/")) { "Website content image must be HTTPS or an assets path." }
            }
        }
        if (data.has("forms")) {
            val forms = data.optJSONObject("forms") ?: throw IllegalArgumentException("Forms settings must be an object.")
            if (forms.has("appointment")) {
                val form = forms.optJSONObject("appointment") ?: throw IllegalArgumentException("Appointment form settings are invalid.")
                listOf("title", "instructions", "submitText", "successMessage", "errorMessage").forEach { field ->
                    require(form.optString(field).length <= 1000) { "Appointment form $field is too long." }
                }
                listOf("labels", "placeholders", "required", "options").forEach { field ->
                    if (form.has(field)) require(form.optJSONObject(field) != null) { "Appointment form $field settings are invalid." }
                }
                val required = form.optJSONObject("required")
                if (required?.has("name") == true) require(required.opt("name") is Boolean) { "Name required setting must be true or false." }
                val options = form.optJSONObject("options")?.optJSONArray("guestCount")
                if (options != null) {
                    require(options.length() in 1..4) { "Guest count options must contain 1 to 4 choices." }
                    for (index in 0 until options.length()) require(options.optString(index) in setOf("1", "2", "3", "4")) { "Guest count options must be selected from 1 to 4." }
                }
            }
        }
        if (data.has("footer")) {
            val footer = data.optJSONObject("footer") ?: throw IllegalArgumentException("Footer settings must be an object.")
            listOf("heading", "about", "contactInfo", "linksText", "copyright").forEach { field ->
                require(footer.optString(field).length <= 2000) { "Footer $field is too long." }
            }
            footer.optString("linksText").lineSequence().filter { it.isNotBlank() }.forEach { line ->
                val parts = line.split("|", limit = 2)
                require(parts.size == 2 && parts[0].isNotBlank() && isSafeLink(parts[1].trim())) { "Footer links must use LABEL | HTTPS URL or a relative URL." }
            }
        }
        if (data.has("galleryDefaults")) require(data.optJSONArray("galleryDefaults") != null) { "Original gallery defaults must be an array." }
        if (data.has("galleryLibrary")) {
            val library = data.optJSONObject("galleryLibrary") ?: throw IllegalArgumentException("Gallery library must be an object.")
            require((library.optJSONArray("images")?.length() ?: 0) <= 100) { "Gallery library contains too many image references." }
        }

        val menu = data.getJSONArray("menu")
        for (index in 0 until menu.length()) {
            val service = menu.optJSONObject(index)
                ?: throw IllegalArgumentException("Menu entries must be valid service objects.")
            require(service.optString("name").isNotBlank()) { "Menu service name is missing." }
            require(service.optString("category").isNotBlank()) { "Menu service category is missing." }
        }
        val gallery = data.getJSONArray("gallery")
        require(gallery.length() <= 20) { "Gallery supports up to 20 active images." }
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

    private fun isSafeLink(value: String): Boolean =
        value.startsWith("https://") || value.startsWith("http://") || value.startsWith("/") || value.startsWith("./") || value.startsWith("#")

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
        val format = backup.optString("format")
        if (format == "the-ark-spa-github-local-backup" && backup.optInt("version", -1) == 1) {
            val legacyContent = backup.optJSONObject("siteContent")
                ?: throw IllegalArgumentException("Legacy backup does not contain website content.")
            validateWebsiteContent(legacyContent)
            return JSONObject(legacyContent.toString())
        }
        require(format == BACKUP_FORMAT) { "This is not a The Ark Spa owner backup." }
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
