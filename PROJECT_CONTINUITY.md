# InWorking — Project Continuity File

Last updated: 2026-12-20
Current app version: InWorking 5.75 (versionCode 96)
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


## Latest implemented change (5.62)
- Fixed the Files website-button discovery path to recognize an explicit `Files` / `Browse Files` menu item as well as existing attachment controls, while preserving the non-image input filter so Photos remains separate.
- Increased the clock/battery line in the BACK control to 11sp and adjusted its allocated height.
- Centered and enlarged the airplane progress marker (14dp) and progress track (14dp).
- Added visible rounded outlines to Cloudflare dialog buttons, editable fields, and clickable/focusable text options. Shared Cloudflare option windows also apply the outline styling to their dialog action buttons without forcing those option menus to full-screen size.
- Reordered the news area: the economic/learning ticker now appears first, above the broadcaster ticker and all four blue news tickers.
- Removed the old top project-report row from the visible home layout. Reports now appear in a white 10dp strip immediately below the page-loading progress bar for four seconds. Report history remains stored.
- Added the missing `android.view.ViewGroup` import required by the recursive Cloudflare dialog-outline helper.
- App version changed from 5.58 / code 79 to 5.62 / code 83.

## Build and test status for 5.62
- Source edits, version values, and ZIP integrity were checked. Android Gradle/APK build and on-device verification were not available in this environment.
- Files and Document forwarding to the corresponding website controls still needs separate runtime/device investigation. The Files menu discovery was improved, but this is not a claim that the full site-to-Android-to-site attachment flow is verified.


## Latest implemented change (5.63)
- The clock displayed inside the BACK control now includes seconds (`HH:mm:ss`).
- The clock/battery display refreshes every second while the app is resumed and stops refreshing while the app is paused.
- The temporary white report strip beneath the page-loading progress track is now 14dp high, matching the 14dp progress-track container. It continues to show each new report for four seconds. The old top report row remains hidden and is not reintroduced.
- The Cloudflare `Download index.js` action was already present in 5.62 and remains available in Cloudflare Settings and the Cloudflare features/index manager. It selects a Worker, fetches its current complete source through the configured Worker bridge, and opens Android's Save As document picker with `<worker>-index.js` as the suggested filename. No live Worker source was fetched or changed during this project edit.
- App version changed from 5.62 / code 83 to 5.63 / code 84.

## Build and test status for 5.63
- Updated source and version metadata; ZIP structure and archive integrity checked.
- Android Gradle/APK build and on-device verification have not been run in this environment. The reported `ViewGroup` import is present in the source.


## Latest implemented change (5.64 — 2026-12-22)
- Increased the fixed Text Size / control strip height from 28dp to 31dp (+3dp).
- Moved the Hide control out of the upper address row into the fixed Text Size control strip.
- Added a compact bordered clock/battery indicator to the same strip. It uses the existing live status updater and shows HH:mm:ss plus battery percentage.
- Reduced the tabs/navigation row from 40dp to 38dp (-2dp) and resized its internal controls to fit the shorter row.
- Save Page now appends a local date-and-time suffix (`yyyyMMdd_HHmmss`) to every exported format: HTML, TXT, PDF and JPG. The original extension remains at the end.
- App version changed from 5.63 / code 84 to 5.64 / code 85.

## Build and test status for 5.64
- Source edits, requested dimensions, timestamp naming logic, version metadata and ZIP integrity checked.
- Android Gradle/APK build and on-device verification have not been run in this environment. Do not describe this version as APK-build-verified.


نسخه 5.65: فاصله‌های خالی ابتدا و انتهای TXT و حاشیه‌های HTML/PDF در خروجی Save Page حذف/صفر شدند. Build و آزمون دستگاه انجام نشده است.


## آخرین نسخه — 5.66 (2026-12-22)
- ساعت در سمت راست نوار کنترل، جدا از آیکون و درصد باتری؛ متن ساعت از دکمه BACK حذف شد.
- رویداد ساعتی اکنون متن دکمه‌ها را نارنجی چشمک‌زن می‌کند (۱۰ ثانیه) و پس‌زمینه دکمه‌ها را تغییر نمی‌دهد.
- کلید «عدد تکست» کنار Text Size پنل دو ستونه متن‌های FastKeysWork را نشان می‌دهد. پیشنهادها بر اساس طول نزولی مرتب‌اند؛ تطبیق ابتدای واژه در حال تایپ، رنگ نارنجی/زمینه زرد و اسکرول به مرکز ستون دارد. لمس پیشنهاد، آن را در ورودی فعال WebView درج می‌کند.
- نسخه 5.66 / versionCode 87؛ Build و آزمون واقعی دستگاه هنوز لازم است.


