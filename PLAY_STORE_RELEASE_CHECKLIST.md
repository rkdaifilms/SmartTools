# Watch &Translator Smart Tool Google Play release checklist

## Build
- [x] Preserve the 200-model clock catalogue and per-clock thumbnails/previews from the restored feature branch.
- [x] Preserve the worldwide currency picker and automatic converted-amount display from the restored feature branch.
- [x] Target Android 16 (API 36) and compile against API 36.
- [x] Enable Java API desugaring for the declared minimum Android API.
- [x] CI runs unit tests and builds a debug APK plus a release Android App Bundle.
- [ ] Verify the final APK/AAB on physical devices, including clock selection, photo picker, live wallpaper, compass, GPS, currency, calendar and translation.

## Required before Play Console submission
- [ ] Replace every developer/contact placeholder in PRIVACY_POLICY.md and publish the policy at a stable public HTTPS URL.
- [ ] Confirm the final release build's permissions, SDKs, data flows and third-party services; complete the Play Console Data safety form accurately.
- [ ] Complete app access, content rating, target audience, ads and other Play Console declarations truthfully.
- [ ] Prepare the final store listing: app name, short/full descriptions, app icon, phone screenshots and feature graphic.
- [ ] Create and securely back up an upload key outside the repository; never commit keystores or passwords. Sign the AAB with that upload key and enroll in Play App Signing.
- [ ] Complete Play Console testing and review using the responsible adult developer/account holder.

The CI AAB is intentionally unsigned because no upload-key credentials are configured. It is a release-build artifact, not yet an upload-ready signed bundle. Google Play can reject an app for policy, listing, account, testing or review reasons even when the build succeeds.
