package com.thearkspa.owner

import android.util.Base64
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

internal data class PrivateAppointmentsSnapshot(val content: String, val sha: String)

internal class GitHubAppointmentsRepository {
    fun read(token: String): PrivateAppointmentsSnapshot {
        val response = JSONObject(request("GET", token, null))
        val encoded = response.getString("content").replace("\n", "")
        val content = String(Base64.decode(encoded, Base64.DEFAULT), Charsets.UTF_8)
        JSONObject(content)
        return PrivateAppointmentsSnapshot(content, response.getString("sha"))
    }

    fun publish(token: String, content: String, currentSha: String): PrivateAppointmentsSnapshot {
        JSONObject(content)
        val body = JSONObject()
            .put("message", "Update private Ark Spa appointment inbox")
            .put("content", Base64.encodeToString(content.toByteArray(Charsets.UTF_8), Base64.NO_WRAP))
            .put("sha", currentSha)
            .put("branch", "main")
        val response = JSONObject(request("PUT", token, body.toString()))
        val file = response.optJSONObject("content")
            ?: throw IOException("GitHub did not confirm the private inbox update.")
        return PrivateAppointmentsSnapshot(content, file.getString("sha"))
    }

    private fun request(method: String, token: String, body: String?): String {
        val url = URL("https://api.github.com/repos/The-Ark-Spa/the-ark-spa-private-data/contents/data/appointments.json")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15000
            readTimeout = 20000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("Authorization", "Bearer " + token)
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
                    401 -> "GitHub rejected the token. Reconnect with a valid token."
                    403 -> "Private inbox access denied. The token must include Contents read/write permission for The-Ark-Spa/the-ark-spa-private-data."
                    404 -> "The private appointment inbox file was not found."
                    409, 422 -> "The private inbox changed during this save. Refresh and try again."
                    else -> "Private inbox request failed (HTTP " + status + ")."
                }
                throw IOException(if (detail.isBlank()) reason else reason + " " + detail)
            }
            return response
        } finally { connection.disconnect() }
    }
}
