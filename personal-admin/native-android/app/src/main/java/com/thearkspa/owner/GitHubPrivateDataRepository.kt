package com.thearkspa.owner

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant

internal data class PrivateAppointment(
    val id: String,
    val name: String,
    val phone: String,
    val date: String,
    val time: String,
    val service: String,
    val status: String,
    val createdAt: String,
    val peopleCount: Int = 1,
    val duration: String = "",
    val offer: String = "",
    val price: String = "",
    val channel: String = "",
    val fullDetails: String = ""
)

internal data class PrivateAppointmentsSnapshot(
    val appointments: List<PrivateAppointment>,
    val sha: String
)

internal data class PrivateOwnerSettingsSnapshot(
    val document: JSONObject,
    val sha: String
)

internal data class PrivateDataSnapshot(
    val appointmentsDocument: JSONObject,
    val appointmentsSha: String,
    val settingsDocument: JSONObject,
    val settingsSha: String
)

/** Owner-authorized access to the private operational-data repository. */
internal class GitHubPrivateDataRepository {
    fun verifyAccess(token: String) {
        val metadata = JSONObject(request("GET", "", token, null, repositoryRoot = true))
        val permissions = metadata.optJSONObject("permissions")
            ?: throw IOException("GitHub did not report permissions for the private owner-data repository.")
        if (!permissions.optBoolean("pull")) throw IOException("Token does not have read access to the private owner-data repository.")
        if (!permissions.optBoolean("push")) throw IOException("Token needs Contents write permission on the private owner-data repository.")
        readAll(token)
    }

    private fun validateAppointmentsDocument(document: JSONObject) {
        if (document.optInt("schemaVersion", 0) != 1) throw IOException("Unsupported private appointments schema version.")
        val rows = document.optJSONArray("appointments")
            ?: throw IOException("Private appointments list is missing or invalid.")
        val ids = mutableSetOf<String>()
        for (index in 0 until rows.length()) {
            val item = rows.optJSONObject(index) ?: throw IOException("Appointment record ${index + 1} is invalid.")
            val id = item.optString("id").trim()
            val customer = item.optJSONObject("customer") ?: throw IOException("Appointment record ${index + 1} has no customer object.")
            val service = item.optJSONObject("service") ?: throw IOException("Appointment record ${index + 1} has no service object.")
            val booking = item.optJSONObject("booking") ?: throw IOException("Appointment record ${index + 1} has no booking object.")
            if (id.isBlank() || !ids.add(id)) throw IOException("Appointment record ${index + 1} has a missing or duplicate ID.")
            try { Instant.parse(item.optString("createdAt")) } catch (_: Exception) { throw IOException("Appointment record ${index + 1} has an invalid creation timestamp.") }
            if (!item.has("status") || item.optString("status") !in VALID_STATUSES) throw IOException("Appointment record ${index + 1} has an invalid or missing status.")
            if (customer.optString("name").length > 120 || !customer.optString("phone").matches(Regex("^[0-9+() -]{7,20}$"))) throw IOException("Appointment record ${index + 1} has invalid customer details.")
            if (service.optString("name").isBlank()) throw IOException("Appointment record ${index + 1} has no service name.")
            try { java.time.LocalDate.parse(booking.optString("date")) } catch (_: Exception) { throw IOException("Appointment record ${index + 1} has an invalid booking date.") }
            if (!booking.optString("time").matches(Regex("^([01]\\d|2[0-3]):[0-5]\\d$"))) throw IOException("Appointment record ${index + 1} has an invalid booking time.")
            if (booking.optString("channel") !in setOf("whatsapp", "website", "app", "app+website", "phone", "walk_in")) throw IOException("Appointment record ${index + 1} has an invalid booking channel.")
        }
    }

