# InWorking 3.5 — Android Browser + Cloudflare Workers AI

This release preserves the existing Android browser source and synchronizes the Cloudflare Worker bridge with the consolidated `index.js`.

## Android
- Package: `com.inworking.browser`
- Main source: `app/src/main/java/MainActivity.kt`
- Build environment: JDK 17, Gradle 8.9, Android Gradle Plugin 8.7.3, Kotlin 2.3.0

## Cloudflare Worker
- Worker name: `inworking-bridge`
- Entry point: `cloudflare-worker/src/index.js`
- AI binding: `AI`
- Text model: `@cf/google/gemma-4-26b-a4b-it`
- Vision model: `@cf/meta/llama-3.2-11b-vision-instruct`

## Free-only policy
Use only the Cloudflare Workers Free plan. Workers AI has a daily free allocation; when the Free allowance is exhausted, requests should fail until reset. This project has no paid fallback, no automatic plan upgrade, and no automatic payment logic. Do not upgrade the account or add a paid billing method for this project.

Optional account-management functions require `CLOUDFLARE_ACCOUNT_ID` and the `CLOUDFLARE_API_TOKEN` Secret on the Worker. The token must never be embedded in the Android app.

See `cloudflare-worker/README_FA.md` for setup instructions.

## Web Finder (v2.6)
Open Setup → Web Finder to search the public web for file links by topic and format. Common formats and a custom extension are supported. Results can be opened or copied. If the search engine returns no extractable links, InWorking displays a search report and offers a Google fallback. Search results are not verified as safe or guaranteed direct downloads.


## Games Online (v2.7)
- Added Games Online under Setup.
- Search for online games by name and open selected results in the browser; if search extraction fails, show a report and a full-search fallback.
- Includes a local Tic-Tac-Toe duel against an unbeatable minimax opponent.
- Game creator can send the user's specification to the configured Cloudflare Worker `/v1/assistant` and request a self-contained HTML5 game. If the Worker session is unavailable or generation fails, it can save a simple local prototype instead.
- HTML games can be saved with Android's document picker and run in a browser/WebView.
- APK generation is not included yet: a real APK requires an Android wrapper project and a Gradle build pipeline (for example GitHub Actions). The app explicitly explains this rather than labeling HTML as APK.


## Last News (v2.8)
- Setup now opens a Cloudflare hub with Last News and Worker/Secret management.
- Last News displays two independent rows: Politics (سیاسی) and Incidents (حوادث).
- The Android app calls the authenticated Worker endpoint `/v1/news?category=politics|incidents`; the Worker fetches public Google News RSS, parses headlines, source names, publication dates, and article URLs.
- Tap a headline to open its source in the browser. Refresh requests both categories through the Worker.
- This uses public RSS and the existing APP_ACCESS_TOKEN only; no new Cloudflare token, paid API, or account permission is required.
- News availability and freshness depend on the upstream RSS provider and network access; the app reports errors rather than fabricating headlines.


## Build It — v2.9

The Cloudflare hub includes **Build It**. Enter a tool name or description (for example, calculator, unit converter, timer, or notes). InWorking sends the request to the existing authenticated `/v1/assistant` Worker endpoint, asks Workers AI for a self-contained offline HTML tool, and opens the result in an interactive Android WebView panel. The panel also offers copying the generated HTML source. It reuses the existing Worker URL, `APP_ACCESS_TOKEN`, and `AI` binding; no additional token, permission, paid API, or Worker endpoint is introduced. Generated tools are transient in this version and are not yet saved to a library.


## Version 3.0 — Tv_Rd TV & Radio
- Added `Tv_Rd | TV & Radio` inside the existing Cloudflare hub, alongside Last News and Build It.
- Enter a station name to search the web, or enter a direct media stream URL to play it in the app.
- Includes play/pause, stop, and ±15 second seek controls where the media source supports seeking.
- Direct non-HLS streams can be recorded to `Downloads/InWorking`, replayed with Play Recording, and finalized with Save / Stop.
- A station name search only displays search results; it does not automatically identify or play an authorized stream.


## Decrease Internet — v3.1
- Added a persistent Setup checkbox named **Decrease Internet**.
- When enabled, browser pages use cache-first loading (`LOAD_CACHE_ELSE_NETWORK`) where cached resources are available, automatic network images are blocked, and media playback requires a user gesture.
- Automatic GitHub build-status polling is reduced from every 1 minute to every 5 minutes; automatic news refresh is reduced from every 30 minutes to every 2 hours. User-triggered refreshes and requests remain available.
- The setting applies to existing browser tabs and the Tv_Rd station-search WebView.
- This is a practical data-saving mode, not a guaranteed data cap. Pages may show cached/older content and images remain hidden until the setting is disabled. Live TV/radio streaming and recording still consume data according to the stream bitrate; the app cannot force a lower bitrate when the provider does not offer quality choices.
- No Cloudflare Worker update, new token, permission, paid API, or billing path is required.


