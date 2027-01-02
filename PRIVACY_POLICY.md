# Calendar Watch & Translator — Privacy Policy

**Last updated: 2 January 2027**

## 1. Who operates the app

Calendar Watch & Translator is maintained by **RKD AI Films**.

Privacy contact: **rkdaifilms@gmail.com**.

The app does not currently require users to create an account.

## 2. Information stored on your device

The app stores information needed for its features on your device, which may include app language, selected country, calendar/time-zone/display preferences, clock preferences, calculator memory and history, saved places and destination details, reminder titles and times, birthday names and dates, and a clock photo you choose.

These feature items are stored in app-private preferences or files in the reviewed implementation. The Android manifest sets `allowBackup=false`. Clearing app data or uninstalling the app can remove locally stored information.

## 3. Location and place search

If you grant location permission and use Direction Finder, the app reads your device location to calculate direction and straight-line distance to a selected destination. You can deny or revoke location permission in Android settings; direction and distance may then be unavailable.

When you search for a place, the search text and selected language are sent to OpenStreetMap Nominatim. The reviewed place-search request does not send your GPS coordinates. If you choose to open a route in Google Maps, the external map link can include your current coordinates (if available) and the selected destination. Google Maps is a separate service governed by Google's terms and privacy policy.

## 4. Advertising and Google Mobile Ads

The app integrates Google Mobile Ads (AdMob) for banner, interstitial, rewarded and app-open advertising. Rewarded ads may be offered with optional clock wallpaper functionality. The app does not guarantee that an ad will always be available or shown.

Google's published Android SDK disclosure says the Google Mobile Ads SDK may automatically collect and share:
- IP address, which may be used to estimate a device's general location;
- app and ad interactions, such as app launches, taps and video views;
- diagnostic information about app and SDK performance; and
- device or account identifiers, which may include Android advertising ID and App Set ID.

Google says this SDK data is encrypted in transit using TLS. The exact data processed can depend on SDK version, device settings, consent choices and enabled features. Google processes this information for advertising, analytics and fraud prevention under its own terms and policies. See [Google's Mobile Ads SDK data disclosure](https://developers.google.com/admob/android/privacy/play-data-disclosure).

The app integrates Google's User Messaging Platform (UMP). At app launch it refreshes consent information and displays a Google consent message when one is required. The app requests ads only when UMP reports that ads may be requested. Where Google requires a privacy-options entry point, the app provides an **Ad privacy options** control in Settings. Its visibility depends on the UMP requirement for the user's region and consent state.

### Ad placement and user protections

- Banner ads are placed in a reserved area separate from app navigation and feature controls.
- Interstitial ads are intended for a natural return-to-home transition, not while a user is actively entering data.
- Rewarded ads are optional and associated with the clock wallpaper action. If an ad is unavailable or fails, the wallpaper action remains available without requiring an ad view.
- App-open ads are cached for a later return to the foreground; the first cold launch is not intended to be interrupted by an app-open ad.
- Ads are not presented as app controls. Users are never asked or rewarded to click ads.

The developer must comply with Google Publisher Policies, AdMob policies and applicable privacy/consent rules. Do not click your own ads, encourage clicks, buy or generate artificial traffic, or place ads where accidental clicks are likely. Rewarded ads may provide only a clearly disclosed optional in-app benefit supported by the rewarded-ad format.

Ad serving may be limited or disabled because of account/app status, policy review, consent, network connectivity, traffic quality or available ad inventory. The app cannot guarantee ad delivery or earnings. The developer must keep the app's target-audience and child-directed settings accurate in AdMob and Google Play Console.

## 5. Other online services

Some features contact third-party services when you use them:

- **OpenStreetMap Nominatim** for online place searches using the search text and language.
- **Nager.Date** for country lists and public-holiday information.
- **ExchangeRate-API (open.er-api.com)** for currency rates; the app caches rate data for up to 24 hours.
- **Google Maps** when you choose to open a route.
- **Google ML Kit Translation** to obtain translation models. After a required model is downloaded, supported translation can run on-device.
- **Android speech recognition and text-to-speech services** when you choose speech input or spoken output. Audio and recognition handling may depend on the speech provider configured on your device.

These services are operated by their respective providers. They may receive connection information such as your IP address and process information under their own privacy policies and terms. Online features may not work without an internet connection.

## 6. Microphone and photos

Microphone access is used when you choose speech input in the translator. The app launches Android's speech-recognition interface; the speech provider may process audio and recognition results under its own terms.

You select a clock photo through Android's photo picker or gallery flow. The selected image is copied into the app's private storage for the clock display/live wallpaper. The reviewed app code does not upload that selected photo to a server operated by RKD AI Films. This does not cover separate sharing actions you initiate through another app.

## 7. Data sharing, retention and deletion

The app does not currently provide an RKD AI Films-operated account service or user profile. Feature data described in section 2 remains in app-private storage until you delete it using an available in-app control, clear the app's data, or uninstall the app.

Information handled by Google Mobile Ads, UMP or other third-party providers is transmitted to and processed by those providers as required to deliver their services. Their retention and deletion practices are governed by their own policies. The developer cannot directly delete provider-held data on your behalf.

The developer does not sell personal information through an in-app sale feature. This does not mean third-party SDKs or service providers do not collect or process data as described in this policy.

## 8. Permissions and your choices

You can deny or revoke location and microphone permissions in Android settings, review app permissions from Settings, use **Ad privacy options** when UMP indicates that the entry point is required, and choose whether to use online place search, currency conversion, holiday lookup, speech input or external map navigation. You can delete locally saved items using available app controls, or clear app data/uninstall the app to remove local app data.

Some features will not work fully if the relevant permission or internet connection is unavailable.

## 9. Children's privacy and audience

The developer must set the app's target audience accurately in Google Play Console and comply with applicable child-privacy, Families, consent and advertising requirements. Advertising configuration and data practices must match the actual audience declaration and applicable Google policies.

## 10. Security

The app stores feature data in app-private local storage and uses HTTPS endpoints for the listed online services. Google states that Google Mobile Ads SDK data is encrypted in transit using TLS. No electronic storage or transmission method is completely secure. Keep your device protected and install updates from trusted sources.

## 11. Changes to this policy

This policy will be updated when the app's data practices, SDKs, permissions, advertising configuration or third-party services change. The latest version should be available at the public privacy-policy URL shown in the app and Google Play listing.

## 12. Contact

For privacy questions or requests, contact:

**RKD AI Films**  
**rkdaifilms@gmail.com**
