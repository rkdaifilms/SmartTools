# SmartTools Privacy Policy (Draft)

**Last updated: 30 December 2026**

> **Publication checklist:** This document is a draft based on the SmartTools source code reviewed on 30 December 2026. Before publishing the app, the developer must replace the contact placeholder below, verify every statement against the final release build and the actual third-party SDK/service terms, and publish this policy at a stable public URL. This draft is not legal advice.

## 1. Who operates SmartTools

SmartTools is maintained by **[Developer / legal entity name]**.

Privacy contact: **[Add an official, monitored privacy contact email or postal address before release]**.

The privacy-policy contact should be a channel the developer is authorized to publish and can regularly monitor. A personal phone number does not need to be placed in this policy by default. Google Play Console's developer-account and store-listing contact fields are separate; complete those fields according to the account type and Google's current verification requirements.

## 2. Information stored on your device

SmartTools does not require an account to use its current features. The app stores feature settings and information you choose to enter or select on your device, including:

- App language, country, time-zone, display and clock preferences.
- Calculator memory and calculation history.
- Saved places and destination details.
- Reminder titles and scheduled dates/times.
- Birthday names and dates you choose to save.
- The clock photo you select, plus its display settings.

The reviewed implementation stores these items in app-private preferences or app-private files. The Android manifest currently sets `allowBackup=false`. Uninstalling the app or clearing its app data can remove locally stored information. Do not use the app to store information you do not want available to someone with access to your unlocked device.

## 3. Location

If you grant location permission and use Direction Finder, SmartTools reads the device's location to calculate direction and straight-line distance to a selected destination. Location updates are stopped when tracking is disabled or the feature is no longer active.

The app's place-search request sends the place-search text and selected language to the OpenStreetMap Nominatim service; the reviewed request does not include the device's GPS coordinates. If you choose **Open route in map**, SmartTools opens an external Google Maps URL that can include your current coordinates (if available) and the selected destination. Google Maps is a separate service governed by Google's terms and privacy policy.

You can deny or revoke location permission in Android settings. Direction and distance features may then be unavailable.

## 4. Online services

Some features connect to third-party services when you use them:

- **OpenStreetMap Nominatim**: searches for a place using the search text and language. The service provider may receive normal connection information such as your IP address.
- **Nager.Date**: retrieves public-holiday country lists and holiday data for the selected country and year.
- **ExchangeRate-API (open.er-api.com)**: retrieves currency rates for the selected base currency. The app caches rate data for up to 24 hours.
- **Google Maps**: opened only when you choose to open a route. The map link may contain the origin and destination coordinates described above.
- **Google ML Kit Translation**: translation models may be downloaded when needed. Once the required model is available, the reviewed translation feature performs text translation on the device.
- **Android speech recognition and text-to-speech services**: speech recognition is launched through the device's Android speech-recognition service. Audio and recognition results may be handled according to the speech provider selected on your device. Text-to-speech uses the device's configured engine.

These services are operated by their respective providers, not by SmartTools. Their handling of connection data or information they receive is governed by their own policies and terms. Online features may not work when internet access is unavailable.

## 5. Microphone and photos

Microphone permission is used when you choose speech input in the translator. SmartTools launches the Android speech-recognition interface; the speech provider's handling of audio is outside SmartTools' control.

You choose a photo through Android's photo picker or gallery flow for the clock face. The selected image is copied into SmartTools' app-private storage for the clock wallpaper. The reviewed code does not upload that photo to a SmartTools server.

## 6. Sharing, advertising and analytics

SmartTools includes the Google Mobile Ads SDK (AdMob) and Google's User Messaging Platform (UMP) consent SDK. The app may request and display banner ads in designated areas of the Home screen, Calendar, Calculator, Clock, Compass/Direction Finder (GPS), Translator, and Currency Converter. Banners are placed outside active controls and text-entry areas so they do not cover the feature controls. Full-screen interstitial ads are currently disabled. The current test configuration is limited to banner placements. Ads are not required to use the app's offline tools, and the app does not ask users to click ads. Ad requests are gated by the consent state reported by UMP. Where required by the user's region or consent status, the app provides a privacy-options entry point in Settings.

When the advertising SDK is active, Google and its advertising partners may process information such as IP address, device or advertising identifiers, app and device information, approximate location inferred from IP, ad impressions, and interactions for purposes described in Google's documentation and privacy policy. The exact data processed can depend on device settings, region, consent choices, and the ad configuration. Review Google's privacy information at https://policies.google.com/privacy and Google's advertising information at https://policies.google.com/technologies/ads.

The current development configuration uses Google's official test banner ad unit only; test ads do not generate revenue. Full-screen interstitial ads are disabled. Any later production advertising configuration must be reviewed against the app's accurately declared target audience, regional consent requirements, and Google Play policies, then reflected in this policy before release. UMP and AdMob may update their behavior or data handling as their services change.

SmartTools does not sell personal information through its own app implementation. Google and other third-party providers may independently process information under their own terms and privacy policies. No separate SmartTools analytics SDK or user-account system is included in the reviewed build.

## 7. Data retention and deletion

Information saved by the app remains in the app's private storage until you delete it in the app (where a delete option is provided), clear SmartTools' app data, or uninstall SmartTools. Third-party providers may retain information under their own policies. SmartTools cannot delete data held by those providers on your behalf.

## 8. Children's privacy

The developer must accurately declare SmartTools' target audience in Google Play. If the app is directed to, or made available to, children, the developer must comply with applicable child-privacy and Families requirements. No advertising or child-directed data practice should be introduced without a separate policy and compliance review.

## 9. Security

The reviewed implementation stores app data in app-private local storage and uses HTTPS endpoints for the listed online services. No method of electronic storage or transmission is completely secure. Keep your device protected and install app updates from trusted sources.

## 10. Your choices

You can:
- Deny or revoke location and microphone permissions in Android settings.
- Choose whether to use online place search, currency conversion, holiday lookup, speech input, or external map navigation.
- Delete saved items using the app's available controls, or clear the app's data/uninstall it to remove local app data.

## 11. Changes to this policy

This policy must be updated when the app's data practices, SDKs, permissions, or third-party services change. The latest version should be available at the public policy URL shown in the app and in the Google Play listing.

## 12. Contact

For privacy questions or requests, contact:

**[Add the same official, monitored privacy contact email or postal address listed in Section 1 before release]**
