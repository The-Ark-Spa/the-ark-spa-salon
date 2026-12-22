package com.thearkspa.owner

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant

internal data class ArkSnapshot(val document: JSONObject, val sha: String)

internal class ArkApiClient {
    suspend fun login(adminId: String, password: String): String {
        val result = request(AUTH_BASE, "/api/auth/login", "POST",
            JSONObject().put("adminId", adminId.trim()).put("password", password))
        val token = result.optString("token")
        if (!result.optBoolean("success") || token.isBlank()) throw IOException(result.optString("error", "Server Admin login failed."))
        return token
    }

    suspend fun verify(token: String): Boolean = try {
        request(AUTH_BASE, "/api/auth/verify", "POST", JSONObject(), token).optBoolean("success")
    } catch (_: Exception) { false }

    suspend fun loadPublicContent(token: String): ArkSnapshot {
        val result = request(GATEWAY_BASE, "/api/admin/public-content", "GET", token = token)
        return ArkSnapshot(result.getJSONObject("document"), result.optString("sha"))
    }

    suspend fun savePublicContent(token: String, document: JSONObject, expectedSha: String): ArkSnapshot {
        val result = request(GATEWAY_BASE, "/api/admin/public-content", "PUT",
            JSONObject().put("document", document).put("expectedSha", expectedSha), token)
        return ArkSnapshot(result.getJSONObject("document"), result.optString("sha"))
    }

    suspend fun loadAppointments(token: String): ArkSnapshot {
        val result = request(GATEWAY_BASE, "/api/admin/appointments", "GET", token = token)
        return ArkSnapshot(result.getJSONObject("document"), result.optString("sha"))
    }

    suspend fun saveAppointments(token: String, document: JSONObject, expectedSha: String): ArkSnapshot {
        val result = request(GATEWAY_BASE, "/api/admin/appointments", "PUT",
            JSONObject().put("document", document).put("expectedSha", expectedSha), token)
        return ArkSnapshot(result.getJSONObject("document"), result.optString("sha"))
    }

    suspend fun loadPrivateSettings(token: String): ArkSnapshot {
        val result = request(GATEWAY_BASE, "/api/admin/settings", "GET", token = token)
        return ArkSnapshot(result.getJSONObject("document"), result.optString("sha"))
    }

    suspend fun healthCheck(): JSONObject = request(GATEWAY_BASE, "/api/health/check", "GET")

    suspend fun createFullBackup(token: String): JSONObject {
        val public = loadPublicContent(token)
        val appointments = loadAppointments(token)
        val settings = loadPrivateSettings(token)
        val privateData = JSONObject()
            .put("format", "the-ark-spa-private-owner-backup")
            .put("version", 1)
            .put("createdAt", Instant.now().toString())
            .put("appointments", appointments.document)
            .put("ownerPrivateSettings", settings.document)
        val payload = JSONObject()
            .put("format", "the-ark-spa-owner-backup")
            .put("schemaVersion", 1)
            .put("createdAt", Instant.now().toString())
            .put("websiteContent", public.document)
            .put("privateData", privateData)
        return request(GATEWAY_BASE, "/api/admin/full-backup", "POST", payload, token)
    }

    private suspend fun request(
        base: String,
        path: String,
        method: String,
        body: JSONObject? = null,
        token: String? = null
    ): JSONObject = withContext(Dispatchers.IO) {
        val connection = (URL(base + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 25_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            if (!token.isNullOrBlank()) setRequestProperty("X-Ark-Admin-Key", token)
            if (body != null) doOutput = true
        }
        try {
            if (body != null) connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val result = try { JSONObject(raw) } catch (_: Exception) { JSONObject() }
            if (status !in 200..299 || result.optBoolean("success") == false) {
                throw IOException(result.optString("error").ifBlank { "Ark server request failed (HTTP $status)." })
            }
            result
        } finally { connection.disconnect() }
    }

    companion object {
        const val AUTH_BASE = "https://the-ark-server-admin-auth.the-ark-spa-gateway.workers.dev"
        const val GATEWAY_BASE = "https://the-ark-github-gateway.the-ark-spa-gateway.workers.dev"
        const val WEBSITE_URL = "https://the-ark-spa.github.io/the-ark-spa-salon/"
    }
}
