// API تطبيق البقالة على Cloudflare Workers + D1.
// قراءة عامة للزباين، كتابة للإدارة فقط بترويسة X-Admin-Pin
// (يقارن الـ Worker تجزئة SHA-256 للرمز مع سر ADMIN_PIN_HASH).
import {
  isValidId,
  sha256Hex,
  timingSafeEqual,
  validateProduct,
  validateShop,
} from "./validate.js";
import { emptyState, evaluate, onFailure } from "./authguard.js";

const APK_URL =
  "https://github.com/MahmoudAbiad/baqala-app/releases/latest/download/baqala.apk";

// حد معدل بسيط بالذاكرة (لكل isolate): يكفي لمنع الإساءة العابرة بلا تعقيد.
const hits = new Map();
function rateLimited(request, limitPerMinute) {
  const ip = request.headers.get("CF-Connecting-IP") ?? "unknown";
  const windowStart = Math.floor(Date.now() / 60_000);
  const key = `${ip}:${windowStart}`;
  const count = (hits.get(key) ?? 0) + 1;
  hits.set(key, count);
  if (hits.size > 10_000) hits.clear();
  return count > limitPerMinute;
}

function corsHeaders(request) {
  // التطبيق الأصلي لا يحتاج CORS؛ نقيّده على نطاق محمود لأي صفحة ويب مستقبلية.
  const origin = request.headers.get("Origin") ?? "";
  const allowed = origin === "https://abiad.me" || origin.endsWith(".abiad.me");
  return allowed ? { "Access-Control-Allow-Origin": origin, Vary: "Origin" } : {};
}

function json(request, body, status = 200, extraHeaders = {}) {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      ...corsHeaders(request),
      ...extraHeaders,
    },
  });
}

function productRow(row) {
  return {
    id: row.id,
    name: row.name,
    price: row.price,
    category: row.category,
    unit: row.unit,
    available: row.available === 1,
    imageUrl: row.has_image ? `/api/products/${row.id}/image?v=${row.updated_at}` : null,
    updatedAt: row.updated_at,
  };
}

async function isAdmin(request, env) {
  if (!env.ADMIN_PIN_HASH) return null; // الإدارة غير مهيأة بعد
  const pin = request.headers.get("X-Admin-Pin");
  if (!pin) return false;
  return timingSafeEqual(await sha256Hex(pin), env.ADMIN_PIN_HASH.toLowerCase());
}

// تقييد تخمين الرمز: جدول محاولات فاشلة في D1 لكل IP، قفل تصاعدي،
// وفشل مغلق — إن تعطل المقيّد تُرفض الكتابة بدل فتح باب التخمين.
let authTableReady = false;
async function ensureAuthTable(env) {
  if (authTableReady) return;
  await env.DB.prepare(
    `CREATE TABLE IF NOT EXISTS auth_attempts (
       ip TEXT PRIMARY KEY, failures INTEGER NOT NULL DEFAULT 0,
       window_start INTEGER NOT NULL DEFAULT 0,
       locked_until INTEGER NOT NULL DEFAULT 0,
       lock_count INTEGER NOT NULL DEFAULT 0)`,
  ).run();
  authTableReady = true;
}

async function requireAdmin(request, env) {
  if (!env.ADMIN_PIN_HASH) {
    return json(request, { error: "الإدارة غير مهيأة على الخادم بعد" }, 503);
  }
  const ip = request.headers.get("CF-Connecting-IP") ?? "unknown";
  const now = Date.now();
  let state;
  try {
    await ensureAuthTable(env);
    const row = await env.DB.prepare("SELECT * FROM auth_attempts WHERE ip = ?")
      .bind(ip)
      .first();
    state = row
      ? {
          failures: row.failures,
          windowStart: row.window_start,
          lockedUntil: row.locked_until,
          lockCount: row.lock_count,
        }
      : emptyState();
  } catch (err) {
    console.error(err);
    return json(request, { error: "خدمة الإدارة غير متاحة مؤقتاً" }, 503);
  }

  const { locked, retryAfterSec } = evaluate(state, now);
  if (locked) {
    return json(
      request,
      { error: "محاولات كثيرة، انتظر ثم حاول من جديد" },
      429,
      { "Retry-After": String(retryAfterSec) },
    );
  }

  const ok = await isAdmin(request, env);
  try {
    if (ok) {
      await env.DB.prepare("DELETE FROM auth_attempts WHERE ip = ?").bind(ip).run();
    } else {
      const next = onFailure(state, now);
      await env.DB.prepare(
        `INSERT INTO auth_attempts (ip, failures, window_start, locked_until, lock_count)
         VALUES (?, ?, ?, ?, ?)
         ON CONFLICT(ip) DO UPDATE SET failures = excluded.failures,
           window_start = excluded.window_start,
           locked_until = excluded.locked_until,
           lock_count = excluded.lock_count`,
      )
        .bind(ip, next.failures, next.windowStart, next.lockedUntil, next.lockCount)
        .run();
      const after = evaluate(next, now);
      if (after.locked) {
        return json(
          request,
          { error: "محاولات كثيرة، انتظر ثم حاول من جديد" },
          429,
          { "Retry-After": String(after.retryAfterSec) },
        );
      }
    }
  } catch (err) {
    console.error(err);
    return json(request, { error: "خدمة الإدارة غير متاحة مؤقتاً" }, 503);
  }
  if (!ok) return json(request, { error: "رمز الإدارة غير صحيح" }, 401);
  return null;
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const path = url.pathname;

    if (request.method === "OPTIONS") {
      return new Response(null, {
        status: 204,
        headers: {
          ...corsHeaders(request),
          "Access-Control-Allow-Methods": "GET, POST, PUT, DELETE, OPTIONS",
          "Access-Control-Allow-Headers": "Content-Type, X-Admin-Pin",
        },
      });
    }

    try {
      if (path === "/" && request.method === "GET") return landingPage(env);
      if (path.startsWith("/api/")) {
        const write = request.method !== "GET";
        if (rateLimited(request, write ? 60 : 300)) {
          return json(request, { error: "طلبات كثيرة، انتظر دقيقة" }, 429);
        }
        return await api(request, env, path);
      }
      return json(request, { error: "غير موجود" }, 404);
    } catch (err) {
      console.error(err);
      return json(request, { error: "خطأ داخلي بالخادم" }, 500);
    }
  },
};

