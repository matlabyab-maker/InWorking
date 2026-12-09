# InWorking 2.4 — Android Browser + Cloudflare Workers AI

This package consolidates the project documentation around the Cloudflare Worker source corresponding to the successful deployment reported by the user. It preserves the Android application source and existing browser features; it does not perform a new Cloudflare deployment.

## Project version and Android app version
- Project/package documentation version: **2.4**
- Android app `versionName` in `app/build.gradle`: **2.3** (intentionally unchanged in this documentation-only cleanup)
- Android package: `com.inworking.browser`
- Main source: `app/src/main/java/MainActivity.kt`
- Build environment configured in GitHub Actions: JDK 17, Gradle 8.9, Android Gradle Plugin 8.7.3, Kotlin plugin 2.3.0

## Cloudflare Worker
- Worker name: `inworking-bridge`
- Entry point: `cloudflare-worker/src/index.js`
- AI binding: `AI`
- Text model: `@cf/google/gemma-4-26b-a4b-it`
- Vision model: `@cf/meta/llama-3.2-11b-vision-instruct`
- Reported successful version ID: `fb494b87` (recorded from the user's Cloudflare session; not independently queried from the account during this packaging step)

## Free-only policy
Use only the Cloudflare Workers Free plan and the available free Workers AI allocation. When the free allocation is exhausted, requests may fail until it resets. This project has no paid fallback, no automatic plan upgrade, and no automatic payment logic. Do not upgrade the account or add a paid billing method for this project.

Optional account-management functions require `CLOUDFLARE_ACCOUNT_ID` and the `CLOUDFLARE_API_TOKEN` Secret on the Worker. The token must never be embedded in the Android app or committed to GitHub.

## Editing and publishing
- Edit the Worker source outside the Cloudflare dashboard if preferred: `cloudflare-worker/src/index.js`.
- Keep credentials in Cloudflare Secrets/Variables, never in source files.
- GitHub-to-Cloudflare automatic builds are **not yet connected or verified** in this package. A GitHub commit alone does not currently prove that a deployment occurred.
- Do not redeploy the existing Worker merely to test this ZIP. First test the project files and confirm the desired GitHub/Cloudflare workflow separately.

See `cloudflare-worker/README_FA.md`, `cloudflare-worker/EDITING_WORKFLOW_FA.md`, and `cloudflare-worker/DEPLOYMENT_STATUS.txt` for details.
