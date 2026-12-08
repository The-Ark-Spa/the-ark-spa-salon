# Ark booking test receiver (GitHub Codespaces)

This is a temporary test bridge for the existing public appointment form and private appointments inbox. It is not a production hosting setup.

## Start in GitHub Codespaces
1. Open this branch in a GitHub Codespace.
2. Add a Codespaces secret named `ARK_GITHUB_TOKEN` with write access to the private repository `The-Ark-Spa/the-ark-spa-private-data`. Do not put the token in website files or chat.
3. In the Codespace terminal run `cd receiver && npm start`.
4. Forward port `3000` and set its visibility to **Public** for this test.
5. Open the forwarded URL plus `/health`; it should return `{"ok":true,...}`.
6. Put the forwarded base URL into `booking-test-config.js` as `window.ARK_BOOKING_RECEIVER_URL`, commit that config change to this test branch, and wait for the GitHub Pages test-branch deployment.
7. In Admin Panel, connect GitHub and refresh Appointments. Submit a clearly labelled test booking from the matching test website page.

## Codespaces environment
- `ARK_GITHUB_TOKEN` (required; Codespaces secret)
- `ARK_PRIVATE_REPO_OWNER` (default `The-Ark-Spa`)
- `ARK_PRIVATE_REPO_NAME` (default `the-ark-spa-private-data`)
- `ARK_PRIVATE_REPO_BRANCH` (default `main`; test records are written here so the existing Admin inbox can read them)
- `ARK_ALLOWED_ORIGIN` (default `https://the-ark-spa.github.io`)
- `PORT` (default `3000`)

Every successful response is returned only after GitHub confirms the private-repository commit. Test records are marked by their source in the commit message. Delete test records from the Admin Panel after validation.
