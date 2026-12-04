# The Ark Spa — Native Android Personal Admin App

This is an isolated native Android application for the single owner of The Ark Spa.

## Isolation guarantee
- App implementation lives under `personal-admin/native-android/`.
- The public website, existing Web Admin, Worker/API, booking state and their deployment configuration are not modified by the app security work.
- The app connects directly to the GitHub Contents API for this repository. It reads and publishes only `data/site-content.json` after owner confirmation; it does not edit the public website source or existing Web Admin.

## Current app foundation
- Android application ID: `com.thearkspa.owner`
- Kotlin + Jetpack Compose
- Minimum Android version: API 26 (Android 8.0)
- Compile/target SDK: 35
- Java target: 17
- Green/gold/cream The Ark Spa brand palette
- GitHub-hosted logo and Buddha hero artwork

## Owner-only device security (Step 5)
- A system biometric/device-credential prompt is required before the owner dashboard is shown.
- On Android 11 (API 30) and newer, the prompt accepts strong biometrics or the device's secure screen credential (PIN, pattern or password).
- On Android 8–10, this build requires a supported strong biometric credential.
- First successful authentication enrolls this app installation on the current device.
- An installation-specific random marker is encrypted using an AES-256-GCM key held by Android Keystore. The encrypted marker is checked after subsequent successful system authentication.
- The app returns to its locked screen when it moves to the background.
- `FLAG_SECURE` blocks screenshots and recent-app snapshots while the app is open.
- Android app backup is disabled and cleartext network traffic is disabled.
- No owner password, biometric template, PIN, or raw credential is stored by this app. Android handles the authentication prompt.

### Important security boundary
This is local device/app access protection. It does not yet prove owner identity to a website or authorize remote API operations; those controls belong in the later integration step and must be enforced by the remote system too. The app should only be installed by the owner on the owner's own secured phone. A compromised/rooted operating system is outside this local gate's protection boundary.

If the app's local device-binding record becomes invalid, access fails closed. Since no business data is stored in this app yet, reinstalling the app allows the owner to enroll the installation again. Do not clear app data as a routine troubleshooting step.

## Build
Open this directory in Android Studio, install Android SDK Platform 35 and JDK 17, then run the `app` configuration. For a local debug APK:

```bash
gradle :app:assembleDebug
```

The debug APK will be at `app/build/outputs/apk/debug/app-debug.apk`.

## Remaining work
- Step 9 automated validation now covers website schema rules, malformed service/offer/gallery data, backup format/version/repository validation and restore booking-safety preservation. Physical owner-phone and real-token tests remain a required device acceptance gate.
- Step 10 release pipeline is prepared, but a signed installable release APK is blocked until the owner adds the four signing secrets listed below and triggers the release workflow.
- Real owner-token read/publish, biometric/device lock behaviour, Android document-provider export/import and an end-to-end restore still require the owner's phone; CI alone cannot prove those device-level flows.

No feature is presented as device-verified until its real data flow and failure paths are tested on the owner's phone.

## Automated verification
The repository workflow `.github/workflows/personal-admin-android.yml` runs Android lint, unit tests and a debug APK build when this project changes. The generated APK is uploaded as a short-lived workflow artifact. A successful GitHub Pages deployment is not evidence that the Android app compiles.


## Step 6 — GitHub-only website integration

The Manage tab now connects directly to this repository's GitHub Contents API:
- Repository: `The-Ark-Spa/the-ark-spa-salon`
- Branch: `main`
- Only writable file: `data/site-content.json`
- Reads the latest JSON and its Git blob SHA before editing.
- Publishing requires a separate confirmation and sends the expected SHA. A stale edit is rejected by GitHub instead of overwriting a newer change.
- The publisher validates required website data fields and array types before sending the update.
- A successful publish creates a GitHub commit; the existing Pages workflow may then publish the changed content.

