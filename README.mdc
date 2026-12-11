# InWorking — Android Browser + Cloudflare Worker

## Identity
- Android project/app: InWorking
- Android package: `com.inworking.browser`
- Cloudflare Worker: `inworking-bridge`
- Embedded cloud browser feature: ChizYab
- Android entry point: `app/src/main/java/MainActivity.kt`
- Worker entry point: `cloudflare-worker/src/index.js`

## Build
- JDK 17
- Gradle wrapper/build configuration: Gradle 8.9
- Android Gradle Plugin 8.7.3
- Kotlin plugin 2.3.0
- GitHub Actions workflow: `.github/workflows/android.yml`

## Cloudflare connection
The Worker uses a Workers AI binding named `AI`. Keep the account on the Workers Free plan; this project does not implement paid fallbacks, automatic upgrades, or automatic billing.

Required bridge configuration:
- `APP_ACCESS_TOKEN` — Worker Secret used to authenticate the Android app.
- `CLOUDFLARE_ACCOUNT_ID` — account ID variable for optional account management.
- `CLOUDFLARE_API_TOKEN` — Worker Secret for account-management API calls. Never embed this token in Android source or APK.

For Index.js management, the Cloudflare API token needs Workers Scripts Read and Edit permissions. Browser Rendering is not required for Index.js replacement.

## Index.js management
- `GET /v1/cloudflare/index?script=inworking-bridge` retrieves the current main module.
- `POST /v1/cloudflare/index` replaces the main module content.
- The bridge restricts this operation to the exact Worker name `inworking-bridge`.
- The Android editor asks for confirmation before deployment.
- After deployment, verify the content by reading it back and compare it with the submitted source.

The Cloudflare content API is used to update script content. Real deployment must still be tested against the user's Cloudflare account.

## Main features
The Android app includes browser tabs/navigation, downloads, Copy/Past controls, setup/settings, Cloudflare hub, Workers AI text and image requests, news, Tv_Rd, Build It, File Creator, Video Tool preview, View/editor entry point, ChizYab, and Index.js management. Some advanced editing/video workflows remain partial; see `InWorking_Status.txt`.

## Security
Do not share API tokens or `APP_ACCESS_TOKEN` in chat, screenshots, source files, or ZIP archives. Store secrets only in Cloudflare Worker settings and the app's protected local configuration where applicable.
