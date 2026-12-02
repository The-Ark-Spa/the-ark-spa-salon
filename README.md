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
- Admin edits are browser-local. Use **Backup Current State** to export a JSON file; use **Restore Backup File** to import it into a browser. Commit approved JSON changes to GitHub to publish them for all visitors.
- WhatsApp booking is active. Website appointment submission remains OFF and locked.
- Shared appointment inbox, cross-device Admin sync, automatic repository commits and persistent shared image uploads are not active. Their original controls are retained and show their limitations rather than reporting false success.

## Deploying on GitHub Pages
The workflow in `.github/workflows/deploy-pages.yml` deploys the static site from `main`. In repository Settings → Pages, choose **Deploy from a branch**, select branch **gh-pages** and folder **/(root)**. The workflow publishes that branch automatically after every push to main. No external hosting, database or API provider is required.

## Original assets
The original artwork and media files are stored in `assets/` in this repository. The asset-sync workflow reads from the old repository and copies files into this one; it does not write to the old repository.
