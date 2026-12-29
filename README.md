# SmartTools — Native Android Utility App

SmartTools is a native Android application built with Kotlin, Jetpack Compose, and Material 3. It does not use a WebView or Trusted Web Activity.

## Current tools

- **Calendar:** Gregorian month navigation, regional calendar options, country/time-zone settings, reminders, and holiday markers. Nepali Vikram Samvat event data is available only for its bundled dataset range; holiday coverage varies by region.
- **Calculator:** expression evaluation, percentage and square-root operations, calculation history, and additional calculator tools.
- **3D Clock:** analog and digital clock views, time-zone selection, text-to-speech, hourly chime, clock photo dial, Android live wallpaper, and a home-screen widget.
- **Compass:** direction display with location support.
- **Currency converter:** online exchange-rate lookup with a short-lived in-memory cache.
- **Translator:** on-device ML Kit text translation, speech input, and text-to-speech. Available languages depend on the installed ML Kit SDK and the device's speech/TTS services. Language models may need an initial download.

## Android compatibility

- Minimum Android API: 23
- Target Android API: 36
- Java/Kotlin target: 17

Some features depend on device capabilities, permissions, internet access, Android system settings, or installed speech services. The CI build does not replace testing on a physical device.

## Build and tests

The **Android Debug APK** GitHub Actions workflow runs the Android unit-test task, assembles the debug APK, and uploads it as a workflow artifact.

1. Open the repository's **Actions** tab.
2. Select **Android Debug APK**.
3. Open a successful run and download **SmartTools-debug-apk** from Artifacts.

The CI workflow uses Gradle 8.13 and Java 17. To build locally, use a compatible Gradle 8.13 installation:

```bash
gradle --no-daemon :app:testDebugUnitTest
gradle --no-daemon :app:assembleDebug
```

The APK output is `app/build/outputs/apk/debug/app-debug.apk`.

## Offline place database

Android CI downloads the GeoNames `allCountries` extract and packages records in the populated-place feature class (`P`), including many towns and villages, as separate compressed country indexes. The app loads and caches only the selected country's index, so country changes do not require scanning the entire global dataset and offline results stay within that country. Coverage depends on GeoNames data and does not guarantee every village or locality; online country-scoped search remains available for additional matches. Local builds without the generated asset fall back to the bundled city indexes.

GeoNames Gazetteer data is licensed under Creative Commons Attribution 4.0 (CC BY 4.0): https://creativecommons.org/licenses/by/4.0/
