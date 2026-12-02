# The Ark Spa & Salon — GitHub-only standalone rebuild

This repository is the only target for the new website and Admin Panel. The original repository and existing live website are reference-only and must not be modified.

## GitHub-backed baseline
- `data/site-content.json` contains the published website content/configuration baseline.
- `app.js` loads that published JSON when the browser has no local override.
- Git commit history versions the published files and allows repository rollback.
- Static GitHub Pages cannot commit edits into this repository from public browser code without a GitHub authorization mechanism. No private key or access token is embedded in the site.

## Admin access and storage limitations
- First login lets the owner set a password locally in that browser. Only a salted PBKDF2 hash is stored in that browser's local storage; the password itself is not committed.
- This is a local convenience gate, **not server-side security**. It can be bypassed by someone who can inspect or modify the public client code or browser storage. Do not treat it as protection for confidential data.
- Admin changes are currently browser-local until exported and committed to GitHub. They are not automatically published to all visitors/devices.
- WhatsApp booking is active. Website appointment submission is retained in the UI but locked OFF.
- Shared appointment inbox, cross-device sync, automatic GitHub commits, and persistent shared image uploads remain visibly unavailable rather than reporting fake success.

## Original assets
The original image assets are still referenced from the reference repository where binary transfer is unavailable through the current GitHub text-file connector. Move them into this repository's `assets/` folder before treating this rebuild as self-contained.
