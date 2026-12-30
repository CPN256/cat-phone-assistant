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