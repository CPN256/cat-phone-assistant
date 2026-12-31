# CAT Phone Assistant — Gemini brain

## Architecture

- The Android app keeps its existing local command handlers.
- Unmatched spoken requests are sent to the CAT backend.
- The backend calls Google's Gemini Interactions API and returns a text answer.
- The request uses `store: false` so this endpoint does not ask Gemini to retain the interaction.
- If the network or backend is unavailable, the app reports that the online brain is offline and keeps local commands available.
- The Gemini API key is stored only as a Vercel environment variable. It must never be added to Android source, APK resources, GitHub, or app settings.

## Configure the backend

1. A parent/guardian should review Google's AI Studio terms, data settings, available free-tier models, quotas, and any billing requirements.
2. Create a Gemini API key in Google AI Studio: https://aistudio.google.com/apikey
3. In Vercel Project Settings → Environment Variables, add:
   - `GEMINI_API_KEY` — the secret key from AI Studio.
   - `GEMINI_MODEL` — optional; defaults to `gemini-3.8-flash`. Use a model currently enabled for the AI Studio project.
4. Redeploy the `main` branch. The endpoint remains `https://YOUR-VERCEL-DOMAIN/api/chat`.
5. Never paste API keys into ChatGPT, GitHub files, issues, or chat messages.

Free access is subject to Google's model availability, account eligibility, and rate limits. It is not an unlimited service; requests may be throttled or unavailable. Check the AI Studio rate-limit page for the actual project limits.

## Configure the Android app

The Android build reads the endpoint from the Gradle property `CAT_BRAIN_URL`. The default endpoint is unchanged, so no Android source change is needed for this provider switch.

Build with:

```sh
gradle -p android :app:assembleDebug -PCAT_BRAIN_URL=https://YOUR-VERCEL-DOMAIN/api/chat
```

For GitHub Actions, add a repository variable named `CAT_BRAIN_URL` containing the endpoint and pass it to Gradle as `-PCAT_BRAIN_URL=${{ vars.CAT_BRAIN_URL }}`. The endpoint URL is not a secret; the API key is.

## Hybrid behaviour

- Existing local commands are matched first and run on-device.
- Other spoken requests use the online Gemini brain.
- If the online call fails, local commands are not disabled.
- The AI endpoint cannot directly perform Android actions. Device actions remain in the native app and should use Android's normal permission and confirmation flows.

## Cost and security notes

Google may provide free-tier API access for eligible models and projects, but quotas and availability can change. Review the current AI Studio limits and terms before enabling it. A parent/guardian should handle developer-account setup and any billing decisions.

The endpoint applies a basic in-memory per-IP request throttle and a message length limit. In-memory throttles are best-effort on serverless infrastructure; before public release, add persistent rate limiting and authenticated device pairing.
