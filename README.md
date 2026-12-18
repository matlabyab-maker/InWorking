# InWorking

Android browser project.

## Configuration
- Application ID / namespace: `com.inworking.browser`
- Version name: `5.23`; version code: `49`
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

## Build
Use JDK 17 and Gradle 8.9, then run `gradle assembleDebug`.
The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

## Cleanup
Historical version reports/status snapshots and the unused duplicate
`app/src/res/` directory have been removed. The active `app/res/` directory
is retained because `app/build.gradle` explicitly uses it. Application
source, manifest, Gradle files, Cloudflare Worker source, and CI workflow
are retained. No generated build output, local SDK settings, cache, or APK
is included.
