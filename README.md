# InWorking

Android browser project.

## وضعیت فعلی — InWorking 5.88 (۲۳ دسامبر ۲۰۲۶)

- نسخه برنامه: 5.88؛ versionCode: 109.
- مسیر خبری `/v1/news` به Worker اصلی افزوده شد و خبرها را از Google News RSS دریافت می‌کند.
- خبرهای فاقد تاریخ معتبر، تکراری، قدیمی‌تر از ۴۸ ساعت و دارای تاریخ آینده کنار گذاشته می‌شوند؛ در خطای منبع، خطا گزارش می‌شود و خبر ساختگی نمایش داده نمی‌شود.
- صفحه Downloads اکنون رکوردهای متعلق به برنامه در Android DownloadManager را با فیلترهای All، Active، Completed و Failed نمایش می‌دهد؛ فایل‌های تکمیل‌شده با لمس قابل بازکردن هستند.
- نوارهای آبی خبر به ارتفاع پیش‌فرض ۱۴dp و اندازه متن ۱۳sp تنظیم شدند؛ برای نصب‌های قبلی نیز مهاجرت یک‌باره تنظیمات افزوده شد.
- نوار پیشرفت بارگذاری به ۱۰dp و پیام گزارش شناور به ۳ ثانیه تنظیم شد.
- گزارش‌های قدیمی‌تر از سه نسخه پایانی از ZIP حذف شدند؛ گزارش‌های 5.84، 5.85 و 5.88 حفظ شده‌اند.
- آزمون Node.js برای MyCloudBox و آزمون جدید مسیر اخبار Worker اجرا شد. Build واقعی Android/Gradle و آزمایش APK روی گوشی هنوز در این محیط ممکن نبود؛ Android SDK و Gradle نصب‌شده در دسترس نیستند.

## Configuration
- Application ID / namespace: `com.inworking.browser`
- Version name: `5.88`; version code: `109`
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


## Version 5.43 changes
- Files button now searches specifically for file-oriented attachment actions and excludes Photos/Gallery actions.
- Save Page moved from the upper address row into the bottom Send toolbar.
- Reduced the upper row containing Hide to 33dp (approximately one-third shorter than 50dp).
- Set the report row to 14dp.
- Set all four blue news rows to 14dp with 13sp text and reduced the news frame to remove unused vertical space.
- East Asia ticker now uses Persian-localized Google News RSS queries for several East Asian regions.
- Save Page includes a full-page JPG capture option in addition to HTML, TXT and PDF.
- Earthquake summaries use both the University of Tehran source and the independent USGS global 24-hour GeoJSON feed.
- Existing Google sign-in and Cloudflare Worker/token source files were left unchanged.

Build note: this source update has not been compiled in this environment. Please use the GitHub Actions workflow or an Android/Gradle environment to verify the APK build.


## Version 5.44 - Android system status bar

The Android status bar at the top (clock, mobile signal/SIM and battery icons) is hidden persistently throughout InWorking, including the Downloads activity. The bottom Android navigation bar (Back, Home and Recents) remains visible. The in-app Full Screen button, when used, only toggles the bottom navigation bar and does not restore the top status bar.


## Version 5.45 - Temporary live reports

The permanent report strip under the address row has been removed from the visible layout. Activity, loading, connection, download, build, success and error messages routed through `updateProjectReport` appear immediately in a temporary overlay for 10 seconds and then disappear automatically. A newer event replaces the visible message and restarts the 10-second display period. The existing report history remains accessible by tapping the temporary message.


## Version 5.46 - Keyboard visibility

The main Activity uses Android `adjustResize` so the WebView viewport can shrink above the keyboard instead of being obscured. While the keyboard is visible, the app temporarily hides its lower Text Size/Compact/scroll/Full Screen strip and the learning/news ticker area to reserve space for the ChatGPT composer and the app's Send button. These rows return when the keyboard closes. The focused text input is also scrolled into the visible WebView area.


## Version 5.47 - Send toolbar remains visible with keyboard

Some Android fullscreen windows do not consistently apply `adjustResize`. InWorking now calculates the visible viewport above the IME and explicitly reduces the WebView host height, reserving space for all visible fixed rows. This keeps the bottom toolbar, including Send, immediately above the keyboard. The host returns to its normal weighted height when the keyboard closes.


## Version 5.48 - Files versus Photos

The bottom Files button now prioritizes the website attachment menu's explicit File/Files option. It filters out image-only and camera-capture file inputs so the Files action does not open the Photos flow. If no document/file option is found, the app reports that rather than intentionally selecting an image input. The separate Photos behavior is unchanged.


## Version 5.49 - Send row height

The Send toolbar container is now 64dp high, matching its 64dp buttons exactly. Its sizing default and vertical separators were aligned to 64dp. A one-time settings migration corrects a previously stored 70dp container height on existing installations.


