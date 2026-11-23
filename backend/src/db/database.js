const fs = require('node:fs');
const path = require('node:path');
const { DatabaseSync } = require('node:sqlite');

const DEFAULT_DB_PATH = path.join(__dirname, '..', '..', 'data', 'd2c_fnb.sqlite');

function createDatabase(dbPath = DEFAULT_DB_PATH) {
  if (dbPath !== ':memory:') {
    const dir = path.dirname(dbPath);
    fs.mkdirSync(dir, { recursive: true });
  }

  const db = new DatabaseSync(dbPath);
  db.exec('PRAGMA foreign_keys = ON;');
  db.exec('PRAGMA journal_mode = WAL;');

  initSchema(db);
  return db;
}

function initSchema(db) {
  db.exec(`
    CREATE TABLE IF NOT EXISTS store_settings (
      id INTEGER PRIMARY KEY CHECK (id = 1),
      name TEXT NOT NULL,
      address TEXT NOT NULL,
      lat REAL NOT NULL,
      lng REAL NOT NULL,
      status TEXT NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'BUSY', 'CLOSED')),
      busy_until TEXT,
      busy_label TEXT,
      phone TEXT NOT NULL
    );

    CREATE TABLE IF NOT EXISTS store_regular_schedules (
      day_of_week INTEGER PRIMARY KEY CHECK (day_of_week BETWEEN 0 AND 6),
      is_open INTEGER NOT NULL DEFAULT 1,
      open_time TEXT NOT NULL,
      close_time TEXT NOT NULL
    );

    CREATE TABLE IF NOT EXISTS store_custom_schedules (
      id TEXT PRIMARY KEY,
      date TEXT NOT NULL UNIQUE,
      is_open INTEGER NOT NULL DEFAULT 0,
      open_time TEXT,
      close_time TEXT,
      note TEXT
    );

    CREATE TABLE IF NOT EXISTS categories (
      id TEXT PRIMARY KEY,
      name TEXT NOT NULL UNIQUE,
      sort_order INTEGER NOT NULL DEFAULT 0
    );

    CREATE TABLE IF NOT EXISTS dishes (
      id TEXT PRIMARY KEY,
      category_id TEXT NOT NULL,
      name TEXT NOT NULL,
      description TEXT NOT NULL DEFAULT '',
      base_price INTEGER NOT NULL CHECK (base_price >= 0),
      image_url TEXT NOT NULL DEFAULT '',
      is_available INTEGER NOT NULL DEFAULT 1,
      created_at TEXT NOT NULL,
      FOREIGN KEY (category_id) REFERENCES categories(id) ON DELETE CASCADE
    );

    CREATE TABLE IF NOT EXISTS option_groups (
      id TEXT PRIMARY KEY,
      dish_id TEXT NOT NULL,
      name TEXT NOT NULL,
      type TEXT NOT NULL CHECK (type IN ('SINGLE_REQUIRED', 'MULTI_OPTIONAL')),
      sort_order INTEGER NOT NULL DEFAULT 0,
      FOREIGN KEY (dish_id) REFERENCES dishes(id) ON DELETE CASCADE
    );

    CREATE TABLE IF NOT EXISTS option_items (
      id TEXT PRIMARY KEY,
      group_id TEXT NOT NULL,
      name TEXT NOT NULL,
      extra_price INTEGER NOT NULL DEFAULT 0,
      is_available INTEGER NOT NULL DEFAULT 1,
      FOREIGN KEY (group_id) REFERENCES option_groups(id) ON DELETE CASCADE
    );

    CREATE TABLE IF NOT EXISTS vouchers (
      id TEXT PRIMARY KEY,
      code TEXT NOT NULL UNIQUE,
      title TEXT NOT NULL,
      discount_type TEXT NOT NULL CHECK (discount_type IN ('PERCENT', 'FIXED')),
      discount_value INTEGER NOT NULL CHECK (discount_value > 0),
      max_discount_cap INTEGER,
      min_order_amount INTEGER NOT NULL DEFAULT 0 CHECK (min_order_amount >= 0),
      expires_at TEXT NOT NULL,
      max_uses INTEGER NOT NULL CHECK (max_uses > 0),
      used_count INTEGER NOT NULL DEFAULT 0 CHECK (used_count >= 0),
      is_active INTEGER NOT NULL DEFAULT 1
    );

    CREATE TABLE IF NOT EXISTS orders (
      id TEXT PRIMARY KEY,
      order_code TEXT NOT NULL UNIQUE,
      customer_name TEXT NOT NULL,
      customer_phone TEXT NOT NULL,
      delivery_address TEXT NOT NULL,
      delivery_lat REAL NOT NULL,
      delivery_lng REAL NOT NULL,
      distance_km REAL NOT NULL,
      shipping_partner TEXT NOT NULL CHECK (shipping_partner IN ('AHAMOVE', 'LALAMOVE')),
      dish_subtotal INTEGER NOT NULL,
      addon_subtotal INTEGER NOT NULL,
      voucher_code TEXT,
      voucher_discount INTEGER NOT NULL DEFAULT 0,
      shipping_fee INTEGER NOT NULL,
      total_amount INTEGER NOT NULL,
      payment_method TEXT NOT NULL CHECK (payment_method IN ('COD', 'PREPAID')),
      payment_status TEXT NOT NULL CHECK (payment_status IN ('UNPAID', 'PAID', 'REFUNDED')),
      cod_amount INTEGER NOT NULL DEFAULT 0,
      delivery_note TEXT NOT NULL DEFAULT '',
      order_status TEXT NOT NULL CHECK (order_status IN (
        'PENDING',
        'CONFIRMED',
        'REJECTED',
        'FINDING_DRIVER',
        'DRIVER_ARRIVED',
        'PICKED_UP',
        'DELIVERING',
        'DELIVERED'
      )),
      rejection_reason TEXT,
      refund_note TEXT,
      driver_name TEXT,
      driver_phone TEXT,
      driver_plate TEXT,
      partner_tracking_code TEXT,
      simulate_delay INTEGER NOT NULL DEFAULT 0,
      dispatched_at TEXT,
      status_updated_at TEXT NOT NULL,
      created_at TEXT NOT NULL
    );

    CREATE TABLE IF NOT EXISTS order_items (
      id TEXT PRIMARY KEY,
      order_id TEXT NOT NULL,
      dish_id TEXT NOT NULL,
      dish_name TEXT NOT NULL,
      base_price INTEGER NOT NULL,
      quantity INTEGER NOT NULL CHECK (quantity > 0),
      selected_options_json TEXT NOT NULL,
      addons_unit_price INTEGER NOT NULL DEFAULT 0,
      special_note TEXT NOT NULL DEFAULT '',
      line_total INTEGER NOT NULL,
      FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE
    );

    CREATE TABLE IF NOT EXISTS order_status_logs (
      id TEXT PRIMARY KEY,
      order_id TEXT NOT NULL,
      status TEXT NOT NULL,
      message TEXT NOT NULL,
      created_at TEXT NOT NULL,
      FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE
    );

    CREATE TABLE IF NOT EXISTS reviews (
      id TEXT PRIMARY KEY,
      order_id TEXT NOT NULL UNIQUE,
      rating INTEGER NOT NULL CHECK (rating BETWEEN 1 AND 5),
      comment TEXT NOT NULL DEFAULT '',
      created_at TEXT NOT NULL,
      FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE
    );
  `);
}

function withTransaction(db, fn) {
  db.exec('BEGIN IMMEDIATE');
  try {
    const result = fn();
    db.exec('COMMIT');
    return result;
  } catch (error) {
    try {
      db.exec('ROLLBACK');
    } catch (_) {
      // ignore rollback errors
    }
    throw error;
  }
}

module.exports = {
  createDatabase,
  initSchema,
  withTransaction,
  DEFAULT_DB_PATH
};
