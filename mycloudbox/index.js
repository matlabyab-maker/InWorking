// MyCloudBox v1.1. A standalone Cloudflare Worker. Do not replace InWorking's AI bridge.
const MAX_FILE = 1024 * 1024;
const MAX_TEXT = 64 * 1024;
const MAX_BODY = MAX_FILE + 64 * 1024;
const MAX_TOTAL = 50 * 1024 * 1024;
const MAX_ITEMS = 500;
const PAGE_SIZE = 30;
const MAX_DELETE = 100;
const encoder = new TextEncoder();
const decoder = new TextDecoder();
const META = "id, kind, title, category, description, filename, mime, size, created_at, share_until";
const security = {
  "Cache-Control": "no-store",
  "Referrer-Policy": "no-referrer",
  "X-Content-Type-Options": "nosniff",
  "X-Frame-Options": "DENY",
  "Permissions-Policy": "camera=(), microphone=(), geolocation=()",
};
class ApiError extends Error {
  constructor(status, message) { super(message); this.status = status; }
}
const fail = (status, message) => { throw new ApiError(status, message); };
function json(body, status = 200) {
  return new Response(JSON.stringify(body), { status, headers: {...security, "Content-Type":"application/json; charset=utf-8"} });
}
function randomHex(bytes) {
  return [...crypto.getRandomValues(new Uint8Array(bytes))].map(x => x.toString(16).padStart(2,"0")).join("");
}
async function digest(s) {
  return new Uint8Array(await crypto.subtle.digest("SHA-256", encoder.encode(s)));
}
async function hashHex(s) {
  return [...await digest(s)].map(x => x.toString(16).padStart(2,"0")).join("");
}
async function authorized(request, env) {
  const match = /^Bearer ([!-~]{32,512})$/.exec(request.headers.get("Authorization") || "");
  if (!match) return false;
  const [a,b] = await Promise.all([digest(match[1]), digest(env.BOX_ACCESS_TOKEN)]);
  let diff = 0;
  for (let i=0; i<a.length; i++) diff |= a[i] ^ b[i];
  return diff === 0;
}
function configured(env) {
  return Boolean(env.BOX_DB && typeof env.BOX_ACCESS_TOKEN === "string" && /^[!-~]{32,512}$/.test(env.BOX_ACCESS_TOKEN));
}
function cleanString(value, label, max, required = false) {
  if (value == null) value = "";
  if (typeof value !== "string") fail(400, label + " must be text");
  const s = value.trim();
  if (s.length > max || (required && !s)) fail(400, label + " is missing or too long");
  return s;
}
async function boundedBody(request, limit) {
  const length = request.headers.get("Content-Length");
  if (length && Number(length) > limit) fail(413, "Request too large");
  const reader = request.body?.getReader();
  if (!reader) return new Uint8Array();
  const chunks = [];
  let size = 0;
  try {
    while (true) {
      const {value, done} = await reader.read();
      if (done) break;
      size += value.byteLength;
      if (size > limit) { await reader.cancel(); fail(413, "Request too large"); }
      chunks.push(value);
    }
  } finally { reader.releaseLock(); }
  const bytes = new Uint8Array(size);
  let offset = 0;
  for (const chunk of chunks) { bytes.set(chunk, offset); offset += chunk.byteLength; }
  return bytes;
}
async function readJson(request, max = 4096) {
  if (!(request.headers.get("Content-Type") || "").toLowerCase().startsWith("application/json")) fail(415,"Use application/json");
  const bytes = await boundedBody(request, max);
  let data;
  try { data = JSON.parse(decoder.decode(bytes)); } catch (_) { fail(400,"Invalid JSON"); }
  if (!data || typeof data !== "object" || Array.isArray(data)) fail(400,"Invalid JSON object");
  return data;
}
function toBase64(bytes) {
  if (typeof bytes.toBase64 === "function") return bytes.toBase64();
  let s = "";
  for (let i=0; i<bytes.length; i+=8192) s += String.fromCharCode(...bytes.subarray(i,i+8192));
  return btoa(s);
}
function fromBase64(s) {
  if (typeof Uint8Array.fromBase64 === "function") return Uint8Array.fromBase64(s);
  const b = atob(s);
  const bytes = new Uint8Array(b.length);
  for (let i=0; i<b.length; i++) bytes[i] = b.charCodeAt(i);
  return bytes;
}
function safeFilename(filename) {
  const cleaned = filename.replace(/[\/\\\u0000-\u001f\u007f]/g,"_").trim().slice(0,160);
  return cleaned || "download.bin";
}
const mimeSafe = (value) => /^[\w.+-]+\/[\w.+-]+$/.test(value) && value.length < 100 ? value : "application/octet-stream";
function encodedName(s) {
  return encodeURIComponent(safeFilename(s).replace(/[\uD800-\uDFFF]/g,"_")).replace(/['()*]/g, c => "%" + c.charCodeAt(0).toString(16).toUpperCase());
}
function download(row) {
  return new Response(fromBase64(row.content), {headers:{
    ...security, "Content-Type":"application/octet-stream",
    "Content-Disposition":"attachment; filename=\"download\"; filename*=UTF-8''" + encodedName(row.filename),
    "Content-Security-Policy":"default-src 'none'; sandbox",
  }});
}
async function usage(db) {
  const r = await db.prepare("SELECT COUNT(*) AS count, COALESCE(SUM(size),0) AS bytes FROM items").first();
  return {count:Number(r.count),bytes:Number(r.bytes),max_items:MAX_ITEMS,max_bytes:MAX_TOTAL,max_file_bytes:MAX_FILE,max_text_bytes:MAX_TEXT};
}
async function createItem(request, db) {
  const type = request.headers.get("Content-Type") || "";
  let fields, file;
  if (type.toLowerCase().startsWith("multipart/form-data;")) {
    const bytes = await boundedBody(request,MAX_BODY);
    let form;
    try { form = await new Response(bytes,{headers:{"Content-Type":type}}).formData(); } catch (_) { fail(400,"Invalid form data"); }
    fields = Object.fromEntries([...form.entries()].filter(([key]) => key !== "file"));
    file = form.get("file");
  } else {
    fields = await readJson(request, 300 * 1024);
  }
  const kind = cleanString(fields.kind,"kind",10,true);
  if (!["text","link","code","file"].includes(kind)) fail(400,"Unknown item type");
  const title = cleanString(fields.title,"title",160,true);
  const category = cleanString(fields.category,"category",80);
  const description = cleanString(fields.description,"description",500);
  let bytes, filename, mime;
  if (kind === "file") {
    if (!file || typeof file === "string" || typeof file.arrayBuffer !== "function" || !file.name) fail(400,"Select a file");
    if (file.size > MAX_FILE) fail(413,"File must be at most 1 MiB");
    bytes = new Uint8Array(await file.arrayBuffer());
    filename = safeFilename(file.name);
    mime = mimeSafe(file.type || "application/octet-stream");
  } else {
    const text = fields.text;
    if (typeof text !== "string" || !text.trim()) fail(400,"Content is required");
    bytes = encoder.encode(text);
    if (bytes.length > MAX_TEXT) fail(413,"Text must be at most 64 KiB");
    if (kind === "link") {
      let u;
      try { u = new URL(text.trim()); } catch (_) { fail(400,"Enter a valid HTTP(S) URL"); }
      if (!["http:","https:"].includes(u.protocol) || u.username || u.password) fail(400,"Only normal HTTP(S) URLs are allowed");
    }
    filename = safeFilename(title + ".txt");
    mime = "text/plain";
  }
  const id = crypto.randomUUID();
  const date = new Date().toISOString();
  // Conditional INSERT is atomic: uploads cannot bypass the box capacity by racing.
  const result = await db.prepare(
    "INSERT INTO items (id,kind,title,category,description,filename,mime,size,content,created_at) " +
    "SELECT ?,?,?,?,?,?,?,?,?,? WHERE (SELECT COUNT(*) FROM items) < ? AND (SELECT COALESCE(SUM(size),0) FROM items) + ? <= ?"
  ).bind(id,kind,title,category,description,filename,mime,bytes.length,toBase64(bytes),date,MAX_ITEMS,bytes.length,MAX_TOTAL).run();
  if (result.meta.changes !== 1) fail(409,"The box is full. Delete some items first.");
  return json({ok:true,id},201);
}
async function handle(request, env) {
  const url = new URL(request.url);
  const path = url.pathname;
  const method = request.method;
  if (method === "GET" && path === "/") {
    const nonce = randomHex(16);
    return new Response(HTML.replaceAll("__NONCE__",nonce),{headers:{
      ...security,"Content-Type":"text/html; charset=utf-8",
      "Content-Security-Policy": "default-src 'none'; script-src 'nonce-"+nonce+"'; style-src 'nonce-"+nonce+"'; connect-src 'self'; img-src 'self' data:; base-uri 'none'; frame-ancestors 'none'; form-action 'none'",
    }});
  }
  if (method === "GET" && path === "/health") {
    if (!configured(env)) return json({ok:false,error:"MyCloudBox is not configured"},503);
    await env.BOX_DB.prepare("SELECT id FROM items LIMIT 1").all();
    return json({ok:true,service:"MyCloudBox",version:"1.1"});
  }
  if (!configured(env)) fail(503,"MyCloudBox is not configured");
  const db = env.BOX_DB;
  const publicMatch = /^\/s\/([a-f0-9]{64})$/.exec(path);
  if (method === "GET" && publicMatch) {
    const row = await db.prepare("SELECT filename,content FROM items WHERE share_hash = ? AND share_until > ?").bind(await hashHex(publicMatch[1]),Date.now()).first();
    if (!row) fail(404,"Link expired or unavailable");
    return download(row);
  }
  if (!path.startsWith("/v1/")) fail(404,"Not found");
  if (!await authorized(request,env)) fail(401,"Invalid box access key");
  if (method === "GET" && path === "/v1/items") {
    const query = cleanString(url.searchParams.get("q"),"q",120).toLowerCase();
    const kind = cleanString(url.searchParams.get("kind"),"kind",10);
    if (kind && !["text","link","code","file"].includes(kind)) fail(400,"Unknown item type");
    const page = Number(url.searchParams.get("page") || 1);
    if (!Number.isInteger(page) || page<1 || page>Math.ceil(MAX_ITEMS/PAGE_SIZE)) fail(400,"Invalid page");
    const filter = "WHERE (? = '' OR kind = ?) AND (? = '' OR instr(lower(title || ' ' || category || ' ' || description || ' ' || filename),?) > 0)";
    const bindings = [kind,kind,query,query];
    const count = await db.prepare("SELECT COUNT(*) AS n FROM items "+filter).bind(...bindings).first();
    const result = await db.prepare("SELECT "+META+" FROM items "+filter+" ORDER BY created_at DESC,id DESC LIMIT ? OFFSET ?").bind(...bindings,PAGE_SIZE,(page-1)*PAGE_SIZE).all();
    return json({ok:true,items:result.results,matched:Number(count.n),page,page_size:PAGE_SIZE,usage:await usage(db)});
  }
  if (method === "POST" && path === "/v1/items") return createItem(request,db);
  if (method === "POST" && path === "/v1/items/bulk-delete") {
    const {ids} = await readJson(request,8192);
    // Explicit, validated IDs only: no wildcard or empty selection can delete records.
    if (!Array.isArray(ids) || ids.length < 1 || ids.length > MAX_DELETE ||
        ids.some(id => typeof id !== "string" || !/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/.test(id))) {
      fail(400,"Select 1 to 100 valid item IDs");
    }
    const unique = [...new Set(ids)];
    // One bound DELETE statement, so the selected set is deleted atomically.
    const placeholders = unique.map(() => "?").join(",");
    const result = await db.prepare("DELETE FROM items WHERE id IN ("+placeholders+")").bind(...unique).run();
    return json({ok:true,requested:unique.length,deleted:Number(result.meta.changes)});
  }
  const itemMatch = /^\/v1\/items\/([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})(?:\/(download|share))?$/.exec(path);
  if (!itemMatch) fail(404,"Not found");
  const [,id,action] = itemMatch;
  if (method === "GET" && !action) {
    const row = await db.prepare("SELECT "+META+", CASE WHEN kind != 'file' THEN content ELSE NULL END AS content FROM items WHERE id = ?").bind(id).first();
    if (!row) fail(404,"Item not found");
    const {content,...item} = row;
    return json({ok:true,item,text:content === null ? null : decoder.decode(fromBase64(content))});
  }
  if (method === "GET" && action === "download") {
    const row = await db.prepare("SELECT filename,content FROM items WHERE id = ?").bind(id).first();
    if (!row) fail(404,"Item not found");
    return download(row);
  }
  if (method === "POST" && action === "share") {
    const {hours} = await readJson(request);
    if (![1,24,168].includes(hours)) fail(400,"Choose 1, 24 or 168 hours");
    const token = randomHex(32);
    const expires = Date.now()+hours*3600000;
    const r = await db.prepare("UPDATE items SET share_hash=?,share_until=? WHERE id=?").bind(await hashHex(token),expires,id).run();
    if (r.meta.changes !== 1) fail(404,"Item not found");
    return json({ok:true,url:url.origin+"/s/"+token,expires_at:new Date(expires).toISOString()});
  }
  if (method === "DELETE" && action === "share") {
    const r = await db.prepare("UPDATE items SET share_hash=NULL,share_until=NULL WHERE id=?").bind(id).run();
    if (r.meta.changes !== 1) fail(404,"Item not found");
    return json({ok:true});
  }
  if (method === "DELETE" && !action) {
    const r = await db.prepare("DELETE FROM items WHERE id=?").bind(id).run();
    if (r.meta.changes !== 1) fail(404,"Item not found");
    return json({ok:true});
  }
  fail(405,"Method not allowed");
}

export default {
  async fetch(request,env) {
    try { return await handle(request,env); }
    catch (error) {
      if (error instanceof ApiError) return json({ok:false,error:error.message},error.status);
      // Do not log request content, keys or share URLs.
      return json({ok:false,error:"Storage unavailable. Check D1 schema, bindings and Free plan quotas."},503);
    }
  }
};

const HTML = String.raw`<!doctype html>
<html lang="fa" dir="rtl">
<head>
<meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
<title>MyCloudBox | صندوق شخصی</title>
<style nonce="__NONCE__">
:root{color-scheme:light;--ink:#172b3b;--muted:#607586;--accent:#087e83;--accent-dark:#066169;--border:#dce7ea;--paper:#fff;--bg:#edf4f5;--danger:#a42c38}
*{box-sizing:border-box}body{margin:0;background:var(--bg);color:var(--ink);font-family:Tahoma,Arial,sans-serif;font-size:15px;line-height:1.75}button,input,textarea,select{font:inherit}button{cursor:pointer;min-height:44px;border-radius:10px;border:1px solid var(--border);background:white;color:var(--ink);padding:8px 14px}button:hover{border-color:var(--accent);background:#effafa}button:disabled{opacity:.55;cursor:not-allowed}.primary{color:white;background:var(--accent);border-color:var(--accent);font-weight:bold}.primary:hover{color:white;background:var(--accent-dark)}.danger{color:var(--danger)}button:focus-visible,input:focus-visible,select:focus-visible,textarea:focus-visible{outline:2px solid #148c99;outline-offset:2px}input,textarea,select{width:100%;border:1px solid #c9dade;border-radius:10px;background:#fff;padding:10px 12px;color:var(--ink);min-height:44px}textarea{resize:vertical;min-height:105px}label{display:block;font-weight:bold;margin-bottom:5px;font-size:13px}small,.muted{color:var(--muted);font-size:13px}.ltr{direction:ltr;text-align:left}header{background:#123d4c;color:white;padding:19px max(16px,calc((100vw - 1060px)/2));display:flex;justify-content:space-between;align-items:center;gap:12px}.brand{display:flex;gap:12px;align-items:center}.mark{width:43px;height:43px;border-radius:13px;background:#9be0d8;color:#123d4c;display:grid;place-items:center;font-size:25px;font-weight:bold}.brand strong{font-family:Arial,sans-serif;font-size:23px;letter-spacing:-.7px;line-height:1.2}.brand small{display:block;color:#b9dadd;font-size:12px}.header-action{background:transparent;color:#fff;border-color:#6292a0;font-size:13px}main{max-width:1060px;margin:auto;padding:26px 16px 46px}.card{background:var(--paper);border:1px solid var(--border);border-radius:16px;padding:20px;box-shadow:0 6px 24px #123d4c08}h1,h2,h3,p{margin:0}h1{font-size:25px;line-height:1.4}h2{font-size:17px;margin-bottom:14px}h3{font-size:15px}.login{max-width:430px;margin:55px auto}.login p{margin:12px 0 22px}.field{margin-bottom:13px}.full{width:100%}.status{margin-top:12px;min-height:24px;color:var(--accent-dark);white-space:pre-wrap;overflow-wrap:anywhere;font-size:13px}.error{color:var(--danger)}.hero{display:flex;justify-content:space-between;align-items:center;gap:16px;margin-bottom:20px}.usage{min-width:220px;max-width:320px;flex:0 1 36%;padding:13px 15px;border:1px solid #c9e8e5;border-radius:13px;background:#e1f4f1}.usage progress{width:100%;height:8px;accent-color:var(--accent);display:block;margin:7px 0}.usage strong{font-size:14px}.grid{display:grid;grid-template-columns: minmax(0,350px) minmax(0,1fr);gap:18px;align-items:start}.filters{display:grid;grid-template-columns:1fr 115px auto;gap:8px;margin-bottom:12px}.list{display:grid;gap:10px}.item{border:1px solid var(--border);border-radius:12px;padding:13px;overflow-wrap:anywhere}.item-head{display:flex;align-items:flex-start;justify-content:space-between;gap:10px}.type{display:inline-block;font-size:12px;padding:3px 8px;border-radius:7px;background:#e1f4f1;color:var(--accent-dark);white-space:nowrap}.desc{color:var(--muted);font-size:13px;margin:5px 0;white-space:pre-wrap}.meta{color:var(--muted);font-size:12px}.actions{display:flex;gap:7px;flex-wrap:wrap;margin-top:12px}.actions button{font-size:13px;min-height:40px;padding:7px 10px}.empty{padding:42px 12px;text-align:center;border:1px dashed #c9dade;border-radius:12px;color:var(--muted)}.pagination{display:flex;align-items:center;justify-content:space-between;margin-top:14px;gap:10px}.pagination button{font-size:13px}.message{margin:0 0 14px}.notice{font-size:12px;color:var(--muted);margin:8px 0 16px}dialog{border:1px solid var(--border);border-radius:17px;background:#fff;color:var(--ink);width:min(600px,calc(100% - 24px));max-height:85dvh;padding:20px;box-shadow:0 20px 70px #0004;overflow:auto}dialog::backdrop{background:#102b3b99}.dialog-top{display:flex;justify-content:space-between;align-items:center;gap:8px;margin-bottom:12px}.dialog-top h2{margin-bottom:0}.preview{white-space:pre-wrap;overflow-wrap:anywhere;text-align:start;border:1px solid var(--border);background:#f4f8f8;max-height:42dvh;overflow:auto;padding:12px;border-radius:10px;font:inherit}.share-url{margin-top:10px} [hidden]{display:none!important}
.list-heading{display:flex;align-items:center;justify-content:space-between;gap:12px;margin-bottom:14px;flex-wrap:wrap}.list-heading h2{margin-bottom:0}.cleanup-toggle{color:var(--danger);font-weight:bold;font-size:13px;border-color:#e9bec3}.cleanup-toggle[aria-pressed="true"]{background:#fceff0}.cleanup-panel{background:#fff5f5;border:1px solid #edcdd0;border-radius:12px;padding:12px;margin:12px 0}.cleanup-controls{display:flex;align-items:center;justify-content:space-between;gap:10px;flex-wrap:wrap}.check-label{display:flex;align-items:center;gap:9px;min-height:44px;margin:0;font-size:14px;cursor:pointer}.check-label input{width:22px;height:22px;min-height:0;margin:0;accent-color:var(--danger);flex:none}.cleanup-panel .notice{margin:4px 0}.delete-primary{background:var(--danger);color:white;border-color:var(--danger);font-weight:bold}.delete-primary:hover{background:#81232c;color:white;border-color:#81232c}.item.is-selected{border-color:#bb5360;background:#fff9f9}.selection-row{margin-top:7px}.review-list{max-height:36dvh;overflow:auto;list-style:none;padding:0;margin:12px 0;border:1px solid var(--border);border-radius:10px}.review-list li{padding:9px 12px;border-bottom:1px solid var(--border);overflow-wrap:anywhere;display:flex;justify-content:space-between;align-items:baseline;gap:10px}.review-list li:last-child{border-bottom:0}.review-list small{white-space:nowrap;flex:none}
@media(max-width:720px){main{padding-top:18px}.grid{grid-template-columns:1fr}.hero{align-items:flex-start;flex-direction:column}.usage{width:100%;max-width:none;min-width:0}.card{padding:15px}.login{margin:30px auto}.filters{grid-template-columns:1fr 108px}.filters button{grid-column:1/-1}.brand strong{font-size:21px}}
</style>
</head>
<body>
<header><div class="brand"><div class="mark" aria-hidden="true">▣</div><div><strong dir="ltr">MyCloudBox</strong><small>صندوق ابری شخصی</small></div></div><button id="logout" class="header-action" hidden>خروج</button></header>
<main>
<section id="login" class="card login"><h1>ورود به صندوق</h1><p class="muted">کلید خصوصی صندوق را وارد کنید. کلید فقط تا زمان باز بودن این صفحه نگه داشته می‌شود.</p><form id="loginForm"><label for="key">کلید دسترسی</label><input id="key" class="ltr" type="password" minlength="32" maxlength="512" required placeholder="BOX_ACCESS_TOKEN" autocomplete="off" spellcheck="false"><p id="loginStatus" class="status" role="status"></p><button id="loginButton" class="primary full">ورود</button></form></section>
<section id="workspace" hidden>
<div class="hero"><div><h1>صندوق من</h1><p class="muted">متن، کد، لینک و فایل‌های خود را ذخیره و به اشتراک بگذارید.</p></div><div class="usage"><strong id="usageCount">—</strong><progress id="usageProgress" max="52428800" value="0" aria-label="فضای مصرف‌شده"></progress><small id="usageText"></small></div></div>
<p id="status" class="status message" role="status"></p>
<div class="grid">
<section class="card"><h2>افزودن به صندوق</h2>
<form id="createForm">
<div class="field"><label for="kind">نوع محتوا</label><select id="kind" name="kind"><option value="text">یادداشت / متن</option><option value="link">لینک</option><option value="code">کد</option><option value="file">فایل / تصویر</option></select></div>
<div class="field"><label for="title">عنوان</label><input id="title" name="title" required maxlength="160" placeholder="عنوان مورد"></div>
<div class="field"><label for="category">دسته‌بندی (اختیاری)</label><input id="category" name="category" maxlength="80" placeholder="مثلاً پروژه InWorking"></div>
<div class="field"><label for="description">توضیحات (اختیاری)</label><input id="description" name="description" maxlength="500" placeholder="توضیح کوتاه"></div>
<div id="textField" class="field"><label for="text">محتوا</label><textarea id="text" name="text" required dir="auto" placeholder="متن خود را وارد کنید"></textarea><small>حداکثر ۶۴ KiB</small></div>
<div id="fileField" class="field" hidden><label for="file">انتخاب فایل</label><input id="file" name="file" type="file" disabled><small>حداکثر ۱ MiB برای هر فایل</small></div>
<button id="saveButton" class="primary full">ذخیره در صندوق</button>
</form>
</section>
<section class="card"><div class="list-heading"><h2>محتوای ذخیره‌شده</h2><button id="cleanupToggle" type="button" class="cleanup-toggle" aria-pressed="false" aria-controls="cleanupPanel">Delete | تمیزکاری</button></div>
<form id="searchForm" class="filters"><input id="search" aria-label="جست‌وجو در عنوان و دسته‌بندی" placeholder="جست‌وجو در عنوان، دسته و توضیحات" maxlength="120"><select id="filter" aria-label="نوع محتوا"><option value="">همه انواع</option><option value="text">متن</option><option value="link">لینک</option><option value="code">کد</option><option value="file">فایل</option></select><button>جست‌وجو</button></form>
<p id="resultCount" class="notice"></p>
<div id="cleanupPanel" class="cleanup-panel" hidden>
  <div class="cleanup-controls"><label class="check-label"><input id="selectPage" type="checkbox" disabled> انتخاب همهٔ موارد این صفحه</label><button id="deleteSelected" class="delete-primary" type="button" disabled>Delete | حذف انتخاب‌شده‌ها</button></div>
  <p id="selectedCount" class="notice" role="status">هیچ موردی انتخاب نشده است.</p>
  <p class="notice">انتخاب فقط مربوط به صفحهٔ فعلی است. پیش از حذف، فهرست موارد را تأیید کنید.</p>
</div>
<div id="list" class="list"></div>
<div class="pagination"><button id="prev" disabled>قبلی</button><small id="pageLabel"></small><button id="next" disabled>بعدی</button></div>
</section>
</div></section>
</main>
<dialog id="detail"><div class="dialog-top"><h2 id="detailTitle"></h2><button id="closeDetail" aria-label="بستن">×</button></div><p id="detailMeta" class="muted"></p><p id="detailDesc" class="desc"></p><pre id="preview" class="preview" dir="auto"></pre><div id="detailActions" class="actions"></div><p id="detailStatus" class="status" role="status"></p></dialog>
<dialog id="shareDialog"><div class="dialog-top"><h2>لینک اشتراک‌گذاری</h2><button id="closeShare" aria-label="بستن">×</button></div><p class="notice">هر کسی که لینک را داشته باشد تا پایان اعتبار می‌تواند مورد را بدون کلید صندوق دریافت کند. ساخت لینک جدید، لینک قبلی همین مورد را غیرفعال می‌کند.</p><label for="hours">مدت اعتبار</label><select id="hours"><option value="1">۱ ساعت</option><option value="24" selected>۲۴ ساعت</option><option value="168">۷ روز</option></select><div class="actions"><button id="makeShare" class="primary">ساخت لینک</button><button id="revokeShare" class="danger">لغو لینک فعال</button></div><div id="shareResult" hidden><input id="shareUrl" class="ltr share-url" readonly aria-label="نشانی اشتراک"><p id="expires" class="muted"></p><div class="actions"><button id="copyShare">کپی لینک</button><button id="sendShare" hidden>اشتراک با برنامه دیگر</button></div></div><p id="shareStatus" class="status" role="status"></p></dialog>
<dialog id="deleteDialog" aria-labelledby="deleteTitle"><div class="dialog-top"><h2 id="deleteTitle">تأیید حذف دائمی</h2></div><p id="deleteSummary"></p><ul id="deleteReview" class="review-list"></ul><p class="notice">محتوای انتخاب‌شده و لینک‌های اشتراک آن حذف می‌شوند. این عمل در صندوق قابل بازگشت نیست.</p><div class="actions"><button id="confirmBulkDelete" type="button" class="delete-primary">Delete | حذف دائمی</button><button id="cancelBulkDelete" type="button">انصراف</button></div><p id="deleteStatus" class="status" role="status"></p></dialog>
<script nonce="__NONCE__">
"use strict";
const $=id=>document.getElementById(id);
let token="",page=1,totalPages=1,shareId="",epoch=0,searchEpoch=0;
let cleanupMode=false,cleanupBusy=false,loadingItems=false,visibleItems=[],pendingDeleteItems=[];
const selectedIds=new Set();
const labels={text:"متن",link:"لینک",code:"کد",file:"فایل"};
const fmt=new Intl.NumberFormat("fa-IR",{maximumFractionDigits:2});
const dateFmt=new Intl.DateTimeFormat("fa-IR",{dateStyle:"medium",timeStyle:"short"});
function bytes(n){return n>=1048576?fmt.format(n/1048576)+" MiB":n>=1024?fmt.format(n/1024)+" KiB":fmt.format(n)+" B";}
function date(s){try{return dateFmt.format(new Date(s));}catch(_){return s;}}
function message(id,text,error=false){$(id).textContent=text;$(id).classList.toggle("error",error);}
function localized(e){const t=e.message||String(e);return ({
 "Invalid box access key":"کلید دسترسی اشتباه است.",
 "MyCloudBox is not configured":"صندوق هنوز در Cloudflare تنظیم نشده است.",
 "Storage unavailable. Check D1 schema, bindings and Free plan quotas.":"دسترسی به پایگاه داده ممکن نیست. تنظیمات یا سهمیه D1 را بررسی کنید.",
 "The box is full. Delete some items first.":"صندوق پر شده است؛ ابتدا چند مورد حذف کنید.",
 "Text must be at most 64 KiB":"متن بیش از ۶۴ KiB است.",
 "File must be at most 1 MiB":"حجم فایل بیش از ۱ MiB است.",
 "Request too large":"حجم درخواست بیش از حد مجاز است.",
 "Enter a valid HTTP(S) URL":"یک نشانی معتبر اینترنتی وارد کنید.",
 "Only normal HTTP(S) URLs are allowed":"فقط نشانی‌های معمول HTTP یا HTTPS پذیرفته می‌شوند.",
 "Item not found":"مورد پیدا نشد.",
 "Select 1 to 100 valid item IDs":"موردهای معتبر برای حذف انتخاب کنید.",
 "Failed to fetch":"ارتباط با صندوق برقرار نشد."
 })[t]||t;}
async function api(path,options={}){
 const current=epoch, headers=new Headers(options.headers||{});headers.set("Authorization","Bearer "+token);
 const response=await fetch(path,{...options,headers,cache:"no-store",credentials:"omit",redirect:"error"});
 if(current!==epoch)throw Error("نشست تغییر کرده است.");
 if(!response.ok){let detail;try{detail=await response.json();}catch(_){}throw Error(detail?.error||("HTTP "+response.status));}
 return response;
}
async function data(path,options){return (await api(path,options)).json();}
function signOut(){
 epoch++;searchEpoch++;token="";page=1;shareId="";
 cleanupMode=false;cleanupBusy=false;loadingItems=false;visibleItems=[];pendingDeleteItems=[];selectedIds.clear();
 $("deleteDialog").close();$("deleteReview").replaceChildren();$("confirmBulkDelete").disabled=false;$("cancelBulkDelete").disabled=false;message("deleteStatus","");updateCleanupControls();
 $("workspace").hidden=true;$("logout").hidden=true;$("login").hidden=false;
 $("list").replaceChildren();$("createForm").reset();$("searchForm").reset();$("key").value="";
 $("detail").close();$("shareDialog").close();$("detailTitle").textContent="";$("detailMeta").textContent="";
 $("detailDesc").textContent="";$("preview").textContent="";$("detailActions").replaceChildren();$("shareUrl").value="";$("shareResult").hidden=true;
 message("status","");message("loginStatus","");message("detailStatus","");message("shareStatus","");toggleKind();
}
function el(tag,cls,text){const e=document.createElement(tag);if(cls)e.className=cls;if(text!==undefined)e.textContent=text;return e;}
function btn(text,callback,cls){const b=el("button",cls,text);b.type="button";b.addEventListener("click",callback);return b;}
function updateUsage(u){
 $("usageCount").textContent=fmt.format(u.count)+" از "+fmt.format(u.max_items)+" مورد";
 $("usageProgress").max=u.max_bytes;$("usageProgress").value=u.bytes;
 $("usageText").textContent=bytes(u.bytes)+" از "+bytes(u.max_bytes)+" فضای محتوا";
}
function selectedItems(){return visibleItems.filter(item=>selectedIds.has(item.id));}
function selectedSize(items){return items.reduce((sum,item)=>sum+Number(item.size||0),0);}
function updateCleanupControls(){
 const items=selectedItems(),disabled=loadingItems||cleanupBusy;
 $("cleanupToggle").setAttribute("aria-pressed",String(cleanupMode));
 $("cleanupToggle").textContent=cleanupMode?"پایان تمیزکاری":"Delete | تمیزکاری";
 $("cleanupToggle").disabled=cleanupBusy;
 $("cleanupPanel").hidden=!cleanupMode;
 $("selectPage").checked=visibleItems.length>0&&items.length===visibleItems.length;
 $("selectPage").indeterminate=items.length>0&&items.length<visibleItems.length;
 $("selectPage").disabled=disabled||!visibleItems.length;
 $("deleteSelected").disabled=disabled||!items.length;
 $("selectedCount").textContent=items.length?fmt.format(items.length)+" مورد انتخاب‌شده • "+bytes(selectedSize(items)):"هیچ موردی انتخاب نشده است.";
}
function renderItems(){
 const list=$("list");list.replaceChildren();updateCleanupControls();
 if(!visibleItems.length){list.append(el("div","empty",loadingItems?"در حال دریافت…":"موردی پیدا نشد."));return;}
 for(const item of visibleItems){
  const card=el("article","item"),head=el("div","item-head");
  head.append(el("h3","",item.title),el("span","type",labels[item.kind]||item.kind));card.append(head);
  if(item.category)card.append(el("p","desc",item.category));
  if(item.description)card.append(el("p","desc",item.description));
  const shared=item.share_until>Date.now()?" • لینک فعال":"";
  card.append(el("div","meta",bytes(item.size)+" • "+date(item.created_at)+shared));
  if(cleanupMode){
   if(item.kind==="file"&&item.filename!==item.title)card.append(el("div","meta",item.filename));
   const label=el("label","check-label selection-row");const checkbox=el("input");
   checkbox.type="checkbox";checkbox.checked=selectedIds.has(item.id);checkbox.disabled=loadingItems||cleanupBusy;
   checkbox.setAttribute("aria-label","انتخاب برای حذف: "+item.title);
   card.classList.toggle("is-selected",checkbox.checked);
   checkbox.addEventListener("change",()=>{
    if(loadingItems||cleanupBusy)return;
    if(checkbox.checked)selectedIds.add(item.id);else selectedIds.delete(item.id);
    card.classList.toggle("is-selected",checkbox.checked);updateCleanupControls();
   });
   label.append(checkbox,el("span","","انتخاب برای حذف"));card.append(label);
  }else{
   const actions=el("div","actions");
   actions.append(btn("باز کردن",()=>openItem(item)),btn("دریافت",()=>downloadItem(item)),btn("اشتراک",()=>openShare(item)),btn("Delete | حذف",()=>deleteItem(item),"danger"));
   card.append(actions);
  }
  list.append(card);
 }
}
async function load(reset=false){
 if(reset)page=1;
 const version=++searchEpoch;
 loadingItems=true;selectedIds.clear();renderItems();
 try{
  const params=new URLSearchParams({q:$("search").value.trim(),kind:$("filter").value,page:String(page)});
  const d=await data("/v1/items?"+params);
  if(version!==searchEpoch)return;
  totalPages=Math.max(1,Math.ceil(d.matched/d.page_size));
  if(page>totalPages){page=totalPages;return load();}
  updateUsage(d.usage);
  $("resultCount").textContent=fmt.format(d.matched)+" مورد";
  $("prev").disabled=page===1;$("next").disabled=page>=totalPages;
  $("pageLabel").textContent="صفحه "+fmt.format(page)+" از "+fmt.format(totalPages);
  visibleItems=d.items;
 }finally{
  if(version===searchEpoch){loadingItems=false;selectedIds.clear();renderItems();}
 }
}
$("cleanupToggle").addEventListener("click",()=>{
 if(cleanupBusy)return;
 cleanupMode=!cleanupMode;selectedIds.clear();renderItems();
});
$("selectPage").addEventListener("change",()=>{
 if(loadingItems||cleanupBusy||!cleanupMode)return;
 selectedIds.clear();
 if($("selectPage").checked)for(const item of visibleItems)selectedIds.add(item.id);
 renderItems();
});
$("deleteSelected").addEventListener("click",()=>{
 if(loadingItems||cleanupBusy||!cleanupMode)return;
 const items=selectedItems();if(!items.length)return;
 pendingDeleteItems=items.slice();
 $("deleteSummary").textContent=fmt.format(items.length)+" مورد • "+bytes(selectedSize(items))+" از محتوای صندوق";
 const review=$("deleteReview");review.replaceChildren();
 for(const item of items){const row=el("li");row.append(el("span","",item.title),el("small","",bytes(item.size)));review.append(row);}
 message("deleteStatus","");$("deleteDialog").showModal();
 $("cancelBulkDelete").focus();
});
$("cancelBulkDelete").addEventListener("click",()=>{if(!cleanupBusy)$("deleteDialog").close();});
$("deleteDialog").addEventListener("cancel",e=>{if(cleanupBusy)e.preventDefault();});
$("deleteDialog").addEventListener("close",()=>{if(!cleanupBusy){pendingDeleteItems=[];$("deleteReview").replaceChildren();message("deleteStatus","");}});
$("confirmBulkDelete").addEventListener("click",async()=>{
 if(!token||cleanupBusy||!$("deleteDialog").open||!pendingDeleteItems.length)return;
 const current=epoch,ids=pendingDeleteItems.map(item=>item.id);
 cleanupBusy=true;$("confirmBulkDelete").disabled=true;$("cancelBulkDelete").disabled=true;updateCleanupControls();
 message("deleteStatus","در حال حذف موارد انتخاب‌شده…");
 try{
  const result=await data("/v1/items/bulk-delete",{method:"POST",headers:{"Content-Type":"application/json"},body:JSON.stringify({ids})});
  if(epoch!==current)return;
  selectedIds.clear();pendingDeleteItems=[];$("deleteReview").replaceChildren();$("deleteDialog").close();
  const report=fmt.format(result.deleted)+" مورد حذف شد."+(result.deleted<result.requested?" سایر موارد قبلاً حذف شده بودند.":"");
  try{await load();if(epoch===current)message("status",report);}
  catch(e){if(epoch===current)message("status",report+" به‌روزرسانی فهرست ناموفق بود؛ دوباره جست‌وجو کنید.",true);}
 }catch(e){if(epoch===current&&token)message("deleteStatus",localized(e),true);}
 finally{
  if(epoch===current){cleanupBusy=false;$("confirmBulkDelete").disabled=false;$("cancelBulkDelete").disabled=false;renderItems();}
 }
});
async function refresh(reset=false){try{await load(reset);}catch(e){if(token)message("status",localized(e),true);}}
$("loginForm").addEventListener("submit",async e=>{
 e.preventDefault();const button=$("loginButton");button.disabled=true;message("loginStatus","در حال اتصال…");token=$("key").value.trim();epoch++;
 try{await load(true);$("key").value="";$("login").hidden=true;$("workspace").hidden=false;$("logout").hidden=false;message("loginStatus","");}
 catch(err){token="";message("loginStatus",localized(err),true);}
 finally{button.disabled=false;}
});
$("logout").addEventListener("click",signOut);
function toggleKind(){
 const isFile=$("kind").value==="file";$("fileField").hidden=!isFile;$("file").disabled=!isFile;$("file").required=isFile;
 $("textField").hidden=isFile;$("text").disabled=isFile;$("text").required=!isFile;
}
$("kind").addEventListener("change",toggleKind);
$("file").addEventListener("change",()=>{if(!$("title").value && $("file").files[0])$("title").value=$("file").files[0].name.slice(0,160);});
$("createForm").addEventListener("submit",async e=>{
 e.preventDefault();const b=$("saveButton");b.disabled=true;message("status","در حال ذخیره…");
 try{
  const file=$("file").files[0];if($("kind").value==="file"&&file?.size>1048576)throw Error("File must be at most 1 MiB");
  if($("kind").value!=="file"&&new TextEncoder().encode($("text").value).length>65536)throw Error("Text must be at most 64 KiB");
  const form=new FormData($("createForm"));await data("/v1/items",{method:"POST",body:form});
  $("createForm").reset();toggleKind();$("searchForm").reset();await refresh(true);message("status","با موفقیت ذخیره شد.");
 }catch(err){if(token)message("status",localized(err),true);}finally{b.disabled=false;}
});
$("searchForm").addEventListener("submit",e=>{e.preventDefault();refresh(true);});
$("filter").addEventListener("change",()=>refresh(true));
$("prev").addEventListener("click",()=>{if(page>1){page--;refresh();}});
$("next").addEventListener("click",()=>{if(page<totalPages){page++;refresh();}});
async function copy(text,id){
 try{await navigator.clipboard.writeText(text);message(id,"کپی شد.");}
 catch(_){message(id,"کپی خودکار ممکن نیست؛ متن یا لینک را دستی انتخاب و کپی کنید.",true);}
}
async function downloadItem(item){
 try{
  const res=await api("/v1/items/"+item.id+"/download"), blob=await res.blob();
  const url=URL.createObjectURL(blob), a=el("a");a.href=url;a.download=item.filename;
  document.body.append(a);a.click();a.remove();setTimeout(()=>URL.revokeObjectURL(url),2000);
 }catch(e){if(token)message("status",localized(e),true);}
}
async function openItem(item){
 try{
  const d=await data("/v1/items/"+item.id);$("detailTitle").textContent=d.item.title;
  $("detailMeta").textContent=bytes(d.item.size)+" • "+date(d.item.created_at);
  $("detailDesc").textContent=d.item.description||"";
  $("preview").textContent=d.text??("فایل: "+d.item.filename+"\nبرای دریافت، دکمه دانلود را انتخاب کنید.");
  $("detailActions").replaceChildren(btn("دانلود",()=>downloadItem(d.item)));
  if(d.text!==null)$("detailActions").append(btn("کپی محتوا",()=>copy(d.text,"detailStatus")));
  message("detailStatus","");$("detail").showModal();
 }catch(e){if(token)message("status",localized(e),true);}
}
$("closeDetail").addEventListener("click",()=>$("detail").close());
async function deleteItem(item){if(!confirm("مورد «"+item.title+"» و لینک آن برای همیشه حذف شود؟"))return;
 try{await data("/v1/items/"+item.id,{method:"DELETE"});await refresh();message("status","مورد حذف شد.");}
 catch(e){if(token)message("status",localized(e),true);}
}
function openShare(item){
 shareId=item.id;$("shareResult").hidden=true;$("shareUrl").value="";$("expires").textContent="";
 message("shareStatus",item.share_until>Date.now()?"این مورد لینک فعال دارد. می‌توانید لینک جدید بسازید یا لینک قبلی را لغو کنید.":"");
 $("shareDialog").showModal();
}
$("closeShare").addEventListener("click",()=>$("shareDialog").close());
$("makeShare").addEventListener("click",async()=>{
 const b=$("makeShare"),id=shareId;b.disabled=true;$("revokeShare").disabled=true;
 try{
  const d=await data("/v1/items/"+id+"/share",{method:"POST",headers:{"Content-Type":"application/json"},body:JSON.stringify({hours:Number($("hours").value)})});
  if(shareId!==id||!$("shareDialog").open){await refresh();return;}
  $("shareUrl").value=d.url;$("expires").textContent="اعتبار تا "+date(d.expires_at);
  $("shareResult").hidden=false;$("sendShare").hidden=!navigator.share;
  message("shareStatus","لینک ساخته شد.");await refresh();
 }catch(e){if(token)message("shareStatus",localized(e),true);}finally{b.disabled=false;$("revokeShare").disabled=false;}
});
$("revokeShare").addEventListener("click",async()=>{
 if(!confirm("لینک اشتراک‌گذاری این مورد غیرفعال شود؟"))return;const id=shareId;
 $("makeShare").disabled=true;$("revokeShare").disabled=true;
 try{await data("/v1/items/"+id+"/share",{method:"DELETE"});if(shareId===id){$("shareResult").hidden=true;$("shareUrl").value="";message("shareStatus","لینک غیرفعال شد.");}await refresh();}
 catch(e){if(token)message("shareStatus",localized(e),true);}finally{$("makeShare").disabled=false;$("revokeShare").disabled=false;}
});
$("copyShare").addEventListener("click",()=>copy($("shareUrl").value,"shareStatus"));
$("sendShare").addEventListener("click",async()=>{try{await navigator.share({title:"MyCloudBox",url:$("shareUrl").value});}catch(e){if(e.name!=="AbortError")message("shareStatus","اشتراک خودکار ممکن نیست؛ لینک را کپی کنید.",true);}});
toggleKind();updateCleanupControls();
</script>
</body></html>`;
