# Video Companion

A small Android companion app for Redmi 10C / Android 13.

## Features
- Pick a video from the device using Android's document picker.
- Preview the selected video.
- Choose a start and end point and export a trimmed MP4 using AndroidX Media3 Transformer.
- Share the trimmed video (or the original if no trim was made) through Android's share sheet, including WhatsApp and Telegram when installed.

## Important limitation
This app does **not** replace the live camera feed in WhatsApp or Telegram video calls. Android 13 does not expose a public API for an ordinary third-party app to become a system-wide virtual camera. The share action sends a normal video file.

## Build
Open this repository in Android Studio (JDK 17, Android SDK 35) and build the app module, or run the GitHub Actions workflow named Build Android APK. The workflow publishes a debug APK artifact.

## Device
Minimum Android 6.0 (API 23); intended initial testing device: Redmi 10C running Android 13.
