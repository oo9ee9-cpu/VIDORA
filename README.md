# VIDORA

VIDORA is a native Android app built with Kotlin and Jetpack Compose.

## Current features
- Arabic and English interface
- Direct HTTP/HTTPS media downloads through Android Download Manager
- Built-in video playback for compatible direct media URLs
- Dark teal-and-navy interface

## Build
Push to `main` or run the **VIDORA Android APK** workflow manually from GitHub Actions. The workflow builds a debug APK and uploads it as the `VIDORA-debug-APK` artifact.

Only download media that you own or are authorized to save. This initial version supports direct media URLs; it does not bypass platform restrictions or DRM.