## آخرین تغییر — نسخه 5.67 (2026-12-22)
- دکمه ChatGPT از ردیف آدرس برداشته و به ردیف کنترل‌ها کنار Hide منتقل شد؛ رفتار لمس کوتاه و بلند حفظ شد.
- ارتفاع ردیف آدرس از 33dp به 22dp (حدود یک‌سوم کاهش) و ارتفاع دکمه‌های آن از 32dp به 21dp تغییر کرد.
- نسخه 5.67 / versionCode 88؛ Build و تست دستگاه انجام نشده است.


## Latest corrective change (5.68)
- Fixed the Kotlin compile error reported at `MainActivity.kt:1897` in `NumberTextBridge.onText`.
- `substringAfterLast(Regex(...))` was invalid because Kotlin provides `Char` and `String` delimiter overloads, not a `Regex` overload. It now uses `split(Regex(...)).lastOrNull().orEmpty()`.
- Version: 5.68 / versionCode 89.
- Build verification remains pending; run the GitHub Actions Android workflow and inspect the complete result.


## آخرین تغییرات — InWorking 5.71
- ردیف نشانی و کنترل‌های بالایی ۲۰dp؛ Favorites و History هم‌ارتفاع ردیف و جداکننده حذف شد.
- متن ساعت ۲۷sp و باتری ۲۴sp شد و وزن افقی آن‌ها افزایش یافت.
- Text Phrases شامل ۱۷ عبارت چندواژه‌ای بلندتر است.
- Full Screen کنار Text Size قرار گرفت و عرض آن برابر Hide است.
- عرض Hide، فلش پایین و ChatGPT افزایش یافت.
- Build و آزمایش دستگاه در انتظار انجام است.


## Latest UI update (5.72)
- Full Screen and Hide are equal width (weight 0.95).
- Hide, ChatGPT, and the down-arrow buttons are wider.
- Build verification remains pending.


## Latest UI update (5.73)
- Clock and battery fields fill the control-strip height.
- Control strip height is 38dp to support the larger status text.
- Full Screen and Hide remain equal width; ChatGPT and down arrow remain widened.
- Build verification remains pending.


## Latest UI update (5.74)
- Hide is now in the up/down arrow row.
- Clock and battery are positioned to the right of Hide in RTL layout.
- Only the clock card blinks briefly at the top of each local hour; the other buttons no longer animate.
- Back remains at its normal label and behavior; top-row clock/battery remain active.
- Build verification remains pending.


## آخرین اصلاح — نسخه 5.75
- خطای Kotlin ناشی از تعریف دوباره `updateBackStatusInfo()` برطرف شد.
- فقط یک تعریف تابع باقی است؛ پیاده‌سازی اصلی و فراخوانی‌های لازم حفظ شده‌اند.
- ساعت و باتری همچنان در ردیف کنترل مستقل به‌روزرسانی می‌شوند.
- نسخه: 5.75؛ versionCode: 96.
- Build واقعی و آزمایش روی دستگاه: در انتظار اجرا.


## آخرین تغییر — InWorking 5.76
در Save Page، تاریخ و ساعت محلی به نام فایل خروجی اضافه شد. الگوی نام فایل `عنوان_YYYY-MM-DD_HH-mm-ss.پسوند` است و برای HTML، TXT، PDF و JPG استفاده می‌شود. نسخه برنامه 5.76 و versionCode برابر 97 است. بررسی ساختاری ZIP انجام شده؛ Build واقعی Gradle هنوز تأیید نشده است.


## آخرین کار — نسخه 5.77
از نسخه 5.76 ادامه داده شد. ردیف کنترل‌های بالایی 28dp شد، دکمه Text Phrases حذف شد، حاشیه‌های افقی کادر ساعت و باتری افزایش یافت تا عرض هرکدام 4dp کمتر شود، و اندازه متن ساعت/باتری برای جلوگیری از خروج از کادر کاهش یافت. Build واقعی هنوز باید در GitHub Actions اجرا و تأیید شود.


