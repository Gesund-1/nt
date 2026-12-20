# Network Tools Android

Native Android network diagnostics app written in Kotlin.

## Features
- Dashboard: local IP, Wi-Fi SSID, gateway, DNS and hostname.
- Local subnet reachability scan (1–254).
- Host reachability test, DNS lookup and TCP port check.
- Router/network information.
- Wi-Fi QR generation from SSID and password entered by the user.
- Dark mobile interface with bottom navigation.

## Build
Requires JDK 17, Android SDK 35 and Gradle 8.9.

```bash
gradle assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`.

GitHub Actions builds on pushes to `main` or `master`; start manually from Actions.
Download the `NetworkTools-debug-apk` artifact from a successful run.

This project intentionally uses the installed Gradle action in CI, so no `gradlew`
file is required in the repository.

## Android limitations
Android does not expose a general public API for saved Wi-Fi passwords, reliable
router WPS status, or all other devices' MAC addresses. Scans may miss hosts that
ignore reachability probes. Only scan networks and ports you own or are authorized
to test. The app does not brute-force WPS or extract stored credentials.
