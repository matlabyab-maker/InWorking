# InWorking

Android browser project.

## Configuration
- Application ID / namespace: `com.inworking.browser`
- Version name: `5.42`; version code: `64`
- Compile SDK: `35`; minimum SDK: `23`
- Java/Kotlin JVM target: `17`

## Layout
- `app/src/java/` — Kotlin source files.
- `app/src/AndroidManifest.xml` — Android manifest.
- `app/res/` — active launcher icon resources.
- `app/build.gradle` — app build configuration.
- `cloudflare/index.js` — Cloudflare Worker source.
- `cloudflare/DEPLOY_WORKER.txt` — Worker deployment notes.
- `.github/workflows/android.yml` — GitHub Actions build workflow.

## Changes in 5.42
- Added the Send-containing bottom toolbar to the Compact Row selection list while keeping it excluded from Hide.
- Added Fine Compact with a persistent 0–100 slider for selected rows and news tickers. Zero restores normal height; 100 applies the maximum compact setting (half height). The default is 100 to preserve the existing half-height Compact Row behavior.
- Changed the hourly button event from opacity pulsing to a 10-second multi-colour light show, restoring each button's original colour afterward.
- Shortened and constrained the Compact Row and Fine Compact button labels to fit their fixed-strip buttons.

## Build
Use JDK 17 and Gradle 8.9, then run `gradle assembleDebug`.
The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

## Verification notes
The source and ZIP structure were checked. A local Android build could not be run in this environment because this project archive does not include the Gradle wrapper and no Gradle installation or Android SDK is available here. Install/build verification on a device remains outstanding.
