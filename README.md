# The Ark Spa & Salon — Standalone Rebuild

The public website and Admin Panel are being rebuilt from the approved reference repository. The original visual design, content model, settings and controls are to be retained; features requiring shared persistence or secure server-side access remain visible but locked until their storage/authentication path is configured.

## GitHub-backed content

- `data/site-content.json` is the published baseline for website content and configuration.
- The site reads this file from the published repository when there is no browser-local override.
- GitHub commit history provides versioning and rollback for published content, settings and static assets.
- Admin edits are currently saved only in the current browser. Exported JSON can be reviewed and committed to this repository to publish a new shared baseline.
- A static GitHub Pages site cannot safely write to its own repository from a public browser. Never place a GitHub token or private key in frontend files.

## Current boundaries

- WhatsApp booking remains active.
- Website appointment submission remains OFF until shared storage and secure processing are configured.
- Appointment inbox, shared uploads, cross-device sync, secure admin sessions and automatic repository writes must not display fake success while their required infrastructure is absent.
- Browser-local saves are not shared with other devices or visitors.

## Artwork

Original image assets still need to be copied into this repository's `assets/` directory before all artwork references can be made repository-local.
