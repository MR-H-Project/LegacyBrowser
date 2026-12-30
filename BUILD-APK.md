# Build LegacyBrowser APK

This project includes a GitHub Actions workflow at `.github/workflows/android-apk.yml`.

## Build in GitHub Actions

1. Push this project to a GitHub repository on branch `main` or `master`.
2. Open the repository's **Actions** tab.
3. Select **Build LegacyBrowser APK**. It runs on pushes and can also be started with **Run workflow**.
4. Open the completed workflow run and download the artifact named `LegacyBrowser-0.3.0-debug-apk`.
5. Extract the ZIP artifact; it contains `app-debug.apk`.

The workflow uses JDK 17, Gradle 8.11.1, Android SDK Platform 35, and Build Tools 35.0.0.

This is a debug APK for testing, not a Play Store release build. The APK is not signed with a production release key.
