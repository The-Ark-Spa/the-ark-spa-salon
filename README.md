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
- Web Admin and Owner Android App use the same private owner-data repository for appointment records and owner-only settings. Appointment status changes are written with the current GitHub file SHA; stale edits are rejected or safely re-applied to the latest record.
- The Web Admin appointment inbox and private settings editor read/write data/appointments.json and data/owner-private-settings.json in the private repository. The Owner App provides the same appointment status workflow and a private settings editor.
- **Backup Current State** exports public website data plus private appointments/settings, and creates a versioned backup file in the private repository. Restore validates both data documents and preserves the website's current booking safety flags.
- The browser Admin token remains in sessionStorage, where page scripts can access it. This is not server-side authentication; use a narrowly scoped token and disconnect after owner work. Android stores its token encrypted with Android Keystore.
- WhatsApp booking is active. Website appointment submission remains OFF and locked. The public website does not write customer data to the private repository; no booking receiver has been enabled.
- Persistent shared image uploads and automatic public-site publishing after draft edits remain separate limitations; public content publishing is documented in the Phase 2 workflow.

## Deploying on GitHub Pages
The workflow in `.github/workflows/deploy-pages.yml` deploys the static site from `main`. In repository Settings → Pages, choose **Deploy from a branch**, select branch **gh-pages** and folder **/(root)**. The workflow publishes that branch automatically after every push to main. No external hosting, database or API provider is required.

## Original assets
The original artwork and media files are stored in `assets/` in this repository. The asset-sync workflow reads from the old repository and copies files into this one; it does not write to the old repository.
