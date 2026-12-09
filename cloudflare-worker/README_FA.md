# راهنمای فارسی InWorking — بسته پروژه 2.4

## هدف و سیاست هزینه
این پروژه یک مرورگر اندرویدی همراه با پل هوش مصنوعی Cloudflare است. اتصال هوش مصنوعی فقط از Cloudflare Workers AI انجام می‌شود. هیچ OpenAI API، کلید OpenAI، سرویس جایگزین پولی، ارتقای خودکار طرح یا پرداخت خودکار در کد وجود ندارد.

**شرط استفاده رایگان:** حساب Cloudflare باید روی Workers Free باقی بماند. سهمیه و محدودیت‌های جاری را در صفحه رسمی قیمت‌گذاری Cloudflare بررسی کنید؛ پس از مصرف سهمیه رایگان، درخواست‌ها ممکن است تا زمان بازنشانی سهمیه متوقف شوند. پروژه هیچ تلاش خودکاری برای رفتن به طرح Paid انجام نمی‌دهد. از ارتقای طرح یا افزودن روش پرداخت برای این پروژه خودداری کنید.

## مدل‌های ثبت‌شده در کد
- دستیار متنی: `@cf/google/gemma-4-26b-a4b-it`
- تحلیل تصویر: `@cf/meta/llama-3.2-11b-vision-instruct`

فعال‌بودن مدل‌ها و دسترسی حساب باید در آزمون واقعی Cloudflare تأیید شود. مدل Vision ممکن است در اولین استفاده نیازمند پذیرش مجوز Meta باشد.

## فایل‌های اصلی
- برنامه اندروید: `app/src/main/java/MainActivity.kt`
- Worker: `cloudflare-worker/src/index.js`
- تنظیمات Worker: `cloudflare-worker/wrangler.toml`
- گردش ساخت اندروید: `.github/workflows/android.yml`

## وضعیت نسخه Cloudflare
- Worker: `inworking-bridge`
- شناسه نسخه موفق گزارش‌شده از نشست کاربر: `fb494b87`
- فایل مرجع این بسته: `src/index.js` (۵۸۲ خط)
- در آماده‌سازی این بسته Deploy جدیدی انجام نشده و دسترسی زنده به حساب برای استعلام شناسه وجود نداشته است.
- تا وقتی قصد تغییر Worker را ندارید، برای آزمایش ساختار ZIP نیازی به Deploy مجدد نیست.

## راه‌اندازی و تنظیم Cloudflare (فقط در صورت نیاز)
1. در Workers & Pages همان Worker موجود با نام `inworking-bridge` را باز کنید؛ برای آزمایش ZIP، Worker دوم نسازید.
2. فایل `cloudflare-worker/src/index.js` منبع کد Worker است. جایگزینی کد فعال فقط زمانی انجام شود که تغییرات بررسی و تأیید شده باشند.
3. در Settings → Bindings باید Workers AI binding با نام دقیق `AI` تنظیم شده باشد.
4. در Settings → Variables and Secrets یک Secret با نام `APP_ACCESS_TOKEN` قرار می‌گیرد. این رمز اتصال برنامه است.
5. در برنامه، نشانی HTTPS Worker و مقدار `APP_ACCESS_TOKEN` را در Setup وارد و «ذخیره و آزمایش» را اجرا کنید.

### مدیریت اختیاری حساب Cloudflare
برای فهرست Workerها و مدیریت نام Secretها، دو مقدار زیر لازم است:
- Variable: `CLOUDFLARE_ACCOUNT_ID`
- Secret: `CLOUDFLARE_API_TOKEN`

اگر این دو مورد تنظیم نشوند، دستیار متنی و تحلیل تصویر می‌توانند مستقل از پنل مدیریت حساب کار کنند؛ فقط پنل مدیریت حساب غیرفعال می‌ماند. API Token را با حداقل مجوزهای موردنیاز بسازید و فقط به‌صورت Secret در تنظیمات Worker نگه دارید؛ هرگز آن را داخل برنامه یا APK وارد نکنید.

Secretهای اصلی `APP_ACCESS_TOKEN`، `CLOUDFLARE_API_TOKEN` و `CLOUDFLARE_ACCOUNT_ID` از پنل داخل برنامه محافظت شده‌اند و قابل حذف یا تغییر از آن پنل نیستند.

## مسیرهای Worker
- `GET /health` — آزمایش اتصال
- `POST /v1/assistant` — دستیار متنی
- `POST /v1/vision` — تحلیل تصویر
- `GET /v1/cloudflare/workers` — فهرست Workerهای حساب
- `GET /v1/cloudflare/secrets?script=NAME` — نمایش نام Secretها، نه مقدار آن‌ها
- `POST /v1/cloudflare/secrets` — افزودن Secret با تأیید کاربر
- `DELETE /v1/cloudflare/secrets?script=NAME&name=SECRET` — حذف Secret با تأیید کاربر

## مجوز تحلیل تصویر
مدل `@cf/meta/llama-3.2-11b-vision-instruct` ممکن است نیازمند پذیرش مجوز Meta و Acceptable Use Policy باشد. در اولین استفاده، طبق دستورالعمل رسمی Cloudflare مجوز را بپذیرید. این پذیرش در برنامه به‌صورت خودکار انجام نمی‌شود.

## دکمه‌های Cloudflare در برنامه
- `Creat Key` صفحه رسمی ساخت API Token را باز می‌کند.
- `Creat Action` صفحه Workers & Pages را باز می‌کند.
این دکمه‌ها فقط صفحه رسمی را باز می‌کنند و هیچ کلید، Worker، طرح پولی یا پرداختی را خودکار ایجاد نمی‌کنند.

## ساخت اندروید
پروژه برای JDK 17 و Gradle 8.9 در GitHub Actions تنظیم شده است. مقدار `versionName` برنامه اندروید در `app/build.gradle` هنوز 2.3 است؛ این بسته‌بندی مستندات، نسخه برنامه را تغییر نداده است. اجرای واقعی Build باید در GitHub Actions یا محیط دارای Android SDK تأیید شود.

## اتصال GitHub به Cloudflare
اتصال خودکار GitHub به Cloudflare Workers Builds هنوز در این بسته برقرار یا آزمایش نشده است. تا پیش از اتصال و تأیید تنظیمات، Commit به‌تنهایی به معنی Deploy نیست. برای حفظ نسخه موفق فعلی، ابتدا مخزن و تنظیمات Build را جداگانه آماده و بررسی کنید.

## پیوندهای رسمی
- Workers AI pricing: https://developers.cloudflare.com/workers-ai/platform/pricing/
- Gemma 4 model: https://developers.cloudflare.com/workers-ai/models/gemma-4-26b-a4b-it/
- Llama Vision model: https://developers.cloudflare.com/workers-ai/models/llama-3.2-11b-vision-instruct/
