# Shared Booking Receiver

A reusable, transport-neutral booking receiver for The Ark Spa website and future Android/desktop apps.

## Files
- `booking-receiver.js` — shared validation, normalized booking schema, delivery contract, browser and Android WebView adapters.
- `booking-receiver.test.js` — Node.js built-in tests.

## One data contract
Every client submits the same envelope:

```json
{
  "schema": "ark.booking.v1",
  "receiverVersion": "1.0.0",
  "id": "ark-unique-id",
  "createdAt": "ISO-8601",
  "source": "website|android|desktop",
  "booking": {
    "name": "Guest",
    "phone": "+91 ...",
    "date": "YYYY-MM-DD",
    "time": "HH:MM",
    "service": "Service",
    "offer": "",
    "guests": 1,
    "notes": ""
  }
}
```

## Website
Load `booking-receiver.js`, then configure a trusted transport:
```js
const receiver = ArkBookingReceiver.create({
  transport: ArkBookingReceiver.createBrowserAdapter(window)
});
```
A same-page listener for `ark:booking:receive` must persist the envelope and call `event.detail.resolve({ok:true, receipt:"..."})` only after the save is confirmed. Reject on failure. The browser adapter itself is a hand-off, not persistent storage.

## Android WebView
Load the same JS file and configure:
```js
const receiver = ArkBookingReceiver.create({
  transport: ArkBookingReceiver.createAndroidAdapter(window)
});
```
The native app must expose `window.ArkBookingNative.submitBooking(json)` and return a JSON result such as `{"ok":true,"receipt":"..." }`. The native implementation is responsible for secure authentication and writing to the private data repository.

## Security boundary
- Never place a GitHub token or private-repository credential in public website JavaScript.
- GitHub Pages is static hosting; this library does not magically grant public browsers write access to a private repository.
- A website can deliver directly only when a trusted, authenticated receiver is provided. The Android adapter is designed for an owner-controlled native bridge.
- Do not treat a dispatched browser event or a locally queued booking as saved. Only acknowledge success after durable storage confirms it.

## Run tests
`node --test booking-receiver.test.js`

This is the reusable receiver core and adapter contract. Connecting the current public appointment form and implementing the Android native bridge are separate integration steps.
