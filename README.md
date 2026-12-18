# InWorking 5.21 — Android Browser + Cloudflare Workers AI

## Changes in 5.21
- Reduced the width weight of the combined Page Up / Page Down toggle button to one-third of its previous width; its alternating scroll behavior is unchanged.
- Replaced full WebView MHTML archiving with a compact single-part MHTML snapshot of the currently open page's text and title. The compact archive excludes images, scripts, stylesheets, frames, and other separately bundled resources to avoid multi-megabyte files. File size depends on the amount of page text.

## Project identity
- Android app and repository name: InWorking
- Package: `com.inworking.browser`
- Main Android source: `app/src/java/MainActivity.kt`
- Cloudflare Worker: `cloudflare-worker/src/index.js`
- Worker name used in the existing setup: `inworking-bridge`

## Changes in 5.13
- Added a fourth bottom news ticker dedicated to China, Japan, Korea, Taiwan and other East Asian countries, using separate Google News RSS searches in Persian and English and additional international/regional source filters.
- Added a vertical control column at the right edge of the news panel: Next, Previous, then Stop/Play. Next/Previous select and highlight one of the four news rows; Stop/Play controls marquee movement for all four rows.
- Added the East Asia row as an independent Hide target and a sizing target, with persisted visibility and sizing preferences.
- Preserved existing sizing preferences for the original three news bars during the fourth-row migration.

## Changes in 5.12
- Replaced the former bottom-toolbar Copy/Past group with one Hide button.
- Added independent visibility checkboxes for the address/top row, project report/Build row, tabs/navigation row, loading-progress bar, learning/economy ticker, and each of the three blue news bars.
- Visibility choices are applied immediately and saved locally across app restarts.
- Added Show All to restore every manageable section. The bottom toolbar containing Hide and Send is intentionally excluded from the Hide list, so Send remains available and the user can always reopen visibility settings.
- News separators and the news panel height adapt when individual news rows are hidden.

## Changes in 4.9
- Added a dedicated orange learning / market ticker above three equal-height news rows, with Previous, Next, Stop/Play, and search across all ticker content.
- Split news into weather/earthquake/market, politics/world, and health/science/culture rows.
- Added starter driving-sign guidance, Japanese/French/German/Korean vocabulary, and a local-date display in the learning ticker. Market headlines are clearly identified as news headlines, not verified live quotes.

## Changes in 4.8
- ChatGPT Home button beside the upper GO button.
- Downloads button beside the vertical Copy/Past controls; download activity is indicated on Downloads, not Go.
- ChizYab is a separate lightweight in-app browser opened from Cloudflare; the Cloudflare button and InWorking app name are unchanged.
- Horizontal separators in Setup and Cloudflare menus.
- API Name / API Token fields for creating and replacing non-protected Worker Secrets.
- Duplicate creation and updates of missing Secrets are rejected. Protected connection Secrets cannot be modified or deleted from the panel.
- InWorking Protocol 1.0 handshake and capabilities.
- Broader news ticker inputs including Iranian, European, US and Canadian sources, plus China/Japan/Vietnam topics.
- Existing browser, Google-related integration, text assistant, image analysis, file creator, index manager and other tools are retained in source.

## Cloudflare source files
- `cloudflare-worker/deployed-current/index.js` is the exact source uploaded by the user as the currently deployed Worker snapshot.
- `cloudflare-worker/src/index.js` is the maintained app-compatible Worker source, with the additional routes the Android app expects.
- `cloudflare-worker/README_FA.md` explains deployment, secrets, endpoints and safety.

The archive does not deploy anything to Cloudflare. The deployed Worker remains unchanged until the user reviews the maintained source and explicitly replaces/deploys it.

## Free-only and security policy
- Use Cloudflare Workers Free only. No paid fallback, automatic plan upgrade, or automatic billing.
- `APP_ACCESS_TOKEN` is the app-to-Worker authentication secret.
- `CLOUDFLARE_API_TOKEN` and `CLOUDFLARE_ACCOUNT_ID` belong only in Worker settings; never embed the management token in Android or APK.
- Secret values are never returned to the app as readable values and are not sent to Workers AI.
- Meta model terms are not accepted automatically; explicit user acceptance in Cloudflare is required if prompted.

## Build
GitHub Actions is configured for every pushed branch and manual dispatch. It uses JDK 17 and Gradle 8.9 and runs `gradle :app:assembleDebug`. Check the Actions result for the actual build outcome.


## Output naming rule
- Project/repository root folder: `InWorking`
- Deliverable archive filename: `InWorking.zip` (exact case and spelling)
- GitHub Actions workflow path: `.github/workflows/android.yml`
- Do not rename the app, repository, root folder, package ID, or ZIP to a different project name.


## Project status ledger
See `InWorking_Status_v5.15.txt` for implemented items, limitations, and tests still required.


## Version 5.14 - Download filenames
Downloaded files automatically receive a local date/time suffix in the form `_yyyy-MM-dd_HH-mm-ss` before the extension. This applies to standard HTTP/HTTPS downloads, Save As, and Blob/data downloads.


## Version 5.15 - Download timestamp safety
- Kept automatic local date/time suffixes for HTTP/HTTPS, Save As, and Blob/data downloads.
- Added a guard so an already timestamped filename is not timestamped a second time.
- The suffix remains immediately before the original extension, which is preserved.


## InWorking 5.18 — Cloudflare file analysis (Phase 1)

- Cloudflare Answer now lets the user select a local file and sends it to the authenticated Worker endpoint `/v1/files/analyze`.
- Plain-text/code formats and JPG/JPEG, PNG, WEBP are supported for analysis.
- ZIP and TAR archive inventories can be inspected; inner files are not extracted in this phase.
- RAR/7Z and PDF/Office formats are recognized but not unpacked or parsed yet.
- Per-file upload cap: 3.5 MB.
- Complete Worker source is in `cloudflare/index.js`; review and back up the deployed Worker before manual deployment.
- Worker code has not been deployed. Android build/device testing has not been performed.


## InWorking 5.20 — Split screen controls

- Split the screen-control area into two equal side-by-side vertical halves.
- Left half: Full Screen (existing behavior retained).
- Right half: Compact Rows / Normal Rows toggle.
- Compact Rows continues to reduce fixed-height browser rows and controls to approximately half height; tapping again restores their recorded original heights.
- WebView's flexible content area remains excluded from height scaling.
- Updated Android versionName to 5.20 and versionCode to 46.
- No intended changes to Google Identity, Cloudflare authentication/token handling, Worker source, or download engines.


Current UI update: InWorking 5.22 — Cloudflare-related dialogs expand to the maximum usable app-window width and height.