## Version 5.50 - Compact controls remain visible while typing

The control strip containing Text Size, Compact Row, Fine Compact, page scroll and Full Screen remains visible when the Android keyboard opens. Only the learning/news ticker rows are hidden temporarily to make room. The keyboard-aware WebView sizing continues to reserve space for the Send toolbar.


## Version 5.51 - Files picker regression

The Files toolbar action no longer clicks any menu item or anchor whose label contains “Files”. It invokes the site's actual non-image file input directly, avoiding navigation to a link. If the file input is created dynamically, it opens the attachment popover only through a genuine button, then locates the file input. Image-only and camera-capture inputs remain excluded.

## Version 5.56 — MyCloudBox (standalone private cloud inbox)

- Added `mycloudbox/` with a separate Cloudflare Worker, D1 schema, a responsive Persian web app, documented API, optional Wrangler configuration and local tests.
- Open Cloudflare → MyCloudBox in InWorking to configure its HTTPS origin and launch the private box in an Android Custom Tab (or the default browser).
- Supports text, code, HTTP(S) links and small files/images; title/category/description, search, download, delete, copy, and expiring revocable sharing links.
- Uses a dedicated BOX_ACCESS_TOKEN Secret and BOX_DB D1 binding. Never reuse the existing AI or Cloudflare management tokens. The existing `cloudflare/index.js` and Google sign-in were not changed.
- D1-only design; no R2 subscription or paid service added. Local content cap is 50 MiB, 500 items, 1 MiB per file, 64 KiB per text. Keep the Cloudflare account on Workers Free.
- Setup instructions (Persian): `mycloudbox/DEPLOY_FA.md`.
- Verification: Node.js syntax checks and automated API tests against SQLite via a local D1-compatible adapter passed. No live Cloudflare deployment, Android SDK/Gradle build or device test was performed.

- Browser-interaction check: not run; Chromium executable unavailable. Embedded frontend JavaScript syntax validated.

## MyCloudBox 1.1 — Delete / cleanup (InWorking app remains 5.56)

- Added a dedicated Delete | تمیزکاری mode to the private inbox, individual and current-page selection (up to 30 items), count and content size, and a review/confirmation dialog.
- Added authenticated `POST /v1/items/bulk-delete` with explicit validated IDs and a single parameterized DELETE statement (up to 100 IDs for API clients). Only explicitly selected items are deleted, and their share links stop working.
- No automatic data deletion. The content usage meter refreshes after deletion. The database schema, existing BOX_DB binding, BOX_ACCESS_TOKEN, Worker URL, Android application/version, and original AI bridge remain unchanged.
- For an existing MyCloudBox deployment replace only the standalone `mycloudbox/index.js`. No schema migration or APK rebuild is required.
- Local SQL/API tests, including malformed/unauthorized deletion attempts, unchanged unselected data, released content capacity, and the cleanup UI event flow via a lightweight DOM adapter, passed. Live Cloudflare and real-browser/device rendering remain untested.


## InWorking 5.63 update (2026-12-20)
- BACK control clock now displays hours, minutes, and seconds and refreshes once per second while the app is active.
- Temporary white report strip below page progress is 14dp high (matching the progress-track container) and remains visible for four seconds per report. The former top report row stays hidden.
- Cloudflare `Download index.js` remains available: choose a Worker, retrieve its current source through the configured bridge, then save as `<worker>-index.js` using Android's document picker.
- Version: 5.63 / versionCode 84. Build and device verification are still pending.


## InWorking 5.65 (2026-12-22)
- Text Size control strip increased by 3dp; Hide moved into that strip.
- Added a compact live clock/battery box to the control strip.
- Tabs row shortened by 2dp; internal controls resized to fit.
- Save Page filenames now include local date and time for HTML, TXT, PDF and JPG exports.
- Build/device verification remains pending.


## InWorking 5.65 (2026-12-22)
- حذف فاصله‌های ابتدا و انتهای متن خروجی TXT.
- حذف حاشیه و فاصله پیش‌فرض بالا و پایین در خروجی HTML ذخیره‌شده.
- اعمال CSS چاپ بدون حاشیه برای PDF و حفظ تنظیم NO_MARGINS.
- نسخه برنامه: 5.65؛ versionCode: 86.
- Build و آزمون روی دستگاه در این مرحله انجام نشده است.


## نسخه 5.66 (2026-12-22)
- نسخه برنامه: 5.66؛ versionCode: 87.
- کادر ساعت در سمت راست نوار کنترل و جدا از نشانگر کوچک باتری قرار گرفت؛ ساعت تکراری از دکمه BACK حذف شد.
- جلوه ساعتی به چشمک نارنجی متن دکمه‌ها به مدت ۱۰ ثانیه تغییر کرد.
- کلید «عدد تکست» با پنل دو ستونه پیشنهادهای فارسی/فنی برگرفته از فهرست FastKeysWork و موارد تازه درخواستی اضافه شد؛ پیشنهاد منطبق با ابتدای واژه تایپ‌شده برجسته و اسکرول می‌شود.
- وضعیت Build و آزمون دستگاه: انجام نشده.


