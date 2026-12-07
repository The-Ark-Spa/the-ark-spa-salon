# Booking Receiver Integration Boundary

## Current hand-off point

The website booking form already validates and creates the shared payload through `booking-contract.js`, then emits:

- Event: `ark:booking-intake-ready`
- Payload: `event.detail.payload`
- Current Website/App delivery state: `pending_receiver`

This module adds the receiver adapter contract at that exact event boundary. It does not replace the booking form, validation contract, WhatsApp flow, or private repository schema.

## What is ready

- `booking-receiver-contract.js` validates the prepared intake before handing it to a receiver.
- `createReceiver({ persist })` requires an injected trusted persistence adapter.
- `attach(eventTarget)` subscribes to the existing event and can be detached cleanly.
- A booking is reported as `received` only when the persistence adapter explicitly returns `{ persisted: true }`.
- Failed validation or unconfirmed persistence is reported as `failed`; it is never shown as saved.
- Automated tests cover validation, missing adapter, confirmed/failed persistence, event attachment and detach.

## Security boundary — deliberately not bypassed

This repository is a public website repository; the appointment repository is private. A browser script running on a public website must never contain a GitHub token or direct private-repository write credential. This adapter therefore does **not** contain a token, GitHub API writer, public endpoint, secret, or fake persistence implementation.

A trusted adapter must be supplied by an authenticated host. The intended GitHub-only path is an owner-authorized native app bridge using the Owner App's Android Keystore-protected credential. The bridge must validate again at the write boundary, write only to the private repository, use the current file SHA for conflict detection, and return `{ persisted: true }` only after GitHub confirms the write.

A normal public-browser website visit has no such trusted bridge. Until that authenticated host is attached and verified, Website/App intake must remain `pending_receiver`; do not enable those booking modes. WhatsApp remains independent and active.

## Future attachment

Attach the adapter from the trusted host by calling:

```js
const receiver = window.arkBookingReceiver.createReceiver({
  persist: trustedPrivateRepositoryWriter,
  onResult: handleBookingResult
});
const detach = receiver.attach(window);
```

The `trustedPrivateRepositoryWriter` function is intentionally not implemented in this public repository. It belongs only in the authenticated owner-controlled runtime. Do not implement it with a token in `appointment.html`, `app.js`, or any public asset.

## Verification boundary

CI tests prove the adapter contract only. They do not prove a real private-repository write, owner-token access, phone acceptance, or website-to-app delivery. Those require the final authenticated device test. No production deployment or booking-mode activation is part of this scaffold.