    /**
     * Idempotently append a website booking to the private inbox.
     * Re-reads the current SHA and retries conflicts; a repeated booking ID is never duplicated.
     */
    fun appendWebsiteBooking(token: String, payload: JSONObject): String {
        validateWebsiteBookingPayload(payload)
        repeat(3) { attempt ->
            val current = readFile(APPOINTMENTS_PATH, token)
            val document = decodeDocument(current)
            validateAppointmentsDocument(document)
            val rows = document.getJSONArray("appointments")
            val bookingId = payload.getString("id")
            for (index in 0 until rows.length()) {
                val existing = rows.optJSONObject(index) ?: continue
                if (existing.optString("id") == bookingId) return "already-saved"
            }
            rows.put(toPrivateAppointmentRecord(payload))
            document.put("updatedAt", Instant.now().toString())
            validateAppointmentsDocument(document)
            try {
                return writeDocument(APPOINTMENTS_PATH, token, document, current.getString("sha"),
                    "Receive website appointment " + bookingId.take(12))
            } catch (error: IOException) {
                val conflict = error.message.orEmpty().contains("HTTP 409") || error.message.orEmpty().contains("HTTP 422")
                if (!conflict || attempt == 2) throw error
            }
        }
        throw IOException("Booking inbox changed repeatedly. Retry the booking.")
    }

    private fun validateWebsiteBookingPayload(payload: JSONObject) {
        if (payload.optString("format") != "the-ark-spa-booking-intake" ||
            payload.optInt("schemaVersion") != 1 || payload.optString("source") != "website") {
            throw IOException("Unsupported website booking format.")
        }
        val id = payload.optString("id").trim()
        if (!id.matches(Regex("^[A-Za-z0-9_-]{8,100}$"))) throw IOException("Booking ID is invalid.")
        try { Instant.parse(payload.optString("createdAt")) } catch (_: Exception) { throw IOException("Booking timestamp is invalid.") }
        val customer = payload.optJSONObject("customer") ?: throw IOException("Customer details are missing.")
        val name = customer.optString("name").trim()
        val phone = customer.optString("phone").trim()
        if (name.length > 120) throw IOException("Customer name is invalid.")
        if (!phone.matches(Regex("^[6-9][0-9]{9}$"))) throw IOException("Customer mobile number is invalid.")
        val slot = payload.optJSONObject("requestedSlot") ?: throw IOException("Appointment slot is missing.")
        try { java.time.LocalDate.parse(slot.optString("date")) } catch (_: Exception) { throw IOException("Appointment date is invalid.") }
        if (!slot.optString("time").matches(Regex("^([01]\\d|2[0-3]):[0-5]\\d$"))) throw IOException("Appointment time is invalid.")
        val selections = payload.optJSONArray("selections") ?: throw IOException("Booking selections are missing.")
        if (selections.length() !in 1..4) throw IOException("Booking must contain 1 to 4 selections.")
        for (index in 0 until selections.length()) {
            val selection = selections.optJSONObject(index) ?: throw IOException("Booking selection is invalid.")
            if (selection.optString("service").isBlank() || selection.optString("duration").isBlank()) {
                throw IOException("Booking selection " + (index + 1) + " is incomplete.")
            }
            if (selection.has("quotedPrice") && !selection.isNull("quotedPrice")) {
                val price = selection.opt("quotedPrice").toString().toDoubleOrNull()
                if (price == null || price < 0.0) throw IOException("Booking price is invalid.")
            }
        }
        val destinations = payload.optJSONObject("destinations") ?: throw IOException("Booking destinations are missing.")
        if (!destinations.optBoolean("website") && !destinations.optBoolean("app")) throw IOException("No private booking destination is enabled.")
    }

