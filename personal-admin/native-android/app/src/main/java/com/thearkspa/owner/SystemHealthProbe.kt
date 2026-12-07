package com.thearkspa.owner

import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant

internal data class SystemHealthSnapshot(
    val status: String = "NOT CHECKED",
    val checkedAt: String = "Not checked yet",
    val lastSuccessfulAt: String = "No successful check yet",
    val detail: String = "No check has been performed."
)

/** Read-only HTTPS availability probe. It never changes website or repository data. */
internal object SystemHealthProbe {
    fun check(url: String, previous: SystemHealthSnapshot = SystemHealthSnapshot()): SystemHealthSnapshot {
        val checkedAt = Instant.now().toString()
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                instanceFollowRedirects = true
                useCaches = false
                setRequestProperty("Cache-Control", "no-cache")
                setRequestProperty("User-Agent", "The-Ark-Spa-Owner-Health-Check")
            }
            val code = connection.responseCode
            val successful = code in 200..399
            val stream = if (successful) connection.inputStream else connection.errorStream
            stream?.use { input ->
                val buffer = ByteArray(512)
                input.read(buffer)
            }
            SystemHealthSnapshot(
                status = if (successful) "CONNECTED" else if (code in 400..499) "WARNING" else "ERROR",
                checkedAt = checkedAt,
                lastSuccessfulAt = if (successful) checkedAt else previous.lastSuccessfulAt,
                detail = "HTTP $code · " + if (successful) "Endpoint responded." else "Endpoint returned an unsuccessful response."
            )
        } catch (error: Exception) {
            SystemHealthSnapshot(
                status = "ERROR",
                checkedAt = checkedAt,
                lastSuccessfulAt = previous.lastSuccessfulAt,
                detail = error.message?.take(180) ?: "Connection could not be completed."
            )
        } finally {
            connection?.disconnect()
        }
    }
}
