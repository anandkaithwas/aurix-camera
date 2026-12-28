# AURIX Camera

**Professional photography, one tap away.**

AURIX Camera is an open-source Android camera built around a premium, distraction-free photography experience, one-tap shooting templates, and professional controls.

## Product principles
- Offline-first: no account, cloud storage, or application backend.
- Privacy-first: photographs and location metadata stay on the device.
- Hardware-aware: controls and presets must reflect capabilities actually exposed by the phone.
- Accessible: simple shooting experiences alongside advanced controls.
- Open source: community contributions and transparent dependencies.

## Current development status

### Foundation (0.1.0-alpha)
- Native Android application using Kotlin and Jetpack Compose.
- CameraX live viewfinder and JPEG capture.
- Local photo saving to Pictures/AURIX Camera.
- Optional GPS geotagging embedded in JPEG EXIF metadata.
- Flash mode selector (Auto / On / Off).
- No Internet permission or network SDK.

### Planned
- Camera capability scanner and Camera2 manual controls.
- One-tap photography presets with hardware-aware fallbacks.
- Lens switching, exposure controls, focus controls and RAW capture where supported.
- Local gallery and non-destructive photo editing.
- On-device scene recognition.

## Build
Requirements: Android Studio with JDK 17, Android SDK 35, and Gradle 8.10.2 or compatible.

Open this repository in Android Studio and run the app configuration, or run gradle assembleDebug from a machine with Gradle installed. The debug APK is generated at app/build/outputs/apk/debug/app-debug.apk.

## Geotagging and privacy
Geotagging is off by default. When enabled, the app requests foreground location permission, obtains the device location, and writes latitude/longitude into the captured JPEG EXIF GPS tags. The app does not transmit location or photos. If a location fix is unavailable, the photo is saved without GPS tags.

Location is sensitive. Before sharing a geotagged photograph publicly, consider removing its location metadata.

The application intentionally does not declare the Android Internet permission.

## License
Apache License 2.0. See LICENSE.
