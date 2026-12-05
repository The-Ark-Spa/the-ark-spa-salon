# Booking Receiver Integration

## Existing website hand-off

The appointment form continues to validate through `booking-contract.js` and emits:

- Event: `ark:booking-intake-ready`
- Payload: `event.detail.payload`
- Website/App delivery state: `pending_receiver` until a trusted writer confirms the commit.

The form and WhatsApp hand-off are not replaced.

## Implemented owner-app route

When the public appointment page is opened inside the authenticated Owner Android App's Website Preview WebView:

1. The WebView accepts only HTTPS pages hosted on `the-ark-spa.github.io` under the Ark Spa repository path; other navigations are opened outside the trusted WebView.
2. A narrowly scoped JavaScript bridge listens for `ark:booking-intake-ready`.
3. The bridge passes the payload to native Android code. The GitHub token is never exposed to JavaScript.
4. Native code reads the token from `GitHubTokenVault` (Android Keystore-backed encryption), validates the payload again, maps it to the private appointment schema, and writes `data/appointments.json`.
5. The writer re-reads the current file SHA, prevents duplicate booking IDs, retries SHA conflicts, and acknowledges receipt only after GitHub returns a confirmed commit.
6. The WebView dispatches `ark:booking-intake-result`; the form shows a saved message only after commit confirmation, or an explicit not-saved error.

The bridge is only for website pages rendered inside the owner app. It does not give a normal customer browser access to the owner's token.

## Normal public-browser limitation

A customer visiting GitHub Pages in Chrome or another browser has no authenticated native bridge and must never receive the owner's GitHub credential. GitHub Pages is static hosting and cannot accept a private-repository write on its own. GitHub Actions also cannot accept arbitrary anonymous customer form submissions without a separately authenticated ingress.

Therefore, **automatic booking from a customer's ordinary external browser is not implemented** under the current no-external-server rule. In that case the booking remains pending/not saved; WhatsApp remains the independent customer-confirmation route. Do not display a saved/received state.

To support automatic bookings from any browser, the owner must approve one secure ingress design (for example, a narrowly scoped backend endpoint or a customer-authenticated flow). Neither is silently added here.

## Private repository writer rules

- No token, private repository write credential, or secret is added to public HTML/JavaScript.
- The Android bridge accepts calls only through the trusted Ark Spa WebView route.
- Native code validates format/version, booking ID, timestamp, customer, phone, date, time, destinations and selections again.
- Duplicate IDs are idempotently acknowledged; SHA conflicts are re-read/retried up to three attempts.
- Only a GitHub-confirmed commit can produce `status: received`.
- No real customer records should be written during CI.

## Verification boundary

CI can prove compilation, static validation and automated contract tests. It cannot prove a real token has the required private-repository Contents permission or that the physical phone completes a write. Those remain part of the single final owner-device integration test. Website/App booking modes must remain OFF until that real test is completed and approved.
