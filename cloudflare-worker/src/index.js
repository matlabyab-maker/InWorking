const JSON_HEADERS = {
  "content-type": "application/json; charset=utf-8",
  "cache-control": "no-store",
  "access-control-allow-origin": "*",
  "access-control-allow-methods": "GET, POST, OPTIONS",
  "access-control-allow-headers": "Authorization, Content-Type"
};

function json(data, status = 200) {
  return new Response(JSON.stringify(data), { status, headers: JSON_HEADERS });
}

function safeEqual(a, b) {
  if (typeof a !== "string" || typeof b !== "string" || a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return diff === 0;
}

function collectOutput(response) {
  let answer = "";
  const sources = [];
  for (const item of response.output || []) {
    if (item.type === "message") {
      for (const part of item.content || []) {
        if (part.type === "output_text" && typeof part.text === "string") answer += part.text;
      }
    }
    if (item.type === "web_search_call") {
      for (const source of item.action?.sources || []) {
        if (source.url && source.url.startsWith("https://")) {
          sources.push({ title: source.title || source.url, url: source.url });
        }
      }
    }
  }
  const unique = [];
  const seen = new Set();
  for (const source of sources) {
    if (!seen.has(source.url)) {
      seen.add(source.url);
      unique.push(source);
    }
  }
  return { answer: answer.trim(), sources: unique.slice(0, 8) };
}

export default {
  async fetch(request, env) {
    if (request.method === "OPTIONS") return new Response(null, { status: 204, headers: JSON_HEADERS });
    const url = new URL(request.url);
    if (url.pathname === "/health" && request.method === "GET") {
      const supplied = (request.headers.get("Authorization") || "").replace(/^Bearer\s+/i, "");
      if (!safeEqual(supplied, env.APP_ACCESS_TOKEN)) return json({ ok: false, error: "Unauthorized" }, 401);
      return json({ ok: true, service: "InWorking AI Bridge", model: env.OPENAI_MODEL || "configured" });
    }
    if (url.pathname !== "/v1/assistant" || request.method !== "POST") {
      return json({ ok: false, error: "Not found" }, 404);
    }
    const supplied = (request.headers.get("Authorization") || "").replace(/^Bearer\s+/i, "");
    if (!safeEqual(supplied, env.APP_ACCESS_TOKEN)) return json({ ok: false, error: "Unauthorized" }, 401);
    if (!env.OPENAI_API_KEY) return json({ ok: false, error: "OPENAI_API_KEY is not configured on Cloudflare" }, 503);

    let body;
    try {
      const raw = await request.text();
      if (raw.length > 60000) return json({ ok: false, error: "Request is too large" }, 413);
      body = JSON.parse(raw);
    } catch {
      return json({ ok: false, error: "Invalid JSON request" }, 400);
    }
    const message = typeof body.message === "string" ? body.message.trim() : "";
    if (!message) return json({ ok: false, error: "Message is required" }, 400);

    const instructions = [
      "You are the technical analysis assistant inside the InWorking Android browser.",
      "Answer in Persian unless the user explicitly requests another language.",
      "Help with Android, Kotlin, Gradle, GitHub Actions, browser behavior, and software troubleshooting.",
      "Use web search when current information, documentation, or external verification would materially improve the answer.",
      "Prefer official Android, Kotlin, Gradle, GitHub, Cloudflare, and OpenAI documentation; use community sources such as Stack Overflow only as supporting evidence.",
      "Clearly distinguish verified facts, likely causes, and recommendations. Never invent build logs, repository contents, or test results.",
      "This initial InWorking bridge is analysis-only: do not claim to edit files, commit, push, trigger builds, or perform actions.",
      "If the user asks to fix code but has not supplied the relevant file or complete error log, explain exactly what is missing.",
      "Keep the answer practical and understandable to a non-programmer."
    ].join(" ");

    let upstream;
    try {
      upstream = await fetch("https://api.openai.com/v1/responses", {
        method: "POST",
        headers: {
          "authorization": `Bearer ${env.OPENAI_API_KEY}`,
          "content-type": "application/json"
        },
        body: JSON.stringify({
          model: env.OPENAI_MODEL || "gpt-6.2-astra",
          instructions,
          input: message,
          tools: [{ type: "web_search_preview" }],
          include: ["web_search_call.action.sources"],
          store: false,
          max_output_tokens: 1800
        })
      });
    } catch {
      return json({ ok: false, error: "Could not reach the OpenAI API" }, 502);
    }

    const rawResult = await upstream.text();
    let result;
    try { result = JSON.parse(rawResult); }
    catch { return json({ ok: false, error: `Invalid OpenAI response (HTTP ${upstream.status})` }, 502); }
    if (!upstream.ok) {
      const detail = result.error?.message || `OpenAI API returned HTTP ${upstream.status}`;
      return json({ ok: false, error: detail }, upstream.status === 429 ? 429 : 502);
    }
    const output = collectOutput(result);
    if (!output.answer) return json({ ok: false, error: "The AI response did not contain text" }, 502);
    return json({ ok: true, answer: output.answer, sources: output.sources, model: result.model || env.OPENAI_MODEL || "unknown" });
  }
};
