# AdMob ↔ GitHub Actions setup

This integration lets this repository securely request AdMob account metadata and network performance reports. It does **not** change ad serving, edit AdMob console settings, or connect ChatGPT directly to AdMob.

## 1. Create Google OAuth credentials

1. In Google Cloud Console, select or create a project.
2. Enable the **AdMob API**.
3. Configure the OAuth consent screen.
4. Create an OAuth 2.0 **Web application** client if using the OAuth Playground flow.
5. Add `https://developers.google.com/oauthplayground` as an authorized redirect URI if using OAuth Playground.
6. Generate an offline refresh token for the Google account that owns or has access to the AdMob publisher account. Authorize these scopes:
   - `https://www.googleapis.com/auth/admob.readonly`
   - `https://www.googleapis.com/auth/admob.report`

Use Google's official AdMob API OAuth guide and OAuth Playground instructions. Never paste client secrets or refresh tokens into issues, commits, chat messages, or source files.

## 2. Add repository Actions secrets

In GitHub, open **Settings → Secrets and variables → Actions → New repository secret** and add:

| Secret name | Value |
| --- | --- |
| `ADMOB_CLIENT_ID` | Google OAuth client ID |
| `ADMOB_CLIENT_SECRET` | Google OAuth client secret |
| `ADMOB_REFRESH_TOKEN` | OAuth refresh token authorized for the AdMob account |
| `ADMOB_PUBLISHER_ID` | AdMob publisher ID, in the `pub-...` format |

Optional repository Actions variables:
- `ADMOB_REPORT_START_DATE`: report start date, `YYYY-MM-DD`
- `ADMOB_REPORT_END_DATE`: report end date, `YYYY-MM-DD`

If the optional dates are omitted, the workflow requests the previous UTC calendar day.

## 3. Run and verify

1. Open **Actions → AdMob API report**.
2. Select **Run workflow**.
3. Open the run and inspect its logs.
4. On success, download the `admob-report-...` artifact. It contains account metadata and the network report; artifacts expire after 7 days.

A successful run verifies OAuth/API access for the configured Google account. A failed run should be diagnosed from the sanitized error message in the Actions log.

## 4. Important limitations

- App ID and ad-unit IDs are not OAuth credentials. They identify ad placements in the Android app; they do not authorize access to the AdMob account.
- The API scopes above are read/report scopes. This workflow does not modify AdMob account settings or force ads to serve.
- GitHub Actions can fetch reports, but it is not itself a live ChatGPT connector. Direct ChatGPT access requires a separately hosted, authenticated MCP/API service and a supported ChatGPT app/connector configuration.
- Do not store OAuth credentials in repository files. Use GitHub Actions secrets only.