    private fun toPrivateAppointmentRecord(payload: JSONObject): JSONObject {
        val customer = payload.getJSONObject("customer")
        val slot = payload.getJSONObject("requestedSlot")
        val selections = payload.getJSONArray("selections")
        val serviceNames = mutableListOf<String>()
        val details = JSONArray()
        var totalPrice = 0.0
        var totalMinutes = 0
        for (index in 0 until selections.length()) {
            val selection = selections.getJSONObject(index)
            val name = selection.getString("service").trim()
            val duration = selection.getString("duration").trim()
            serviceNames.add(name)
            val price = if (selection.isNull("quotedPrice")) null else selection.optDouble("quotedPrice")
            if (price != null) totalPrice += price
            val minutes = Regex("\\d+").find(duration)?.value?.toIntOrNull()
            if (minutes != null) totalMinutes += minutes
            details.put(JSONObject()
                .put("person", selection.optInt("person", index + 1))
                .put("service", name)
                .put("offer", selection.optString("offer"))
                .put("duration", duration)
                .put("quotedPrice", price ?: JSONObject.NULL))
        }
        val service = JSONObject().put("name", serviceNames.joinToString(" + ").take(160))
            .put("durationMinutes", if (totalMinutes > 0) totalMinutes else JSONObject.NULL)
            .put("quotedPrice", totalPrice)
        return JSONObject()
            .put("id", payload.getString("id"))
            .put("createdAt", payload.getString("createdAt"))
            .put("updatedAt", JSONObject.NULL)
            .put("status", "new")
            .put("customer", JSONObject().put("name", customer.getString("name").trim()).put("phone", customer.getString("phone").trim()))
            .put("service", service)
            .put("booking", JSONObject()
                .put("date", slot.getString("date"))
                .put("time", slot.getString("time"))
                .put("channel", run { val destinations = payload.optJSONObject("destinations") ?: JSONObject(); when { destinations.optBoolean("app") && destinations.optBoolean("website") -> "app+website"; destinations.optBoolean("app") -> "app"; else -> "website" } })
                .put("message", ("Website booking selections: " + details.toString()).take(4000)))
    }

    fun readAppointments(token: String): PrivateAppointmentsSnapshot {
        val file = readFile(APPOINTMENTS_PATH, token)
        val document = decodeDocument(file)
        validateAppointmentsDocument(document)
        val rows = document.getJSONArray("appointments")
        val appointments = buildList {
            for (index in 0 until rows.length()) {
                val item = rows.optJSONObject(index)
                    ?: throw IOException("Appointment record ${index + 1} is invalid.")
                val customer = item.optJSONObject("customer") ?: JSONObject()
                val service = item.optJSONObject("service") ?: JSONObject()
                val booking = item.optJSONObject("booking") ?: JSONObject()
                val id = item.optString("id").trim()
                val name = customer.optString("name").trim()
                val phone = customer.optString("phone").trim()
                val date = booking.optString("date").trim()
                val time = booking.optString("time").trim()
                require(id.isNotEmpty()) { "Appointment record ${index + 1} has no ID." }
                require(name.length <= 120) { "Appointment record ${index + 1} has an invalid customer name." }
                require(phone.matches(Regex("^[0-9+() -]{7,20}$"))) { "Appointment record ${index + 1} has an invalid phone number." }
                require(item.optString("status", "new") in VALID_STATUSES) { "Appointment record ${index + 1} has an invalid status." }
                require(date.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) { "Appointment record ${index + 1} has an invalid booking date." }
                require(time.matches(Regex("^([01]\\d|2[0-3]):[0-5]\\d$"))) { "Appointment record ${index + 1} has an invalid booking time." }
                require(service.optString("name").isNotBlank()) { "Appointment record ${index + 1} has no service name." }
                val message = booking.optString("message").trim()
                val detailText = message.substringAfter("Website booking selections:", "").trim()
                val detailRows = try { if (detailText.startsWith("[")) org.json.JSONArray(detailText) else org.json.JSONArray() } catch (_: Exception) { org.json.JSONArray() }
                val people = linkedSetOf<Int>()
                val durations = linkedSetOf<String>()
                val offers = linkedSetOf<String>()
                for (detailIndex in 0 until detailRows.length()) {
                    val detail = detailRows.optJSONObject(detailIndex) ?: continue
                    detail.optInt("person", detailIndex + 1).takeIf { it > 0 }?.let { people.add(it) }
                    detail.optString("duration").takeIf { it.isNotBlank() }?.let { durations.add(it) }
                    detail.optString("offer").takeIf { it.isNotBlank() }?.let { offers.add(it) }
                }
                add(PrivateAppointment(
                    id = id,
                    name = name,
                    phone = phone,
                    date = date,
                    time = time,
                    service = service.optString("name"),
                    status = item.optString("status", "new"),
                    createdAt = item.optString("createdAt"),
                    peopleCount = people.size.coerceAtLeast(1),
                    duration = durations.joinToString(" + ").ifBlank { service.optString("durationMinutes").takeIf { it.isNotBlank() }?.plus(" min") ?: "" },
                    offer = offers.joinToString(", "),
                    price = service.opt("quotedPrice")?.toString()?.takeUnless { it == "null" || it.isBlank() } ?: "",
                    channel = booking.optString("channel"),
                    fullDetails = message
                ))
            }
        }
        return PrivateAppointmentsSnapshot(appointments, file.getString("sha"))
    }

