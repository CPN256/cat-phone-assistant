# CAT Phone Assistant — OpenAI brain

## Architecture

- The Android app keeps its existing local command handlers.
- Unmatched spoken requests are sent to the CAT backend.
- The backend calls the OpenAI Responses API and returns a text answer.
- If the network or backend is unavailable, the app reports that the online brain is offline and keeps local commands available.
- The OpenAI API key is stored only as a Vercel environment variable. It must never be added to Android source, APK resources, GitHub, or app settings.

## Deploy the backend

1. Link this repository to a Vercel project using the repository root as the project root.
2. In Vercel Project Settings → Environment Variables, add `OPENAI_API_KEY` with a project API key. Optionally set `OPENAI_MODEL` to a model available to the API project.
3. Deploy the `main` branch. The endpoint is `https://YOUR-VERCEL-DOMAIN/api/chat`.
4. Do not paste API keys into ChatGPT, GitHub files, issues, or chat messages. A parent/guardian should handle any API account, billing, and spending controls.

## Configure the Android app

The Android build reads the endpoint from the Gradle property `CAT_BRAIN_URL`. Build with:

```sh
gradle -p android :app:assembleDebug -PCAT_BRAIN_URL=https://YOUR-VERCEL-DOMAIN/api/chat
```

For GitHub Actions, add a repository variable named `CAT_BRAIN_URL` containing the endpoint and pass it to Gradle as `-PCAT_BRAIN_URL=${{ vars.CAT_BRAIN_URL }}`. The endpoint URL is not a secret; the API key is.

## Hybrid behaviour

- Existing local commands are matched first and run on-device.
- Other spoken requests use the online brain.
- If the online call fails, local commands are not disabled.
- CAT's AI endpoint cannot directly perform Android actions. Device actions remain in the native app and should use Android's normal permission and confirmation flows.

## Cost and security notes

OpenAI API usage is billed separately from ChatGPT. Before enabling the backend, review the API project's billing, usage, alerts, and hard limits with a parent/guardian. The endpoint applies a basic in-memory per-IP request throttle and a message length limit. In-memory throttles are best-effort on serverless infrastructure; before public release, add persistent rate limiting and an authenticated pairing flow.