async function api(request, env, path) {
  const method = request.method;

  if (path === "/api/shop" && method === "GET") {
    const row = await env.DB.prepare("SELECT * FROM shop WHERE id = 1").first();
    return json(request, {
      name: row?.name ?? "إسبريسو أبو محمود",
      isOpen: row ? row.is_open === 1 : true,
      message: row?.message ?? "",
      updatedAt: row?.updated_at ?? 0,
    });
  }

  if (path === "/api/shop" && method === "PUT") {
    const denied = await requireAdmin(request, env);
    if (denied) return denied;
    const { ok, error, value } = validateShop(await request.json().catch(() => null));
    if (!ok) return json(request, { error }, 400);
    // آخر كتابة تفوز: لا نكتب فوق حالة أحدث
    await env.DB.prepare(
      `INSERT INTO shop (id, name, is_open, message, updated_at) VALUES (1, ?, ?, ?, ?)
       ON CONFLICT(id) DO UPDATE SET name = excluded.name, is_open = excluded.is_open,
         message = excluded.message, updated_at = excluded.updated_at
       WHERE excluded.updated_at >= shop.updated_at`,
    )
      .bind(value.name, value.isOpen ? 1 : 0, value.message, value.updatedAt)
      .run();
    return json(request, { ok: true });
  }

  if (path === "/api/products" && method === "GET") {
    const { results } = await env.DB.prepare(
      `SELECT id, name, price, category, unit, available, updated_at,
              (image IS NOT NULL) AS has_image
       FROM products ORDER BY category, name`,
    ).all();
    return json(request, { products: results.map(productRow) }, 200, {
      "Cache-Control": "public, max-age=30",
    });
  }

  if (path === "/api/products" && method === "POST") {
    const denied = await requireAdmin(request, env);
    if (denied) return denied;
    const { ok, error, value } = validateProduct(await request.json().catch(() => null));
    if (!ok) return json(request, { error }, 400);

    const existing = await env.DB.prepare("SELECT updated_at FROM products WHERE id = ?")
      .bind(value.id)
      .first();
    if (existing && existing.updated_at > value.updatedAt) {
      return json(request, { error: "يوجد نسخة أحدث على الخادم" }, 409);
    }

    if (value.image) {
      await env.DB.prepare(
        `INSERT INTO products (id, name, price, category, unit, available, image, image_type, updated_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, 'image/jpeg', ?)
         ON CONFLICT(id) DO UPDATE SET name = excluded.name, price = excluded.price,
           category = excluded.category, unit = excluded.unit,
           available = excluded.available, image = excluded.image,
           image_type = excluded.image_type, updated_at = excluded.updated_at`,
      )
        .bind(
          value.id, value.name, value.price, value.category, value.unit,
          // D1 يخزن BLOB من ArrayBuffer؛ تمرير Uint8Array كان يخزن قيمة فارغة/تالفة
          value.available ? 1 : 0, value.image.buffer, value.updatedAt,
        )
        .run();
    } else {
      // بلا صورة جديدة: نحافظ على الصورة الموجودة إن وجدت
      await env.DB.prepare(
        `INSERT INTO products (id, name, price, category, unit, available, updated_at)
         VALUES (?, ?, ?, ?, ?, ?, ?)
         ON CONFLICT(id) DO UPDATE SET name = excluded.name, price = excluded.price,
           category = excluded.category, unit = excluded.unit,
           available = excluded.available, updated_at = excluded.updated_at`,
      )
        .bind(
          value.id, value.name, value.price, value.category, value.unit,
          value.available ? 1 : 0, value.updatedAt,
        )
        .run();
    }

    const row = await env.DB.prepare(
      `SELECT id, name, price, category, unit, available, updated_at,
              (image IS NOT NULL) AS has_image FROM products WHERE id = ?`,
    )
      .bind(value.id)
      .first();
    return json(request, { product: productRow(row) });
  }

  const imageMatch = path.match(/^\/api\/products\/([^/]+)\/image$/);
  if (imageMatch && method === "GET") {
    const id = decodeURIComponent(imageMatch[1]);
    if (!isValidId(id)) return json(request, { error: "معرّف غير صالح" }, 400);
    const row = await env.DB.prepare(
      "SELECT image, image_type, updated_at FROM products WHERE id = ?",
    )
      .bind(id)
      .first();
    if (!row?.image) return json(request, { error: "لا توجد صورة" }, 404);
    // D1 قد يرجع BLOB بصيغ مختلفة حسب العميل؛ نوحّدها إلى بايتات JPEG
    const bytes = row.image instanceof ArrayBuffer
      ? new Uint8Array(row.image)
      : Array.isArray(row.image)
        ? Uint8Array.from(row.image)
        : new Uint8Array(row.image);
    if (bytes.byteLength === 0) return json(request, { error: "لا توجد صورة" }, 404);
    const etag = `"${id}-${row.updated_at}"`;
    if (request.headers.get("If-None-Match") === etag) {
      return new Response(null, { status: 304, headers: { ETag: etag } });
    }
    return new Response(bytes, {
      headers: {
        "Content-Type": row.image_type ?? "image/jpeg",
        "Content-Length": String(bytes.byteLength),
        // الرابط يحمل ?v=updated_at فالمحتوى ثابت لكل رابط
        "Cache-Control": "public, max-age=31536000, immutable",
        ETag: etag,
      },
    });
  }

  const productMatch = path.match(/^\/api\/products\/([^/]+)$/);
  if (productMatch && method === "DELETE") {
    const denied = await requireAdmin(request, env);
    if (denied) return denied;
    const id = decodeURIComponent(productMatch[1]);
    if (!isValidId(id)) return json(request, { error: "معرّف غير صالح" }, 400);
    await env.DB.prepare("DELETE FROM products WHERE id = ?").bind(id).run();
    return json(request, { ok: true });
  }

  return json(request, { error: "غير موجود" }, 404);
}

