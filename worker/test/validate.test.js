import assert from "node:assert/strict";
import test from "node:test";
import {
  isValidId,
  sha256Hex,
  timingSafeEqual,
  validateProduct,
  validateShop,
} from "../src/validate.js";

const base = {
  id: "abc-123",
  name: "سكر أبيض",
  price: 25,
  category: "مشروبات وأكل جاهز",
  unit: "كغ",
  available: true,
  updatedAt: 1700000000000,
};

test("منتج صالح يمر منظفاً", () => {
  const { ok, value } = validateProduct({ ...base, name: "  سكر أبيض  " });
  assert.equal(ok, true);
  assert.equal(value.name, "سكر أبيض");
  assert.equal(value.image, null);
});

test("السعر الغائب مسموح (السعر عند المحل)", () => {
  const { ok, value } = validateProduct({ ...base, price: null });
  assert.equal(ok, true);
  assert.equal(value.price, null);
});

test("رفض سعر سالب وتصنيف وهمي ومعرّف خبيث", () => {
  assert.equal(validateProduct({ ...base, price: -1 }).ok, false);
  assert.equal(validateProduct({ ...base, category: "أسلحة" }).ok, false);
  assert.equal(validateProduct({ ...base, id: "../etc/passwd" }).ok, false);
  assert.equal(validateProduct({ ...base, name: "س" }).ok, false);
});

test("صورة JPEG صغيرة تمر وغير JPEG ترفض", () => {
  const jpeg = Buffer.from([0xff, 0xd8, 0xff, 0xe0, 1, 2, 3]).toString("base64");
  assert.equal(validateProduct({ ...base, imageBase64: jpeg }).ok, true);
  const png = Buffer.from([0x89, 0x50, 0x4e, 0x47]).toString("base64");
  assert.equal(validateProduct({ ...base, imageBase64: png }).ok, false);
  const huge = Buffer.alloc(100_000, 0xff).toString("base64");
  assert.equal(validateProduct({ ...base, imageBase64: huge }).ok, false);
});

test("حالة المحل", () => {
  const { ok, value } = validateShop({
    name: "إسبريسو أبو محمود",
    isOpen: false,
    message: "نفتح الساعة ٤",
    updatedAt: 1700000000000,
  });
  assert.equal(ok, true);
  assert.equal(value.isOpen, false);
  assert.equal(validateShop({ name: "", updatedAt: 1 }).ok, false);
});

test("تجزئة PIN ومقارنة ثابتة الزمن", async () => {
  const hash = await sha256Hex("1234");
  assert.equal(hash.length, 64);
  assert.equal(timingSafeEqual(hash, hash), true);
  assert.equal(timingSafeEqual(hash, await sha256Hex("9999")), false);
  assert.equal(timingSafeEqual("", ""), false);
  assert.equal(isValidId("seed-choco-one-super"), true);
  assert.equal(isValidId("a/b"), false);
});
