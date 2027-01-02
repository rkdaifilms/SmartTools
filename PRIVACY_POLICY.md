# Calendar Watch & Translator — Privacy Policy

**Last updated: 2 January 2027**

> **Release checklist:** Before publishing, verify the developer/contact details, publish this policy at a stable public HTTPS URL, verify it against the exact release APK and enabled AdMob features (including app-open ads), and complete Google Play's Data safety and target-audience declarations consistently. This draft is not legal advice. The developer is responsible for the final declarations.

## 1. Who operates the app

Calendar Watch & Translator is maintained by **RKD AI Films**.

Privacy contact: **rkdaifilms@gmail.com**.

The app currently does not require users to create an account.

## 2. Information stored on your device

The app stores information needed for its features on your device, which may include:

- App language, selected country, calendar, time-zone, display and clock preferences.
- Calculator memory and calculation history.
- Places and destination details you choose to save.
- Reminder titles and scheduled dates/times.
- Birthday names and dates you choose to save.
- The clock photo you select and its display settings.

These feature items are stored in app-private preferences or files in the reviewed implementation. The Android manifest sets `allowBackup=false`. Clearing app data or uninstalling the app can remove locally stored information. Protect your device if other people may access it.

## 3. Location

If you grant location permission and use Direction Finder, the app reads your device location to calculate direction and straight-line distance to a selected destination. Location updates are controlled by the feature's tracking state.

When you search for a place, the search text and selected language are sent to OpenStreetMap Nominatim. The reviewed place-search request does not send your GPS coordinates. If you choose to open a route in Google Maps, the external map link can include your current coordinates (if available) and the selected destination. Google Maps is a separate service governed by Google's own terms and privacy policy.

You can deny or revoke location permission in Android settings. Direction and distance features may then be unavailable.

## 4. Advertising and Google Mobile Ads

The app uses the Google Mobile Ads SDK (AdMob) to request and display banner, interstitial, rewarded and app-open and app-open advertising. Rewarded ads may be offered in connection with optional clock wallpaper functionality. The app does not promise that an ad will always be available or shown.

According to Google's published Android SDK disclosure, the Google Mobile Ads SDK may automatically collect and share information such as:
- IP address, which may be used to estimate general location;
- app and ad interactions, such as app launches, taps and video views;
- diagnostic information about app/SDK performance; and
- device or account identifiers, which can include the Android advertising ID and App Set ID.

The exact data processed can depend on SDK version, device settings, consent choices and enabled ad features. Google states that SDK data is encrypted in transit using TLS. Google processes this information for advertising, analytics and fraud prevention under its own policies and terms. The developer must verify the SDK's current disclosure and the app's actual configuration before release.

The app integrates Google's User Messaging Platform (UMP) consent flow. At app launch it refreshes consent information and displays a Google consent message when one is required. Ad requests are made only when UMP reports that ads may be requested. Where Google requires a privacy-options entry point, the app provides an **Ad privacy options** control in Settings. This control is displayed according to the UMP privacy-options requirement; it may not be shown in every region or consent state.

### Ad placement and user protections

- Banner ads are placed in a reserved area separated from the app's navigation and feature controls.
- Interstitial ads are intended to appear only at a natural return-to-home transition, not while a user is actively entering data or using a feature.
- Rewarded ads are optional and are associated with the clock wallpaper action. If an ad is unavailable or fails, the wallpaper action remains available without requiring an ad view.
- App-open ads are preloaded after the Mobile Ads SDK is initialized and are intended for a later return to the foreground; the first cold launch is not interrupted by an app-open ad.
- Ads are not presented as app controls, and users are not asked or rewarded to click ads. Never click ads in this app to test them.

### AdMob and Google publisher rules

The developer must comply with the current Google Publisher Policies, Google Publisher Restrictions, AdMob policies and implementation guidance. This includes prohibitions on invalid traffic, artificial or repeated clicks/impressions, encouraging ad clicks, misleading ad placement, ads that cover navigation or cause accidental taps, and ads shown on screens without meaningful publisher content. Users must not click their own ads or repeatedly interact with ads to generate revenue. The developer must not buy or generate artificial traffic or offer money/rewards for ad clicks or views. Rewarded ads may only provide the clearly disclosed optional in-app reward supported by the rewarded-ad format.

