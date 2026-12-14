# AR Sky Guide

A real-time Android sky guide that uses the rotation-vector sensor and a camera preview to label visible stars, planets, and representative satellites.

## Features

- CameraX live camera preview
- Android rotation-vector attitude tracking
- Projection of horizontal-azimuth/altitude targets into the camera view
- Interactive sensor simulator for testing orientation math without moving the phone
- Dark, high-contrast labels designed for outdoor readability
- GitHub Actions workflow that builds and publishes the debug APK as an artifact

## Build locally

```bash
export ANDROID_HOME="$HOME/android-sdk"
./gradlew :app:assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Notes on the sky catalog

The included bright-star catalog uses J2000 right ascension/declination values converted to the current local sidereal time. Planet and satellite entries are representative approximations for testing the interface, not an ephemeris-grade navigation source.

## GitHub Actions

The workflow at `.github/workflows/build-apk.yml` runs on pushes and pull requests. A successful run uploads `ar-sky-guide-debug-apk` to the Actions artifacts section.
