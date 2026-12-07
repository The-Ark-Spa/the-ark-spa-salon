/*!
 * The Ark Spa — Private Booking Repository Bridge
 * Connects the shared booking receiver to the existing private-repository
 * writer exposed by app.js. No token is embedded in this file.
 */
(function (root) {
  "use strict";
  if (!root || typeof root.addEventListener !== "function") return;
  if (root.__arkPrivateBookingBridgeInstalled) return;
  root.__arkPrivateBookingBridgeInstalled = true;

  function toPrivateAppointment(envelope) {
    const booking = envelope && envelope.booking;
    if (!envelope || envelope.schema !== "ark.booking.v1" || !booking) {
      throw new Error("Unsupported booking receiver envelope.");
    }
    return {
      id: String(envelope.id || ""),
      createdAt: String(envelope.createdAt || new Date().toISOString()),
      customer: {
        name: String(booking.name || "").trim(),
        phone: String(booking.phone || "").trim()
      },
      service: {
        name: String(booking.service || "").trim(),
        offer: String(booking.offer || "").trim(),
        guests: Number(booking.guests || 1),
        notes: String(booking.notes || "").trim()
      },
      booking: {
        date: String(booking.date || ""),
        time: String(booking.time || ""),
        channel: "website"
      },
      status: "new"
    };
  }

  root.addEventListener("ark:booking:receive", async function (event) {
    const detail = event && event.detail;
    if (!detail || !detail.envelope || typeof detail.resolve !== "function" ||
        typeof detail.reject !== "function") return;
    try {
      if (typeof root.arkPrivateMutateAppointments !== "function") {
        const error = new Error("Private repository writer is unavailable on this page.");
        error.code = "PRIVATE_WRITER_UNAVAILABLE";
        throw error;
      }
      const appointment = toPrivateAppointment(detail.envelope);
      if (!appointment.id || !appointment.customer.name || !appointment.customer.phone ||
          !appointment.service.name || !appointment.booking.date || !appointment.booking.time) {
        const error = new Error("Booking is missing fields required by the private appointments schema.");
        error.code = "INVALID_PRIVATE_APPOINTMENT";
        throw error;
      }
      const saved = await root.arkPrivateMutateAppointments(function (document) {
        if (!document || document.schemaVersion !== 1 || !Array.isArray(document.appointments)) {
          throw new Error("Private appointments document has an invalid schema.");
        }
        if (document.appointments.some(function (item) { return item.id === appointment.id; })) {
          throw new Error("This booking has already been received.");
        }
        document.appointments.push(appointment);
        document.updatedAt = new Date().toISOString();
        return document;
      }, "Receive website booking " + appointment.id);
      if (!saved || !saved.commit || !saved.sha) {
        const error = new Error("GitHub did not confirm the private booking commit.");
        error.code = "PRIVATE_WRITE_UNCONFIRMED";
        throw error;
      }
      detail.resolve({
        ok: true,
        receipt: { repository: "The-Ark-Spa/the-ark-spa-private-data", path: "data/appointments.json", commit: saved.commit }
      });
    } catch (error) {
      detail.reject(error);
    }
  });
})(typeof window !== "undefined" ? window : null);
