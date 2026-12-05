(function (root, factory) {
  const api = factory();
  if (typeof module === "object" && module.exports) module.exports = api;
  if (root) root.arkBookingContract = api;
})(typeof globalThis !== "undefined" ? globalThis : this, function () {
  "use strict";

  const FORMAT = "the-ark-spa-booking-intake";
  const SCHEMA_VERSION = 1;
  const PHONE = /^[6-9][0-9]{9}$/;
  const TIME = /^(?:[01][0-9]|2[0-3]):[0-5][0-9]$/;

  function normalizedPhone(value) {
    const digits = String(value == null ? "" : value).replace(/\\D/g, "");
    return digits.length === 12 && digits.startsWith("91") ? digits.slice(2) : digits;
  }

  function validDate(value) {
    if (!/^\\d{4}-\\d{2}-\\d{2}$/.test(String(value || ""))) return false;
    const date = new Date(value + "T00:00:00Z");
    return Number.isFinite(date.getTime()) && date.toISOString().slice(0, 10) === value;
  }

  function validate(input) {
    if (!input || typeof input !== "object" || Array.isArray(input)) throw new Error("Booking details must be an object.");
    const customer = input.customer || {};
    const slot = input.requestedSlot || {};
    const selections = input.selections;
    const destinations = input.destinations || {};
    if (!PHONE.test(normalizedPhone(customer.phone))) throw new Error("Enter a valid 10-digit Indian mobile number.");
    if (!validDate(slot.date)) throw new Error("Choose a valid appointment date.");
    if (!TIME.test(String(slot.time || ""))) throw new Error("Choose a valid appointment time.");
    if (!Array.isArray(selections) || selections.length < 1 || selections.length > 4) throw new Error("Booking must contain between 1 and 4 people.");
    selections.forEach(function (person, index) {
      if (!person || typeof person !== "object" || !String(person.service || "").trim()) throw new Error("Select a service for person " + (index + 1) + ".");
      if (!String(person.duration || "").trim()) throw new Error("Select a duration for person " + (index + 1) + ".");
      if (person.quotedPrice != null && (!Number.isFinite(Number(person.quotedPrice)) || Number(person.quotedPrice) < 0)) throw new Error("Quoted price is invalid for person " + (index + 1) + ".");
    });
    if (![destinations.whatsapp, destinations.website, destinations.app].some(value => value === true)) throw new Error("At least one booking destination must be enabled.");
    return true;
  }

  function createPayload(input) {
    validate(input);
    const customer = input.customer || {};
    const selections = input.selections.map(function (person, index) {
      return {
        person: index + 1,
        service: String(person.service).trim(),
        offer: String(person.offer || "").trim(),
        duration: String(person.duration).trim(),
        regularPrice: person.regularPrice == null ? null : Number(person.regularPrice),
        quotedPrice: person.quotedPrice == null ? null : Number(person.quotedPrice)
      };
    });
    const destinations = {
      whatsapp: input.destinations.whatsapp === true,
      website: input.destinations.website === true,
      app: input.destinations.app === true
    };
    return {
      format: FORMAT,
      schemaVersion: SCHEMA_VERSION,
      id: String(input.id || ""),
      createdAt: String(input.createdAt || ""),
      status: "prepared",
      source: "website",
      customer: {
        name: String(customer.name || "").trim(),
        phone: normalizedPhone(customer.phone)
      },
      partySize: selections.length,
      selections,
      totals: {
        quotedAmount: selections.reduce((sum, item) => sum + (item.quotedPrice == null ? 0 : item.quotedPrice), 0),
        currency: "INR"
      },
      requestedSlot: {
        date: String(input.requestedSlot.date),
        time: String(input.requestedSlot.time)
      },
      destinations,
      delivery: {
        whatsapp: destinations.whatsapp ? "customer_confirmation_required" : "disabled",
        website: destinations.website ? "pending_receiver" : "disabled",
        app: destinations.app ? "pending_receiver" : "disabled"
      }
    };
  }

  return { FORMAT, SCHEMA_VERSION, normalizedPhone, validate, createPayload };
});