    fun readOwnerSettingsSnapshot(token: String): PrivateOwnerSettingsSnapshot {
        val file = readFile(OWNER_SETTINGS_PATH, token)
        val document = decodeDocument(file)
        if (document.optInt("schemaVersion", 0) != 1) {
            throw IOException("Unsupported private owner settings schema version.")
        }
        val settings = document.optJSONObject("settings")
            ?: throw IOException("Private owner settings object is missing or invalid.")
        return PrivateOwnerSettingsSnapshot(JSONObject(document.toString()).put("settings", JSONObject(settings.toString())), file.getString("sha"))
    }

    fun readOwnerSettings(token: String): JSONObject = readOwnerSettingsSnapshot(token).document

    fun readAll(token: String): PrivateDataSnapshot {
        val appointmentsFile = readFile(APPOINTMENTS_PATH, token)
        val settingsFile = readFile(OWNER_SETTINGS_PATH, token)
        val appointments = decodeDocument(appointmentsFile)
        val settings = decodeDocument(settingsFile)
        validateAppointmentsDocument(appointments)
        if (settings.optInt("schemaVersion", 0) != 1 || settings.optJSONObject("settings") == null) {
            throw IOException("Private owner settings document failed schema validation.")
        }
        return PrivateDataSnapshot(
            appointments, appointmentsFile.getString("sha"),
            settings, settingsFile.getString("sha")
        )
    }

    /** Save against the SHA the editor originally loaded; stale edits are rejected. */
    fun updateOwnerSettings(token: String, settings: JSONObject, expectedSha: String): String {
        require(settings.length() <= 100) { "Private settings contain too many top-level entries." }
        val current = readFile(OWNER_SETTINGS_PATH, token)
        if (current.optString("sha") != expectedSha) {
            throw IOException("Private owner settings changed on GitHub. Refresh before saving to avoid overwriting another Admin's changes.")
        }
        val document = decodeDocument(current)
        document.put("settings", JSONObject(settings.toString()))
        document.put("updatedAt", Instant.now().toString())
        return writeDocument(OWNER_SETTINGS_PATH, token, document, current.getString("sha"),
            "Update private Ark owner settings from Owner App")
    }

    /** Delete only the selected private appointment, retrying SHA conflicts safely. */
    fun deleteAppointment(token: String, id: String): String {
        require(id.isNotBlank()) { "Appointment ID is required." }
        repeat(3) { attempt ->
            val current = readFile(APPOINTMENTS_PATH, token)
            val document = decodeDocument(current)
            validateAppointmentsDocument(document)
            val rows = document.getJSONArray("appointments")
            var found = false
            for (index in 0 until rows.length()) {
                val item = rows.optJSONObject(index) ?: continue
                if (item.optString("id") == id) {
                    rows.remove(index)
                    found = true
                    break
                }
            }
            if (!found) throw IOException("Appointment not found. Refresh the private inbox.")
            document.put("updatedAt", Instant.now().toString())
            validateAppointmentsDocument(document)
            try {
                return writeDocument(APPOINTMENTS_PATH, token, document, current.getString("sha"),
                    "Delete private Ark appointment from Owner App")
            } catch (error: IOException) {
                val conflict = error.message.orEmpty().contains("HTTP 409") || error.message.orEmpty().contains("HTTP 422")
                if (!conflict || attempt == 2) throw error
            }
        }
        throw IOException("Appointment inbox changed repeatedly. Refresh and try again.")
    }

