/*!
 * The Ark Spa — Shared Booking Receiver
 * Transport-neutral booking validation and delivery contract.
 * Version: 1.0.0
 */
(function (root, factory) {
  const api = factory();
  if (typeof module === "object" && module.exports) module.exports = api;
  if (root) {
    root.ArkBookingReceiver = api;
    // Install the shared browser receiver used by appointment.html and
    // booking-private-bridge.js. The bridge resolves only after persistence.
    if (typeof root.dispatchEvent === "function" && typeof root.CustomEvent === "function") {
      root.arkBookingReceiver = api.create({
        transport: api.createBrowserAdapter(root)
      });
    }
  }
})(typeof globalThis !== "undefined" ? globalThis : this, function () {
  "use strict";

  const VERSION = "1.0.0";
  const MAX_TEXT = 500;

  function clean(value, max) {
    return String(value == null ? "" : value).trim().slice(0, max || MAX_TEXT);
  }

  function normalize(input) {
    if (!input || typeof input !== "object" || Array.isArray(input)) {
      throw new TypeError("Booking must be an object.");
    }
    const booking = {
      name: clean(input.name, 100),
      phone: clean(input.phone, 30),
      date: clean(input.date, 20),
      time: clean(input.time, 20),
      service: clean(input.service, 120),
      offer: clean(input.offer, 120),
      guests: Math.max(1, Math.min(20, Number.parseInt(input.guests, 10) || 1)),
      notes: clean(input.notes, 1000)
    };
    const missing = ["name", "phone", "date", "time", "service"].filter((key) => !booking[key]);
    if (missing.length) {
      const error = new Error("Missing required booking fields: " + missing.join(", "));
      error.code = "INVALID_BOOKING";
      error.fields = missing;
      throw error;
    }
    if (!/^[+0-9() .-]{7,30}$/.test(booking.phone)) {
      const error = new Error("Phone number format is invalid.");
      error.code = "INVALID_PHONE";
      throw error;
    }
    return booking;
  }

  function createEnvelope(input, options) {
    const opts = options || {};
    return {
      schema: "ark.booking.v1",
      receiverVersion: VERSION,
      id: clean(opts.id, 100) || createId(),
      createdAt: opts.createdAt || new Date().toISOString(),
      source: clean(opts.source, 40) || "unknown",
      booking: normalize(input)
    };
  }

  function createId() {
    return "ark-" + Date.now().toString(36) + "-" +
      Math.random().toString(36).slice(2, 10);
  }

  function create(options) {
    const opts = options || {};
    let transport = opts.transport || null;

    return Object.freeze({
      version: VERSION,
      setTransport(nextTransport) {
        if (!nextTransport || typeof nextTransport.send !== "function") {
          throw new TypeError("Transport must provide send(envelope).");
        }
        transport = nextTransport;
      },
      async submit(input, metadata) {
        if (!transport || typeof transport.send !== "function") {
          const error = new Error("No booking receiver transport is connected.");
          error.code = "RECEIVER_NOT_CONNECTED";
          throw error;
        }
        const envelope = createEnvelope(input, metadata);
        const result = await transport.send(envelope);
        if (!result || result.ok !== true) {
          const error = new Error((result && result.message) || "Booking delivery failed.");
          error.code = (result && result.code) || "DELIVERY_FAILED";
          throw error;
        }
        return { ok: true, id: envelope.id, receipt: result.receipt || null };
      }
    });
  }

  // Browser adapter: hands the validated envelope to a same-page receiver.
  // A listener must call detail.resolve({ok:true,...}) after it has really saved it.
  function createBrowserAdapter(target) {
    const host = target || (typeof window !== "undefined" ? window : null);
    if (!host || typeof host.dispatchEvent !== "function" || typeof CustomEvent === "undefined") {
      throw new Error("Browser event receiver is unavailable in this environment.");
    }
    return {
      send(envelope) {
        return new Promise((resolve, reject) => {
          let settled = false;
          const detail = {
            envelope,
            resolve(value) {
              if (settled) return;
              settled = true;
              resolve(value);
            },
            reject(error) {
              if (settled) return;
              settled = true;
              reject(error instanceof Error ? error : new Error(String(error || "Receiver rejected booking.")));
            }
          };
          host.dispatchEvent(new CustomEvent("ark:booking:receive", { detail }));
          if (!settled) {
            // Event listeners may resolve asynchronously after dispatch.
            // No timeout is imposed; the receiving adapter owns its lifecycle.
          }
        });
      }
    };
  }

  // Android WebView adapter: native app exposes window.ArkBookingNative.submitBooking(json).
  function createAndroidAdapter(host) {
    const bridgeHost = host || (typeof window !== "undefined" ? window : null);
    return {
      async send(envelope) {
        const bridge = bridgeHost && bridgeHost.ArkBookingNative;
        if (!bridge || typeof bridge.submitBooking !== "function") {
          return { ok: false, code: "ANDROID_BRIDGE_UNAVAILABLE", message: "Android booking bridge is not installed." };
        }
        const raw = await bridge.submitBooking(JSON.stringify(envelope));
        const result = typeof raw === "string" ? JSON.parse(raw) : raw;
        return result || { ok: false, code: "EMPTY_ANDROID_RESPONSE" };
      }
    };
  }

  return Object.freeze({
    version: VERSION,
    normalize,
    createEnvelope,
    create,
    createBrowserAdapter,
    createAndroidAdapter
  });
});