## Decrease Internet Meter — v3.2
- The Decrease Internet dialog now includes a compact live meter showing this app's measured network traffic in the current rolling interval (up to one minute).
- While Decrease Internet is off, the app records a rolling baseline of normal one-minute traffic. When the option is on, it compares current measured traffic against that baseline and displays an explicitly labeled estimated reduction.
- The estimate is not a direct measurement of bytes that would otherwise have been transferred; it is a comparison with the app's previously observed normal-use average. A baseline must first be collected while the option is off. Android may report traffic counters as unavailable on some devices.


## Cloudflare Hub — v3.4
- All Cloudflare-related controls are now grouped under the single `Cloudflare` entry in Setup.
- The Cloudflare hub has two sections: `Settings` (Worker connection/request, Worker & Secrets management, and Sct connection check) and `Features` (Last News, Tv_Rd, Build It, and AI Assistant/Image Analysis).
- The standalone Sct button was removed from the browser toolbar so Cloudflare actions are accessed through the Cloudflare hub.
- No Worker endpoint, token, permission, paid service, or billing configuration was added or changed.

## Cloudflare Index Manager (new)

The Cloudflare Features menu now includes **Last Index / Replace Index**. It lists account Workers, downloads the current main JavaScript module through the configured bridge, and lets the user save it using Android's document picker (including cloud-storage providers exposed by Android). Replace Index opens the Android document picker, asks for explicit Deploy confirmation, then updates only the Worker script content through Cloudflare's content endpoint so existing Worker settings and bindings are retained. The result dialog shows a blinking green success indicator or blinking red failure indicator with the returned reason.

**Cloudflare permission requirement:** the bridge Worker must have `CLOUDFLARE_ACCOUNT_ID` and `CLOUDFLARE_API_TOKEN` configured. The token needs Workers Scripts Read for Last Index and Workers Scripts Write for Replace/Deploy. A read-only token cannot deploy. The app's `APP_ACCESS_TOKEN` must already be configured in the app session. Deploy is not claimed successful unless Cloudflare returns a successful API response.


## Cloudflare Index Editor — v3.5
- Added **Index Editor** beside Last Index and Replace Index in the selected Worker actions.
- The editor fetches the current complete main module from Cloudflare and displays it in an editable, monospaced text area.
- **Copy** copies the complete editor contents to the Android clipboard.
- **Save** stores a local draft per Worker on the device; it does not publish code.
- **Deploy** asks for confirmation, then sends the editor contents through the existing authenticated bridge endpoint. A successful result is shown only after Cloudflare confirms the update; on failure the reason is displayed and the local draft is retained.
- Existing Worker settings and bindings are preserved because the bridge updates script content only. The bridge token must have Workers Scripts Read and Write permissions for the respective operations.

## Cloudflare داخل Setup
تمام تنظیمات و امکانات Cloudflare از مسیر `Setup` → `Cloudflare | تنظیمات و امکانات` باز می‌شوند. درون دکمه اصلی Cloudflare، امکانات در دو بخش مرتب شده‌اند:
- **Settings:** اتصال Worker، مدیریت Worker و Secretها، و بررسی یک‌دقیقه‌ای Sct.
- **Features:** آخرین اخبار، Tv_Rd، Build It، دستیار و تحلیل تصویر، و مدیریت Last Index / Replace Index / Index Editor.
دکمه مستقل Cloudflare در نوار اصلی مرورگر اضافه نشده است؛ ورودی اصلی آن در Setup قرار دارد.


## UI update (v3.6)
- Moved the Downloads control from the top address row to the bottom toolbar, immediately beside the Copy/Past control group.
- Replaced the separate Copy and Past buttons with a vertical two-button group, matching the stacked Text Size / Full Screen control style.
- Preserved the existing Copy, Paste, and Downloads actions, including the Downloads activity indicator.


## Sender (Google Drive) — v4.0

The Cloudflare Features menu includes Sender. It uses the Android system document picker and Google Identity Authorization (Drive `drive.file` scope), then uploads selected files or a selected folder tree to the signed-in user’s Google Drive using Drive API v3 resumable sessions. Up to three file uploads run concurrently. Before use, enable Google Drive API in Google Cloud, configure the OAuth consent screen, and register an Android OAuth client for package `com.inworking.browser` with the SHA-1 certificate fingerprint of the installed build. No broad Android storage permission is requested.
