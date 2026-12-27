# Lumen Flashlight

A small Android flashlight app with a dark interface, a large one-tap control, and a real LED brightness slider when the phone supports torch strength levels.

## Features

- One large button to turn the camera LED flash on or off.
- Brightness control uses Android's hardware torch-strength API when available.
- Detects the phone's flash capabilities at runtime.
- Shows an honest fallback on devices that only support on/off.
- No internet permission, analytics, ads, or camera preview.

## Device compatibility

- Android 8.0 (API 26) or newer.
- Basic flashlight on devices with a camera flash.
- Real brightness control requires Android 13 (API 33) or newer **and** hardware that reports more than one flash-strength level.

Android does not let an app invent extra brightness levels. On unsupported phones, the slider is disabled and the app still works as a normal on/off flashlight.

## Build

The GitHub Actions workflow builds a debug APK on every push to the demo branch. Download the \`Lumen-Flashlight-debug-apk\` artifact from the completed workflow run.

For a local build, install Android SDK Platform 36 and run:

\`\`\`bash
gradle assembleDebug
\`\`\`

The APK is created at \`app/build/outputs/apk/debug/app-debug.apk\` when running Gradle from this directory.

## Permission

Android's CAMERA permission is requested only after the user taps the flashlight button. The app does not take photos or record video; the permission is required to control the camera flash through Android's camera service.