## تغییرات نسخه 5.78 (۲۳ دسامبر ۲۰۲۶)
- فاصله و حاشیه داخلی دکمه‌های ردیف نشانی (GO، Downloads، Favorites و History) حذف/کاهش داده شد تا دکمه‌ها فضای خالی دو طرف نداشته باشند.
- ارتفاع نوار کنترل‌های شامل فلش‌های پیمایش از 28dp به 32dp افزایش یافت؛ رفتار دکمه‌ها بدون تغییر باقی ماند.
- چهار نشانک پیش‌فرض ChatGPT، GitHub، Internet Archive و Cloudflare در اولین اجرا/به‌روزرسانی به فهرست نشانک‌ها افزوده می‌شوند؛ نشانک‌های قبلی کاربر حفظ می‌شوند و موارد تکراری اضافه نمی‌شوند.
- نمایش باتری از نماد بلوکی به نماد ترسیمی باتری قلمی با درصد شارژ تغییر کرد.
- آیکون موجود برنامه بررسی شد: فایل‌های mipmap در تمام چگالی‌ها تمام‌صفحه و بدون ناحیه شفاف هستند؛ بنابراین برای این نسخه بازطراحی یا برش مخرب انجام نشد.
- نسخه برنامه: 5.78؛ versionCode: 99.
- وضعیت آزمون: بررسی ایستای تغییرات و سلامت ZIP انجام شد؛ Build واقعی Gradle و آزمون روی دستگاه در این محیط تأیید نشده است.

## آخرین تغییر — InWorking 5.83 (versionCode 104)
- نماد باتری عمودی شد؛ قطب در بالا و پرشدن سطح شارژ از پایین به بالا است.
- به پنجره Compact Row فرمان‌های «انتخاب همه» و «عدم انتخاب همه» افزوده شد.
- به پنجره Hide نیز فرمان‌های «انتخاب همه» و «عدم انتخاب همه» افزوده شد.
- مورد مهم در انتظار: ارتفاع کادر ردیف اول بالای صفحه باید دقیقاً هم‌اندازه دکمه‌هایش شود؛ در نسخه 5.83 هنوز اعمال نشده است.
- ZIP بررسی شده است؛ Gradle Wrapper اجرایی در بسته موجود نیست و Build واقعی اجرا نشده است.


## آخرین اصلاحات — InWorking 5.84 (۲۳ دسامبر ۲۰۲۶)
- عرض کادر تیره باتری کمی افزایش یافت؛ وزن افقی آن از 0.52 به 0.62 تغییر کرد.
- کادر ساعت باریک‌تر شد (وزن 1.55 به 1.20) و اندازه متن ساعت از 17sp به 12sp کاهش یافت.
- اندازه متن دکمه‌های نوار کنترل/فلش‌ها و ردیف پایین دو برابر شد. سازوکار اندازه‌گذاری خودکار دکمه‌ها برای جاگرفتن متن در عرض موجود حفظ شده است؛ در صورت کمبود فضا ممکن است اندازه نهایی متن برای جلوگیری از بریدگی کمتر از دو برابر شود.
- نوار نشانی به ارتفاع ثابت 20dp تنظیم شد که با ارتفاع دکمه History برابر است. حداقل ارتفاع و فاصله داخلی عمودی EditText حذف و پس‌زمینه پیش‌فرض دارای inset با پس‌زمینه تخت جایگزین شد تا فضای خالی عمودی واقعی حذف شود.
- نسخه برنامه: 5.84؛ versionCode: 105.
- ZIP و تغییرات متنی بررسی شده‌اند. Build واقعی Gradle و آزمایش روی دستگاه هنوز انجام نشده است.


