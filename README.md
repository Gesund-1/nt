# Network Tools Android

A native Android network diagnostics starter built with Kotlin. The interface uses a custom dashboard, app logo, vector-drawable icons, and a four-item bottom navigation bar. No emoji are used in the interface.

## Features

- Local IP, Wi-Fi SSID, gateway/router, DNS, and device hostname overview.
- Local subnet reachability scan and hostname lookup where available.
- DNS lookup and Java reachability test.
- TCP port checks for explicitly authorized targets.
- WPS and Wi-Fi password access explanation respecting Android platform restrictions.
- Local Wi-Fi QR generation from an SSID and password entered by the user.
- Android native APIs and runtime permission requests where applicable.

## Build locally

Requires JDK 17, Android SDK, and Gradle 8.9.

```bash
gradle assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`.

## Build on GitHub

The included `.github/workflows/build.yml` builds the debug APK on pushes to `main` or `master`, and can also be started manually from the Actions tab. Download the `NetworkTools-debug-apk` artifact from a successful run.

For pushing source code from Termux, a fine-grained GitHub token needs repository `Contents: Read and write`. Add `Workflows: Read and write` only if you create or modify workflow files through HTTPS Git operations using that token. `Actions` permission is not needed for a normal push/build workflow.

## Platform limitations

Android does not expose a general public API for reading saved Wi-Fi passwords or reliably querying router WPS status. MAC addresses of other devices are also restricted. The app does not brute-force WPS PINs or retrieve stored credentials. A host may ignore reachability probes, so a scan result is not a definitive inventory of every connected device.
