const JSON_HEADERS = {
  "content-type": "application/json; charset=utf-8",
  "cache-control": "no-store",
  "access-control-allow-origin": "*",
  "access-control-allow-methods": "GET, POST, DELETE, OPTIONS",
  "access-control-allow-headers": "Authorization, Content-Type"
};

const TEXT_MODEL = "@cf/google/gemma-4-26b-a4b-it";
const VISION_MODEL = "@cf/meta/llama-3.2-11b-vision-instruct";

const PROTECTED_SECRET_NAMES = new Set([
  "APP_ACCESS_TOKEN",
  "CLOUDFLARE_API_TOKEN",
  "CLOUDFLARE_ACCOUNT_ID"
]);

function json(data, status = 200) {
  return new Response(JSON.stringify(data), {
    status,
    headers: JSON_HEADERS
  });
}

function safeEqual(a, b) {
  if (
    typeof a !== "string" ||
    typeof b !== "string" ||
    !a ||
    a.length !== b.length
  ) {
    return false;
  }

  let difference = 0;

  for (let i = 0; i < a.length; i++) {
    difference |= a.charCodeAt(i) ^ b.charCodeAt(i);
  }

  return difference === 0;
}

function bearer(request) {
  const header = request.headers.get("Authorization") || "";
  const match = header.match(/^Bearer\s+(.+)$/i);

  return match ? match[1].trim() : "";
}

async function readJson(request, maxBytes = 5500000) {
  const raw = await request.text();

  if (new TextEncoder().encode(raw).byteLength > maxBytes) {
    throw new Error("REQUEST_TOO_LARGE");
  }

  try {
    return JSON.parse(raw);
  } catch {
    throw new Error("INVALID_JSON");
  }
}

function resultText(result) {
  if (typeof result === "string") return result.trim();

  if (typeof result?.response === "string") {
    return result.response.trim();
  }

  if (typeof result?.result?.response === "string") {
    return result.result.response.trim();
  }

  if (typeof result?.output_text === "string") {
    return result.output_text.trim();
  }

  const choice = result?.choices?.[0];

  if (typeof choice?.message?.content === "string") {
    return choice.message.content.trim();
  }

  if (typeof choice?.text === "string") {
    return choice.text.trim();
  }

  return "";
}

function systemInstructions() {
  return [
    "You are the InWorking assistant running on Cloudflare Workers AI.",
    "Answer in Persian unless the user explicitly requests another language.",
    "Help with Android, Kotlin, Gradle, GitHub Actions, browser design, Cloudflare and software troubleshooting.",
    "Be accurate and practical for a non-programmer.",
    "Clearly distinguish verified facts from assumptions.",
    "Never claim to have edited, built, deployed, uploaded, or tested anything unless it actually happened.",
    "When providing code, include the correct file path and complete replacement instructions.",
    "Prefer free services. Never recommend enabling paid services or automatic billing without the user's explicit request."
  ].join(" ");
}

function cloudflareApiErrorMessage(data, status) {
  const message = data?.errors?.[0]?.message;

  return typeof message === "string" && message
    ? message
    : `Cloudflare API request failed (HTTP ${status}).`;
}


async function acceptMetaVisionTerms(env) {
  const accountId = env.CLOUDFLARE_ACCOUNT_ID;
  const apiToken = env.CLOUDFLARE_API_TOKEN;

  if (!accountId || !apiToken) {
    throw new Error(
      "برای پذیرش مجوز Meta، مقدارهای CLOUDFLARE_ACCOUNT_ID و CLOUDFLARE_API_TOKEN باید در Worker ثبت شوند."
    );
  }

  const response = await fetch(
    `https://api.cloudflare.com/client/v4/accounts/${encodeURIComponent(accountId)}/ai/run/${VISION_MODEL}`,
    {
      method: "POST",
      headers: {
        "Authorization": `Bearer ${apiToken}`,
        "Content-Type": "application/json"
      },
      body: JSON.stringify({ prompt: "agree" })
    }
  );

  let data;

  try {
    data = await response.json();
  } catch {
    throw new Error("پاسخ پذیرش مجوز Meta از Cloudflare قابل خواندن نبود.");
  }

  if (!response.ok || data?.success === false) {
    const detail = data?.errors?.[0]?.message || `HTTP ${response.status}`;
    throw new Error(`پذیرش مجوز Meta انجام نشد: ${detail}`);
  }

  return data;
}

