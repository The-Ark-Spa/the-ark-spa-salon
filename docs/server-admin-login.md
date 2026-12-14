# Server Admin Login and GitHub Connection

## Authentication model
- The website Admin Login checks the Cloudflare Server Admin account first.
- The existing browser-local Admin Login remains an independent fallback and is not modified by Server Admin credential changes.
- Server Admin account metadata is stored in a private Cloudflare KV namespace. Only a random salt and PBKDF2-SHA-256 password hash are stored; plaintext passwords are never saved.
- Server sessions are HMAC-signed, stored in the current browser tab's session storage, and expire after 8 hours. Updating the Admin ID or password increments the account version and invalidates prior Server sessions.
- The GitHub token is encrypted with AES-GCM before being stored in a separate Cloudflare KV namespace. The encryption key is a Cloudflare Worker secret. The raw token is not stored in browser storage or public JavaScript.
- The Cloudflare Gateway uses the stored token for both the public website repository and the private owner-data repository. Appointment and owner settings data remain in the private GitHub repository; Cloudflare KV holds only the encrypted GitHub credential and Server Admin authentication records.

## GitHub connection
1. In Settings → Get public private data connectivity, paste the existing GitHub token once.
2. Connect verifies the GitHub identity, write access to both Ark repositories, and access to the public website content plus the private appointments and owner-settings files.
3. After successful verification, the token is encrypted and stored in Cloudflare KV. The browser field is cleared; no token is kept in localStorage or sessionStorage.
4. A later invalid/expired token is reported as invalid but is not automatically deleted. Reconnect with a valid token to replace it. Only the explicit Disconnect action deletes the encrypted token record.
5. GitHub-backed admin operations use the Server Admin session to reach the Gateway. Public website content and private owner data are not sent through direct GitHub API calls from the browser.

## Initial Server Admin setup
1. Connect GitHub in Settings first.
2. In Settings → Server Admin Account, enter a new Server Admin ID and password (minimum 10 characters) and confirm the password.
3. On an unconfigured account, Current Server Admin ID/Password fields and the credential-change action stay hidden. The first setup does not ask for existing credentials.
4. Create Server Account. The Auth Worker verifies owner access using the encrypted token stored in Cloudflare KV and saves the salted password hash in the Server Admin KV namespace.
5. Use the same Server Admin ID/password in the website Admin Login popup from any browser or device.

## Changes and recovery
- Save ID / Password requires the current Server Admin password and an authenticated Server Admin session.
- Recover / Reset Server Account uses the stored Cloudflare GitHub connection to verify owner access and set a replacement ID/password.
- After a credential change, sign in again. The Local Storage Login is unaffected.
- Logging out of the Admin Panel does not disconnect GitHub. Only Settings → Disconnect removes the stored token.

## Runtime verification
- Worker deployments and KV/secret bindings are configured.
- A successful live GitHub token validation, both-repository read/write check, first Server Admin creation, and cross-browser login still require the owner to enter the existing GitHub token in the Settings connection field and complete the live checks.
