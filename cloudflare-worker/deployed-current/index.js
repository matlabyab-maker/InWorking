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

    // List account Workers
    if (
      url.pathname === "/v1/cloudflare/workers" &&
      request.method === "GET"
    ) {
      const api = await cloudflareApi(
        env,
        `/accounts/${encodeURIComponent(
          env.CLOUDFLARE_ACCOUNT_ID || ""
        )}/workers/scripts`
      );

      if (!api.ok) return apiError(api);

      const workers = (api.data.result || []).map(worker => ({
        id: worker.id,
        modified_on: worker.modified_on || ""
      }));

      return json({
        ok: true,
        workers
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