## نسخه 5.67 (2026-12-22)
- دکمه پیوند ChatGPT از ردیف نوار آدرس به ردیف کنترل‌ها، کنار دکمه Hide منتقل شد. لمس کوتاه همچنان ChatGPT را در WebView باز می‌کند و لمس طولانی Custom Tabs را اجرا می‌کند.
- ارتفاع ردیف نوار آدرس از 33dp به 22dp کاهش یافت (تقریباً یک‌سوم کمتر) و ارتفاع کنترل‌های داخل آن از 32dp به 21dp تنظیم شد.
- نسخه برنامه: 5.67 / versionCode 88.
- Build و آزمایش روی دستگاه هنوز انجام نشده است.


## Version 5.68 changes
- Fixed the Kotlin compilation error in `NumberTextBridge.onText`: `substringAfterLast` does not accept a `Regex`. The final token is now obtained with `split(Regex(...)).lastOrNull().orEmpty()`.
- This is a source-level correction; a full Android Gradle build and device test are still required.


## Version 5.71 changes
- Tightened the complete top address/navigation row to 20dp; Favorites and History buttons match the row height and the redundant divider was removed.
- Increased clock and battery text sizes threefold (9sp to 27sp; 8sp to 24sp) and expanded their horizontal layout weights.
- Limited Text Phrases to the 17 longest multi-word entries and changed its label to English.
- Moved Full Screen beside Text Size and set its width equal to Hide.
- Increased the widths of Hide, the down-arrow control, and ChatGPT.
- Build/device verification is pending.


## Version 5.72 changes
- Full Screen and Hide now use the same width weight (0.95); both are wider than in 5.71.
- ChatGPT button width weight increased from 0.90 to 1.05.
- Down-arrow button width weight increased from 0.70 to 0.85.
- Build and device verification remain pending.


## Version 5.73 changes
- Clock and battery status containers now fill the control-strip height instead of being fixed at 23dp.
- Control-strip height increased from 31dp to 38dp so the requested larger clock and battery text has vertical room.
- Preserved the 5.72 width settings: Full Screen = Hide (0.95), ChatGPT = 1.05, down arrow = 0.85.
- Build and device verification remain pending.


## Version 5.74 changes
- Moved Hide into the row containing the up/down page-scroll arrows.
- Clock and battery remain on that same row, placed at the right of Hide in RTL layout.
- At each local hour boundary, only the clock card blinks briefly; other buttons no longer receive the hourly light show.
- Kept the top-row clock/battery updater independent; the Back control remains at its normal label and behavior.
- Build and device verification remain pending.


## نسخه 5.75 — اصلاح خطای کامپایل Kotlin
- تعریف تکراری تابع `updateBackStatusInfo()` در `app/src/java/MainActivity.kt` حذف شد.
- تعریف اصلی تابع و تمام فراخوانی‌های لازم برای به‌روزرسانی ساعت و باتری حفظ شدند.
- نسخه برنامه به 5.75 و versionCode به 96 ارتقا یافت.
- وضعیت تأیید: بررسی ایستا و سلامت ZIP انجام شد؛ اجرای Build واقعی Gradle و آزمایش روی دستگاه هنوز انجام نشده است.


## تغییرات نسخه 5.76
نام فایل خروجی Save Page در قالب‌های HTML، TXT، PDF و JPG شامل تاریخ و ساعت محلی با الگوی `YYYY-MM-DD_HH-mm-ss` است.


## نسخه 5.77
تغییرات رابط کاربری: ردیف کنترل بالایی 28dp، حذف Text Phrases، باریک‌تر شدن کادرهای ساعت و باتری و تنظیم اندازه نوشته‌ها برای جلوگیری از بیرون‌زدگی.


## اصلاح ردیف بالایی — نسخه 5.88
- ارتفاع کل ردیف بالایی شامل نوار نشانی و دکمه‌های GO، Downloads، Favorites و History دقیقاً ۲۰dp است.
- تنظیم ذخیره‌شده قبلی ۳۳dp با مهاجرت یک‌باره به ۲۰dp تغییر می‌کند؛ گزینه اندازه‌گذاری دستی نیز مقدار پیش‌فرض ۲۰dp دارد.


## اصلاح نسخه 5.88
- رفع خطای کامپایل صفحه Downloads با افزودن import صریح `android.widget.ProgressBar`؛ خطاهای زنجیره‌ای `max` و `progress` ناشی از ناشناخته‌بودن همین نوع برطرف می‌شوند.
- نسخه برنامه: 5.88؛ versionCode: 109.
- آزمون Build واقعی Android در این محیط اجرا نشده است.
