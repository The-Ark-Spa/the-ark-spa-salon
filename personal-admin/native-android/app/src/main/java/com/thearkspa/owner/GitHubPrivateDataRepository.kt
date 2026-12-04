package com.thearkspa.owner

import android.util.Base64
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

internal data class PrivateAppointmentsSnapshot(
    val content: String,
    val sha: String,
    val commit: String?
)

/**
 * Owner-only access to the private data repository.
 *
 * The token is supplied by GitHubTokenVault and must be narrowly scoped to
 * Contents read/write for the two explicitly approved repositories.
 * Never call this class from website JavaScript or expose its token to a WebView.
 */
internal class GitHubPrivateDataRepository {
    private val repository = "The-Ark-Spa/the-ark-spa-private-data"
    private val branch = "main"
    private val path = "data/appointments.json"

    fun read(token: String): PrivateAppointmentsSnapshot {
        val response = JSONObject(request("GET", token, null))
        val encoded = response.getString("content").replace("\n", "")
        val content = String(Base64.decode(encoded, Base64.DEFAULT), Charsets.UTF_8)
        val data = JSONObject(content)
        require(data.optInt("schemaVersion") == 1) { "Unsupported private appointment data version." }
        require(data.optJSONArray("appointments") != null) { "Private appointment inbox is malformed." }
        return PrivateAppointmentsSnapshot(content, response.getString("sha"), null)
    }

    fun save(token: String, content: String, currentSha: String): PrivateAppointmentsSnapshot {
        val data = JSONObject(content)
        require(data.optInt("schemaVersion") == 1) { "Unsupported private appointment data version." }
        require(data.optJSONArray("appointments") != null) { "Private appointment inbox is malformed." }
        val body = JSONObject()
            .put("message", "Update private appointment inbox from The Ark Spa Owner App")
            .put("content", Base64.encodeToString(data.toString(2).toByteArray(Charsets.UTF_8), Base64.NO_WRAP))
            .put("sha", currentSha)
            .put("branch", branch)
        val response = JSONObject(request("PUT", token, body.toString()))
        val file = response.optJSONObject("content")
            ?: throw IOException("GitHub did not confirm the private appointment update.")
        return PrivateAppointmentsSnapshot(data.toString(2), file.getString("sha"),
            response.optJSONObject("commit")?.optString("sha"))
    }

    private fun request(method: String, token: String, body: String?): String {
        val url = URL("https://api.github.com/repos/$repository/contents/$path?ref=$branch")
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
                val detail = runCatching { JSONObject(response).optString("message") }.getOrDefault("")
                val reason = when (status) {
                    401 -> "GitHub rejected the saved token."
                    403 -> "Token lacks Contents read/write access to the private data repository."
                    404 -> "Private data repository or appointment file is not accessible to this token."
                    409, 422 -> "Private appointment data changed elsewhere. Refresh before saving."
                    else -> "Private data request failed (HTTP $status)."
                }
                throw IOException(if (detail.isBlank()) reason else "$reason $detail")
            }
            return response
        } finally {
            connection.disconnect()
        }
    }
}
