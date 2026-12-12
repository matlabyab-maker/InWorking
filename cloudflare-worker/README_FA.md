# راهنمای Cloudflare برای InWorking 4.8

## فایل‌ها و تفاوت نسخه‌ها
- `deployed-current/index.js`: تصویر دقیق فایل `index.js` که کاربر فرستاده و گفته در Cloudflare قرار دارد؛ این فایل برای سابقه و مقایسه حفظ شده است.
- `src/index.js`: نسخه هماهنگ‌شده با برنامه InWorking 4.8؛ شامل قابلیت‌های فایل ارسالی به‌علاوه مسیرهای لازم برای Last News، مدیریت Index و InWorking Protocol 1.0.
- `index.js`: کپی مستقیم همان نسخه هماهنگ‌شده برای دسترسی ساده‌تر.

هیچ تغییری در حساب Cloudflare از داخل این بسته اعمال نشده است. برای استفاده از قابلیت‌های جدید، کاربر باید پس از بازبینی خودش محتوای `src/index.js` را در Worker جایگزین و Deploy کند.

## راه‌اندازی و اتصال
1. Worker موجود `inworking-bridge` را در Cloudflare باز کنید.
2. در Settings → Bindings، یک Workers AI binding با نام دقیق `AI` داشته باشید.
3. در Settings → Variables and Secrets، یک Secret با نام دقیق `APP_ACCESS_TOKEN` ثبت کنید.
4. اگر مدیریت Workerها، Secretها یا Index لازم است، `CLOUDFLARE_ACCOUNT_ID` را به‌صورت Variable و `CLOUDFLARE_API_TOKEN` را به‌صورت Secret در همان Worker ثبت کنید. توکن مدیریتی باید مجوزهای لازم خواندن و ویرایش Worker/Secret را داشته باشد.
5. در InWorking، نشانی HTTPS Worker و `APP_ACCESS_TOKEN` را در Cloudflare → Settings → Worker Connection ثبت و «ذخیره و آزمایش» کنید.

## امنیت و هزینه
- `APP_ACCESS_TOKEN` فقط برای احراز هویت برنامه با Worker است.
- `CLOUDFLARE_API_TOKEN` فقط داخل تنظیمات Worker نگهداری می‌شود و نباید در برنامه یا APK وارد شود.
- مقادیر Secret در پاسخ‌های Worker نمایش داده نمی‌شوند و برای مدل هوش مصنوعی ارسال نمی‌شوند.
- `APP_ACCESS_TOKEN`، `CLOUDFLARE_API_TOKEN` و `CLOUDFLARE_ACCOUNT_ID` از پنل مدیریت Secret محافظت شده‌اند.
- ایجاد Secret تکراری رد می‌شود؛ به‌روزرسانی Secret موجود عملیات جداگانه است؛ ویرایش Secret ناموجود رد می‌شود.
- Worker مجوز Meta را خودکار قبول نمی‌کند. اگر مدل تصویر درخواست پذیرش مجوز کرد، کاربر باید شخصاً آن را در داشبورد Cloudflare بررسی و تأیید کند.
- سیاست پروژه فقط Workers Free است: هیچ fallback پولی، ارتقای خودکار یا پرداخت خودکار وجود ندارد. پس از اتمام سهمیه رایگان، درخواست‌ها باید متوقف شوند.

## مسیرهای برنامه
- `GET /health` — آزمایش اتصال و نمایش نسخه پروتکل
- `GET /v1/protocol` — معرفی InWorking Protocol 1.0 و قابلیت‌ها
- `POST /v1/assistant` — دستیار متنی
- `POST /v1/vision` — تحلیل تصویر (در صورت نیاز به مجوز مدل، تأیید دستی لازم است)
- `GET /v1/news?category=politics|incidents` — خبرهای RSS
- `GET /v1/cloudflare/workers` — فهرست Workerها
- `GET /v1/cloudflare/secrets?script=NAME` — نام Secretها، بدون مقدار
- `POST /v1/cloudflare/secrets` با `action=create` — افزودن Secret جدید
- `POST /v1/cloudflare/secrets` با `action=update` — جایگزینی مقدار Secret موجود
- `DELETE /v1/cloudflare/secrets?script=NAME&name=SECRET` — حذف Secret پس از تأیید در برنامه
- `GET /v1/cloudflare/index?script=NAME` — دریافت کد Worker
- `POST /v1/cloudflare/index` — جایگزینی و Deploy کد Worker پس از تأیید در برنامه

## ساخت اندروید
Build پروژه از طریق GitHub Actions با JDK 17 و Gradle 8.9 انجام می‌شود. وضعیت Build باید در Actions بررسی شود؛ این بسته به‌تنهایی تأییدکننده Build موفق نیست.
