# Smart Tool Appwrite backend

Smart Tool must use its own independent Appwrite project. It must never reuse the **Super Coding AI** project or its database, collections, or storage bucket.

## Current status

**Not configured yet.** No separate Smart Tool Appwrite Project ID has been supplied, so cloud sync is intentionally disabled.

- Android application ID: `com.smarttools.calendar`
- Required: a new Appwrite project created specifically for Smart Tool.
- Required after project creation: its Project ID, database, collections, and (only if needed) a dedicated storage bucket.
- The Android client must use the new Smart Tool Project ID only.

The Android REST client currently fails closed when the Project ID is blank. This prevents accidental requests to the Super Coding AI project. Do not replace the blank value with `super-coding-ai`.

## Integration boundary

The app remains local-first. Calendar, calculator, clock, compass, currency, translator, reminders, and other local features must continue to work without Appwrite or an account. Do not add a login/signup screen or silently create anonymous accounts. Cloud backup/sync should be implemented only after the separate Smart Tool project is provisioned and the user-facing behavior is agreed and tested.

## Security requirements

- Never embed an Appwrite API key or server secret in the APK.
- Use only the public Project ID in the Android client.
- Keep any session material in app-private storage and never log it.
- Configure document permissions so one user's data cannot be read or changed by another user.
- Keep the Super Coding AI project and its resources completely separate and untouched.