Ad serving can be limited or disabled by Google for policy, account, app-review, consent, inventory or traffic-quality reasons. The app cannot override Google's serving decisions and cannot guarantee that an ad will appear or generate earnings. The developer must monitor AdMob's Policy Center and account notifications and resolve any enforcement there.

The app's target-audience and child-directed settings must be accurate in Google Play Console and AdMob. If the app is directed to children or a mixed audience, the developer must apply the additional Families, child-directed treatment, consent and ad-format requirements before serving ads. The in-app text does not replace those account-level declarations or legal obligations.

You can also review your Android advertising ID controls in Android settings. Your choices and the ads that can be served may affect ad personalization and availability. Ad delivery depends on AdMob account/app status, consent, network connectivity, policy review and available advertising inventory; an ad is not guaranteed to appear.

## 5. Other online services

Some features contact third-party services when you use them:

- **OpenStreetMap Nominatim** for online place searches using the search text and language.
- **Nager.Date** for country lists and public-holiday information.
- **ExchangeRate-API (open.er-api.com)** for currency rates; rate data is cached by the app for up to 24 hours.
- **Google Maps** when you explicitly choose to open a route.
- **Google ML Kit Translation** to obtain translation models. After a required model is downloaded, supported translation can run on-device.
- **Android speech recognition and text-to-speech services** when you choose speech input or spoken output. Audio and recognition handling may depend on the speech provider configured on your device.

These services are operated by their respective providers. They may receive connection information such as your IP address and process information under their own privacy policies and terms. Online features may not work without an internet connection.

## 6. Microphone and photos

Microphone access is used only when you choose speech input in the translator. The app launches Android's speech-recognition interface; the speech provider may process audio and recognition results under its own terms.

You select a clock photo through Android's photo picker or gallery flow. The selected image is copied into the app's private storage for the clock display/live wallpaper. The reviewed app code does not upload that selected photo to a SmartTools-operated server. This statement does not cover any separate sharing action you initiate through another app.

## 7. Data sharing, retention and deletion

The app does not currently provide a SmartTools-operated account service or user profile. Feature data described in section 2 remains in app-private storage until you delete it using an available in-app control, clear the app's data, or uninstall the app.

Information handled by Google Mobile Ads, UMP, or the other third-party providers described above is transmitted to and processed by those providers as required to deliver their services. Their retention and deletion practices are governed by their own policies. The developer cannot directly delete provider-held data on your behalf.

The developer does not sell personal information through an in-app sale feature. This does not mean third-party SDK/service providers do not collect or process data as described in this policy.

## 8. Permissions and your choices

You can:
- Deny or revoke location and microphone permissions in Android settings.
- Use the app's Settings to open Android app permissions.
- Use **Ad privacy options** when the UMP SDK indicates that the entry point is required.
- Choose whether to use online place search, currency conversion, holiday lookup, speech input or external map navigation.
- Delete locally saved items using available app controls, or clear app data/uninstall the app to remove local app data.

Some features will not work fully if the relevant permission or internet connection is unavailable.

## 9. Children's privacy and audience

The developer must set the app's target audience accurately in Google Play Console and comply with all applicable child-privacy, Families, consent and advertising requirements. The app must not be declared child-directed or mixed-audience unless the actual audience and required safeguards have been reviewed. Advertising configuration and data practices must match the audience declaration and the applicable Google policies.

## 10. Security

The reviewed implementation stores feature data in app-private local storage and uses HTTPS endpoints for the listed online services. Google states that Google Mobile Ads SDK data is encrypted in transit using TLS. No electronic storage or transmission method is completely secure. Keep your device protected and install updates from trusted sources.

## 11. Changes to this policy

This policy must be updated whenever the app's data practices, SDKs, permissions, advertising configuration or third-party services change. The current version must be available at the public privacy-policy URL shown in the app and Google Play listing.

## 12. Contact

For privacy questions or requests, contact:

**rkdaifilms@gmail.com**

---

## Developer release checklist (not user-facing policy text)

- Confirm the exact Google Mobile Ads SDK version and re-check Google's current Android data-disclosure page.
- Complete Google Play Data safety based on the final APK/AAB, SDK version, manifest, consent setup and all other SDKs/services. This policy text does not submit or certify the Play Console form.
- Confirm the target-audience declaration and child-directed treatment in AdMob/Play Console.
- Configure and test the UMP messages and privacy-options entry point for the regions where the app is distributed.
- Replace developer/contact placeholders and publish this policy at a stable public HTTPS URL.
- Re-check all statements against the final release artifact before submission.
