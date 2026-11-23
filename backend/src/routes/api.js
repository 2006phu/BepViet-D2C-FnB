const express = require('express');
const { v4: uuidv4 } = require('uuid');
const { withTransaction } = require('../db/database');
const { validateVoucher, formatVoucher } = require('../services/voucherService');
const { evaluateStoreAvailability, getBusyDurationConfig } = require('../services/storeScheduleService');
const { quoteShipping } = require('../services/shippingAdapter');
const {
  DomainError,
  hydrateOrder,
  createOrder,
  confirmOrder,
  rejectOrder,
  callShipper,
  advanceShippingStatus,
  submitReview,
  buildReorderPayload
} = require('../services/orderService');

function formatFullMenu(db) {
  const categories = db.prepare('SELECT * FROM categories ORDER BY sort_order ASC, name ASC').all();
  const dishes = db.prepare('SELECT * FROM dishes ORDER BY created_at ASC, name ASC').all();
  const groups = db.prepare('SELECT * FROM option_groups ORDER BY sort_order ASC').all();
  const items = db.prepare('SELECT * FROM option_items ORDER BY rowid ASC').all();

  const itemsByGroup = new Map();
  for (const item of items) {
    if (!itemsByGroup.has(item.group_id)) itemsByGroup.set(item.group_id, []);
    itemsByGroup.get(item.group_id).push({
      id: item.id,
      groupId: item.group_id,
      name: item.name,
      extraPrice: Number(item.extra_price),
      isAvailable: Boolean(item.is_available)
    });
  }

  const groupsByDish = new Map();
  for (const grp of groups) {
    if (!groupsByDish.has(grp.dish_id)) groupsByDish.set(grp.dish_id, []);
    groupsByDish.get(grp.dish_id).push({
      id: grp.id,
      dishId: grp.dish_id,
      name: grp.name,
      type: grp.type,
      sortOrder: Number(grp.sort_order),
      items: itemsByGroup.get(grp.id) || []
    });
  }

  return {
    categories: categories.map((c) => ({
      id: c.id,
      name: c.name,
      sortOrder: Number(c.sort_order)
    })),
    dishes: dishes.map((d) => ({
      id: d.id,
      categoryId: d.category_id,
      name: d.name,
      description: d.description,
      basePrice: Number(d.base_price),
      imageUrl: d.image_url,
      isAvailable: Boolean(d.is_available),
      optionGroups: groupsByDish.get(d.id) || []
    }))
  };
}

function getFullStorePayload(db) {
  const store = db.prepare('SELECT * FROM store_settings WHERE id = 1').get();
  const availability = evaluateStoreAvailability(db);
  const regularSchedules = db
    .prepare('SELECT * FROM store_regular_schedules ORDER BY day_of_week ASC')
    .all()
    .map((r) => ({
      dayOfWeek: Number(r.day_of_week),
      isOpen: Boolean(r.is_open),
      openTime: r.open_time,
      closeTime: r.close_time
    }));

  const customSchedules = db
    .prepare('SELECT * FROM store_custom_schedules ORDER BY date ASC')
    .all()
    .map((c) => ({
      id: c.id,
      date: c.date,
      isOpen: Boolean(c.is_open),
      openTime: c.open_time,
      closeTime: c.close_time,
      note: c.note || ''
    }));

  return {
    store: {
      id: store.id,
      name: store.name,
      address: store.address,
      lat: Number(store.lat),
      lng: Number(store.lng),
      phone: store.phone,
      manualStatus: store.status,
      busyUntil: store.busy_until,
      busyLabel: store.busy_label
    },
    availability,
    regularSchedules,
    customSchedules
  };
}