    /** Re-read/re-apply only the selected appointment status on conflicts. */
    fun updateStatus(token: String, id: String, status: String): String {
        require(status in VALID_STATUSES) { "Unsupported appointment status." }
        repeat(3) { attempt ->
            val current = readFile(APPOINTMENTS_PATH, token)
            val document = decodeDocument(current)
            validateAppointmentsDocument(document)
            val rows = document.getJSONArray("appointments")
            var found = false
            for (index in 0 until rows.length()) {
                val item = rows.optJSONObject(index) ?: continue
                if (item.optString("id") == id) {
                    item.put("status", status)
                    item.put("updatedAt", Instant.now().toString())
                    found = true
                    break
                }
            }
            if (!found) throw IOException("Appointment not found. Refresh the private inbox.")
            document.put("updatedAt", Instant.now().toString())
            validateAppointmentsDocument(document)
            try {
                return writeDocument(APPOINTMENTS_PATH, token, document, current.getString("sha"),
                    "Update private Ark appointment status from Owner App")
            } catch (error: IOException) {
                val conflict = error.message.orEmpty().contains("HTTP 409") || error.message.orEmpty().contains("HTTP 422")
                if (!conflict || attempt == 2) throw error
            }
        }
        throw IOException("Appointment changed repeatedly. Refresh the private inbox.")
    }

    /** Create a versioned private-repository snapshot containing both private data documents. */
    fun createBackup(token: String, snapshot: PrivateDataSnapshot = readAll(token)): String {
        val verification = readAll(token)
        if (verification.appointmentsSha != snapshot.appointmentsSha || verification.settingsSha != snapshot.settingsSha) {
            throw IOException("Private data changed while the backup was being prepared. Refresh and create the backup again.")
        }
        val createdAt = Instant.now()
        val safeStamp = createdAt.toString().replace(":", "-")
        val backup = JSONObject()
            .put("format", "the-ark-spa-private-owner-backup")
            .put("version", 1)
            .put("createdAt", createdAt.toString())
            .put("source", JSONObject()
                .put("appointmentsSha", snapshot.appointmentsSha)
                .put("settingsSha", snapshot.settingsSha))
            .put("appointments", snapshot.appointmentsDocument)
            .put("ownerPrivateSettings", snapshot.settingsDocument)
        val path = "backups/private-owner-data-$safeStamp.json"
        val body = JSONObject()
            .put("message", "Create versioned private Ark owner-data backup")
            .put("content", Base64.encodeToString((backup.toString(2) + "\n").toByteArray(Charsets.UTF_8), Base64.NO_WRAP))
            .put("branch", BuildConfig.DATA_BRANCH)
        val result = JSONObject(request("PUT", path, token, body.toString()))
        if (!result.optJSONObject("content").orEmptyHasSha() || !result.optJSONObject("commit").orEmptyHasSha()) {
            throw IOException("GitHub did not confirm the private backup commit.")
        }
        return result.getJSONObject("commit").getString("sha")
    }