### GitHub credential setup
Create a fine-grained personal access token in GitHub and select exactly these two repositories: `The-Ark-Spa/the-ark-spa-salon` and `The-Ark-Spa/the-ark-spa-private-data`. Grant **Contents: Read and write** only. The token is used by the native Owner App for the website content file in the app repository and the private appointment JSON in the private data repository. Do not select the public main website repository. Save it inside Manage. The app encrypts the token using AES-256-GCM with an Android Keystore key; it is not stored in source code, committed, or included in Android backup. Use **Forget token** to remove it from this device and revoke the token in GitHub when no longer needed.

This is a direct GitHub integration; it adds no Cloudflare, Supabase, Worker, database, or separate server. The GitHub token grants the app the repository permissions configured for that token. Keep it private and use a narrowly scoped, expiring token.

The app does not write to website HTML, CSS, JavaScript, the existing Web Admin, booking configuration, or any other repository file through this integration screen. The native editor is an advanced JSON editor; structured owner-friendly management controls are part of Step 7.

### Verification boundary
GitHub API operations are implemented, but a real owner token must be configured on the owner's phone to verify authenticated read and publish end-to-end. Automated Android CI verifies compilation, lint, unit tests and APK generation; it cannot prove the owner's GitHub credential works.


## Step 7 — Management modules

The Manage tab now provides structured editors backed by the live repository JSON:
- **Rates & services:** edits rates and durations for the existing catalogue. Names, categories and descriptions are deliberately read-only because the existing public site's normalization maps only the known catalogue and rate/duration values.
- **Offers:** create, edit, activate/deactivate and remove the existing `percentage` and `special` offer types using the website's current `scopeType`, `category`, `serviceNames`, `percent`, `rate` and `duration` fields.
- **Gallery:** update the published gallery URL/path list and its matching `galleryDefaults` / `galleryLibrary.defaults` values.
- **Hero & brand:** update the logo reference, hero image reference and desktop/mobile crop positions and zoom.
- **Contact & footer:** update phone, WhatsApp, address, social links and footer text.
- **Booking:** the native Booking tab reads/saves booking-mode flags in `data/site-content.json` and reads real appointment records from the private data repository. It displays customer contact, date/time, service, price, channel and notes. Confirm/Cancel write status changes to the private JSON; Delete is confirmation-gated. The website-only/both modes remain disabled in the selector until the public site has a secure private-inbox submission path. WhatsApp remains the existing customer booking route.

Changes remain a draft until the owner confirms publishing. Publishing still writes only `data/site-content.json` with its current Git SHA, so stale updates are rejected. New binary image uploads are not provided because the existing GitHub-only site has no image-upload API; use an image path/URL already present in the repository. Appointment inbox management is not claimed as complete because the current public configuration keeps website appointment submission off.

### Step 7 verification boundary
The editor uses the existing site's data schema and has no write path to HTML, CSS, JavaScript, Admin Panel source, appointment state or other repository files. CI compilation, lint, unit tests and APK creation must pass before this step is marked build-verified. Authenticated owner-device publishing still needs a real token and phone test.


## Step 8 — Backup, restore & monitoring

The Settings tab now contains owner-controlled recovery tools:
- **Create backup:** fetches the latest live `data/site-content.json` from GitHub and exports a versioned JSON file through Android's document picker to a location chosen by the owner.
- **Restore:** imports only a version-1 Ark Spa backup for this exact repository and file, validates the required content structure, previews the source date, then requires explicit confirmation.
- Restore fetches the latest remote file immediately before publishing and uses its current Git SHA. A concurrent update is rejected rather than overwritten.
- Restore preserves the live `bookingMode`, `bookingEnabled`, `websiteAppointmentsEnabled` and `websiteBookingEnabled` values. It cannot turn website appointment submission on or change the active booking mode through a backup restore.
- **On-demand monitor:** checks authenticated GitHub access, reads and parses the current website JSON, validates the core arrays and displays the last check time and remote content SHA.

Backup files contain website content only. They never include the GitHub token, Android Keystore keys, device-binding data or other app credentials. No scheduled background polling or external uptime service is added; checks run only when the owner taps the button. This preserves the server-free, GitHub-only design.

### Step 8 verification boundary

Automated Android lint, unit tests and APK build must pass for build verification. The owner must still test file export/import on the actual phone and confirm the GitHub token can read and publish. A successful build does not prove Android document-provider behaviour or a real restore.


