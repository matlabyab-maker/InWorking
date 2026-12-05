# پل هوشمند InWorking — نسخه اولیه

این Worker یک پل امن میان برنامه Android و OpenAI Responses API است. در این مرحله فقط تحلیل و جست‌وجوی وب انجام می‌دهد؛ هیچ دسترسی برای تغییر فایل یا مخزن GitHub ندارد.

## پیش‌نیازها

- حساب Cloudflare با امکان ساخت Workers
- کلید API از OpenAI Platform و اعتبار/پرداخت فعال API (اشتراک ChatGPT به‌تنهایی اعتبار API نیست)
- یک مقدار تصادفی طولانی برای APP_ACCESS_TOKEN

## استقرار از داشبورد Cloudflare

1. وارد Workers & Pages شوید و یک Worker با نام `inworking-ai-bridge` بسازید.
2. محتوای فایل `src/index.js` را در ویرایشگر Worker قرار دهید و Deploy کنید.
3. در Settings → Variables and Secrets دو مقدار از نوع **Secret** بسازید:
   - `OPENAI_API_KEY`: کلید API حساب OpenAI
   - `APP_ACCESS_TOKEN`: یک رمز تصادفی طولانی که خودتان تولید می‌کنید؛ همین مقدار را بعداً در تنظیمات InWorking وارد کنید.
4. در بخش Variables یک متغیر متنی به نام `OPENAI_MODEL` با مقدار `gpt-6.2-astra` بسازید. اگر این مدل در حساب API شما در دسترس نبود، نام مدل مجاز حساب خود را قرار دهید.
5. پس از تغییر Secrets/Variables، Worker را Deploy کنید.
6. نشانی Worker که معمولاً به شکل `https://inworking-ai-bridge.<subdomain>.workers.dev` است، همراه APP_ACCESS_TOKEN در Setup برنامه وارد کنید.

## استقرار با Wrangler (اختیاری)

در پوشه `cloudflare-worker` اجرا کنید:

`npx wrangler deploy`

سپس Secrets را جداگانه ثبت کنید؛ مقدار واقعی هیچ‌کدام را در فایل‌های پروژه یا GitHub قرار ندهید:

`npx wrangler secret put OPENAI_API_KEY`

`npx wrangler secret put APP_ACCESS_TOKEN`

## مسیرهای API

- `GET /health` — آزمایش اتصال و احراز هویت
- `POST /v1/assistant` — تحلیل درخواست فارسی و استفاده از جست‌وجوی وب در صورت نیاز

درخواست POST دارای JSON با فیلد `message` است و باید هدر `Authorization: Bearer <APP_ACCESS_TOKEN>` داشته باشد.

## امنیت و محدودیت‌های این نسخه

- کلید OpenAI فقط در Cloudflare Secret نگهداری می‌شود و به APK ارسال نمی‌شود.
- APP_ACCESS_TOKEN در برنامه فقط در حافظه نشست نگهداری می‌شود؛ پس از بستن برنامه باید دوباره وارد شود.
- از این پل عمومی/بدون احراز هویت استفاده نکنید و APP_ACCESS_TOKEN را با کسی به اشتراک نگذارید.
- این نسخه به GitHub اجازه نوشتن، Commit، Push یا تغییر فایل نمی‌دهد.
- برای مرحله بعد باید احراز هویت قوی‌تر/اختصاصی دستگاه، محدودیت نرخ، اتصال GitHub با حداقل مجوز، گردش تأیید کاربر و ثبت رویدادهای بدون اطلاعات محرمانه اضافه شود.
- جست‌وجوی وب از ابزار وب OpenAI استفاده می‌کند؛ منابعی که مدل در پاسخ برمی‌گرداند به برنامه نمایش داده می‌شوند.
