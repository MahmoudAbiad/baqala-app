// منطق نقي قابل للاختبار بـ node --test — نفس قواعد التطبيق
// (app/.../domain/ProductValidator.kt). عدّل الطرفين معاً دائماً.

export const CATEGORIES = [
  "مشروبات وأكل جاهز",
  "مشروبات ساخنة",
  "شاي وأعشاب",
  "مشروبات باردة",
  "بسكويت وكيك",
  "شوكولا وحلويات",
  "علكة وسكاكر",
  "موالح",
  "مواد غذائية",
  "ألبان وأجبان",
  "منظفات",
  "عناية شخصية",
  "أخرى",
];

export const MAX_IMAGE_BYTES = 90_000;
// سقف الطابع الزمني: لا كتابة من المستقبل البعيد حتى لا تُقفل بمنطق آخر كتابة تفوز
export const MAX_FUTURE_MS = 5 * 60_000;

function validTimestamp(updatedAt, now) {
  return Number.isFinite(updatedAt) && updatedAt > 0 && updatedAt <= now + MAX_FUTURE_MS;
}
const ID_PATTERN = /^[A-Za-z0-9_-]{1,64}$/;

/** يتحقق من منتج وارد. يرجع { ok, error?, value? } بقيم منظفة. */
export function validateProduct(input, now = Date.now()) {
  if (!input || typeof input !== "object") return fail("جسم الطلب غير صالح");
  const id = String(input.id ?? "");
  if (!ID_PATTERN.test(id)) return fail("معرّف المنتج غير صالح");

  const name = String(input.name ?? "").trim();
  if (name.length < 2 || name.length > 80) return fail("اسم المنتج غير صالح");

  let price = input.price ?? null;
  if (price !== null) {
    price = Number(price);
    // ليرة سورية جديدة: أرقام صغيرة، كسور بسيطة مسموحة (منزلتان عشريتان كحد أقصى)
    if (!Number.isFinite(price) || price < 0 || price > 1_000_000) {
      return fail("السعر غير صالح");
    }
    price = Math.round(price * 100) / 100;
  }

  const category = String(input.category ?? "");
  if (!CATEGORIES.includes(category)) return fail("التصنيف غير صالح");

  const unit = String(input.unit ?? "قطعة").trim().slice(0, 30) || "قطعة";
  const available = input.available !== false;
  const updatedAt = Number(input.updatedAt);
  if (!validTimestamp(updatedAt, now)) return fail("وقت التحديث غير صالح");

  let image = null;
  if (input.imageBase64 != null) {
    image = decodeBase64(input.imageBase64);
    if (!image) return fail("الصورة غير صالحة");
    if (image.byteLength > MAX_IMAGE_BYTES) return fail("الصورة كبيرة جداً");
    // JPEG فقط: يبدأ بـ FF D8
    if (image[0] !== 0xff || image[1] !== 0xd8) return fail("الصورة لازم تكون JPEG");
  }

  return { ok: true, value: { id, name, price, category, unit, available, updatedAt, image } };
}

export function validateShop(input, now = Date.now()) {
  if (!input || typeof input !== "object") return fail("جسم الطلب غير صالح");
  const name = String(input.name ?? "").trim();
  if (name.length < 1 || name.length > 60) return fail("اسم المحل غير صالح");
  const message = String(input.message ?? "").trim().slice(0, 120);
  const updatedAt = Number(input.updatedAt);
  if (!validTimestamp(updatedAt, now)) return fail("وقت التحديث غير صالح");
  return {
    ok: true,
    value: { name, isOpen: input.isOpen === true, message, updatedAt },
  };
}

export function isValidId(id) {
  return ID_PATTERN.test(String(id ?? ""));
}

function fail(error) {
  return { ok: false, error };
}

function decodeBase64(b64) {
  try {
    const binary = atob(String(b64));
    const bytes = new Uint8Array(binary.length);
    for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i);
    return bytes;
  } catch {
    return null;
  }
}

/** مقارنة ثابتة الزمن لتجزئات PIN حتى لا تتسرب عبر التوقيت. */
export function timingSafeEqual(a, b) {
  const left = String(a ?? "");
  const right = String(b ?? "");
  if (left.length !== right.length || left.length === 0) return false;
  let diff = 0;
  for (let i = 0; i < left.length; i++) diff |= left.charCodeAt(i) ^ right.charCodeAt(i);
  return diff === 0;
}

export async function sha256Hex(text) {
  const digest = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(text));
  return [...new Uint8Array(digest)].map((b) => b.toString(16).padStart(2, "0")).join("");
}