function createApiRouter(db, io) {
  const router = express.Router();

  const handle = (fn) => (req, res) => {
    try {
      fn(req, res);
    } catch (err) {
      if (err instanceof DomainError) {
        return res.status(err.statusCode).json({ error: err.errorCode, message: err.message });
      }
      console.error('[API Error]', err);
      return res.status(500).json({ error: 'INTERNAL_ERROR', message: err.message || 'Lỗi máy chủ nội bộ' });
    }
  };

  router.get('/health', (_req, res) => {
    res.json({ ok: true, service: 'd2c-fnb-backend', timestamp: new Date().toISOString() });
  });

  // --- STORE & SCHEDULES ---
  router.get('/store', handle((_req, res) => {
    res.json(getFullStorePayload(db));
  }));

  router.patch('/store/status', handle((req, res) => {
    const status = String(req.body.status || '').toUpperCase();
    if (!['OPEN', 'BUSY', 'CLOSED'].includes(status)) {
      throw new DomainError('Trạng thái quán phải là OPEN, BUSY hoặc CLOSED.', 400);
    }

    let busyUntil = null;
    let busyLabel = null;
    if (status === 'BUSY') {
      const durationKey = req.body.durationKey || '30m';
      const config = getBusyDurationConfig(durationKey);
      const customMinutes = Number(req.body.customMinutes || 0);
      const minutes = config ? config.minutes : customMinutes;
      if (!minutes || minutes <= 0) {
        throw new DomainError('Vui lòng chọn thời lượng bận hợp lệ (15m, 30m, 1h, 1d).', 400);
      }
      busyUntil = new Date(Date.now() + minutes * 60000).toISOString();
      busyLabel = config ? config.label : `${minutes} phút`;
    }

    db.prepare('UPDATE store_settings SET status = ?, busy_until = ?, busy_label = ? WHERE id = 1')
      .run(status, busyUntil, busyLabel);

    const payload = getFullStorePayload(db);
    if (io) io.emit('store_status_updated', payload);
    res.json(payload);
  }));

  router.put('/store/schedules/regular', handle((req, res) => {
    const schedules = req.body.schedules;
    if (!Array.isArray(schedules) || schedules.length === 0) {
      throw new DomainError('Danh sách lịch hoạt động không hợp lệ.', 400);
    }

    const upsert = db.prepare(`
      INSERT INTO store_regular_schedules (day_of_week, is_open, open_time, close_time)
      VALUES (?, ?, ?, ?)
      ON CONFLICT(day_of_week) DO UPDATE SET
        is_open = excluded.is_open,
        open_time = excluded.open_time,
        close_time = excluded.close_time
    `);

    withTransaction(db, () => {
      for (const s of schedules) {
        const dow = Number(s.dayOfWeek);
        if (!Number.isInteger(dow) || dow < 0 || dow > 6) {
          throw new DomainError('dayOfWeek phải nằm trong khoảng 0..6.', 400);
        }
        upsert.run(dow, s.isOpen ? 1 : 0, s.openTime || '06:00', s.closeTime || '22:00');
      }
    });

    const payload = getFullStorePayload(db);
    if (io) io.emit('store_status_updated', payload);
    res.json(payload);
  }));

  router.post('/store/schedules/custom', handle((req, res) => {
    const date = String(req.body.date || '').trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) {
      throw new DomainError('Ngày tùy chỉnh phải theo định dạng YYYY-MM-DD.', 400);
    }
    const isOpen = req.body.isOpen ? 1 : 0;
    const openTime = isOpen ? String(req.body.openTime || '08:00') : null;
    const closeTime = isOpen ? String(req.body.closeTime || '20:00') : null;
    const note = String(req.body.note || '').trim();

    db.prepare(`
      INSERT INTO store_custom_schedules (id, date, is_open, open_time, close_time, note)
      VALUES (?, ?, ?, ?, ?, ?)
      ON CONFLICT(date) DO UPDATE SET
        is_open = excluded.is_open,
        open_time = excluded.open_time,
        close_time = excluded.close_time,
        note = excluded.note
    `).run(uuidv4(), date, isOpen, openTime, closeTime, note);

    const payload = getFullStorePayload(db);
    if (io) io.emit('store_status_updated', payload);
    res.status(201).json(payload);
  }));

  router.delete('/store/schedules/custom/:id', handle((req, res) => {
    db.prepare('DELETE FROM store_custom_schedules WHERE id = ?').run(req.params.id);
    const payload = getFullStorePayload(db);
    if (io) io.emit('store_status_updated', payload);
    res.json(payload);
  }));

  // --- MENU MANAGEMENT ---
  router.get('/menu', handle((_req, res) => {
    res.json(formatFullMenu(db));
  }));

  router.post('/categories', handle((req, res) => {
    const name = String(req.body.name || '').trim();
    if (!name) throw new DomainError('Tên nhóm món không được để trống.', 400);
    const id = uuidv4();
    const sortOrder = Number(req.body.sortOrder || 99);
    db.prepare('INSERT INTO categories (id, name, sort_order) VALUES (?, ?, ?)').run(id, name, sortOrder);
    res.status(201).json(formatFullMenu(db));
  }));

  router.post('/dishes', handle((req, res) => {
    const name = String(req.body.name || '').trim();
    const categoryId = String(req.body.categoryId || '').trim();
    const basePrice = Number(req.body.basePrice);
    if (!name || !categoryId || Number.isNaN(basePrice) || basePrice < 0) {
      throw new DomainError('Vui lòng nhập đầy đủ tên món, nhóm món và giá hợp lệ.', 400);
    }

    const dishId = uuidv4();
    const nowIso = new Date().toISOString();

    withTransaction(db, () => {
      db.prepare(`
        INSERT INTO dishes (id, category_id, name, description, base_price, image_url, is_available, created_at)
        VALUES (?, ?, ?, ?, ?, '', ?, ?)
      `).run(
        dishId,
        categoryId,
        name,
        String(req.body.description || '').trim(),
        Math.round(basePrice),
        req.body.isAvailable === false ? 0 : 1,
        nowIso
      );

      if (Array.isArray(req.body.optionGroups)) {
        const insertGroup = db.prepare(
          'INSERT INTO option_groups (id, dish_id, name, type, sort_order) VALUES (?, ?, ?, ?, ?)'
        );
        const insertOpt = db.prepare(
          'INSERT INTO option_items (id, group_id, name, extra_price, is_available) VALUES (?, ?, ?, ?, 1)'
        );
        req.body.optionGroups.forEach((grp, idx) => {
          const grpId = uuidv4();
          const type = grp.type === 'SINGLE_REQUIRED' ? 'SINGLE_REQUIRED' : 'MULTI_OPTIONAL';
          insertGroup.run(grpId, dishId, String(grp.name || '').trim(), type, idx + 1);
          if (Array.isArray(grp.items)) {
            for (const opt of grp.items) {
              insertOpt.run(uuidv4(), grpId, String(opt.name || '').trim(), Math.round(Number(opt.extraPrice || 0)));
            }
          }
        });
      }
    });

    if (io) io.emit('menu_updated', formatFullMenu(db));
    res.status(201).json({ dishId, menu: formatFullMenu(db) });
  }));

  router.patch('/dishes/:id', handle((req, res) => {
    const existing = db.prepare('SELECT * FROM dishes WHERE id = ?').get(req.params.id);
    if (!existing) throw new DomainError('Không tìm thấy món ăn.', 404);

    const name = req.body.name !== undefined ? String(req.body.name).trim() : existing.name;
    const description = req.body.description !== undefined ? String(req.body.description).trim() : existing.description;
    const categoryId = req.body.categoryId !== undefined ? String(req.body.categoryId) : existing.category_id;
    const basePrice = req.body.basePrice !== undefined ? Math.round(Number(req.body.basePrice)) : existing.base_price;
    const isAvailable = req.body.isAvailable !== undefined ? (req.body.isAvailable ? 1 : 0) : existing.is_available;

    db.prepare(`
      UPDATE dishes SET name = ?, description = ?, category_id = ?, base_price = ?, is_available = ? WHERE id = ?
    `).run(name, description, categoryId, basePrice, isAvailable, req.params.id);

    const menu = formatFullMenu(db);
    if (io) io.emit('menu_updated', menu);
    res.json(menu);
  }));

  router.post('/dishes/:id/option-groups', handle((req, res) => {
    const dish = db.prepare('SELECT * FROM dishes WHERE id = ?').get(req.params.id);
    if (!dish) throw new DomainError('Không tìm thấy món ăn.', 404);

    const name = String(req.body.name || '').trim();
    const type = req.body.type === 'SINGLE_REQUIRED' ? 'SINGLE_REQUIRED' : 'MULTI_OPTIONAL';
    if (!name) throw new DomainError('Tên nhóm tùy chọn không được để trống.', 400);

    withTransaction(db, () => {
      const grpId = uuidv4();
      const sortOrder = Number(req.body.sortOrder || 10);
      db.prepare('INSERT INTO option_groups (id, dish_id, name, type, sort_order) VALUES (?, ?, ?, ?, ?)')
        .run(grpId, dish.id, name, type, sortOrder);

      if (Array.isArray(req.body.items)) {
        const insertOpt = db.prepare(
          'INSERT INTO option_items (id, group_id, name, extra_price, is_available) VALUES (?, ?, ?, ?, 1)'
        );
        for (const item of req.body.items) {
          insertOpt.run(uuidv4(), grpId, String(item.name || '').trim(), Math.round(Number(item.extraPrice || 0)));
        }
      }
    });

    const menu = formatFullMenu(db);
    if (io) io.emit('menu_updated', menu);
    res.status(201).json(menu);
  }));

  router.patch('/option-items/:id', handle((req, res) => {
    const existing = db.prepare('SELECT * FROM option_items WHERE id = ?').get(req.params.id);
    if (!existing) throw new DomainError('Không tìm thấy tùy chọn món.', 404);

    const isAvailable = req.body.isAvailable !== undefined ? (req.body.isAvailable ? 1 : 0) : existing.is_available;
    const extraPrice = req.body.extraPrice !== undefined ? Math.round(Number(req.body.extraPrice)) : existing.extra_price;
    const name = req.body.name !== undefined ? String(req.body.name).trim() : existing.name;

    db.prepare('UPDATE option_items SET name = ?, extra_price = ?, is_available = ? WHERE id = ?')
      .run(name, extraPrice, isAvailable, req.params.id);

    const menu = formatFullMenu(db);
    if (io) io.emit('menu_updated', menu);
    res.json(menu);
  }));

  // --- VOUCHERS ---
  router.get('/vouchers', handle((_req, res) => {
    const rows = db.prepare('SELECT * FROM vouchers ORDER BY is_active DESC, code ASC').all();
    res.json({ vouchers: rows.map(formatVoucher) });
  }));

  router.post('/vouchers', handle((req, res) => {
    const code = String(req.body.code || '').trim().toUpperCase();
    const title = String(req.body.title || '').trim() || `Ưu đãi ${code}`;
    const discountType = req.body.discountType === 'PERCENT' ? 'PERCENT' : 'FIXED';
    const discountValue = Math.round(Number(req.body.discountValue));
    const maxDiscountCap = req.body.maxDiscountCap ? Math.round(Number(req.body.maxDiscountCap)) : null;
    const minOrderAmount = Math.round(Number(req.body.minOrderAmount || 0));
    const expiresAt = String(req.body.expiresAt || '2027-12-31T23:59:59+07:00');
    const maxUses = Math.round(Number(req.body.maxUses || 50));

    if (!code || Number.isNaN(discountValue) || discountValue <= 0 || maxUses <= 0) {
      throw new DomainError('Thông tin mã giảm giá không hợp lệ.', 400);
    }
    if (discountType === 'PERCENT' && discountValue > 100) {
      throw new DomainError('Tỷ lệ phần trăm giảm giá không được vượt quá 100%.', 400);
    }

    const exists = db.prepare('SELECT id FROM vouchers WHERE UPPER(code) = ?').get(code);
    if (exists) throw new DomainError(`Mã "${code}" đã tồn tại.`, 409);

    const id = uuidv4();
    db.prepare(`
      INSERT INTO vouchers (
        id, code, title, discount_type, discount_value, max_discount_cap,
        min_order_amount, expires_at, max_uses, used_count, is_active
      ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 0, 1)
    `).run(id, code, title, discountType, discountValue, maxDiscountCap, minOrderAmount, expiresAt, maxUses);

    res.status(201).json({ voucher: formatVoucher(db.prepare('SELECT * FROM vouchers WHERE id = ?').get(id)) });
  }));

  router.patch('/vouchers/:id', handle((req, res) => {
    const existing = db.prepare('SELECT * FROM vouchers WHERE id = ?').get(req.params.id);
    if (!existing) throw new DomainError('Không tìm thấy mã giảm giá.', 404);
    const isActive = req.body.isActive !== undefined ? (req.body.isActive ? 1 : 0) : existing.is_active;
    db.prepare('UPDATE vouchers SET is_active = ? WHERE id = ?').run(isActive, req.params.id);
    res.json({ voucher: formatVoucher(db.prepare('SELECT * FROM vouchers WHERE id = ?').get(req.params.id)) });
  }));

  router.post('/vouchers/validate', handle((req, res) => {
    const { code, foodTotal } = req.body;
    const result = validateVoucher(db, code, Number(foodTotal || 0));
    if (!result.valid) {
      return res.status(400).json(result);
    }
    return res.json(result);
  }));

  // --- SHIPPING QUOTE ---
  router.post('/shipping/quote', handle((req, res) => {
    const deliveryAddress = String(req.body.deliveryAddress || '').trim();
    if (!deliveryAddress) {
      throw new DomainError('Vui lòng nhập địa chỉ giao hàng để tính cước.', 400);
    }
    const store = db.prepare('SELECT * FROM store_settings WHERE id = 1').get();
    const quote = quoteShipping({
      storeLat: store.lat,
      storeLng: store.lng,
      deliveryAddress,
      deliveryLat: req.body.deliveryLat ?? null,
      deliveryLng: req.body.deliveryLng ?? null,
      partner: req.body.partner || 'AHAMOVE'
    });
    res.json(quote);
  }));

  // --- ORDERS ---
  router.get('/orders', handle((req, res) => {
    const role = req.query.role;
    let rows;
    if (role === 'merchant') {
      rows = db.prepare('SELECT * FROM orders ORDER BY created_at DESC').all();
    } else {
      rows = db.prepare('SELECT * FROM orders ORDER BY created_at DESC').all();
    }
    res.json({ orders: rows.map((r) => hydrateOrder(db, r)) });
  }));

  router.get('/orders/:id', handle((req, res) => {
    const row = db.prepare('SELECT * FROM orders WHERE id = ?').get(req.params.id);
    if (!row) throw new DomainError('Không tìm thấy đơn hàng.', 404);
    res.json({ order: hydrateOrder(db, row) });
  }));

  router.post('/orders', handle((req, res) => {
    const order = createOrder(db, req.body, io);
    res.status(201).json({ order });
  }));

  router.post('/orders/:id/confirm', handle((req, res) => {
    const order = confirmOrder(db, req.params.id, io);
    res.json({ order });
  }));

  router.post('/orders/:id/reject', handle((req, res) => {
    const order = rejectOrder(db, req.params.id, req.body.reason, io);
    res.json({ order });
  }));

  router.post('/orders/:id/call-shipper', handle((req, res) => {
    const result = callShipper(db, req.params.id, req.body.partner || null, io);
    res.json(result);
  }));

  router.post('/orders/:id/shipping/advance', handle((req, res) => {
    const order = advanceShippingStatus(db, req.params.id, req.body.targetStatus || null, io);
    res.json({ order });
  }));

  router.patch('/orders/:id/simulate-delay', handle((req, res) => {
    const existing = db.prepare('SELECT * FROM orders WHERE id = ?').get(req.params.id);
    if (!existing) throw new DomainError('Không tìm thấy đơn hàng.', 404);
    const flag = req.body.simulateDelay ? 1 : 0;
    db.prepare('UPDATE orders SET simulate_delay = ? WHERE id = ?').run(flag, req.params.id);
    const updated = hydrateOrder(db, db.prepare('SELECT * FROM orders WHERE id = ?').get(req.params.id));
    if (io) {
      io.to('merchant').emit('shipping_progress', updated);
      io.to('customer').emit('shipping_progress', updated);
    }
    res.json({ order: updated });
  }));

  router.post('/orders/:id/review', handle((req, res) => {
    const order = submitReview(db, req.params.id, {
      rating: req.body.rating,
      comment: req.body.comment
    });
    res.status(201).json({ order });
  }));

  router.post('/orders/:id/reorder', handle((req, res) => {
    const reorderPayload = buildReorderPayload(db, req.params.id);
    res.json(reorderPayload);
  }));

  return router;
}

module.exports = { createApiRouter, formatFullMenu, getFullStorePayload };
