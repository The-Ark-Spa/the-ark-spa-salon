package com.thearkspa.owner

import android.content.Intent
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

private const val ARK_PUBLIC_SITE_URL = "https://the-ark-spa.github.io/the-ark-spa-salon/"

private fun isTrustedArkOrigin(url: String?): Boolean {
    return try {
        val uri = android.net.Uri.parse(url ?: return false)
        uri.scheme.equals("https", ignoreCase = true) &&
            uri.host.equals("the-ark-spa.github.io", ignoreCase = true) &&
            ((uri.path ?: "") == "/the-ark-spa-salon" || (uri.path ?: "").startsWith("/the-ark-spa-salon/"))
    } catch (_: Exception) {
        false
    }
}

private const val OWNER_BOOKING_BRIDGE_SCRIPT = """
(function () {
  window.__ARK_OWNER_APP__ = true;\n  var popupStyleId = 'ark-owner-popup-appearance';
  if (!document.getElementById(popupStyleId) && document.head) {
    var popupStyle = document.createElement('style');
    popupStyle.id = popupStyleId;
    popupStyle.textContent = '.modal.show{backdrop-filter:blur(6px);-webkit-backdrop-filter:blur(6px)} .modal.show .modal-box{filter:none;max-width:min(620px,calc(100vw - 32px));max-height:calc(100dvh - 40px);overflow:auto}';
    document.head.appendChild(popupStyle);
  }
  if (window.__arkOwnerBookingBridgeAttached) return;
  window.__arkOwnerBookingBridgeAttached = true;
  window.addEventListener('ark:booking-intake-ready', function (event) {
    var payload = event && event.detail && event.detail.payload;
    if (!payload) return;
    var destinations = payload.destinations || {};
    if (!destinations.website && !destinations.app) return;
    if (window.ArkOwnerBookingBridge && typeof window.ArkOwnerBookingBridge.submitBooking === 'function') {
      window.ArkOwnerBookingBridge.submitBooking(JSON.stringify(payload));
    } else {
      window.dispatchEvent(new CustomEvent('ark:booking-intake-result', {
        detail: { status: 'failed', bookingId: payload.id || '', reason: 'Secure owner bridge is unavailable in this browser.' }
      }));
    }
  });
  window.addEventListener('ark:booking-intake-result', function (event) {
    var result = event && event.detail ? event.detail : {};
    var message = document.getElementById('msg');
    if (!message) return;
    if (result.status === 'received') {
      var formCfg = window.arkData && window.arkData.forms && window.arkData.forms.appointment || {};\n      message.textContent = formCfg.successMessage || 'Appointment saved securely to the Owner Private Repository.';
    } else if (result.status === 'failed') {
      var formCfg = window.arkData && window.arkData.forms && window.arkData.forms.appointment || {};\n      message.textContent = (formCfg.errorMessage || 'Appointment was NOT saved.') + ' ' + (result.reason || 'Private receiver failed.') + ' Please use WhatsApp or contact the spa.';
    }
  });
})();
"""

@Composable
fun WebsitePreviewScreen(onBack: (() -> Unit)? = null, modifier: Modifier = Modifier) {
    val webViewState = remember { mutableStateOf<WebView?>(null) }
    val isLoading = remember { mutableStateOf(false) }
    val pageMessage = remember { mutableStateOf("Live website") }

    BackHandler(enabled = webViewState.value?.canGoBack() == true || onBack != null) {
        if (webViewState.value?.canGoBack() == true) webViewState.value?.goBack() else onBack?.invoke()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFFBF6E9))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 10.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "Back to Owner Control Centre", tint = Color(0xFF073F2D))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "LIVE WEBSITE",
                    color = Color(0xFF073F2D),
                    style = MaterialTheme.typography.labelLarge
                )
                Text(
                    pageMessage.value,
                    color = Color(0xFF65716B),
                    fontSize = 10.sp
                )
            }

            Surface(
                shape = CircleShape,
                color = Color(0xFFECE2CC)
            ) {
                IconButton(
                    onClick = {
                        val webView = webViewState.value
                        if (webView != null && !isLoading.value) {
                            pageMessage.value = "Refreshing latest published website…"
                            webView.reload()
                        }
                    },
                    enabled = webViewState.value != null && !isLoading.value,
                    modifier = Modifier.size(44.dp)
                ) {
                    if (isLoading.value) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color(0xFF0D5A41),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = "Refresh live website",
                            tint = Color(0xFF0D5A41)
                        )
                    }
                }
            }
        }

        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                WebView(context).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.loadsImagesAutomatically = true
                    settings.javaScriptCanOpenWindowsAutomatically = false
                    settings.setSupportMultipleWindows(false)
                    settings.builtInZoomControls = false
                    settings.displayZoomControls = false
                    webChromeClient = WebChromeClient()
                    addJavascriptInterface(
                        OwnerBookingJavascriptBridge(this, GitHubTokenVault(context.applicationContext)),
                        "ArkOwnerBookingBridge"
                    )
                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                            isLoading.value = true
                            pageMessage.value = "Loading website…"
                            if (!isTrustedArkOrigin(url)) {
                                view?.stopLoading()
                                view?.loadUrl(ARK_PUBLIC_SITE_URL)
                            }
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            isLoading.value = false
                            if (isTrustedArkOrigin(url)) {
                                pageMessage.value = "Live website · Secure owner booking bridge available"
                                view?.evaluateJavascript(OWNER_BOOKING_BRIDGE_SCRIPT, null)
                            } else {
                                pageMessage.value = "Blocked untrusted page"
                            }
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView,
                            request: WebResourceRequest
                        ): Boolean {
                            val uri = request.url
                            if (uri.scheme.equals("https", ignoreCase = true) &&
                                uri.host.equals("the-ark-spa.github.io", ignoreCase = true) &&
                                ((uri.path ?: "") == "/the-ark-spa-salon" || (uri.path ?: "").startsWith("/the-ark-spa-salon/"))) return false
                            return try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                true
                            } catch (_: Exception) {
                                true
                            }
                        }
                    }
                    webViewState.value = this
                    loadUrl(ARK_PUBLIC_SITE_URL)
                }
            },
            update = { webView ->
                if (webView.url.isNullOrBlank()) webView.loadUrl(ARK_PUBLIC_SITE_URL)
            }
        )
    }
}
