(function (root, factory) {
  const api = factory();
  if (typeof module === "object" && module.exports) module.exports = api;
  if (root) root.arkBookingReceiver = api;
})(typeof globalThis !== "undefined" ? globalThis : this, function () {
  "use strict";

  const EVENT_NAME = "ark:booking-intake-ready";
  const RESULT_EVENT_NAME = "ark:booking-intake-result";
  const FORMAT = "the-ark-spa-booking-intake";
  const SCHEMA_VERSION = 1;

  function validDate(value) {
    if (!/^\d{4}-\d{2}-\d{2}$/.test(String(value || ""))) return false;
    const parsed = new Date(String(value) + "T00:00:00Z");
    return Number.isFinite(parsed.getTime()) && parsed.toISOString().slice(0, 10) === value;
  }

  function validateIntake(payload) {
    if (!payload || typeof payload !== "object" || Array.isArray(payload)) {
      throw new Error("Booking intake must be an object.");
    }
    if (payload.format !== FORMAT || payload.schemaVersion !== SCHEMA_VERSION) {
      throw new Error("Unsupported booking intake format or schema version.");
    }
    if (!String(payload.id || "").trim() || !Number.isFinite(Date.parse(payload.createdAt))) {
      throw new Error("Booking intake is missing a valid ID or creation timestamp.");
    }
    if (!["website", "app"].includes(payload.source)) {
      throw new Error("Unsupported booking source.");
    }
    if (!payload.customer || !String(payload.customer.name || "").trim()) {
      throw new Error("Booking customer name is required.");
    }
    if (!/^[6-9][0-9]{9}$/.test(String(payload.customer.phone || ""))) {
      throw new Error("Booking customer phone is invalid.");
    }
    if (!payload.requestedSlot || !validDate(payload.requestedSlot.date) ||
        !/^(?:[01]\d|2[0-3]):[0-5]\d$/.test(String(payload.requestedSlot.time || ""))) {
      throw new Error("Booking date or time is invalid.");
    }
    if (!Array.isArray(payload.selections) || payload.selections.length < 1 || payload.selections.length > 4) {
      throw new Error("Booking must contain between 1 and 4 selections.");
    }
    payload.selections.forEach(function (selection, index) {
      if (!selection || !String(selection.service || "").trim() || !String(selection.duration || "").trim()) {
        throw new Error("Booking selection " + (index + 1) + " is incomplete.");
      }
      if (selection.quotedPrice != null && (!Number.isFinite(Number(selection.quotedPrice)) || Number(selection.quotedPrice) < 0)) {
        throw new Error("Booking selection " + (index + 1) + " has an invalid quoted price.");
      }
    });
    if (!payload.destinations || typeof payload.destinations !== "object" || Array.isArray(payload.destinations) ||
        typeof payload.destinations.website !== "boolean" || typeof payload.destinations.app !== "boolean" ||
        typeof payload.destinations.whatsapp !== "boolean") {
      throw new Error("Booking destinations are invalid.");
    }
    if (!payload.delivery || (payload.destinations.website && payload.delivery.website !== "pending_receiver") ||
        (payload.destinations.app && payload.delivery.app !== "pending_receiver")) {
      throw new Error("Booking delivery state is invalid.");
    }
    return payload;
  }

  function createReceiver(options) {
    options = options || {};
    if (typeof options.persist !== "function") {
      throw new Error("A trusted private-data persistence adapter is required.");
    }

    async function receive(payload) {
      const intake = validateIntake(payload);
      const result = await options.persist(intake);
      if (!result || result.persisted !== true) {
        throw new Error("The trusted receiver did not confirm persistence.");
      }
      return { status: "received", bookingId: intake.id };
    }

    function attach(eventTarget) {
      if (!eventTarget || typeof eventTarget.addEventListener !== "function") {
        throw new Error("A valid booking event target is required.");
      }
      const listener = async function (event) {
        try {
          const result = await receive(event && event.detail && event.detail.payload);
          if (typeof options.onResult === "function") options.onResult(result);
          if (typeof eventTarget.dispatchEvent === "function" && typeof options.createResultEvent === "function") {
            eventTarget.dispatchEvent(options.createResultEvent(RESULT_EVENT_NAME, result));
          }
        } catch (error) {
          const result = {
            status: "failed",
            bookingId: String(event && event.detail && event.detail.payload && event.detail.payload.id || ""),
            reason: error && error.message ? error.message : "Booking receiver failed."
          };
          if (typeof options.onResult === "function") options.onResult(result);
          if (typeof eventTarget.dispatchEvent === "function" && typeof options.createResultEvent === "function") {
            eventTarget.dispatchEvent(options.createResultEvent(RESULT_EVENT_NAME, result));
          }
        }
      };
      eventTarget.addEventListener(EVENT_NAME, listener);
      return function detach() {
        if (typeof eventTarget.removeEventListener === "function") {
          eventTarget.removeEventListener(EVENT_NAME, listener);
        }
      };
    }

    return { receive, attach };
  }

  return { EVENT_NAME, RESULT_EVENT_NAME, FORMAT, SCHEMA_VERSION, validateIntake, createReceiver };
});
