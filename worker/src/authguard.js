// منطق نقي لتقييد تخمين رمز الإدارة — قابل للاختبار بـ node --test.
// القاعدة: 5 محاولات فاشلة خلال 15 دقيقة لكل IP => قفل تصاعدي
// (15د، 30د، ساعة، ساعتان... بسقف 24 ساعة). النجاح يصفّر كل شيء.

export const MAX_FAILURES = 5;
export const WINDOW_MS = 15 * 60_000;
const BASE_LOCK_MS = 15 * 60_000;
const MAX_LOCK_MS = 24 * 60 * 60_000;

/** حالة فارغة لعنوان لم يفشل بعد. */
export function emptyState() {
  return { failures: 0, windowStart: 0, lockedUntil: 0, lockCount: 0 };
}

/** هل العنوان مقفل الآن؟ يرجع { locked, retryAfterSec }. */
export function evaluate(state, now) {
  if (state && state.lockedUntil > now) {
    return { locked: true, retryAfterSec: Math.ceil((state.lockedUntil - now) / 1000) };
  }
  return { locked: false, retryAfterSec: 0 };
}

/** يسجل محاولة فاشلة ويرجع الحالة الجديدة (قد تتضمن قفلاً). */
export function onFailure(state, now) {
  const s = { ...emptyState(), ...(state ?? {}) };
  // نافذة منتهية أو قفل منتهٍ: نبدأ عدّاً جديداً لكن نحتفظ بعدّاد الأقفال للتصعيد
  if (now - s.windowStart >= WINDOW_MS || (s.lockedUntil && s.lockedUntil <= now)) {
    s.failures = 0;
    s.windowStart = now;
    s.lockedUntil = 0;
  }
  if (!s.windowStart) s.windowStart = now;
  s.failures += 1;
  if (s.failures >= MAX_FAILURES) {
    s.lockCount += 1;
    const lockMs = Math.min(BASE_LOCK_MS * 2 ** (s.lockCount - 1), MAX_LOCK_MS);
    s.lockedUntil = now + lockMs;
    s.failures = 0;
    s.windowStart = now;
  }
  return s;
}

/** نجاح الدخول يصفّر العداد والأقفال معاً. */
export function onSuccess() {
  return emptyState();
}
