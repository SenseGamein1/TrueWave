# Contributing to TrueWave

Thank you for helping make **TrueWave** faster, cleaner, and more privacy-respecting!

## Ground Rules
- **100% Native Kotlin + Jetpack Compose + Material 3 Expressive.** No Flutter, React Native, WebViews, ads, or analytics SDKs.
- **No Liquid Glass / Blur Shaders:** Keep UI surfaces pure Material You tonal containers so 2GB RAM Android phones maintain 60fps.
- **No Post-Call Screen Popups:** Post-call summaries must strictly use standard Android notifications.
- **Secrets Hygiene:** Never commit API tokens, phone numbers, `local.properties`, `.signing/`, `*.jks`, or `.env`.

## Local Setup
1. Clone the repository and open in Android Studio (JDK 17, Android SDK 35).
2. Run unit tests and debug build before opening a PR:
   ```bash
   ./gradlew testDebugUnitTest assembleDebug
   ```
3. Format Kotlin code with official Kotlin style and ensure all new logic includes JUnit unit tests.

## Pull Request Checklist
- [ ] `./gradlew testDebugUnitTest assembleDebug` passes with 0 errors
- [ ] All user-configurable regex/network inputs handle errors gracefully
- [ ] Changes respect GPL-3.0 licensing
