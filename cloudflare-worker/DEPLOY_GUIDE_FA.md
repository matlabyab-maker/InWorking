# راهنمای جایگزینی Worker برای InWorking

## وضعیت ایمن
فایل `deployed-current/index.js` نسخه قبلیِ ثبت‌شده/ارسال‌شده است و دست‌نخورده نگه داشته شده.
فایل `index.js` نسخه پیشنهادی جدید برای Deploy است. فایل `src/index.js` نیز نسخه منبع هماهنگ با آن است.
این بسته به‌تنهایی چیزی را در حساب Cloudflare منتشر نمی‌کند.

## آدرس Worker
در برنامه از این نشانی استفاده کنید:
`https://inworking-bridge.matlabyab.workers.dev`
وجود یا نبودن `/` انتهایی اشکالی ندارد.

## Secretهای موردنیاز
در تنظیمات همان Worker، بخش Variables and Secrets:
- `APP_ACCESS_TOKEN` از نوع Secret: مقدار آن باید دقیقاً همان Token باشد که در صفحه اتصال InWorking وارد می‌کنید.
- `CLOUDFLARE_API_TOKEN` و `CLOUDFLARE_ACCOUNT_ID` فقط برای قابلیت‌های مدیریتی Cloudflare لازم‌اند؛ برای آزمون اتصال پایه ضروری نیستند.

هیچ‌یک از Tokenها را در گفتگو، README عمومی یا کد اندروید قرار ندهید.

## روش جایگزینی
1. ابتدا نسخه فعلی Worker را از داشبورد Cloudflare ذخیره/پشتیبان‌گیری کنید.
2. وارد Worker با نام `inworking-bridge` و بخش Edit code شوید.
3. محتوای کامل `cloudflare-worker/index.js` را جایگزین کد فعلی کنید.
4. Save و Deploy را فقط پس از بازبینی انجام دهید.
5. در Variables and Secrets وجود Secret دقیق `APP_ACCESS_TOKEN` را بررسی کنید.
6. در InWorking همین Worker URL و همان مقدار Token را وارد و «ذخیره و آزمایش» را بزنید.

## تشخیص خطای احراز هویت
نسخه پیشنهادی Worker در مسیر `/health` بین دو وضعیت فرق می‌گذارد:
- `APP_ACCESS_TOKEN_NOT_CONFIGURED`: Secret اصلاً در محیط Worker تنظیم نشده است.
- `APP_ACCESS_TOKEN_MISMATCH`: Token برنامه با Secret تنظیم‌شده مطابقت ندارد.

نسخه قدیمی Worker ممکن است برای هر دو وضعیت فقط `Unauthorized` برگرداند؛ در آن حالت از روی پاسخ قدیمی نمی‌توان فهمید کدام مورد رخ داده است.

## قرارداد ارتباطی
کد اندروید از `/health` و سپس `/v1/protocol` استفاده می‌کند. Worker پیشنهادی هر دو مسیر و مسیرهای قابلیت‌های دیگر را ارائه می‌کند. لازم نیست کد اندروید و Worker متن یکسانی داشته باشند؛ فقط مسیرها، روش HTTP، هدر Authorization، قالب درخواست و پاسخ باید هماهنگ باشند.
