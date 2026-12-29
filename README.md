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

### Working (0.3.0-alpha)
- CameraX viewfinder framed to match the saved picture, with photo, video and pro modes.
- 30 scenes by time of day, place, season and subject. Each sets exposure, white balance, flash, zoom and frame rate, and offers a shooting tip. Suggestions follow the clock and the Indian calendar, offline.
- 16 looks, graded on the phone. The original photo is always kept as well.
- Pro controls: ISO, shutter, exposure, zoom and white balance, where the phone supports them.
- Optional GPS geotagging, a local gallery, and light and dark themes.
- No Internet permission or network SDK.

### Planned
- RAW capture and manual focus where supported.
- Applying looks to existing photos.

Lettering: Barlow Semi Condensed, SIL Open Font License (FONT_LICENSE_OFL.txt).

## Build
Requirements: Android Studio with JDK 17, Android SDK 35, and Gradle 8.10.2 or compatible.

Open this repository in Android Studio and run the app configuration, or run gradle assembleDebug from a machine with Gradle installed. The debug APK is generated at app/build/outputs/apk/debug/app-debug.apk.

## Geotagging and privacy
Geotagging is off by default. When enabled, the app requests foreground location permission, obtains the device location, and writes latitude/longitude into the captured JPEG EXIF GPS tags. The app does not transmit location or photos. If a location fix is unavailable, the photo is saved without GPS tags.

Location is sensitive. Before sharing a geotagged photograph publicly, consider removing its location metadata.

The application intentionally does not declare the Android Internet permission.

## License
Apache License 2.0. See LICENSE.
