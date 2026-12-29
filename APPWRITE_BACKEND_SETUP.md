# Smart Tool Appwrite backend

Smart Tool's Appwrite backend currently reuses the existing Appwrite project in the Singapore region.

- Project ID: `super-coding-ai`
- Android application ID: `com.smarttools.calendar`
- Database ID: `smart-tool`
- Storage bucket ID: `coding-artifacts` (display name: Smart Tool Files)
- Collections: `user-profiles`, `user-settings`

The Android client uses the Appwrite REST API so the app can retain its current minimum Android API level (23). Do not embed an Appwrite API key in the Android application. The current client includes a startup health check and REST methods for anonymous sessions and per-user profile/settings documents.

## Current integration boundary

The backend resources and Android REST client are in place, but account/session persistence and automatic synchronization of the app's existing local preferences have not yet been connected to the UI. Existing local tools remain local-first. Do not treat this setup as completed multi-device sync until those flows and authenticated document permissions have been tested on-device.

## Security notes

- User documents are assigned per-user read/update/delete permissions.
- No Appwrite API key or server secret belongs in the APK.
- Session cookies must be stored only in app-private storage and must never be logged.
