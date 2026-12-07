package com.thearkspa.owner

import android.content.Intent
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceError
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

private const val ARK_PUBLIC_SITE_URL = "https://the-ark-spa.github.io/the-ark-spa/index.html"

private fun isTrustedArkOrigin(url: String?): Boolean {
    return try {
        val uri = android.net.Uri.parse(url ?: return false)
        uri.scheme.equals("https", ignoreCase = true) &&
            uri.host.equals("the-ark-spa.github.io", ignoreCase = true) &&
            ((uri.path ?: "") == "/the-ark-spa" || (uri.path ?: "").startsWith("/the-ark-spa/"))
    } catch (_: Exception) {
        false
    }
}

private const val OWNER_BOOKING_BRIDGE_SCRIPT = """
(function () {
  window.__ARK_OWNER_APP__ = true;
  window.__ARK_OWNER_BRIDGE_NONCE__ = '__ARK_OWNER_BRIDGE_NONCE__';

  // Owner-app-only layout corrections: hide an empty offers block and keep the
  // public Google Maps embed visible without changing the published website.
  var ownerLayoutStyleId = 'ark-owner-preview-layout';
  if (!document.getElementById(ownerLayoutStyleId) && document.head) {
    var ownerLayoutStyle = document.createElement('style');
    ownerLayoutStyle.id = ownerLayoutStyleId;
    ownerLayoutStyle.textContent = [
      '.ark-location-card,.ark-location-map{display:block!important;visibility:visible!important;opacity:1!important}',
      '.ark-location-section{height:auto!important;min-height:0!important;overflow:visible!important}',
      '.ark-location-map{min-height:280px!important;height:clamp(280px,42vw,420px)!important}',
      '.ark-location-map iframe{display:block!important;visibility:visible!important;opacity:1!important;width:100%!important;height:100%!important;min-height:280px!important;border:0!important}',
      'body:not(.admin-body) .offers-strip.ark-owner-empty-offers{display:none!important;visibility:hidden!important;height:0!important;min-height:0!important;margin:0!important;padding:0!important;border:0!important;overflow:hidden!important}'
    ].join('');
    document.head.appendChild(ownerLayoutStyle);
  }
  // The current published index.html has no location/map section at all.
  // Add the map only inside this owner-app WebView; never modify the public site.
  function isOwnerHomePage() {
    var path = window.location.pathname || '';\n    return path === '/the-ark-spa/' || path === '/the-ark-spa/index.html';
  }
  function syncOwnerLocationVisibility() {
    var section = document.getElementById('ark-owner-location-section');
    if (!section) return;
    var modalOpen = !!document.querySelector('.modal.show, [role="dialog"][aria-modal="true"]') ||
      (document.body && document.body.classList.contains('modal-open'));
    section.style.setProperty('display', isOwnerHomePage() && !modalOpen ? 'block' : 'none', 'important');
  }
  function ensureOwnerLocationMap() {
    var existing = document.getElementById('ark-owner-location-section');
    if (!isOwnerHomePage()) {
      if (existing) existing.remove();
      return;
    }
    if (!document.body || existing) {
      syncOwnerLocationVisibility();
      return;
    }
    var anchor = document.querySelector('.footer-info') || document.querySelector('footer');
    if (!anchor) return;
    var section = document.createElement('section');
    section.id = 'ark-owner-location-section';
    section.className = 'ark-location-section';
    section.style.cssText = 'display:block!important;visibility:visible!important;opacity:1!important;width:min(1120px,90%);margin:30px auto;padding:22px;box-sizing:border-box;border:1px solid rgba(201,154,58,.55);border-radius:20px;background:#073f2d;color:#f7edda;box-shadow:0 12px 32px rgba(0,0,0,.12)';
    var heading = document.createElement('h2');
    heading.textContent = 'FIND THE ARK SPA';
    heading.style.cssText = 'margin:0 0 8px;text-align:center;color:#e7c66b;font:700 22px Georgia,serif;letter-spacing:.06em';
    var address = document.createElement('p');
    address.textContent = 'Shop no. 30, 2nd Floor, Malhar Mall, Vijay Nagar, Indore';
    address.style.cssText = 'margin:0 0 16px;text-align:center;color:#f7edda;font-size:14px;line-height:1.5';
    var map = document.createElement('iframe');
    map.className = 'ark-location-map';
    map.title = 'The Ark Spa location map';
    map.loading = 'lazy';
    map.referrerPolicy = 'no-referrer-when-downgrade';
    map.src = 'https://www.google.com/maps?q=Shop%20no.%2030%2C%202nd%20Floor%2C%20Malhar%20Mall%2C%20Vijay%20Nagar%2C%20Indore&output=embed';
    map.style.cssText = 'display:block!important;visibility:visible!important;opacity:1!important;width:100%!important;height:clamp(260px,42vw,380px)!important;min-height:260px!important;border:0;border-radius:14px;background:#e8e4d9';
    var directions = document.createElement('a');
    directions.href = 'https://maps.app.goo.gl/U3sPNq8YrgPUK1789';
    directions.target = '_blank';
    directions.rel = 'noopener noreferrer';
    directions.textContent = 'OPEN DIRECTIONS IN GOOGLE MAPS';
    directions.style.cssText = 'display:block;width:max-content;max-width:100%;box-sizing:border-box;margin:14px auto 0;padding:11px 18px;border:1px solid #e7c66b;border-radius:24px;background:#e7c66b;color:#173b30;text-decoration:none;text-align:center;font-size:12px;font-weight:800;letter-spacing:.04em';
    section.appendChild(heading);
    section.appendChild(address);
    section.appendChild(map);
    section.appendChild(directions);
    anchor.parentNode.insertBefore(section, anchor);
    syncOwnerLocationVisibility();
    if (document.body && !window.__arkOwnerMapObserver) {
      window.__arkOwnerMapObserver = new MutationObserver(syncOwnerLocationVisibility);
      window.__arkOwnerMapObserver.observe(document.body, {
        childList: true, subtree: true, attributes: true,
        attributeFilter: ['class', 'aria-hidden', 'aria-modal']
      });
    }
  }
  ensureOwnerLocationMap();

  function syncOwnerOffersVisibility() {
    var strip = document.querySelector('.offers-strip');
    if (!strip) return;
    var cards = strip.querySelector('.offer-cards');
    var items = cards ? Array.prototype.slice.call(cards.querySelectorAll('.offer-mini')) : [];
    var hasVisibleOffer = items.some(function(item) {
      return !item.hidden && item.getAttribute('aria-hidden') !== 'true' && item.textContent.trim().length > 0;
    });
    strip.classList.toggle('ark-owner-empty-offers', !hasVisibleOffer);
  }
  syncOwnerOffersVisibility();
  if (document.body && !window.__arkOwnerOffersObserver) {
    window.__arkOwnerOffersObserver = new MutationObserver(function() {
      syncOwnerOffersVisibility();
    });
    window.__arkOwnerOffersObserver.observe(document.body, {
      childList: true, subtree: true, attributes: true,
      attributeFilter: ['class', 'style', 'hidden', 'aria-hidden']
    });
  }

  var popupStyleId = 'ark-owner-popup-appearance';
  if (!document.getElementById(popupStyleId) && document.head) {
    var popupStyle = document.createElement('style');
    popupStyle.id = popupStyleId;
    popupStyle.textContent = '.modal.show{display:flex!important;align-items:center!important;justify-content:center!important;padding:8px!important;backdrop-filter:blur(7px);-webkit-backdrop-filter:blur(7px)} .modal.show .modal-box{filter:none;width:min(760px,calc(100vw - 24px))!important;max-width:calc(100vw - 24px)!important;height:min(90dvh,860px)!important;max-height:calc(100dvh - 16px)!important;overflow-y:auto!important;overscroll-behavior:contain;box-sizing:border-box}';
    document.head.appendChild(popupStyle);
  }

  function openOwnerAppointmentPopup(url) {
    if (document.getElementById('ark-owner-appointment-overlay')) return;
    var overlay = document.createElement('div');
    overlay.id = 'ark-owner-appointment-overlay';
    overlay.style.cssText = 'position:fixed;inset:0;z-index:100000;display:flex;align-items:center;justify-content:center;padding:8px;background:rgba(0,0,0,.38);backdrop-filter:blur(7px);-webkit-backdrop-filter:blur(7px)';
    var card = document.createElement('section');
    card.style.cssText = 'width:min(760px,100%);height:min(94dvh,920px);max-height:calc(100dvh - 16px);display:flex;flex-direction:column;overflow:hidden;border:1px solid #c99a3a;border-radius:20px;background:#fbf6e9;box-shadow:0 24px 70px rgba(0,0,0,.35)';
    var header = document.createElement('div');
    header.style.cssText = 'height:52px;min-height:52px;display:flex;align-items:center;justify-content:space-between;padding:0 14px;background:#073f2d;color:#f7edda;font:600 15px Georgia,serif';
    var heading = document.createElement('span');
    heading.textContent = 'Book Appointment';
    var close = document.createElement('button');
    close.type = 'button';
    close.textContent = '×';
    close.setAttribute('aria-label','Close appointment form');
    close.style.cssText = 'width:38px;height:38px;border:0;background:transparent;color:#f3d88b;font-size:30px;cursor:pointer';
    close.addEventListener('click',function(){overlay.remove()});
    header.appendChild(heading);
    header.appendChild(close);
    var frame = document.createElement('iframe');
    frame.id = 'ark-owner-appointment-frame';
    frame.title = 'The Ark Spa appointment form';
    frame.src = url || 'appointment.html?ownerAppPopup=1';
    frame.style.cssText = 'display:block;flex:1;min-height:0;width:100%;border:0;background:#fbf6e9';
    frame.addEventListener('load',function(){
      var frameWindow = frame.contentWindow;
      if (!frameWindow) return;
      try {
        if (!frameWindow.document.getElementById('ark-owner-appointment-form-style')) {
          var formStyle = frameWindow.document.createElement('style');
          formStyle.id = 'ark-owner-appointment-form-style';
          formStyle.textContent = 'html,body{height:100%!important;min-height:100%!important;overflow-y:auto!important;overscroll-behavior:contain!important}body{margin:0!important}header,.mobile-nav-drawer,footer{display:none!important}.page-hero{padding:14px 16px!important}.page-hero h1{font-size:22px!important;margin:0 0 4px!important}.page-hero p{font-size:12px!important}.section{padding:10px!important}.booking-box{display:block!important;box-sizing:border-box!important;max-width:none!important;width:100%!important;min-height:100%!important;max-height:none!important;overflow:visible!important;padding:15px!important;margin:0!important}.booking-box .form{gap:10px!important}.booking-box .form input,.booking-box .form select,.booking-box .form textarea{padding:11px!important;font-size:14px!important}.booking-box .two{gap:9px!important}@media(max-width:520px){.booking-box .two{grid-template-columns:1fr!important}}';
          frameWindow.document.head.appendChild(formStyle);
        }
      } catch (_) {}
      // App-only receiver for the existing live appointment form. This listener
      // is injected into the preview iframe; no public Website source is changed.
      var ownerForm = frameWindow.document.getElementById('bookingForm');
      if (ownerForm && !ownerForm.__arkOwnerBookingFormBridgeAttached) {
        ownerForm.__arkOwnerBookingFormBridgeAttached = true;
        var updateOwnerSubmitState = function() {
          var data = frameWindow.arkData || {};
          var enabled = data.websiteAppointmentsEnabled === true || data.appBookingEnabled === true;
          var button = ownerForm.querySelector('#submitAppointment');
          if (!button) return;
          var shouldDisable = !enabled || !ownerForm.checkValidity();
          if (button.disabled !== shouldDisable) button.disabled = shouldDisable;
        };
        var queueOwnerSubmitState = function() { frameWindow.setTimeout(updateOwnerSubmitState, 0); };
        ownerForm.addEventListener('input', queueOwnerSubmitState, true);
        ownerForm.addEventListener('change', queueOwnerSubmitState, true);
        var ownerSubmitButton = ownerForm.querySelector('#submitAppointment');
        if (ownerSubmitButton && frameWindow.MutationObserver) {
          new frameWindow.MutationObserver(updateOwnerSubmitState).observe(ownerSubmitButton, {
            attributes: true, attributeFilter: ['disabled']
          });
        }
        ownerForm.addEventListener('submit', function(event) {
          var data = frameWindow.arkData || {};
          var destinations = {
            website: data.websiteAppointmentsEnabled === true,
            app: data.appBookingEnabled === true
          };
          if (!destinations.website && !destinations.app) return;
          event.preventDefault();
          event.stopImmediatePropagation();
          var message = ownerForm.querySelector('#msg');
          var guestCount = Math.max(1, Math.min(4, Number(ownerForm.querySelector('#guestCount') && ownerForm.querySelector('#guestCount').value) || 1));
          var selections = [];
          var priceFor = function(element) {
            var raw = String(element && element.innerText || '').replace(/,/g, '');
            var match = raw.match(/(?:₹\s*)?([0-9]+(?:\.[0-9]+)?)/);
            return match ? Number(match[1]) : null;
          };
          if (guestCount === 1) {
            var service = ownerForm.querySelector('#service');
            var offer = ownerForm.querySelector('#offer');
            var duration = ownerForm.querySelector('#duration');
            selections.push({
              person: 1,
              service: service && service.value || '',
              offer: offer && offer.value || '',
              duration: duration && duration.value || '',
              regularPrice: null,
              quotedPrice: priceFor(ownerForm.querySelector('#singleRate'))
            });
          } else {
            var cards = Array.prototype.slice.call(ownerForm.querySelectorAll('.guest-card'));
            if (cards.length !== guestCount) {
              if (message) message.textContent = 'Please select therapy and duration for every person.';
              return;
            }
            cards.forEach(function(card, index) {
              var service = card.querySelector('.guest-service');
              var offer = card.querySelector('.guest-offer');
              var duration = card.querySelector('.guest-duration');
              selections.push({
                person: index + 1,
                service: service && service.value || '',
                offer: offer && offer.value || '',
                duration: duration && duration.value || '',
                regularPrice: null,
                quotedPrice: priceFor(card.querySelector('.guest-rate'))
              });
            });
          }
          if (selections.some(function(item) { return !item.service || !item.duration; })) {
            if (message) message.textContent = 'Please select therapy and duration for every person.';
            return;
          }
          var rawPhone = String((ownerForm.querySelector('[name="phone"]') || {}).value || '');
          var phoneDigits = rawPhone.replace(/\D/g, '');
          var phone = phoneDigits.length > 10 ? phoneDigits.slice(-10) : phoneDigits;
          if (!/^[6-9][0-9]{9}$/.test(phone)) {
            if (message) message.textContent = 'Please enter a valid 10-digit mobile number.';
            return;
          }
          var date = String((ownerForm.querySelector('[name="date"]') || {}).value || '');
          var time = String((ownerForm.querySelector('[name="time"]') || {}).value || '');
          if (!date || !time) {
            if (message) message.textContent = 'Please select the preferred date and time.';
            return;
          }
          var bookingId = frameWindow.crypto && frameWindow.crypto.randomUUID
            ? frameWindow.crypto.randomUUID()
            : 'ark-' + Date.now() + '-' + Math.random().toString(36).slice(2, 10);
          var payload = {
            format: 'the-ark-spa-booking-intake',
            schemaVersion: 1,
            source: 'website',
            id: bookingId,
            createdAt: new Date().toISOString(),
            customer: {
              name: String((ownerForm.querySelector('[name="name"]') || {}).value || '').trim(),
              phone: phone
            },
            requestedSlot: { date: date, time: time },
            selections: selections,
            destinations: destinations
          };
          if (message) message.textContent = 'Saving appointment securely to the owner inbox…';
          if (ownerSubmitButton) ownerSubmitButton.disabled = true;
          frameWindow.dispatchEvent(new frameWindow.CustomEvent('ark:booking-intake-ready', {
            detail: { payload: payload }
          }));
        }, true);
        updateOwnerSubmitState();
      }
      if (frameWindow.__arkOwnerBookingBridgeAttached) return;
      frameWindow.__arkOwnerBookingBridgeAttached = true;
      frameWindow.addEventListener('ark:booking-intake-ready',function(event){
        var payload = event && event.detail && event.detail.payload;
        if (!payload) return;
        var destinations = payload.destinations || {};
        if (!destinations.website && !destinations.app) return;
        if (frameWindow.ArkOwnerBookingBridge && typeof frameWindow.ArkOwnerBookingBridge.submitBooking === 'function') {
          frameWindow.ArkOwnerBookingBridge.submitBooking(JSON.stringify(payload), frameWindow.top.__ARK_OWNER_BRIDGE_NONCE__);
        } else {
          window.dispatchEvent(new CustomEvent('ark:booking-intake-result',{detail:{status:'failed',bookingId:payload.id||'',reason:'Secure owner bridge is unavailable.'}}));
        }
      });
    });
    card.appendChild(header);
    card.appendChild(frame);
    overlay.appendChild(card);
    overlay.addEventListener('click',function(event){if(event.target===overlay)overlay.remove()});
    document.body.appendChild(overlay);
  }

  window.addEventListener('ark:owner-open-appointment-popup',function(event){
    var url = event && event.detail && event.detail.url;
    openOwnerAppointmentPopup(url);
  });
  document.addEventListener('click',function(event){
    var choice = event.target && event.target.closest ? event.target.closest('[data-choice="website"]') : null;
    if (!choice || !choice.closest('.modal.show')) return;
    event.preventDefault();
    event.stopImmediatePropagation();
    var modal = choice.closest('.modal.show');
    if (modal) modal.remove();
    var popupUrl = choice.getAttribute('data-appointment-url') || 'appointment.html';
    popupUrl += (popupUrl.indexOf('?') >= 0 ? '&' : '?') + 'ownerAppPopup=1';
    openOwnerAppointmentPopup(popupUrl);
  },true);
  // All direct service/therapy appointment links use the same centered popup.
  document.addEventListener('click',function(event){
    var target = event.target && event.target.nodeType === 1 ? event.target : event.target && event.target.parentElement;
    var link = target && target.closest ? target.closest('a[href]') : null;
    if (!link) return;
    var destination;
    try { destination = new URL(link.href, window.location.href); } catch (_) { return; }
    if (destination.host !== window.location.host || !/\/appointment\.html$/.test(destination.pathname)) return;
    event.preventDefault();
    event.stopImmediatePropagation();
    var popupUrl = destination.href;
    if (popupUrl.indexOf('ownerAppPopup=1') < 0) popupUrl += (popupUrl.indexOf('?') >= 0 ? '&' : '?') + 'ownerAppPopup=1';
    openOwnerAppointmentPopup(popupUrl);
  },true);

  if (window.__arkOwnerBookingBridgeAttached) return;
  window.__arkOwnerBookingBridgeAttached = true;
  window.addEventListener('ark:booking-intake-ready', function (event) {
    var payload = event && event.detail && event.detail.payload;
    if (!payload) return;
    var destinations = payload.destinations || {};
    if (!destinations.website && !destinations.app) return;
    if (window.ArkOwnerBookingBridge && typeof window.ArkOwnerBookingBridge.submitBooking === 'function') {
      window.ArkOwnerBookingBridge.submitBooking(JSON.stringify(payload), window.__ARK_OWNER_BRIDGE_NONCE__);
    } else {
      window.dispatchEvent(new CustomEvent('ark:booking-intake-result', {
        detail: { status: 'failed', bookingId: payload.id || '', reason: 'Secure owner bridge is unavailable in this browser.' }
      }));
    }
  });
  window.addEventListener('ark:booking-intake-result', function (event) {
    var result = event && event.detail ? event.detail : {};
    var frame = document.getElementById('ark-owner-appointment-frame');
    var frameWindow = frame && frame.contentWindow;
    var message = null;
    var formCfg = {};
    try {
      message = frameWindow && frameWindow.document ? frameWindow.document.getElementById('msg') : null;
      formCfg = frameWindow && frameWindow.arkData && frameWindow.arkData.forms && frameWindow.arkData.forms.appointment || window.arkData && window.arkData.forms && window.arkData.forms.appointment || {};
    } catch (_) {}
    if (!message) message = document.getElementById('msg');
    if (!message) return;
    if (result.status === 'received') {
      message.textContent = formCfg.successMessage || 'Appointment saved securely to the Owner Private Repository.';
      try {
        var savedButton = frameWindow && frameWindow.document && frameWindow.document.getElementById('submitAppointment');
        if (savedButton) savedButton.disabled = true;
      } catch (_) {}
    } else if (result.status === 'failed') {
      message.textContent = (formCfg.errorMessage || 'Appointment was NOT saved.') + ' ' + (result.reason || 'Private receiver failed.') + ' Please contact the spa directly.';
      try {
        var retryButton = frameWindow && frameWindow.document && frameWindow.document.getElementById('submitAppointment');
        var retryForm = frameWindow && frameWindow.document && frameWindow.document.getElementById('bookingForm');
        if (retryButton && retryForm) retryButton.disabled = !retryForm.checkValidity();
      } catch (_) {}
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
                    android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    settings.loadsImagesAutomatically = true
                    settings.javaScriptCanOpenWindowsAutomatically = false
                    settings.setSupportMultipleWindows(false)
                    settings.builtInZoomControls = false
                    settings.displayZoomControls = false
                    webChromeClient = WebChromeClient()
                    val ownerBookingBridge = OwnerBookingJavascriptBridge(this, GitHubTokenVault(context.applicationContext))
                    addJavascriptInterface(ownerBookingBridge, "ArkOwnerBookingBridge")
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
                                view?.evaluateJavascript(OWNER_BOOKING_BRIDGE_SCRIPT.replace("__ARK_OWNER_BRIDGE_NONCE__", ownerBookingBridge.sessionNonce), null)
                            } else {
                                pageMessage.value = "Blocked untrusted page"
                            }
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?
                        ) {
                            if (request?.isForMainFrame == true) {
                                isLoading.value = false
                                pageMessage.value = "Website could not load. Check your internet connection and tap Refresh."
                            }
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView,
                            request: WebResourceRequest
                        ): Boolean {
                            val uri = request.url
                            // Keep third-party iframe resources (notably the Google Maps embed)
                            // inside the WebView. Only top-level external navigation leaves the app.
                            if (!request.isForMainFrame) return false
                            if (uri.scheme.equals("https", ignoreCase = true) &&
                                uri.host.equals("the-ark-spa.github.io", ignoreCase = true) &&
                                ((uri.path ?: "") == "/the-ark-spa" || (uri.path ?: "").startsWith("/the-ark-spa/"))) return false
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
