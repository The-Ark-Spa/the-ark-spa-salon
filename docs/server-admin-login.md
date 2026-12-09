# Server Admin Login

## Authentication model
- The website Admin Login checks the Cloudflare Server Admin account first.
- The existing browser-local Admin Login remains an independent fallback and is not modified by Server Admin credential changes.
- Server Admin account metadata is stored in a private Cloudflare KV namespace. Only a random salt and PBKDF2-SHA-256 password hash are stored; plaintext passwords and GitHub tokens are not stored.
- Server sessions are HMAC-signed, stored in the current browser tab's session storage, and expire after 8 hours. Updating the Admin ID or password increments the account version and invalidates prior Server sessions.

## Initial setup
1. Sign in to the existing Admin Panel using the current local login.
2. Connect the owner GitHub token in Settings, or paste it into the Server Admin Account recovery-token field.
3. In Settings → Server Admin Account, enter the Server Admin ID and a password of at least 10 characters; confirm the password.
4. Select Create Server Account. The Auth Worker verifies that the supplied GitHub token has write access to The-Ark-Spa/the-ark-spa-private-data. The token is used only for that verification and is not saved by the Auth Worker.
5. Use the same Admin ID/password in the website Admin Login popup from any browser or device.

## Changes and recovery
- Save ID / Password requires the current Server Admin password.
- Recover / Reset Server Account requires a valid GitHub token with write access to the private owner-data repository and lets the owner set a new ID/password.
- After a credential change, sign in again. The Local Storage Login is unaffected.
- The Gateway URL, Worker deployment, GitHub token binding, and private-data storage are separate from the Server Admin account.

## Operational note
The legacy Gateway's GITHUB_TOKEN binding currently returns GitHub HTTP 401 in the live diagnostic. This does not prevent Server Admin login, but private repository read/write operations remain blocked until that Worker secret is refreshed with a currently valid owner token.
