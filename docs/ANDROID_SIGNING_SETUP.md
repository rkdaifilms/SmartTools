# Smart Tool release signing setup

A manual GitHub Actions workflow can produce a signed release APK and Android App Bundle after the repository owner adds four Actions secrets. No private key or password belongs in the repository, a pull request, Supabase, or chat.

## Create the upload keystore

On a trusted computer with Java installed, create an upload key using Android Studio: **Build > Generate Signed Bundle / APK > Android App Bundle > Create new**. Save the resulting `.jks` file and passwords in a secure backup. Do not send them to anyone.

With Play App Signing enabled, this key authenticates uploads; Google manages the app-signing key.

## Add four GitHub Actions repository secrets

In the SmartTools repository open **Settings > Secrets and variables > Actions > New repository secret**:

- `ANDROID_KEYSTORE_BASE64`: Base64 text of the complete JKS file.
- `ANDROID_KEYSTORE_PASSWORD`: keystore password.
- `ANDROID_KEY_ALIAS`: key alias.
- `ANDROID_KEY_PASSWORD`: key password.

macOS/Linux: `base64 < your-upload-key.jks | tr -d '\n'`

Windows PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("C:\\path\\upload-key.jks"))`

Paste the resulting Base64 text into the secret value. Never commit the JKS or its Base64 text.

## Run the signed workflow

After all four secrets are saved, open **Actions > Smart Tool Signed Release > Run workflow**. A successful run uploads `SmartTools-release-signed` containing a signed APK and AAB. Download the artifact from that run page.

Missing or invalid secrets cause the workflow to fail; it will not label an unsigned build as signed.

## Security

- Never put signing keys in Supabase, source code, issues, pull requests, or chat.
- Keep at least two secure backups of the JKS and its passwords.
- Keep the upload key for future updates. Follow Google's official upload-key reset process if it is ever lost.
