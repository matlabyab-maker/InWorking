# InWorking — Project Continuity File

Last updated: 2026-12-20
Current app version: 5.58 (versionCode 79)
Previous baseline: InWorking 5.56 / MyCloudBox bundle 1.1

## Purpose
InWorking is an Android browser project. The app name remains **InWorking**. `ChizYab` is only an internal browser-feature name and must not replace the app/project name.

## Project structure
- `app/src/java/MainActivity.kt` — main Android activity and browser UI/behavior.
- `app/src/java/DownloadActivity.kt` — native download manager screen.
- `app/src/AndroidManifest.xml` — Android manifest.
- `app/build.gradle` — Android app configuration and version.
- `app/res/` — launcher icons and resources.
- `cloudflare/index.js` — existing InWorking Cloudflare Worker source (separate from MyCloudBox Worker).
- `cloudflare/DEPLOY_WORKER.txt` — Worker deployment notes.
- `mycloudbox/` — separate MyCloudBox Worker implementation, schema, tests, and Persian deployment guide.
- `.github/workflows/android.yml` — Android GitHub Actions workflow.

## Latest implemented change (5.57)
- The top browser-tab row's `BACK` control now displays the device's local time and battery percentage in a small line above the `BACK` label, inside the same orange button area.
- The whole combined control remains clickable and calls the existing browser `back()` action.
- Time is refreshed on app resume and every 30 seconds while the app is active.
- Battery percentage is read from Android's sticky `ACTION_BATTERY_CHANGED` broadcast; no new runtime permission or dependency is required.
- Accessibility description includes the time and battery status.
- App version changed from 5.56 / code 77 to 5.57 / code 78.

## Latest implemented change (5.58)
- Reduced the home browser tab row height by exactly 2dp (42dp to 40dp).
- Reduced the row's direct controls consistently by 2dp: Tabs button 52dp to 50dp, tab scroller 42dp to 40dp, BACK/FORWARD controls 45dp to 43dp, and separator 32dp to 30dp.
- Reduced individual tab buttons from 44dp to 42dp.
- Preserved the existing tab switching, BACK, and FORWARD click behavior.
- App version changed from 5.57 / code 78 to 5.58 / code 79.

## Preserved constraints
- Do not change Google Identity / Google Account sign-in behavior unless the user explicitly approves it. Do not force external-browser sign-in.
- Preserve existing browser controls and features unless the user explicitly requests a change.
- Keep the Send toolbar out of the Hide list; it remains visible.
- Keep InWorking Cloudflare Worker distinct from the MyCloudBox Worker.
- Do not put access tokens, API keys, passwords, or other secrets in this file or project reports.
- Project ZIP should have the true project root at archive root; do not create a nested ZIP or an extra wrapper directory.

## Current known requirements / pending work
The following are carried forward from the user's previously agreed requirements and may still need implementation or verification against the actual source:
- Fix Files so it performs file-oriented selection/handling; Photos must remain separate.
- Remove wasted blank space between the economic news ticker and Send row.
- Keep the four blue news ticker rows compact, with Persian translations for non-Persian items; retain East Asia news coverage.
- Compact Rows / Fine Compact behavior: selectable rows, persistent 0–100 compact slider; news ticker rows should compact too. Send row can be included in Compact selection but must not be hidden.
- Save Page should offer full-scroll-page JPG export in addition to existing save behavior.
- Download filenames should append a timestamp while preserving the original extension.
- Keep the native Downloader Activity with Active / Completed / Failed / All tabs and preserve existing DownloadManager, Blob, and Save As engines.
- Desktop mode remains a known issue; Via APK was identified by the user as a preferred reference for desktop layout and browser behavior.
- Cloudflare error reporting requirement: exact English text `NEEDS CORRECTION IN CLOUDFLARE`, pale-red blinking Clo6 panel, and `.txt` history.
- The Cloudflare app token has previously been reported to stop working after a fresh InWorking install; investigate without overwriting existing working tokens.
- Continue maintaining the MyCloudBox Worker separately. The current MyCloudBox implementation is not yet a live Cloudflare deployment and is not directly connected to ChatGPT.

## Important architecture / safety notes
- Existing InWorking Worker URL previously used: `https://inworking-bridge.matlabyab.workers.dev/`.
- Replacing the InWorking Worker source has previously been observed to reset/remove tokens; do not overwrite or rotate tokens without explicit user approval and a safe migration plan.
- MyCloudBox uses a separate Worker and separate access token. Never confuse its token with the InWorking AI token.
- MyCloudBox currently has documented D1-only limits and no R2 dependency; do not promise unlimited free storage.
- Avoid billing-enabled Cloudflare services unless the user explicitly approves.

## Build and test status for 5.58
- Source-level edits applied to `MainActivity.kt`, `app/build.gradle`, and this continuity file.
- ZIP integrity and project structure should be checked after packaging.
- Android APK build has **not** been run in this environment because a local Gradle executable / Android SDK build environment is not available here. Do not describe this version as APK-build-verified or device-tested.

## Next step
Build the project with Android Studio or the user's configured GitHub Actions workflow, install it, and confirm the tab row is 2dp shorter without clipping or changing control behavior.

## Latest implemented change (5.59)
- Improved the Files button's attachment-menu discovery: it now recognizes an explicit `Files` / `Browse files` menu button in addition to generic attachment controls, then waits for the site's non-image file input. The Photos/image-only input exclusion remains in place so Files does not take over Photos.
- Increased the clock/battery line in the BACK control from 8sp to 11sp and adjusted its vertical allocation to improve readability.
- Repositioned the loading airplane marker to the vertical center of the progress track (removed the upward offset), and increased the marker/track size for clearer alignment.
- App version changed from 5.58 / code 79 to 5.59 / code 80.

## Build status for 5.59
- Source changes and ZIP integrity are checked; no Android SDK/Gradle build is available in this environment, so APK compilation and on-device behavior are not verified.


## Latest implemented change (5.60)
- Added visible thin borders and rounded outlines to Cloudflare option rows, buttons, and editable fields so their boundaries are clear.
- Removed the old top project-report row from the home layout. Project status messages now appear in a white 10dp strip immediately below the page-loading progress bar and disappear after four seconds. The historical report data remains stored and the report-history screen remains available.
- Kept the economic/learning ticker directly above the four-row news ticker block; no ticker content or selector behavior was removed.
- App version changed from 5.59 / code 80 to 5.60 / code 81.

## Build and test status for 5.60
- Source edits and ZIP integrity were checked. Android Gradle/APK build and on-device verification were not available in this environment; do not describe this version as build-verified or device-tested.


## Latest build-error correction (5.61)
- Fixed the reported Kotlin compilation errors at `MainActivity.kt:3187` by importing `android.view.ViewGroup`. The recursive Cloudflare dialog-outline helper uses `ViewGroup.childCount` and `getChildAt`; the missing import caused all three unresolved-reference errors.
- App version changed from 5.60 / code 81 to 5.61 / code 82.

## Build and test status for 5.61
- Confirmed the missing import is present in source and checked ZIP integrity after packaging. A full Android Gradle/APK build and device test were not available here; the reported compile failure is addressed at source level but a successful CI build is not yet confirmed.