## Step 9 — Failure-path, data-safety and security validation

The shared `WebsiteSafetyRules` is used by GitHub publishing, live monitoring, backup export/import and restore. It validates:
- Required website structure, object/array types, service entries, gallery paths and 10-digit phone/WhatsApp values.
- Supported offer types/scopes, whole-number percentage range, positive special-offer price, and required category/service selections.
- Backup format, schema version, exact repository/file identity, timestamp, source SHA and complete website data.
- Restore keeps current live booking mode and booking-enable flags; those flags cannot be rolled back from an older backup.
- Backup import is capped at 2 MB and timestamps use an actual UTC ISO-8601 value.

JVM unit tests cover valid data and negative cases for malformed content, offers, backups and restore safety. Android lint, unit tests and APK build run in GitHub Actions. Device-only checks remain explicitly separate from automated CI.


## Step 10 — Signed Android release

A dedicated workflow is available at `.github/workflows/personal-admin-android-release.yml`. It runs release lint, unit tests, builds a minified release APK, verifies its APK signature, creates a SHA-256 checksum and uploads the signed APK. A GitHub tag named `personal-admin-vX.Y.Z` also publishes a GitHub Release.

### Owner-only signing setup (required once)

Do not commit the keystore or passwords to the repository and do not paste them into chat.

1. Generate a private Android upload/release keystore on a trusted computer and keep a separate offline backup:

```bash
keytool -genkeypair -v -keystore the-ark-spa-release.jks -keyalg RSA -keysize 4096 -validity 10000 -alias the-ark-spa-owner
```

2. Convert the keystore file to a single-line Base64 value locally:

```bash
base64 -w 0 the-ark-spa-release.jks
```

3. In GitHub, open **The-Ark-Spa/the-ark-spa-salon → Settings → Secrets and variables → Actions → New repository secret**. Add these four secrets:
   - `ANDROID_RELEASE_KEYSTORE_BASE64`: the Base64 output from the keystore file
   - `ANDROID_RELEASE_KEY_ALIAS`: `the-ark-spa-owner` (or the alias selected during key generation)
   - `ANDROID_RELEASE_KEY_PASSWORD`: the private key password
   - `ANDROID_RELEASE_STORE_PASSWORD`: the keystore password

4. Open **Actions → Personal Admin Android Release → Run workflow**. A successful run uploads `the-ark-spa-owner-release-apk`. To publish a versioned GitHub Release, create and push a tag such as `personal-admin-v1.0.0` after confirming the app version is ready.

The release workflow fails closed if any signing secret is missing. It writes the keystore only into the temporary GitHub runner directory and never commits it. Keep the keystore and passwords backed up securely: losing the signing key can prevent future updates from installing over this app.

### Release completion boundary

The release pipeline and secure signing configuration are committed, but no signed APK or public version tag is claimed yet. Those require the owner's private keystore and secrets. After downloading the signed APK, install it on the owner's Android phone and verify biometric lock, token save/read/publish, backup export/import and restore before treating the app as owner-accepted.


## Private appointment data foundation

The private repository `The-Ark-Spa/the-ark-spa-private-data` now has a versioned empty appointment inbox, private owner settings document, appointment schema and backup handling rules. The Android app includes a dedicated GitHub Contents API client for the private appointment file. The Settings connection check and Manage connectivity check verify access to both approved repositories.

**Owner App private inbox integration:** the Booking screen now reads `data/appointments.json` from `The-Ark-Spa/the-ark-spa-private-data` and maps the version-1 appointment records into the inbox. Confirm and Cancel update the record status (`confirmed` / `cancelled`) and `updatedAt`; Delete requires owner confirmation and removes the selected record. Each write first fetches the latest file and submits its current Git blob SHA, so concurrent edits fail rather than silently overwrite newer data. Refresh reloads both booking configuration and the private inbox. The public website and browser Web Admin still do not submit/read private appointment records; a private repository cannot be safely accessed directly from public browser JavaScript. Keep website appointment mode disabled until a secure website submission flow is separately approved and implemented.