async function cloudflareApi(env, path, options = {}) {
  if (
    !env.CLOUDFLARE_API_TOKEN ||
    !env.CLOUDFLARE_ACCOUNT_ID ||
    env.CLOUDFLARE_ACCOUNT_ID ===
      "PUT_YOUR_CLOUDFLARE_ACCOUNT_ID_HERE"
  ) {
    return {
      ok: false,
      status: 503,
      data: {
        errors: [{
          message:
            "مدیریت حساب فعال نیست. برای این قابلیت‌ها باید CLOUDFLARE_ACCOUNT_ID و Secret اختیاری CLOUDFLARE_API_TOKEN تنظیم شوند. گفت‌وگو و تحلیل تصویر به این دو مورد نیاز ندارند."
        }]
      }
    };
  }

  const response = await fetch(
    `https://api.cloudflare.com/client/v4${path}`,
    {
      ...options,
      headers: {
        "Authorization": `Bearer ${env.CLOUDFLARE_API_TOKEN}`,
        ...(options.body
          ? { "Content-Type": "application/json" }
          : {}),
        ...(options.headers || {})
      }
    }
  );

  let data;

  try {
    data = await response.json();
  } catch {
    data = {
      errors: [{
        message: "Cloudflare returned an unreadable response."
      }]
    };
  }

  return {
    ok: response.ok && data.success !== false,
    status: response.status,
    data
  };
}


function decodeNewsXml(value) {
  return String(value || "")
    .replace(/<!\[CDATA\[([\s\S]*?)\]\]>/g, "$1")
    .replace(/&#x([0-9a-f]+);/gi, (_, hex) => {
      const code = Number.parseInt(hex, 16);
      try { return Number.isFinite(code) ? String.fromCodePoint(code) : ""; }
      catch { return ""; }
    })
    .replace(/&#(\d+);/g, (_, dec) => {
      const code = Number.parseInt(dec, 10);
      try { return Number.isFinite(code) ? String.fromCodePoint(code) : ""; }
      catch { return ""; }
    })
    .replace(/&(amp|lt|gt|quot|apos);/g, (_, name) => ({
      amp: "&", lt: "<", gt: ">", quot: '"', apos: "'"
    })[name])
    .trim();
}

function newsTag(block, tag) {
  const match = block.match(new RegExp(`<${tag}(?:\\s[^>]*)?>([\\s\\S]*?)<\\/${tag}>`, "i"));
  return match ? decodeNewsXml(match[1]) : "";
}

async function fetchLatestNews(category) {
  const queries = {
    politics: "(ایران OR سیاست ایران OR خاورمیانه OR جهان) when:2d",
    incidents: "(حوادث ایران OR تصادف OR آتش‌سوزی OR زلزله OR سیل) when:2d"
  };
  const query = queries[category];
  if (!query) return { ok: false, error: "دسته خبری معتبر نیست." };

  const feedUrl = `https://news.google.com/rss/search?q=${encodeURIComponent(query)}&hl=fa&gl=IR&ceid=IR:fa`;
  const response = await fetch(feedUrl, {
    headers: {
      "accept": "application/rss+xml, application/xml, text/xml",
      "user-agent": "InWorking-News/1.0"
    },
    signal: AbortSignal.timeout(9000)
  });

  if (!response.ok) {
    throw new Error(`منبع RSS با کد HTTP ${response.status} پاسخ داد.`);
  }

  const xml = await response.text();
  if (!xml || xml.length > 1_500_000) {
    throw new Error("پاسخ RSS خالی یا بزرگ‌تر از حد مجاز است.");
  }

  const now = Date.now();
  const minimumTime = now - 48 * 60 * 60 * 1000;
  const articles = [];
  const seen = new Set();
  const itemPattern = /<item(?:\s[^>]*)?>([\s\S]*?)<\/item>/gi;
  let match;

  while ((match = itemPattern.exec(xml)) && articles.length < 30) {
    const item = match[1];
    const title = newsTag(item, "title");
    const link = newsTag(item, "link");
    const published = newsTag(item, "pubDate");
    const publishedAt = Date.parse(published);

    // Reject missing, malformed, older-than-48h, and future-dated entries.
    if (!title || !/^https?:\/\//i.test(link) ||
        !Number.isFinite(publishedAt) ||
        publishedAt < minimumTime || publishedAt > now + 60 * 60 * 1000) {
      continue;
    }

    const normalizedTitle = title.toLocaleLowerCase("fa").replace(/[\s\p{P}]+/gu, " ").trim();
    const identity = normalizedTitle || link;
    if (seen.has(identity)) continue;
    seen.add(identity);

    const source = newsTag(item, "source") ||
      (() => { try { return new URL(link).hostname.replace(/^www\\./, ""); } catch { return "منبع نامشخص"; } })();

    articles.push({
      title,
      url: link,
      source,
      published: new Date(publishedAt).toISOString()
    });
  }

  articles.sort((a, b) => Date.parse(b.published) - Date.parse(a.published));
  return {
    ok: true,
    category,
    articles: articles.slice(0, 15),
    count: Math.min(articles.length, 15),
    source: "Google News RSS",
    freshnessHours: 48,
    checkedAt: new Date(now).toISOString()
  };
}

