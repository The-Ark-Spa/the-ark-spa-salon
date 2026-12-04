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

@Composable
fun WebsitePreviewScreen() {
    val webViewState = remember { mutableStateOf<WebView?>(null) }
    val isLoading = remember { mutableStateOf(false) }
    val pageMessage = remember { mutableStateOf("Live website") }

    BackHandler(enabled = webViewState.value?.canGoBack() == true) {
        webViewState.value?.goBack()
    }

    Column(
        modifier = Modifier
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
                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                            isLoading.value = true
                            pageMessage.value = "Loading website…"
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            isLoading.value = false
                            pageMessage.value = "Latest page loaded · Refresh anytime"
                        }
                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: android.webkit.WebResourceError?
                        ) {
                            if (request?.isForMainFrame == true) {
                                isLoading.value = false
                                pageMessage.value = "Website could not load · Check connection and refresh"
                            }
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView,
                            request: WebResourceRequest
                        ): Boolean {
                            val uri = request.url
                            val scheme = uri.scheme?.lowercase()
                            if ((scheme == "http" || scheme == "https") && uri.host == "the-ark-spa.github.io") return false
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
