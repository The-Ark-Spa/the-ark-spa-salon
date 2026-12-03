package com.thearkspa.owner

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

internal data class WebsiteSnapshot(val content: String, val sha: String, val commit: String?)

/** Reads and writes exactly data/site-content.json in the new Ark Spa repository. */
internal class GitHubWebsiteRepository {
    fun read(token: String): WebsiteSnapshot {
        val response = JSONObject(request("GET", token, null))
        val encoded = response.getString("content").replace("\n", "")
        val content = String(Base64.decode(encoded, Base64.DEFAULT), Charsets.UTF_8)
        JSONObject(content)
        return WebsiteSnapshot(content, response.getString("sha"), null)
    }

    fun publish(token: String, content: String, currentSha: String): WebsiteSnapshot {
        val parsed = JSONObject(content)
        listOf("menu", "offers", "gallery", "brand", "hero", "bookingMode").forEach {
            if (!parsed.has(it)) throw IOException("Required website field is missing: " + it)
        }
        listOf("menu", "offers", "gallery").forEach {
            if (parsed.get(it) !is JSONArray) throw IOException("Website field must remain an array: " + it)
        }
        listOf("phone", "whatsapp").forEach {
            val number = parsed.optString(it, "")
            if (!number.matches(Regex("[0-9]{10}"))) {
                throw IOException("Website " + it + " number must contain exactly 10 digits.")
            }
        }
        val offers = parsed.getJSONArray("offers")
        for (index in 0 until offers.length()) {
            val offer = offers.optJSONObject(index) ?: throw IOException("Offer entries must be valid objects.")
            val type = offer.optString("type")
            if (type !in listOf("percentage", "special")) throw IOException("Unsupported offer type.")
            val scope = offer.optString("scopeType", "all")
            if (scope !in listOf("all", "category", "services")) throw IOException("Offer scope must be all, category or services.")
            if (type == "percentage" && offer.optInt("percent", 0) !in 1..100) {
                throw IOException("Percentage discounts must be between 1 and 100.")
            }
            if (type == "special" && offer.optDouble("rate", 0.0) <= 0.0) {
                throw IOException("Special offer price must be greater than zero.")
            }
            if (scope == "services" && (offer.optJSONArray("serviceNames")?.length() ?: 0) == 0) {
                throw IOException("Select at least one service for a services-only offer.")
            }
            if (scope == "category" && offer.optString("category").isBlank()) {
                throw IOException("Select a category for a category-only offer.")
            }
        }
        val body = JSONObject()
            .put("message", "Update website content from The Ark Spa Owner App")
            .put("content", Base64.encodeToString(content.toByteArray(Charsets.UTF_8), Base64.NO_WRAP))
            .put("sha", currentSha)
            .put("branch", "main")
        val response = JSONObject(request("PUT", token, body.toString()))
        val contentObject = response.optJSONObject("content")
            ?: throw IOException("GitHub did not confirm the updated website file.")
        return WebsiteSnapshot(content, contentObject.getString("sha"),
            response.optJSONObject("commit")?.optString("sha"))
    }

    private fun request(method: String, token: String, body: String?): String {
        val url = URL("https://api.github.com/repos/The-Ark-Spa/the-ark-spa-salon/contents/data/site-content.json")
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
                    401 -> "GitHub rejected the token. Check it or create a new one."
                    403 -> "GitHub denied access. Token needs Contents read/write permission for this repository."
                    404 -> "The repository or website content file could not be found."
                    409, 422 -> "The website file changed on GitHub. Reload the latest version before publishing."
                    else -> "GitHub request failed (HTTP " + status + ")."
                }
                throw IOException(if (detail.isBlank()) reason else reason + " " + detail)
            }
            return response
        } finally { connection.disconnect() }
    }
}
