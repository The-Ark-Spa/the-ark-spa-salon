package com.thearkspa.owner

import android.webkit.JavascriptInterface
import android.webkit.WebView
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Narrow bridge exposed only to the trusted Ark Spa website loaded by WebsitePreviewScreen.
 * The GitHub credential is read from Android Keystore-backed storage and never returned to JS.
 */
internal class OwnerBookingJavascriptBridge(
    private val webView: WebView,
    private val tokenVault: GitHubTokenVault,
    private val repository: GitHubPrivateDataRepository = GitHubPrivateDataRepository(),
    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
) {
    val sessionNonce: String = UUID.randomUUID().toString().replace("-", "")

    @JavascriptInterface
    fun submitBooking(payloadJson: String, nonce: String?) {
        val suppliedNonce = nonce.orEmpty()
        if (suppliedNonce.length != sessionNonce.length || !MessageDigest.isEqual(
                sessionNonce.toByteArray(Charsets.UTF_8), suppliedNonce.toByteArray(Charsets.UTF_8)
            )) {
            publishResult(JSONObject().put("status", "failed").put("reason", "Owner booking bridge authorization failed."))
            return
        }
        if (payloadJson.length !in 2..32_768) {
            publishResult(JSONObject().put("status", "failed").put("reason", "Booking payload size is invalid."))
            return
        }
        executor.execute {
            val payload = try {
                JSONObject(payloadJson)
            } catch (_: Exception) {
                publishResult(JSONObject().put("status", "failed").put("reason", "Booking payload is not valid JSON."))
                return@execute
            }
            val bookingId = payload.optString("id")
            try {
                val token = tokenVault.read()
                    ?: throw IllegalStateException("Owner GitHub token is not connected in this app.")
                val commit = repository.appendWebsiteBooking(token, payload)
                publishResult(JSONObject()
                    .put("status", "received")
                    .put("bookingId", bookingId)
                    .put("alreadySaved", commit == "already-saved")
                    .put("commitSha", if (commit == "already-saved") JSONObject.NULL else commit))
            } catch (error: Exception) {
                publishResult(JSONObject()
                    .put("status", "failed")
                    .put("bookingId", bookingId)
                    .put("reason", error.message ?: "Private booking write failed."))
            }
        }
    }

    private fun publishResult(result: JSONObject) {
        webView.post {
            webView.evaluateJavascript(
                "window.dispatchEvent(new CustomEvent('ark:booking-intake-result',{detail:$result}));",
                null
            )
        }
    }
}