/** صفحة هبوط بسيطة: اسم المحل وحالته وزر التحميل — الـ QR يفضّل أن يشير لها بعد النشر. */
async function landingPage(env) {
  let shop = { name: "إسبريسو أبو محمود", is_open: 1, message: "" };
  try {
    shop = (await env.DB.prepare("SELECT * FROM shop WHERE id = 1").first()) ?? shop;
  } catch {
    // القاعدة غير جاهزة بعد: نعرض الافتراضي
  }
  const open = shop.is_open === 1;
  const esc = (s) =>
    String(s ?? "").replace(/[&<>"']/g, (c) => ({
      "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;",
    })[c]);
  const html = `<!doctype html>
<html lang="ar" dir="rtl">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>${esc(shop.name)}</title>
<style>
  body{font-family:system-ui,sans-serif;background:#FAF7F0;color:#1F2421;
       display:flex;min-height:100vh;align-items:center;justify-content:center;margin:0;padding:20px;box-sizing:border-box}
  .card{background:#fff;border-radius:20px;padding:32px 24px;max-width:420px;width:100%;
        text-align:center;box-shadow:0 4px 24px rgba(0,0,0,.08)}
  h1{margin:0 0 12px;font-size:30px}
  .status{display:inline-block;padding:8px 20px;border-radius:999px;color:#fff;
          font-weight:bold;font-size:18px;background:${open ? "#2E9E57" : "#C62828"}}
  .msg{color:#555;margin:14px 0 0}
  a.btn{display:block;margin-top:26px;background:#1B6B3A;color:#fff;text-decoration:none;
        padding:16px;border-radius:14px;font-size:19px;font-weight:bold}
  .hint{color:#777;font-size:14px;margin-top:14px;line-height:1.7}
</style>
</head>
<body>
  <div class="card">
    <div style="font-size:52px">🧺</div>
    <h1>${esc(shop.name)}</h1>
    <span class="status">${open ? "فاتح الآن" : "مسكّر حالياً"}</span>
    ${shop.message ? `<p class="msg">${esc(shop.message)}</p>` : ""}
    <a class="btn" href="${APK_URL}">حمّل تطبيق المحل</a>
    <p class="hint">تصفّح المنتجات والأسعار من هاتفك، حتى بدون نت بعد أول فتح.<br>
    بعد التحميل اسمح بالتثبيت من المتصفح إذا طلب الهاتف ذلك.</p>
  </div>
</body>
</html>`;
  return new Response(html, {
    headers: { "Content-Type": "text/html; charset=utf-8", "Cache-Control": "public, max-age=60" },
  });
}
