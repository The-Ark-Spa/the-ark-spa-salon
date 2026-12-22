# The Ark Spa Owner App — connected Android build

This is a new native Android owner application for the current `the-ark-spa-salon` website repository.

## Connected systems
- Home opens the current live website: `https://the-ark-spa.github.io/the-ark-spa-salon/`.
- Login uses the existing Server Admin account on the deployed Cloudflare Server Admin Auth Worker.
- Manage reads and writes the existing public website content through the deployed GitHub Gateway Worker.
- Bookings reads and writes the private appointments document through the same authenticated gateway.
- Settings checks gateway/private-repository health and creates a full website + private-data backup.
- The app checks the latest public GitHub Release on launch. A signed update is downloaded, SHA-256 verified, and handed to Android's package installer.

## Identity and security
- Application ID remains `com.thearkspa.owner`.
- Release version starts at versionCode 9 / versionName 0.9.0, after the existing 0.8.2 release.
- Release signing uses the existing GitHub Actions secrets and validates the decoded keystore SHA-256 against the previously configured fingerprint.
- The Server Admin session is encrypted using Android Keystore.
- A device-authentication gate protects app access; screenshots and recent-app snapshots are blocked.
- The app stores no GitHub token and never asks the owner to paste one into the app.

## Build
Use JDK 17, Android SDK Platform 35, Build Tools 35.0.0 and Gradle 8.9:
```bash
gradle :app:lintDebug :app:testDebugUnitTest :app:assembleDebug
```

Debug builds use the separate package suffix `.test`. Release builds keep the stable package ID for in-place updates.

## Verification boundary
CI build/test success does not prove live API access or physical-device behavior. Verify login, website content save, booking updates, backup, biometric lock and APK in-place update on the owner's phone before calling the app production-ready.
