# راهنمای InWorking

## شناسه‌های ثابت
- نام برنامه و پروژه: `InWorking`
- شناسه اندروید: `com.inworking.browser`
- نام Worker: `inworking-bridge`
- نام مرورگر ابری داخلی: `ChizYab`
- فایل اصلی اندروید: `app/src/main/java/MainActivity.kt`
- فایل اصلی Worker: `cloudflare-worker/src/index.js`

## ساخت اندروید
- JDK 17
- Gradle 8.9
- Android Gradle Plugin 8.7.3
- Kotlin 2.3.0
- گردش ساخت GitHub Actions: `.github/workflows/android.yml`

## اتصال Cloudflare
Worker از اتصال Workers AI با نام دقیق `AI` استفاده می‌کند. حساب باید روی طرح Workers Free باقی بماند. پروژه هیچ ارتقای خودکار، پرداخت خودکار یا مسیر جایگزین پولی ندارد.

مقادیر لازم برای مدیریت حساب:
- `APP_ACCESS_TOKEN` به‌صورت Secret برای احراز هویت برنامه
- `CLOUDFLARE_ACCOUNT_ID` به‌صورت Variable
- `CLOUDFLARE_API_TOKEN` به‌صورت Secret برای API مدیریت Cloudflare

توکن مدیریت باید مجوز Workers Scripts شامل Read و Edit را داشته باشد. برای Replace Index.js مجوز Browser Rendering لازم نیست. مقدار هیچ توکنی را در برنامه اندروید، APK یا فایل ZIP قرار ندهید.

## مدیریت Index.js
- `GET /v1/cloudflare/index?script=inworking-bridge` متن ماژول اصلی Worker را دریافت می‌کند.
- `POST /v1/cloudflare/index` محتوای ماژول اصلی را جایگزین می‌کند.
- Worker فقط نام دقیق `inworking-bridge` را برای این عملیات می‌پذیرد.
- برنامه پیش از انتشار تأیید کاربر می‌گیرد.
- پس از انتشار باید متن دوباره دریافت و با نسخه ارسالی مقایسه شود.

این قابلیت در کد پروژه پیاده‌سازی شده، اما انتشار واقعی روی حساب Cloudflare کاربر هنوز باید آزمایش شود.

## امکانات
برنامه شامل مرورگر و زبانه‌ها، دانلودها، Copy/Past، تنظیمات، بخش Cloudflare، دستیار متنی و تصویری Workers AI، خبرها، Tv_Rd، Build It، File Creator، پیش‌نمایش Video Tool، ورودی View، ChizYab و مدیریت Index.js است. بعضی گردش‌کارهای پیشرفته ویرایش و تدوین ویدئو هنوز کامل نیستند؛ جزئیات در `InWorking_Status.txt` آمده است.