function apiError(api) {
  return json({
    ok: false,
    error: cloudflareApiErrorMessage(api.data, api.status)
  }, api.status || 502);
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);

    if (request.method === "OPTIONS") {
      return new Response(null, {
        status: 204,
        headers: JSON_HEADERS
      });
    }

    // Connection test
    if (url.pathname === "/health" && request.method === "GET") {
      if (!safeEqual(bearer(request), env.APP_ACCESS_TOKEN)) {
        return json({
          ok: false,
          error: "Unauthorized"
        }, 401);
      }

      return json({
        ok: true,
        service: "InWorking Cloudflare Workers AI",
        textModel: TEXT_MODEL,
        visionModel: VISION_MODEL,
        cloudflareManagement: Boolean(
          env.CLOUDFLARE_API_TOKEN &&
          env.CLOUDFLARE_ACCOUNT_ID &&
          env.CLOUDFLARE_ACCOUNT_ID !==
            "PUT_YOUR_CLOUDFLARE_ACCOUNT_ID_HERE"
        ),
        billingPolicy:
          "No paid fallback. On Workers Free, requests stop when the free daily allowance or account limits are reached."
      });
    }

    // Authentication
    if (!safeEqual(bearer(request), env.APP_ACCESS_TOKEN)) {
      return json({
        ok: false,
        error: "Unauthorized"
      }, 401);
    }


    // Fresh news from Google News RSS. No generated or cached old headlines.
    if (url.pathname === "/v1/news" && request.method === "GET") {
      const category = url.searchParams.get("category") || "";
      if (!["politics", "incidents"].includes(category)) {
        return json({ ok: false, error: "دسته خبری باید politics یا incidents باشد." }, 400);
      }

      try {
        const result = await fetchLatestNews(category);
        return json(result);
      } catch (error) {
        return json({
          ok: false,
          error: `دریافت خبر تازه ناموفق بود: ${String(error?.message || error).slice(0, 220)}`
        }, 502);
      }
    }

    // Text assistant
    if (
      url.pathname === "/v1/assistant" &&
      request.method === "POST"
    ) {
      let body;

      try {
        body = await readJson(request, 100000);
      } catch (error) {
        const tooLarge =
          error.message === "REQUEST_TOO_LARGE";

        return json({
          ok: false,
          error: tooLarge
            ? "Request is too large."
            : "Invalid JSON request."
        }, tooLarge ? 413 : 400);
      }

      const message =
        typeof body.message === "string"
          ? body.message.trim()
          : "";

      if (!message) {
        return json({
          ok: false,
          error: "Message is required."
        }, 400);
      }

      if (!env.AI || typeof env.AI.run !== "function") {
        return json({
          ok: false,
          error:
            "Workers AI binding named AI is missing. Add the AI binding in Worker Settings > Bindings, then deploy again."
        }, 503);
      }


      try {
        const result = await env.AI.run(TEXT_MODEL, {
          messages: [
            {
              role: "system",
              content: systemInstructions()
            },
            {
              role: "user",
              content: message
            }
          ],
          max_tokens: 1200,
          temperature: 0.35,
          chat_template_kwargs: {
            enable_thinking: false
          }
        });

        const answer = resultText(result);

        if (!answer) {
          return json({
            ok: false,
            error: "Workers AI returned no readable text."
          }, 502);
        }

        return json({
          ok: true,
          answer,
          model: TEXT_MODEL,
          sources: []
        });
      } catch (error) {
        return json({
          ok: false,
          error:
            `Workers AI text request failed: ${error?.message || "unknown error"}. Check the AI binding, model availability, and your Workers Free daily allowance.`
        }, 503);
      }
    }

    // File analysis: text formats, image payloads, and safe archive inventory.
    if (url.pathname === "/v1/files/analyze" && request.method === "POST") {
      let body;
      try { body = await readJson(request, 5500000); }
      catch (error) {
        const tooLarge = error.message === "REQUEST_TOO_LARGE";
        return json({ ok: false, error: tooLarge ? "File request is too large. Current request limit is about 5.5 MB." : "Invalid JSON request." }, tooLarge ? 413 : 400);
      }
      const fileName = typeof body.fileName === "string" ? body.fileName.slice(0, 240) : "uploaded-file";
      const mimeType = typeof body.mimeType === "string" ? body.mimeType.slice(0, 120) : "application/octet-stream";
      const prompt = typeof body.prompt === "string" && body.prompt.trim() ? body.prompt.trim().slice(0, 6000) : "این فایل را بررسی و خلاصه کن.";
      const encoded = typeof body.contentBase64 === "string" ? body.contentBase64.replace(/^data:[^,]*;base64,/i, "").replace(/\s/g, "") : "";
      if (!encoded || !/^[A-Za-z0-9+/]*={0,2}$/.test(encoded)) return json({ ok: false, error: "A valid Base64 file payload is required." }, 400);
      if (encoded.length > 4800000) return json({ ok: false, error: "File is too large. Choose a file smaller than about 3.5 MB." }, 413);
      let bytes;
      try { bytes = Uint8Array.from(atob(encoded), c => c.charCodeAt(0)); }
      catch { return json({ ok: false, error: "The file payload could not be decoded." }, 400); }
      if (!bytes.length) return json({ ok: false, error: "The selected file is empty." }, 400);
      const lower = fileName.toLowerCase();
      const ext = lower.includes(".") ? lower.split(".").pop() : "";
      const imageExt = ["jpg", "jpeg", "png", "webp"].includes(ext) || ["image/jpeg", "image/png", "image/webp"].includes(mimeType.toLowerCase());
      if (imageExt) {
        if (!env.AI || typeof env.AI.run !== "function") return json({ ok: false, error: "Workers AI binding named AI is missing." }, 503);
        const imageFormat = ext === "png" || mimeType.includes("png") ? "png" : ext === "webp" || mimeType.includes("webp") ? "webp" : "jpeg";
        const dataUrl = `data:image/${imageFormat};base64,${encoded}`;
        try {
          const result = await env.AI.run(VISION_MODEL, {
            messages: [
              { role: "system", content: systemInstructions() + " Analyze the uploaded image carefully. Do not invent unreadable details." },
              { role: "user", content: `${prompt}\nنام فایل: ${fileName}` }
            ],
            image: dataUrl,
            max_tokens: 1400,
            temperature: 0.25
          });
          const answer = resultText(result);
          if (!answer) return json({ ok: false, error: "Workers AI vision model returned no readable text." }, 502);
          return json({ ok: true, answer, fileName, fileType: "image", model: VISION_MODEL });
        } catch (error) {
          return json({ ok: false, error: `File image analysis failed: ${error?.message || "unknown error"}` }, 503);
        }
      }
      const read16 = (a, i) => a[i] | (a[i + 1] << 8);
      const read32 = (a, i) => (a[i] | (a[i + 1] << 8) | (a[i + 2] << 16) | (a[i + 3] << 24)) >>> 0;
      const isZip = bytes.length >= 4 && bytes[0] === 0x50 && bytes[1] === 0x4b;
      const isGzip = bytes[0] === 0x1f && bytes[1] === 0x8b;
      const isRar = bytes[0] === 0x52 && bytes[1] === 0x61 && bytes[2] === 0x72 && bytes[3] === 0x21;
      const is7z = bytes[0] === 0x37 && bytes[1] === 0x7a && bytes[2] === 0xbc && bytes[3] === 0xaf;
      const isTar = (bytes.length > 262 && String.fromCharCode(...bytes.slice(257, 262)) === "ustar") || ext === "tar";
      let extracted = "";
      let inventory = [];
      let archiveType = "";
      if (isZip) {
        archiveType = "ZIP";
        let eocd = -1;
        for (let i = Math.max(0, bytes.length - 65557); i <= bytes.length - 22; i++) if (read32(bytes, i) === 0x06054b50) eocd = i;
        if (eocd >= 0) {
          const count = Math.min(read16(bytes, eocd + 10), 300);
          let pos = read32(bytes, eocd + 16);
          for (let i = 0; i < count && pos + 46 <= bytes.length && read32(bytes, pos) === 0x02014b50; i++) {
            const nameLen = read16(bytes, pos + 28), extraLen = read16(bytes, pos + 30), commentLen = read16(bytes, pos + 32);
            const name = new TextDecoder().decode(bytes.slice(pos + 46, pos + 46 + nameLen));
            const size = read32(bytes, pos + 24);
            inventory.push(`${name} (${size} bytes)`);
            pos += 46 + nameLen + extraLen + commentLen;
          }
        }
        extracted = `فهرست ورودی‌های ZIP (حداکثر ۳۰۰ مورد):\n${inventory.join("\n") || "فهرست مرکزی ZIP قابل خواندن نبود."}\nمحتوای فایل‌های داخل ZIP در این نسخه استخراج نشده است.`;
      } else if (isTar) {
        archiveType = "TAR";
        let pos = 0;
        while (pos + 512 <= bytes.length && inventory.length < 300) {
          const block = bytes.slice(pos, pos + 512);
          if (block.every(v => v === 0)) break;
          const name = new TextDecoder().decode(block.slice(0, 100)).replace(/\0.*$/, "");
          const sizeText = new TextDecoder().decode(block.slice(124, 136)).replace(/\0.*$/, "").trim();
          const size = parseInt(sizeText || "0", 8) || 0;
          inventory.push(`${name} (${size} bytes)`);
          pos += 512 + Math.ceil(size / 512) * 512;
        }
        extracted = `فهرست فایل‌های TAR (حداکثر ۳۰۰ مورد):\n${inventory.join("\n") || "فهرست TAR خالی یا نامعتبر است."}\nمحتوای فایل‌های داخلی در این نسخه استخراج نشده است.`;
      } else if (isRar || is7z || isGzip || ["rar", "7z", "tar.gz", "tgz", "tar.bz2", "tbz2", "tar.xz", "txz", "gz", "bz2", "xz", "zst", "zstd", "cab", "iso", "arj", "lzh", "lha", "z"].includes(ext)) {
        archiveType = isRar ? "RAR" : is7z ? "7Z" : isGzip ? "GZIP" : ext.toUpperCase();
        const note = isRar ? "امضای RAR شناسایی شد؛ استخراج RAR در این نسخه فعال نیست." : is7z ? "امضای 7Z شناسایی شد؛ استخراج 7Z در این نسخه فعال نیست." : isGzip ? "GZIP شناسایی شد؛ برای استخراج TAR.GZ به پردازشگر آرشیو نیاز است." : `پسوند آرشیوی ${ext} شناسایی شد؛ استخراج آن در این نسخه فعال نیست.`;
        extracted = note;
      } else {
        const textExtensions = ["txt", "md", "markdown", "csv", "tsv", "json", "xml", "html", "htm", "css", "js", "mjs", "cjs", "ts", "tsx", "jsx", "kt", "kts", "java", "py", "gradle", "properties", "yml", "yaml", "sql", "sh", "bash", "toml", "ini", "log", "conf", "cfg", "diff", "patch", "svg"];
        if (!textExtensions.includes(ext) && !mimeType.startsWith("text/")) {
          const recognized = ["pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "rtf"].includes(ext);
          return json({ ok: false, fileName, fileType: ext || mimeType, recognized, error: recognized ? `فرمت ${ext.toUpperCase()} شناسایی شد، اما استخراج متن این قالب در Worker فعلی فعال نیست. فایل متنی یا خروجی TXT/PDF قابل‌خواندن را ارسال کنید.` : `نوع فایل ${ext || mimeType} شناسایی نشد یا پردازش آن در این نسخه پشتیبانی نمی‌شود.` }, 415);
        }
        try { extracted = new TextDecoder("utf-8", { fatal: false }).decode(bytes); }
        catch { return json({ ok: false, error: "Text file decoding failed." }, 400); }
        if (extracted.length > 180000) extracted = extracted.slice(0, 180000) + "\n[متن به علت محدودیت اندازه کوتاه شد]";
      }
      const context = `نام فایل: ${fileName}\nنوع MIME: ${mimeType}\nنوع شناسایی‌شده: ${archiveType || ext || "متن"}\n\nمحتوا/اطلاعات قابل استخراج:\n${extracted}`;
      if (!env.AI || typeof env.AI.run !== "function") return json({ ok: false, error: "Workers AI binding named AI is missing." }, 503);
      try {
        const result = await env.AI.run(TEXT_MODEL, {
          messages: [
            { role: "system", content: systemInstructions() + " Analyze only the supplied file text or archive inventory. Clearly state when archive contents were not extracted. Never claim to have inspected unavailable inner files." },
            { role: "user", content: `${prompt}\n\n${context}` }
          ],
          max_tokens: 1600,
          temperature: 0.25,
          chat_template_kwargs: { enable_thinking: false }
        });
        const answer = resultText(result);
        if (!answer) return json({ ok: false, error: "Workers AI returned no readable text." }, 502);
        return json({ ok: true, answer, fileName, fileType: archiveType || ext || "text", inventoryCount: inventory.length, extractedContent: false, model: TEXT_MODEL });
      } catch (error) {
        return json({ ok: false, error: `Workers AI file analysis failed: ${error?.message || "unknown error"}` }, 503);
      }
    }

  // Image analysis
    if (
      url.pathname === "/v1/vision" &&
      request.method === "POST"
    ) {
      let body;

      try {
        body = await readJson(request, 5500000);
      } catch (error) {
        const tooLarge =
          error.message === "REQUEST_TOO_LARGE";

        return json({
          ok: false,
          error: tooLarge
            ? "Image request is too large. Choose a smaller image."
            : "Invalid JSON request."
        }, tooLarge ? 413 : 400);
      }

      const prompt =
        typeof body.prompt === "string" &&
        body.prompt.trim()
          ? body.prompt.trim()
          : "این تصویر را با جزئیات کاربردی توصیف کن.";

      const image =
        typeof body.image === "string"
          ? body.image
          : "";

      if (
        !/^data:image\/(jpeg|jpg|png|webp);base64,[A-Za-z0-9+/=]+$/i
          .test(image)
      ) {
        return json({
          ok: false,
          error:
            "A valid base64 JPEG, PNG, or WebP data URL is required."
        }, 400);
      }

      if (!env.AI || typeof env.AI.run !== "function") {
        return json({
          ok: false,
          error:
            "Workers AI binding named AI is missing. Add the AI binding in Worker Settings > Bindings, then deploy again."
        }, 503);
      }

      try {
        const runVision = () => env.AI.run(VISION_MODEL, {
          messages: [
            {
              role: "system",
              content:
                systemInstructions() +
                " Analyze screenshots, documents and interface images carefully. Do not invent text that is not visible."
            },
            {
              role: "user",
              content: prompt
            }
          ],
          image,
          max_tokens: 1200,
          temperature: 0.25
        });

        let result;

        try {
          result = await runVision();
        } catch (firstError) {
          const errorText = String(
            firstError?.message || firstError || ""
          ).toLowerCase();

          const requiresMetaAcceptance =
            errorText.includes("5016") ||
            errorText.includes("model agreement") ||
            errorText.includes("not agreed to llama3.2 model terms");

          if (!requiresMetaAcceptance) {
            throw firstError;
          }

          await acceptMetaVisionTerms(env);
          result = await runVision();
        }

        const answer = resultText(result);

        if (!answer) {
          return json({
            ok: false,
            error:
              "Workers AI vision model returned no readable text."
          }, 502);
        }

        return json({
          ok: true,
          answer,
          model: VISION_MODEL
        });

      } catch (error) {
        return json({
          ok: false,
          error:
            `Workers AI vision request failed: ${error?.message || "unknown error"}. The first use may require accepting the Meta license for this model. Check the Workers Free daily allowance as well.`
        }, 503);
      }
    }

    // Download the current main JavaScript module of a Worker.
    if (
      url.pathname === "/v1/cloudflare/index" &&
      request.method === "GET"
    ) {
      const script = url.searchParams.get("script") || "";
      if (!/^[a-zA-Z0-9_-]{1,63}$/.test(script)) {
        return json({ ok: false, error: "Invalid Worker name." }, 400);
      }
      if (!env.CLOUDFLARE_API_TOKEN || !env.CLOUDFLARE_ACCOUNT_ID) {
        return json({ ok: false, error: "CLOUDFLARE_ACCOUNT_ID و CLOUDFLARE_API_TOKEN در Worker تنظیم نشده‌اند." }, 503);
      }

      // Current non-deprecated endpoint returns the raw Worker source.
      const apiUrl = `https://api.cloudflare.com/client/v4/accounts/${encodeURIComponent(env.CLOUDFLARE_ACCOUNT_ID)}/workers/scripts/${encodeURIComponent(script)}`;
      const response = await fetch(apiUrl, {
        headers: { "Authorization": `Bearer ${env.CLOUDFLARE_API_TOKEN}` }
      });
      if (!response.ok) {
        let detail = `Cloudflare HTTP ${response.status}`;
        try {
          const errorData = await response.json();
          detail = errorData?.errors?.[0]?.message || detail;
        } catch {}
        return json({ ok: false, error: detail }, response.status);
      }

      const contentType = response.headers.get("content-type") || "";
      let source = "";

      // The /content/v2 endpoint normally returns the source directly. Keep
      // multipart handling as a compatibility fallback for module responses.
      try {
        if (contentType.toLowerCase().includes("multipart/form-data")) {
          const form = await response.formData();
          for (const [partName, value] of form.entries()) {
            const nameLooksLikeJs = /(?:^|\/)index\.js$/i.test(partName);
            if (typeof value === "string") {
              if (nameLooksLikeJs && value.trim()) {
                source = value;
                break;
              }
            } else if (
              nameLooksLikeJs ||
              (value.type || "").toLowerCase().includes("javascript")
            ) {
              source = await value.text();
              if (source.trim()) break;
            }
          }
        } else {
          source = await response.text();
        }
      } catch {
        return json({ ok: false, error: "خواندن محتوای index.js از پاسخ Cloudflare ناموفق بود." }, 502);
      }

      if (!source.trim()) {
        return json({ ok: false, error: "فایل اصلی JavaScript از پاسخ Cloudflare استخراج نشد؛ نوع پاسخ: " + contentType }, 502);
      }
      return json({ ok: true, script, filename: "index.js", source });
    }

    // Replace only the Worker source module. The content endpoint preserves
    // the existing Worker configuration, bindings, routes and metadata.
    if (
      url.pathname === "/v1/cloudflare/index" &&
      request.method === "POST"
    ) {
      let body;
      try {
        body = await readJson(request, 5500000);
      } catch (error) {
        const tooLarge = error.message === "REQUEST_TOO_LARGE";
        return json({ ok: false, error: tooLarge ? "index.js از حد مجاز ۵ مگابایت بزرگ‌تر است." : "Invalid JSON request." }, tooLarge ? 413 : 400);
      }

      const script = typeof body.script === "string" ? body.script : "";
      const filename = typeof body.filename === "string" ? body.filename : "index.js";
      const source = typeof body.source === "string" ? body.source : "";
      if (!/^[a-zA-Z0-9_-]{1,63}$/.test(script) || filename !== "index.js" || !source.trim()) {
        return json({ ok: false, error: "نام Worker یا فایل معتبر نیست؛ فقط index.js غیرخالی پذیرفته می‌شود." }, 400);
      }
      if (new TextEncoder().encode(source).byteLength > 5000000) {
        return json({ ok: false, error: "index.js از حد مجاز ۵ مگابایت بزرگ‌تر است." }, 413);
      }
      if (!env.CLOUDFLARE_API_TOKEN || !env.CLOUDFLARE_ACCOUNT_ID) {
        return json({ ok: false, error: "CLOUDFLARE_ACCOUNT_ID و CLOUDFLARE_API_TOKEN در Worker تنظیم نشده‌اند." }, 503);
      }

      const metadata = {
        main_module: "index.js"
      };
      const form = new FormData();
      form.append("metadata", new Blob([JSON.stringify(metadata)], { type: "application/json" }));
      form.append("index.js", new Blob([source], { type: "application/javascript+module" }), "index.js");

      const apiUrl = `https://api.cloudflare.com/client/v4/accounts/${encodeURIComponent(env.CLOUDFLARE_ACCOUNT_ID)}/workers/scripts/${encodeURIComponent(script)}/content`;
      const response = await fetch(apiUrl, {
        method: "PUT",
        headers: { "Authorization": `Bearer ${env.CLOUDFLARE_API_TOKEN}` },
        body: form
      });

      let result = {};
      try { result = await response.json(); } catch {}
      if (!response.ok || result.success === false) {
        const detail = result?.errors?.[0]?.message || `Cloudflare HTTP ${response.status}`;
        return json({ ok: false, error: detail }, response.status || 502);
      }
      return json({ ok: true, script, filename: "index.js", deployed: true, message: `index.js برای ${script} جایگزین شد.` });
    }

    // List account Workers
    if (
      url.pathname === "/v1/cloudflare/workers" &&
      request.method === "GET"
    ) {
      if (!env.CLOUDFLARE_ACCOUNT_ID || !env.CLOUDFLARE_API_TOKEN) {
        return json({
          ok: false,
          error: "مدیریت حساب فعال نیست. در Settings > Variables and Secrets همین Worker، مقدار CLOUDFLARE_ACCOUNT_ID را به‌صورت Variable و CLOUDFLARE_API_TOKEN را به‌صورت Secret ثبت و سپس Deploy کنید. توکن باید دسترسی Workers Scripts Read داشته باشد."
        }, 503);
      }

      // Use the current Workers API endpoint. The legacy scripts endpoint is
      // deprecated, and the current response separates UUID (id) from name.
      const allWorkers = [];
      let page = 1;
      let totalPages = 1;
      do {
        const api = await cloudflareApi(
          env,
          `/accounts/${encodeURIComponent(env.CLOUDFLARE_ACCOUNT_ID)}/workers/workers?per_page=100&page=${page}`
        );
        if (!api.ok) return apiError(api);
        const pageWorkers = Array.isArray(api.data.result) ? api.data.result : [];
        allWorkers.push(...pageWorkers);
        totalPages = Math.max(1, Number(api.data.result_info?.total_pages || 1));
        page += 1;
      } while (page <= totalPages && page <= 50);

      const workers = allWorkers.map(worker => ({
        // Existing app actions require the script name, not the UUID.
        id: worker.name || worker.id || "",
        worker_id: worker.id || "",
        modified_on: worker.updated_on || worker.deployed_on || worker.created_on || ""
      })).filter(worker => worker.id);

      return json({
        ok: true,
        workers,
        count: workers.length
      });
    }

    // List Secret names only
    if (
      url.pathname === "/v1/cloudflare/secrets" &&
      request.method === "GET"
    ) {
      const script =
        url.searchParams.get("script") || "";

      if (!/^[a-zA-Z0-9_-]{1,63}$/.test(script)) {
        return json({
          ok: false,
          error: "Invalid Worker name."
        }, 400);
      }

      const api = await cloudflareApi(
        env,
        `/accounts/${encodeURIComponent(
          env.CLOUDFLARE_ACCOUNT_ID || ""
        )}/workers/scripts/${encodeURIComponent(script)}/secrets`
      );

      if (!api.ok) return apiError(api);

      const secrets = (api.data.result || []).map(secret => ({
        name: secret.name,
        type: secret.type || "secret_text"
      }));

      return json({
        ok: true,
        secrets
      });
    }

    // Add Secret
    if (
      url.pathname === "/v1/cloudflare/secrets" &&
      request.method === "POST"
    ) {
      let body;

      try {
        body = await readJson(request, 20000);
      } catch {
        return json({
          ok: false,
          error: "Invalid JSON request."
        }, 400);
      }

      const script =
        typeof body.script === "string"
          ? body.script
          : "";

      const name =
        typeof body.name === "string"
          ? body.name
          : "";

      const value =
        typeof body.value === "string"
          ? body.value
          : "";

      if (
        !/^[a-zA-Z0-9_-]{1,63}$/.test(script) ||
        !/^[A-Z][A-Z0-9_]{1,63}$/.test(name) ||
        !value
      ) {
        return json({
          ok: false,
          error:
            "A valid Worker name, uppercase Secret name, and Secret value are required."
        }, 400);
      }

      if (PROTECTED_SECRET_NAMES.has(name)) {
        return json({
          ok: false,
          error:
            "This protected connection Secret cannot be changed from this panel."
        }, 403);
      }

      const api = await cloudflareApi(
        env,
        `/accounts/${encodeURIComponent(
          env.CLOUDFLARE_ACCOUNT_ID || ""
        )}/workers/scripts/${encodeURIComponent(script)}/secrets`,
        {
          method: "PUT",
          body: JSON.stringify({
            name,
            text: value,
            type: "secret_text"
          })
        }
      );

      if (!api.ok) return apiError(api);

      return json({
        ok: true,
        message: `Secret ${name} added to ${script}.`
      });
    }


    // Delete Secret
    if (
      url.pathname === "/v1/cloudflare/secrets" &&
      request.method === "DELETE"
    ) {
      const script =
        url.searchParams.get("script") || "";

      const name =
        url.searchParams.get("name") || "";

      if (
        !/^[a-zA-Z0-9_-]{1,63}$/.test(script) ||
        !/^[A-Z][A-Z0-9_]{1,63}$/.test(name)
      ) {
        return json({
          ok: false,
          error: "Invalid Worker or Secret name."
        }, 400);
      }

      if (PROTECTED_SECRET_NAMES.has(name)) {
        return json({
          ok: false,
          error:
            "This protected connection Secret cannot be deleted from this panel."
        }, 403);
      }

      const api = await cloudflareApi(
        env,
        `/accounts/${encodeURIComponent(
          env.CLOUDFLARE_ACCOUNT_ID || ""
        )}/workers/scripts/${encodeURIComponent(script)}/secrets/${encodeURIComponent(name)}`,
        {
          method: "DELETE"
        }
      );

      if (!api.ok) return apiError(api);

      return json({
        ok: true,
        message: `Secret ${name} deleted from ${script}.`
      });
    }


    return json({
      ok: false,
      error: "Not found."
    }, 404);
  }
};