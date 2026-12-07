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
    fun verifyAccess(token: String) {
        val metadata = JSONObject(request("GET", token, null, "https://api.github.com/repos/The-Ark-Spa/the-ark-spa-salon"))
        val permissions = metadata.optJSONObject("permissions")
            ?: throw IOException("GitHub did not report repository permissions for this token.")
        if (!permissions.optBoolean("pull")) throw IOException("Token does not have read access to the public website repository.")
        if (!permissions.optBoolean("push")) throw IOException("Token needs Contents write permission on the public website repository.")
        read(token)
    }

    fun read(token: String): WebsiteSnapshot {
        val response = JSONObject(request("GET", token, null))
        val encoded = response.getString("content").replace("\n", "")
        val content = String(Base64.decode(encoded, Base64.DEFAULT), Charsets.UTF_8)
        JSONObject(content)
        return WebsiteSnapshot(content, response.getString("sha"), null)
    }

    fun uploadAsset(token: String, path: String, bytes: ByteArray): String {
        require(path.startsWith("assets/") && !path.contains("..")) { "Image path must stay inside the website assets folder." }
        require(bytes.isNotEmpty() && bytes.size <= 5 * 1024 * 1024) { "Choose an image smaller than 5 MB." }
        val body = JSONObject()
            .put("message", "Upload website image from The Ark Spa Owner App")
            .put("content", Base64.encodeToString(bytes, Base64.NO_WRAP))
            .put("branch", BuildConfig.DATA_BRANCH)
        val endpoint = "https://api.github.com/repos/The-Ark-Spa/the-ark-spa-salon/contents/" + path
        val response = JSONObject(request("PUT", token, body.toString(), endpoint))
        val file = response.optJSONObject("content")
            ?: throw IOException("GitHub did not confirm the image upload.")
        return file.optString("path").takeIf { it.isNotBlank() }
            ?: throw IOException("GitHub confirmed no image path.")
    }

    fun deleteGalleryAsset(token: String, path: String) {
        require(path.startsWith("assets/gallery/") && !path.contains("..")) { "Only uploaded gallery images can be deleted from the library." }
        val endpoint = "https://api.github.com/repos/The-Ark-Spa/the-ark-spa-salon/contents/" + path
        val current = JSONObject(request("GET", token, null, endpoint + "?ref=" + BuildConfig.DATA_BRANCH))
        val sha = current.optString("sha").takeIf { it.isNotBlank() }
            ?: throw IOException("GitHub did not return the image revision needed for deletion.")
        val body = JSONObject()
            .put("message", "Delete uploaded gallery image from The Ark Spa Owner App")
            .put("sha", sha)
            .put("branch", BuildConfig.DATA_BRANCH)
        request("DELETE", token, body.toString(), endpoint)
    }

    fun publish(token: String, content: String, currentSha: String): WebsiteSnapshot {
        val parsed = JSONObject(content)
        WebsiteSafetyRules.validateWebsiteContent(parsed)
        val body = JSONObject()
            .put("message", "Update website content from The Ark Spa Owner App")
            .put("content", Base64.encodeToString(content.toByteArray(Charsets.UTF_8), Base64.NO_WRAP))
            .put("sha", currentSha)
            .put("branch", BuildConfig.DATA_BRANCH)
        val response = JSONObject(request("PUT", token, body.toString()))
        val contentObject = response.optJSONObject("content")
            ?: throw IOException("GitHub did not confirm the updated website file.")
        return WebsiteSnapshot(content, contentObject.getString("sha"),
            response.optJSONObject("commit")?.optString("sha"))
    }

    private fun request(method: String, token: String, body: String?, endpoint: String? = null): String {
        val query = if (method == "GET" && endpoint == null) "?ref=" + BuildConfig.DATA_BRANCH else ""
        val url = URL(endpoint ?: "https://api.github.com/repos/The-Ark-Spa/the-ark-spa-salon/contents/data/site-content.json" + query)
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
