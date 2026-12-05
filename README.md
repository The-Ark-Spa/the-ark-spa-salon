# The Ark Spa & Salon — GitHub-only standalone rebuild

This is the new standalone repository for the public website and its Admin Panel. The original repository is reference-only and is not modified.

## GitHub-hosted website
- The public site is static HTML, CSS, JavaScript and JSON.
- `data/site-content.json` is the published content baseline.
- Website artwork is copied into this repository's `assets/` directory.
- Git commit history provides versioning and rollback.
- GitHub Actions validates source files and syncs original assets from the reference repository.

## Admin Panel
- The original Admin Panel sections and visual styling are retained: Rates, Offers, Hero, Gallery, Logo, Contact, Social Media, Booking Mode, Appointments, and Recovery & Reset.
- First visit allows the owner to set a password in that browser. Only a salted PBKDF2 hash is stored in browser local storage; the password is not committed.
- This is a local convenience gate, **not server-side authentication**. It is not suitable for protecting confidential data or preventing a determined visitor from bypassing the client-side gate.
- The Web Admin and Owner Android App read and publish the public website content file at `data/site-content.json` in this repository's `main` branch. The Android app stores its GitHub token with Android Keystore; the browser Admin keeps its token in `sessionStorage` for the current browser session.
- The Web Admin has a **Refresh Public Data** action. The Owner App has a guarded refresh action that is disabled while draft edits are pending. The public website reads the published JSON from GitHub Pages.
- A push to `main` triggers `.github/workflows/deploy-pages.yml`, which republishes the static site to `gh-pages`. GitHub Pages deployment must finish before public visitors see the new content.
- The first-visit PBKDF2 password remains a browser-local convenience gate, **not server-side authentication**. Because the browser Admin uses a GitHub token in page JavaScript, it is not a hardened server-side security boundary; use a narrowly scoped fine-grained token and disconnect when finished.
- Use **Backup Current State** to export a JSON file; use **Restore Backup File** to import a browser backup. Approved changes are versioned as Git commits.
- WhatsApp booking is active. Website appointment submission remains OFF and locked. Private appointment receiver delivery is a separate integration task.

## Deploying on GitHub Pages
The workflow in `.github/workflows/deploy-pages.yml` deploys the static site from `main`. In repository Settings → Pages, choose **Deploy from a branch**, select branch **gh-pages** and folder **/(root)**. The workflow publishes that branch automatically after every push to main. No external hosting, database or API provider is required.

## Original assets
The original artwork and media files are stored in `assets/` in this repository. The asset-sync workflow reads from the old repository and copies files into this one; it does not write to the old repository.
