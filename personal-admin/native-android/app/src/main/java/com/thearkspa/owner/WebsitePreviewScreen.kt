package com.thearkspa.owner

import android.content.Intent
import.net.Uri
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
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

private const val ARK_PUBLIC_SITE_URL = "https://the-ark-spa.github.io/the-ark-spa-salon/"

@Composable
fun WebsitePreviewScreen() {
    val webViewState = remember { mutableStateOf<WebView?>(null) }
    BackHandler(enabled = webViewState.value?.canGoBack() == true) {
        webViewState.value?.goBack()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFFBF6E9))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "LIVE WEBSITE · MOBILE VIEW",
                color = Color(0xFF073F2D),
                style = MaterialTheme.typography.labelLarge
            )
            IconButton(onClick = { webViewState.value?.reload() }) {
                Icon(
                    Icons.Rounded.Refresh,
                    contentDescription = "Reload website",
                    tint = Color(0xFF0D5A41)
                )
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
                        override fun shouldOverrideUrlLoading(
                            view: WebView,
                            request: WebResourceRequest
                        ): Boolean {
                            val uri = request.url
                            val scheme = uri.scheme?.lowercase()
                            if (scheme == "http" || scheme == "https") return false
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