    /** Restore both private files only when neither has changed since the review snapshot. */
    fun restoreBackup(token: String, backup: JSONObject, expectedAppointmentsSha: String, expectedSettingsSha: String): String {
        require(backup.optString("format") == "the-ark-spa-private-owner-backup" && backup.optInt("version") == 1) {
            "Unsupported private backup format."
        }
        val appointments = backup.optJSONObject("appointments")
            ?: throw IOException("Backup has no private appointments document.")
        val settings = backup.optJSONObject("ownerPrivateSettings")
            ?: throw IOException("Backup has no private settings document.")
        validateAppointmentsDocument(appointments)
        require(settings.optInt("schemaVersion", 0) == 1 && settings.optJSONObject("settings") != null) {
            "Backup private settings document failed validation."
        }
        val currentAppointments = readFile(APPOINTMENTS_PATH, token)
        val currentSettings = readFile(OWNER_SETTINGS_PATH, token)
        if (currentAppointments.optString("sha") != expectedAppointmentsSha ||
            currentSettings.optString("sha") != expectedSettingsSha) {
            throw IOException("Private data changed after backup review. Refresh and review the restore again.")
        }
        val appointmentCommit = writeDocument(APPOINTMENTS_PATH, token, JSONObject(appointments.toString()),
            currentAppointments.getString("sha"), "Restore private Ark appointments from approved backup")
        try {
            val settingsCommit = writeDocument(OWNER_SETTINGS_PATH, token, JSONObject(settings.toString()),
                currentSettings.getString("sha"), "Restore private Ark owner settings from approved backup")
            return settingsCommit
        } catch (error: Exception) {
            throw IOException("Appointments restore committed (${appointmentCommit.take(7)}), but settings restore failed. Refresh both files before retrying. ${error.message}", error)
        }
    }

    private fun readFile(path: String, token: String): JSONObject =
        JSONObject(request("GET", "$path?ref=${BuildConfig.DATA_BRANCH}", token, null))

    private fun decodeDocument(file: JSONObject): JSONObject {
        val encoded = file.getString("content").replace("\n", "")
        return JSONObject(String(Base64.decode(encoded, Base64.DEFAULT), Charsets.UTF_8))
    }

    private fun writeDocument(path: String, token: String, document: JSONObject, sha: String, message: String): String {
        val body = JSONObject()
            .put("message", message)
            .put("content", Base64.encodeToString((document.toString(2) + "\n").toByteArray(Charsets.UTF_8), Base64.NO_WRAP))
            .put("sha", sha)
            .put("branch", BuildConfig.DATA_BRANCH)
        val result = JSONObject(request("PUT", path, token, body.toString()))
        val commit = result.optJSONObject("commit")?.optString("sha").orEmpty()
        if (commit.isBlank()) throw IOException("GitHub did not confirm the private data update.")
        return commit
    }

    private fun request(method: String, path: String, token: String, body: String?, repositoryRoot: Boolean = false): String {
        val url = URL(if (repositoryRoot) API_ROOT else "$API_ROOT/contents/$path")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15000
            readTimeout = 20000
            useCaches = false
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "The-Ark-Spa-Owner-Android-App")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                val detail = try { JSONObject(response).optString("message") } catch (_: Exception) { "" }
                val reason = when (status) {
                    401 -> "GitHub rejected the saved token. Reconnect with a valid token."
                    403 -> "Private repository access denied. Token needs Contents read/write permission for the private owner-data repository."
                    404 -> "Private repository or data file not found. Check that the repository is private and the token includes it."
                    409, 422 -> "Private data changed on GitHub (HTTP $status). Refresh before trying again."
                    else -> "Private GitHub request failed (HTTP $status)."
                }
                throw IOException(if (detail.isBlank()) reason else "$reason $detail")
            }
            return response
        } finally {
            connection.disconnect()
        }
    }

    private fun JSONObject?.orEmptyHasSha(): Boolean = this?.optString("sha")?.isNotBlank() == true

    private companion object {
        const val API_ROOT = "https://api.github.com/repos/The-Ark-Spa/the-ark-spa-private-data"
        const val APPOINTMENTS_PATH = "data/appointments.json"
        const val OWNER_SETTINGS_PATH = "data/owner-private-settings.json"
        val VALID_STATUSES = setOf("new", "confirmed", "completed", "cancelled", "no_show")
    }
}
