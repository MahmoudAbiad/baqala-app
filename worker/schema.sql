-- قاعدة D1 (SQLite) لتطبيق البقالة.
-- الصور BLOB مضغوطة على الجهاز (<60KB عادة) — انظر README لسبب عدم استعمال R2 ومسار الترحيل إليه.
CREATE TABLE IF NOT EXISTS products (
  id         TEXT PRIMARY KEY,
  name       TEXT NOT NULL,
  price      REAL,                  -- ليرة جديدة، NULL = «السعر عند المحل»
  category   TEXT NOT NULL,
  unit       TEXT NOT NULL DEFAULT 'قطعة',
  available  INTEGER NOT NULL DEFAULT 1,
  image      BLOB,
  image_type TEXT,
  updated_at INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_products_category ON products (category, name);

CREATE TABLE IF NOT EXISTS shop (
  id         INTEGER PRIMARY KEY CHECK (id = 1),
  name       TEXT NOT NULL DEFAULT 'إسبريسو أبو محمود',
  is_open    INTEGER NOT NULL DEFAULT 1,
  message    TEXT NOT NULL DEFAULT '',
  updated_at INTEGER NOT NULL DEFAULT 0
);
INSERT OR IGNORE INTO shop (id, name, is_open, message, updated_at)
VALUES (1, 'إسبريسو أبو محمود', 1, '', 0);

-- محاولات تخمين رمز الإدارة الفاشلة لكل IP (قفل تصاعدي، انظر src/authguard.js)
CREATE TABLE IF NOT EXISTS auth_attempts (
  ip           TEXT PRIMARY KEY,
  failures     INTEGER NOT NULL DEFAULT 0,
  window_start INTEGER NOT NULL DEFAULT 0,
  locked_until INTEGER NOT NULL DEFAULT 0,
  lock_count   INTEGER NOT NULL DEFAULT 0
);
