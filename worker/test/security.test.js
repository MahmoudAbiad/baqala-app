import assert from "node:assert/strict";
import test from "node:test";
import {
  MAX_FAILURES,
  WINDOW_MS,
  emptyState,
  evaluate,
  onFailure,
  onSuccess,
} from "../src/authguard.js";
import { validateProduct, validateShop } from "../src/validate.js";

const T0 = 1_800_000_000_000;

test("قفل بعد 5 محاولات فاشلة خلال النافذة", () => {
  let s = emptyState();
  for (let i = 0; i < MAX_FAILURES - 1; i++) {
    s = onFailure(s, T0 + i * 1000);
    assert.equal(evaluate(s, T0 + i * 1000).locked, false);
  }
  s = onFailure(s, T0 + 5000);
  const verdict = evaluate(s, T0 + 5000);
  assert.equal(verdict.locked, true);
  assert.ok(verdict.retryAfterSec >= 14 * 60 && verdict.retryAfterSec <= 15 * 60);
});

test("القفل يتصاعد مع التكرار وينتهي بوقته", () => {
  let s = emptyState();
  for (let i = 0; i < MAX_FAILURES; i++) s = onFailure(s, T0);
  const firstLock = s.lockedUntil - T0;
  const after = s.lockedUntil + 1;
  assert.equal(evaluate(s, after).locked, false);
  for (let i = 0; i < MAX_FAILURES; i++) s = onFailure(s, after);
  assert.equal(s.lockedUntil - after, firstLock * 2);
});

test("فشل متباعد خارج النافذة لا يقفل", () => {
  let s = emptyState();
  for (let i = 0; i < MAX_FAILURES * 2; i++) {
    s = onFailure(s, T0 + i * (WINDOW_MS + 1));
    assert.equal(evaluate(s, T0 + i * (WINDOW_MS + 1)).locked, false);
  }
});

test("النجاح يصفّر العداد والأقفال", () => {
  let s = emptyState();
  for (let i = 0; i < MAX_FAILURES; i++) s = onFailure(s, T0);
  assert.equal(evaluate(s, T0).locked, true);
  s = onSuccess();
  assert.deepEqual(s, emptyState());
  assert.equal(evaluate(s, T0).locked, false);
});

test("رفض طابع زمني من المستقبل البعيد للمنتج والمحل", () => {
  const future = T0 + 60 * 60_000; // ساعة للأمام
  const product = {
    id: "abc-123", name: "سكر أبيض", price: 25,
    category: "مشروبات وأكل جاهز", unit: "كغ", available: true,
    updatedAt: future,
  };
  assert.equal(validateProduct(product, T0).ok, false);
  assert.equal(validateProduct({ ...product, updatedAt: T0 + 4 * 60_000 }, T0).ok, true);
  const shop = { name: "إسبريسو أبو محمود", isOpen: true, message: "", updatedAt: future };
  assert.equal(validateShop(shop, T0).ok, false);
  assert.equal(validateShop({ ...shop, updatedAt: T0 }, T0).ok, true);
});
