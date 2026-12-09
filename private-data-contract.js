(function (root, factory) {
  const api = factory();
  if (typeof module === "object" && module.exports) module.exports = api;
  if (root) root.arkPrivateDataContract = api;
})(typeof globalThis !== "undefined" ? globalThis : this, function () {
  "use strict";

  const STATUSES = ["new", "confirmed", "completed", "cancelled", "no_show"];
  const CHANNELS = ["whatsapp", "website", "app", "app+website", "phone", "walk_in"];
  const PHONE = /^[0-9+() -]{7,20}$/;
  const TIME = /^(?:[01][0-9]|2[0-3]):[0-5][0-9]$/;

  function validDate(value) {
    if (!/^\d{4}-\d{2}-\d{2}$/.test(String(value || ""))) return false;
    const date = new Date(value + "T00:00:00Z");
    return Number.isFinite(date.getTime()) && date.toISOString().slice(0, 10) === value;
  }

  function validateAppointments(document) {
    if (!document || document.schemaVersion !== 1 || !Array.isArray(document.appointments)) {
      throw new Error("Private appointments file has an invalid schema version or appointments list.");
    }
    const ids = new Set();
    document.appointments.forEach(function (item, index) {
      if (!item || typeof item !== "object" || Array.isArray(item)) {
        throw new Error("Private appointment " + (index + 1) + " must be an object.");
      }
      const id = String(item.id || "").trim();
      const customer = item.customer;
      const service = item.service;
      const booking = item.booking;
      if (!id || ids.has(id)) throw new Error("Private appointment " + (index + 1) + " has a missing or duplicate ID.");
      ids.add(id);
      if (!String(item.createdAt || "").trim()) throw new Error("Private appointment " + (index + 1) + " has no creation timestamp.");
      if (!customer || !String(customer.name || "").trim() || !PHONE.test(String(customer.phone || ""))) {
        throw new Error("Private appointment " + (index + 1) + " has invalid customer details.");
      }
      if (!service || !String(service.name || "").trim()) throw new Error("Private appointment " + (index + 1) + " has no service name.");
      if (!booking || !validDate(booking.date) || !TIME.test(String(booking.time || ""))) {
        throw new Error("Private appointment " + (index + 1) + " has invalid date or time.");
      }
      if (!CHANNELS.includes(booking.channel)) throw new Error("Private appointment " + (index + 1) + " has an unsupported booking channel.");
      if (!STATUSES.includes(item.status)) throw new Error("Private appointment " + (index + 1) + " has an unsupported status.");
    });
    return document;
  }

  function validateSettings(document) {
    if (!document || document.schemaVersion !== 1 || !document.settings ||
        typeof document.settings !== "object" || Array.isArray(document.settings)) {
      throw new Error("Private owner settings file has an invalid schema version or settings object.");
    }
    if (Object.keys(document.settings).length > 100) {
      throw new Error("Private owner settings may contain at most 100 top-level entries.");
    }
    return document;
  }

  return { validateAppointments, validateSettings };
});