## قابلیت تازه — InWorking 5.85 (۲۳ دسامبر ۲۰۲۶)
- به پنجره Save Page گزینه Excel (.xlsx) افزوده شد.
- با انتخاب Excel، متن‌های موجود در کلیپ‌بورد Android خوانده می‌شوند؛ هر خط یک ردیف جدول است و جداکننده‌های Tab ستون‌های جدا می‌سازند.
- فایل به‌صورت واقعی OOXML/XLSX و بدون افزودن وابستگی خارجی ساخته می‌شود؛ سایر گزینه‌های HTML/TXT/PDF/JPG دست‌نخورده مانده‌اند.
- در نبود متن کپی‌شده، ذخیره Excel با پیام راهنما متوقف می‌شود.
- نسخه برنامه: 5.85؛ versionCode: 106.
- سورس و ZIP بررسی شده‌اند؛ Build واقعی Gradle و آزمون بازشدن فایل در Excel/LibreOffice هنوز اجرا نشده است.


## آخرین بازبینی و تکمیل — InWorking 5.86 (۲۳ دسامبر ۲۰۲۶)
- نسخه برنامه: 5.86؛ versionCode: 107.
- تکمیل مسیر خبری `/v1/news` در Worker اصلی با دریافت واقعی Google News RSS برای دسته‌های politics و incidents.
- خبرهای قدیمی‌تر از ۴۸ ساعت، فاقد تاریخ معتبر، تکراری و دارای تاریخ آینده فیلتر می‌شوند؛ خطای منبع به برنامه بازگردانده می‌شود و محتوای ساختگی تولید نمی‌شود.
- صفحه Downloads به Android DownloadManager متصل شد: نمایش دانلودهای متعلق به برنامه، وضعیت و حجم، پیشرفت دانلودهای فعال، فیلتر All/Active/Completed/Failed و بازکردن فایل‌های تکمیل‌شده.
- چهار نوار آبی خبر به ارتفاع پیش‌فرض ۱۴dp و متن ۱۳sp تنظیم شدند؛ مهاجرت یک‌باره برای اصلاح تنظیمات ذخیره‌شده نسخه‌های قبلی افزوده شد.
- ارتفاع نوار پیشرفت صفحه ۱۰dp و زمان نمایش گزارش شناور ۳ ثانیه شد.
- فایل‌های گزارش نسخه‌های قدیمی حذف شدند؛ فقط گزارش‌های 5.84، 5.85 و 5.86 در بسته باقی مانده‌اند.
- آزمون‌های Node.js مربوط به MyCloudBox: ۸ مورد موفق؛ آزمون‌های مسیر خبری Worker: ۲ مورد موفق.
- سلامت ZIP و بررسی ایستای سورس انجام شد. Build واقعی Gradle و نصب/آزمایش APK روی گوشی هنوز انجام نشده است؛ در محیط بررسی Android SDK و Gradle در دسترس نبودند.
- محدودیت: صفحه Downloads رکوردهای Android DownloadManager متعلق به برنامه را نشان می‌دهد؛ فایل‌های ذخیره‌شده از مسیر SAF/Save As یا Blob ممکن است در فهرست داخلی Android DownloadManager ثبت نشده باشند.


## آخرین تغییر — 5.87
ارتفاع کامل ردیف بالایی (نوار نشانی و دکمه Downloads و سایر دکمه‌های آن) دقیقاً ۲۰dp شد. مهاجرت یک‌باره مقدار ذخیره‌شده قدیمی ۳۳dp را به ۲۰dp بازنویسی می‌کند.


## رفع خطای کامپایل — InWorking 5.88 (۲۳ دسامبر ۲۰۲۶)
- خطای `Unresolved reference: ProgressBar` در `DownloadActivity.kt` با افزودن `import android.widget.ProgressBar` رفع شد.
- خطاهای `max()`، انتساب `max` و `progress` در همان عبارت، پیامد حل‌نشدن نوع `ProgressBar` بودند؛ کد تنظیم نوار پیشرفت بدون تغییر رفتاری حفظ شد.
- نسخه برنامه: 5.88؛ versionCode: 109.
- Build واقعی Gradle/Android در این محیط اجرا نشده است؛ نتیجه Build باید در GitHub Actions بررسی شود.

## آخرین تغییر — نسخه 5.89
- ساعت: 14sp (بزرگ‌تر از نسخه قبل).
- درصد باتری: 12sp (کمی کوچک‌تر).
- ردیف بالایی شامل نوار نشانی و دکمه Downloads: دقیقاً 23dp.
- versionCode: 110.
- Build اندروید در این محیط اجرا/تأیید نشده است؛ پس از Push، نتیجه GitHub Actions باید بررسی شود.
