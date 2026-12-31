# CAT Phone

CAT Phone is a mobile-first progressive web app, kept separate from CAT Windows and CAT CPN AIR.

## Included
- Mobile-friendly assistant interface
- Local memories with add/delete
- Simple task list
- Optional browser speech input and spoken replies where supported
- Offline app-shell caching and installable manifest

## Current limitations
This is a starter build. General AI answers, online research, account sync, background wake-word listening, and control of other Android apps are not connected yet. Memories and tasks are stored in this browser on this device. Do not store passwords or sensitive information.

## Publish
The GitHub Actions workflow publishes the `phone/` folder to GitHub Pages. In repository Settings → Pages, ensure GitHub Actions is selected as the build and deployment source.

## Install on Android
After the Pages deployment succeeds, open the published CAT Phone URL in a supported browser and choose Install app / Add to Home screen from its menu. Menu wording varies by browser.

## Native Android prototype

A separate native Android project now lives in `android/`. It adds a user-started microphone foreground service, a “Hello CAT” wake phrase detector using Android's speech-recognition service, a visible persistent microphone notification, basic time/date/help responses, app-launch commands based on Android's visible launcher-app list, and a dark neon-green CAT wake screen.

This is an early prototype, not a verified production wake-word engine. Android speech recognition may depend on the device's installed recognition provider and network, and repeated recognition sessions can be interrupted by battery management or the OS. The user must start listening while CAT is visible and grant microphone permission. Stop listening from CAT or say “stop listening”.

When “Hello CAT” is detected while CAT is in the background, Android receives a “CAT is awake” notification. Tap it to open the cinematic CAT screen. Android generally restricts apps from forcing themselves over another app or the lock screen, so CAT does not bypass those restrictions. A fully powered-off phone cannot listen or wake.

The GitHub Actions workflow `.github/workflows/build-android.yml` builds a debug APK and uploads it as the `CAT-Phone-debug-APK` artifact when the workflow succeeds. The APK has not been installed or device-tested yet. Do not treat this prototype as reliable emergency or safety-critical software.
