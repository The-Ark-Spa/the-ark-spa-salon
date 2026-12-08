# Ark booking test receiver (GitHub Codespaces)

This branch contains an isolated test copy of the Ark website, a temporary Node.js receiver, and the Admin Panel connection. It does not change the live website or its deployment.

## Start the test environment
1. Open this branch in GitHub Codespaces.
2. Add a Codespaces secret named `ARK_GITHUB_TOKEN` with permission to read and write `The-Ark-Spa/the-ark-spa-private-data`. Never put the token in website files or chat.
3. In the Codespace terminal run:
   ```sh
   cd receiver
   npm start
   ```
4. Open the forwarded port `3000`. It serves the isolated test website and the receiver from the same URL. Check `/health` for the receiver status.
5. Open `/appointment.html` from that same URL. Open `/admin.html` separately and connect the Admin Panel to GitHub.
6. Submit a clearly labelled test booking. Refresh Admin → Appointments. A booking is reported successful only after GitHub confirms the commit to the private repository.

## Configuration
- `ARK_GITHUB_TOKEN`: required Codespaces secret; private-repo write permission.
- `ARK_PRIVATE_REPO_OWNER`: default `The-Ark-Spa`.
- `ARK_PRIVATE_REPO_NAME`: default `the-ark-spa-private-data`.
- `ARK_PRIVATE_REPO_BRANCH`: default `main`, so the existing Admin inbox can read test records.
- `ARK_ALLOWED_ORIGIN`: optional; Codespaces origin is detected automatically.
- `PORT`: default `3000`.

Test bookings are written to the private appointments document with status `new`. Remove test records from Admin after testing. This temporary Codespaces environment must remain running during the test; it is not a permanent production receiver.
