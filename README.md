# LegacyBrowser 0.3.0

Android Kotlin browser prototype for legacy web compatibility.

## Features
- Address bar, back, reload
- Android WebView with JavaScript and DOM storage
- HTTP/HTTPS top-level navigation
- Mixed content blocked
- Local file/content access disabled
- Detects `applet`, `object`, and `embed`
- Reports `code`, `archive`, absolute archive URL, `codebase`, absolute codebase URL, dimensions and `<param>` values
- Explicit **Run Java Applet** action loads CheerpJ Core 5.1 and calls `cheerpjInit()`
- Explicit JavaScript redirect fallback, restricted to the current page origin
- GitHub Actions workflow for building a debug APK

## Important compatibility notes
- Android WebView does not natively execute Java Applets.
- CheerpJ Core is loaded from its CDN only after the user taps **Run Java Applet**.
- CheerpJ applets run on Java 8; do not pass a newer version to `cheerpjInit()` for applet pages.
- The original page must expose the JAR/class resources at valid HTTP(S) URLs. The server must support HTTP Range requests; `file://` pages are not supported.
- A page's Content Security Policy, cross-origin restrictions, unsupported APIs, or server configuration can still prevent execution.
- The JavaScript fallback does not reverse-engineer the applet. It only navigates to a path explicitly entered by the user and rejects cross-origin destinations.

## Build
See [BUILD-APK.md](BUILD-APK.md). The GitHub Actions workflow builds a debug APK with JDK 17, Gradle 8.11.1, Android SDK Platform 35, and Build Tools 35.0.0.

APK output: `app/build/outputs/apk/debug/app-debug.apk`

## Security
This prototype sets `usesCleartextTraffic=true` to allow legacy HTTP sites. HTTP is unencrypted and should only be used for trusted test sites. Mixed HTTP subresources inside HTTPS pages remain blocked. Do not enter passwords or personal data on HTTP pages. File access is disabled and only HTTP/HTTPS top-level navigation is allowed.

CheerpJ is third-party software. Review current licensing and documentation before distributing a product that embeds it.
