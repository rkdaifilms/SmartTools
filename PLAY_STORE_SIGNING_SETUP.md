# SmartTools protected Play upload signing

The release workflow signs the Play Store AAB only when all four repository Actions secrets are present. Otherwise it intentionally produces an unsigned AAB.

## Required repository secrets

The responsible adult account holder / repository owner should create or obtain the Android upload keystore locally, keep a secure offline backup, and add these secrets under **GitHub repository → Settings → Secrets and variables → Actions**:

- `SMARTTOOLS_UPLOAD_KEYSTORE_BASE64`: the keystore file encoded as one Base64 line (for example, on Linux/macOS: `base64 -w 0 upload-key.jks`; on macOS use `base64 < upload-key.jks | tr -d '\n'`).
- `SMARTTOOLS_UPLOAD_STORE_PASSWORD`: keystore password.
- `SMARTTOOLS_UPLOAD_KEY_ALIAS`: key alias.
- `SMARTTOOLS_UPLOAD_KEY_PASSWORD`: key password.

Do not commit the keystore, put it in a public release, or send the keystore/passwords in chat. Keep the original keystore and passwords backed up securely. If the upload key is lost, follow Google's Play App Signing upload-key reset process; do not generate a replacement casually for an existing app.

After all four secrets are configured, run the **Android Debug APK** workflow on this release branch. The workflow will produce an artifact named `SmartTools-release-aab-signed`. Verify the artifact's signing certificate before submitting it through Play Console.

## Important

- A signed AAB is necessary but does not by itself mean the app is approved or ready for publication.
- Finish physical-device checks, privacy-policy contact details and public hosting, Data safety declarations, content rating, target-audience and ads declarations, and store-listing assets.
- Play Console setup, age/account verification, testing tracks and submission must be handled by the responsible adult developer/account holder.
