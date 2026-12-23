import test from "node:test";
import assert from "node:assert/strict";
import worker from "./index.js";

const token = "local-test-token-1234567890";
const env = { APP_ACCESS_TOKEN: token };
const origin = "https://inworking-worker.test";

function request(path, auth = true) {
  const headers = auth ? { Authorization: `Bearer ${token}` } : {};
  return new Request(origin + path, { headers });
}

test("news endpoint requires authentication and a supported category", async () => {
  const unauthorized = await worker.fetch(request("/v1/news?category=politics", false), env);
  assert.equal(unauthorized.status, 401);

  const invalid = await worker.fetch(request("/v1/news?category=other"), env);
  assert.equal(invalid.status, 400);
});

test("news endpoint returns only fresh, unique RSS articles", async () => {
  const now = Date.now();
  const recent = new Date(now - 2 * 60 * 60 * 1000).toUTCString();
  const old = new Date(now - 4 * 24 * 60 * 60 * 1000).toUTCString();
  const feed = `<?xml version="1.0"?><rss><channel>
    <item><title><![CDATA[خبر تازه ایران]]></title><link>https://example.com/a</link><pubDate>${recent}</pubDate><source>منبع آزمایشی</source></item>
    <item><title>خبر تازه ایران</title><link>https://example.com/b</link><pubDate>${recent}</pubDate><source>منبع دوم</source></item>
    <item><title>خبر قدیمی</title><link>https://example.com/old</link><pubDate>${old}</pubDate></item>
    <item><title>تاریخ نامعتبر</title><link>https://example.com/bad</link><pubDate>not-a-date</pubDate></item>
  </channel></rss>`;

  const originalFetch = globalThis.fetch;
  let calledUrl = "";
  globalThis.fetch = async (url) => {
    calledUrl = String(url);
    return new Response(feed, { status: 200, headers: { "content-type": "application/rss+xml" } });
  };

  try {
    const response = await worker.fetch(request("/v1/news?category=politics"), env);
    assert.equal(response.status, 200);
    const data = await response.json();
    assert.equal(data.ok, true);
    assert.equal(data.count, 1);
    assert.equal(data.articles[0].title, "خبر تازه ایران");
    assert.equal(data.articles[0].source, "منبع آزمایشی");
    assert.ok(calledUrl.includes("news.google.com/rss"));
    assert.match(calledUrl, /when%3A2d/);
  } finally {
    globalThis.fetch = originalFetch;
  }
});
