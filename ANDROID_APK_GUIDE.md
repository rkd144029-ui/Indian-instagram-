# Indian Instagram — Android Studio & GitHub Actions APK Guide

## 1. GitHub Actions Automatic APK Build
This repository includes `.github/workflows/android.yml`. Every push to `main` or `master` (or manual run from the **Actions** tab):
1. Runs unit and Robolectric tests (`:app:testDebugUnitTest`).
2. Builds the Debug APK (`:app:assembleDebug`).
3. Uploads **`indian-instagram-debug-apk`** under **Actions → Latest Run → Artifacts** (valid for 30 days).

## 2. Secure Signed Release APK (No Secrets in Code)
Never commit `.jks` keystores or passwords to Git. To enable automatic signed Release APK artifacts in GitHub Actions, add these 3 repository secrets under **Settings → Secrets and variables → Actions**:
- `ANDROID_KEYSTORE_BASE64`: Base64-encoded contents of your upload keystore (`base64 -w 0 my-upload-key.jks`)
- `STORE_PASSWORD`: Your keystore password
- `KEY_PASSWORD`: Your `upload` key password

Note: `app/build.gradle.kts` expects key alias `upload` and reads `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` from environment variables. Once those 3 secrets are configured, GitHub Actions will also build and upload **`indian-instagram-release-apk`**.

## 2b. Firebase `google-services.json` on GitHub Actions
If `app/google-services.json` is not committed to your GitHub repository, add one of these repository secrets under **Settings → Secrets and variables → Actions**:
- `GOOGLE_SERVICES_JSON`: Paste the raw contents of `app/google-services.json`
- OR `GOOGLE_SERVICES_JSON_BASE64`: Base64-encoded contents (`base64 -w 0 app/google-services.json`)

The workflow verifies it matches `com.aistudio.indianinstagram.vkrpzm` before running tests and building the APK.

## 3. Build Locally in Android Studio
1. Open this root folder in Android Studio.
2. Let Gradle sync (uses `gradle/libs.versions.toml` and `gradle-9.3.1`).
3. Ensure `app/google-services.json` is present and Firebase Storage rules (`storage.rules`) are deployed in Firebase Console.
4. Run **Build → Build Bundle(s) / APK(s) → Build APK(s)** or **Generate Signed App Bundle / APK**.

## 4. Compatibility & Permissions
- `minSdk = 24` (Android 7.0+, covers Android 8–15+), `targetSdk = 37`, `compileSdk = 37`.
- Zero broad storage permissions: Gallery selection uses the Android Photo Picker (`PickVisualMedia`).
- Camera capture uses system intents (`TakePicture`, `CaptureVideo`); Voice messages request `RECORD_AUDIO` at runtime.
