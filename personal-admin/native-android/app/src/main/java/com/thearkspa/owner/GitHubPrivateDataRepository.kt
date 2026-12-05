package com.thearkspa.owner

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

internal data class PrivateAppointment(
    val id: String,
    val name: String,
    val phone: String,
    val date: String,
    val time: String,
    val service: String,
    val status: String,
    val createdAt: String
)

internal data class PrivateAppointmentsSnapshot(
    val appointments: List<PrivateAppointment>,
    val sha: String
)

/** Owner-authorized access to the private operational-data repository. */
internal class GitHubPrivateDataRepository {
    fun readAppointments(token: String): PrivateAppointmentsSnapshot {
        val response = JSONObject(request("GET", APPOINTMENTS_PATH, token, null))
        val encoded = response.getString("content").replace("\n", "")
        val document = JSONObject(String(Base64.decode(encoded, Base64.DEFAULT), Charsets.UTF_8))
        val rows = document.optJSONArray("appointments") ?: JSONArray()
        val appointments = buildList {
            for (index in 0 until rows.length()) {
                val item = rows.optJSONObject(index) ?: continue
                val customer = item.optJSONObject("customer") ?: JSONObject()
                val service = item.optJSONObject("service") ?: JSONObject()
                val booking = item.optJSONObject("booking") ?: JSONObject()
                add(PrivateAppointment(
                    id = item.optString("id"),
                    name = customer.optString("name"),
                    phone = customer.optString("phone"),
                    date = booking.optString("date"),
                    time = booking.optString("time"),
                    service = service.optString("name"),
                    status = item.optString("status", "new"),
                    createdAt = item.optString("createdAt")
                ))
            }
        }
        return PrivateAppointmentsSnapshot(appointments, response.getString("sha"))
    }

    fun readOwnerSettings(token: String): JSONObject {
        val response = JSONObject(request("GET", OWNER_SETTINGS_PATH, token, null))
        val encoded = response.getString("content").replace("\n", "")
        return JSONObject(String(Base64.decode(encoded, Base64.DEFAULT), Charsets.UTF_8))
    }

    fun updateOwnerSettings(token: String, settings: JSONObject) {
        val response = JSONObject(request("GET", OWNER_SETTINGS_PATH, token, null))
        val encoded = response.getString("content").replace("\n", "")
        val document = JSONObject(String(Base64.decode(encoded, Base64.DEFAULT), Charsets.UTF_8))
        document.put("settings", JSONObject(settings.toString()))
        document.put("updatedAt", java.time.Instant.now().toString())
        val body = JSONObject()
            .put("message", "Update private Ark owner settings from Owner App")
            .put("content", Base64.encodeToString((document.toString(2) + "\n").toByteArray(Charsets.UTF_8), Base64.NO_WRAP))
            .put("sha", response.getString("sha"))
            .put("branch", "main")
        request("PUT", OWNER_SETTINGS_PATH, token, body.toString())
    }

    fun updateStatus(token: String, id: String, status: String) {
        require(status in setOf("new", "confirmed", "completed", "cancelled", "no_show")) {
            "Unsupported appointment status."
        }
        val response = JSONObject(request("GET", APPOINTMENTS_PATH, token, null))
        val encoded = response.getString("content").replace("\n", "")
        val document = JSONObject(String(Base64.decode(encoded, Base64.DEFAULT), Charsets.UTF_8))
        val rows = document.optJSONArray("appointments") ?: throw IOException("Private appointments list is missing.")
        var found = false
        for (index in 0 until rows.length()) {
            val item = rows.optJSONObject(index) ?: continue
            if (item.optString("id") == id) {
                item.put("status", status)
                item.put("updatedAt", java.time.Instant.now().toString())
                found = true
                break
            }
        }
        if (!found) throw IOException("Appointment not found. Refresh the private inbox.")
        document.put("updatedAt", java.time.Instant.now().toString())
        val body = JSONObject()
            .put("message", "Update private Ark appointment status from Owner App")
            .put("content", Base64.encodeToString((document.toString(2) + "\n").toByteArray(Charsets.UTF_8), Base64.NO_WRAP))
            .put("sha", response.getString("sha"))
            .put("branch", "main")
        request("PUT", APPOINTMENTS_PATH, token, body.toString())
    }

    private fun request(method: String, path: String, token: String, body: String?): String {
        val url = URL("$API_ROOT/contents/$path")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15000
            readTimeout = 20000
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
                    404 -> "Private repository or appointments file not found. Check that the repository is private and the token includes it."
                    409, 422 -> "Private appointments changed on GitHub. Refresh before trying again."
                    else -> "Private GitHub request failed (HTTP $status)."
                }
                throw IOException(if (detail.isBlank()) reason else "$reason $detail")
            }
            return response
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val API_ROOT = "https://api.github.com/repos/The-Ark-Spa/the-ark-spa-private-data"
        const val APPOINTMENTS_PATH = "data/appointments.json"
        const val OWNER_SETTINGS_PATH = "data/owner-private-settings.json"
    }
}
