const { createDatabase, withTransaction } = require('./database');

function seedDatabase(db, { force = false } = {}) {
  const existingStore = db.prepare('SELECT id FROM store_settings WHERE id = 1').get();
  if (existingStore && !force) {
    return false;
  }

  withTransaction(db, () => {
    if (force) {
      db.exec(`
        DELETE FROM reviews;
        DELETE FROM order_status_logs;
        DELETE FROM order_items;
        DELETE FROM orders;
        DELETE FROM vouchers;
        DELETE FROM option_items;
        DELETE FROM option_groups;
        DELETE FROM dishes;
        DELETE FROM categories;
        DELETE FROM store_custom_schedules;
        DELETE FROM store_regular_schedules;
        DELETE FROM store_settings;
      `);
    }

    const nowIso = new Date().toISOString();

    // 1. Store settings
    db.prepare(`
      INSERT INTO store_settings (id, name, address, lat, lng, status, busy_until, busy_label, phone)
      VALUES (1, ?, ?, ?, ?, 'OPEN', NULL, NULL, ?)
    `).run(
      'Quán Bún Riêu & Bún Chả Cá Cô Ba',
      '19 Nguyễn Hữu Thọ, P. Tân Phong, Quận 7, TP.HCM',
      10.7326,
      106.6997,
      '0909 123 456'
    );

    // 2. Regular weekly schedule (0=Sun..6=Sat): 06:00 - 23:30 so demo/grading works day & evening
    const insertRegular = db.prepare(`
      INSERT INTO store_regular_schedules (day_of_week, is_open, open_time, close_time)
      VALUES (?, 1, '06:00', '23:30')
    `);
    for (let d = 0; d <= 6; d += 1) {
      insertRegular.run(d);
    }

    // Sample upcoming custom schedule (e.g., Tết / Nghỉ bảo trì)
    db.prepare(`
      INSERT INTO store_custom_schedules (id, date, is_open, open_time, close_time, note)
      VALUES (?, ?, 0, NULL, NULL, ?)
    `).run('custom-tet-01', '2027-02-05', 'Nghỉ Tết Nguyên Đán');

    // 3. Categories
    const categories = [
      { id: 'cat-main', name: 'Món chính', sort_order: 1 },
      { id: 'cat-extra', name: 'Món thêm', sort_order: 2 },
      { id: 'cat-drink', name: 'Thức uống', sort_order: 3 }
    ];
    const insertCat = db.prepare('INSERT INTO categories (id, name, sort_order) VALUES (?, ?, ?)');
    for (const c of categories) insertCat.run(c.id, c.name, c.sort_order);

    // 4. Dishes
    const dishes = [
      {
        id: 'dish-bun-rieu',
        category_id: 'cat-main',
        name: 'Bún Riêu Cua Đầy Đủ',
        description: 'Nước dùng riêu cua đồng thanh ngọt, cà chua, đậu hũ chiên, huyết và chả lụa.',
        base_price: 45000
      },
      {
        id: 'dish-bun-cha-ca',
        category_id: 'cat-main',
        name: 'Bún Chả Cá Nha Trang',
        description: 'Chả cá thu chiên vàng dai giòn, nước dùng ninh xương cá ngọt tự nhiên.',
        base_price: 48000
      },
      {
        id: 'dish-bun-rieu-gio',
        category_id: 'cat-main',
        name: 'Bún Riêu Giò Heo Đặc Biệt',
        description: 'Bún riêu cua kèm khoanh giò heo hầm mềm, chả cua và rau sống tươi.',
        base_price: 55000
      },
      {
        id: 'dish-cha-ca-them',
        category_id: 'cat-extra',
        name: 'Chả Cá Thu Chiên Thêm',
        description: 'Phần chả cá Nha Trang thái lát ăn kèm nước mắm ớt tỏi.',
        base_price: 22000
      },
      {
        id: 'dish-gio-heo',
        category_id: 'cat-extra',
        name: 'Giò Heo Khoanh Hầm',
        description: '1 khoanh giò heo nạc gân hầm mềm đậm vị.',
        base_price: 25000
      },
      {
        id: 'dish-tra-chanh',
        category_id: 'cat-drink',
        name: 'Trà Đá Chanh Tươi',
        description: 'Trà lài ủ lạnh pha chanh tươi và đường phèn.',
        base_price: 12000
      },
      {
        id: 'dish-nuoc-sam',
        category_id: 'cat-drink',
        name: 'Nước Sâm Bí Đao Hạt Chia',
        description: 'Nấu thủ công từ bí đao già, la hán quả thanh mát.',
        base_price: 15000
      }
    ];

    const insertDish = db.prepare(`
      INSERT INTO dishes (id, category_id, name, description, base_price, image_url, is_available, created_at)
      VALUES (?, ?, ?, ?, ?, '', 1, ?)
    `);
    for (const d of dishes) {
      insertDish.run(d.id, d.category_id, d.name, d.description, d.base_price, nowIso);
    }

    // 5. Option groups & items for main dishes (1 SINGLE_REQUIRED + 1 MULTI_OPTIONAL)
    const insertGroup = db.prepare(`
      INSERT INTO option_groups (id, dish_id, name, type, sort_order)
      VALUES (?, ?, ?, ?, ?)
    `);
    const insertOpt = db.prepare(`
      INSERT INTO option_items (id, group_id, name, extra_price, is_available)
      VALUES (?, ?, ?, ?, 1)
    `);

    const mainDishIds = ['dish-bun-rieu', 'dish-bun-cha-ca', 'dish-bun-rieu-gio'];
    for (const dishId of mainDishIds) {
      const sizeGroupId = `grp-size-${dishId}`;
      insertGroup.run(sizeGroupId, dishId, 'Kích cỡ phần ăn', 'SINGLE_REQUIRED', 1);
      insertOpt.run(`opt-${dishId}-small`, sizeGroupId, 'Tô trẻ em', 0);
      insertOpt.run(`opt-${dishId}-regular`, sizeGroupId, 'Tô thường', 0);
      insertOpt.run(`opt-${dishId}-large`, sizeGroupId, 'Tô lớn (+ nhiều bún & riêu)', 10000);

      const toppingGroupId = `grp-top-${dishId}`;
      insertGroup.run(toppingGroupId, dishId, 'Thêm món ăn kèm', 'MULTI_OPTIONAL', 2);
      insertOpt.run(`opt-${dishId}-cha`, toppingGroupId, 'Thêm chả cá / chả lụa', 15000);
      insertOpt.run(`opt-${dishId}-gio`, toppingGroupId, 'Thêm giò heo', 20000);
      insertOpt.run(`opt-${dishId}-huyet`, toppingGroupId, 'Thêm huyết / đậu hũ', 8000);
      insertOpt.run(`opt-${dishId}-mamtom`, toppingGroupId, 'Mắm tôm riêng', 0);
    }

    // Drink ice/sugar single-required option
    for (const drinkId of ['dish-tra-chanh', 'dish-nuoc-sam']) {
      const iceGroupId = `grp-ice-${drinkId}`;
      insertGroup.run(iceGroupId, drinkId, 'Mức đá', 'SINGLE_REQUIRED', 1);
      insertOpt.run(`opt-${drinkId}-normal`, iceGroupId, 'Đá vừa', 0);
      insertOpt.run(`opt-${drinkId}-less`, iceGroupId, 'Ít đá', 0);
      insertOpt.run(`opt-${drinkId}-noice`, iceGroupId, 'Không đá (chai riêng)', 2000);
    }

    // 6. Vouchers
    const vouchers = [
      {
        id: 'v-giam10',
        code: 'GIAM10',
        title: 'Giảm 10% cho đơn từ 80.000đ',
        discount_type: 'PERCENT',
        discount_value: 10,
        max_discount_cap: 30000,
        min_order_amount: 80000,
        expires_at: '2027-12-31T23:59:59+07:00',
        max_uses: 100,
        used_count: 2,
        is_active: 1
      },
      {
        id: 'v-giam20k',
        code: 'GIAM20K',
        title: 'Giảm 20.000đ cho đơn từ 100.000đ',
        discount_type: 'FIXED',
        discount_value: 20000,
        max_discount_cap: null,
        min_order_amount: 100000,
        expires_at: '2027-12-31T23:59:59+07:00',
        max_uses: 50,
        used_count: 1,
        is_active: 1
      },
      {
        id: 'v-hethan',
        code: 'HETHAN',
        title: 'Mã khuyến mãi cũ (Đã hết hạn)',
        discount_type: 'FIXED',
        discount_value: 30000,
        max_discount_cap: null,
        min_order_amount: 50000,
        expires_at: '2025-01-01T23:59:59+07:00',
        max_uses: 50,
        used_count: 0,
        is_active: 1
      },
      {
        id: 'v-hetluot',
        code: 'HETLUOT',
        title: 'Mã Flash Sale (Đã hết lượt)',
        discount_type: 'FIXED',
        discount_value: 15000,
        max_discount_cap: null,
        min_order_amount: 0,
        expires_at: '2027-12-31T23:59:59+07:00',
        max_uses: 1,
        used_count: 1,
        is_active: 1
      }
    ];

    const insertVoucher = db.prepare(`
      INSERT INTO vouchers (
        id, code, title, discount_type, discount_value, max_discount_cap,
        min_order_amount, expires_at, max_uses, used_count, is_active
      ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
    `);
    for (const v of vouchers) {
      insertVoucher.run(
        v.id,
        v.code,
        v.title,
        v.discount_type,
        v.discount_value,
        v.max_discount_cap,
        v.min_order_amount,
        v.expires_at,
        v.max_uses,
        v.used_count,
        v.is_active
      );
    }

    // 7. Seed 2 historical delivered orders so Order History & "Đặt lại đơn này" are ready on first launch
    const hist1Time = new Date(Date.now() - 2 * 24 * 60 * 60 * 1000).toISOString();
    db.prepare(`
      INSERT INTO orders (
        id, order_code, customer_name, customer_phone,
        delivery_address, delivery_lat, delivery_lng, distance_km, shipping_partner,
        dish_subtotal, addon_subtotal, voucher_code, voucher_discount, shipping_fee, total_amount,
        payment_method, payment_status, cod_amount, delivery_note, order_status,
        driver_name, driver_phone, driver_plate, partner_tracking_code,
        dispatched_at, status_updated_at, created_at
      ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
    `).run(
      'order-hist-01',
      'BV-1001',
      'Lê Phú',
      '0901234567',
      '19 Nguyễn Hữu Thọ, ĐH Tôn Đức Thắng, Quận 7, TP.HCM',
      10.7329,
      106.7095,
      1.3,
      'AHAMOVE',
      90000,
      25000,
      'GIAM20K',
      20000,
      15000,
      110000,
      'COD',
      'PAID',
      110000,
      'Giao tại cổng chính TDTU, gọi trước 5 phút',
      'DELIVERED',
      'Nguyễn Văn Tài',
      '0908123456',
      '59X2-482.19',
      'AHA-BV1001',
      hist1Time,
      hist1Time,
      hist1Time
    );

    db.prepare(`
      INSERT INTO order_items (
        id, order_id, dish_id, dish_name, base_price, quantity,
        selected_options_json, addons_unit_price, special_note, line_total
      ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
    `).run(
      'oi-hist-01a',
      'order-hist-01',
      'dish-bun-rieu',
      'Bún Riêu Cua Đầy Đủ',
      45000,
      1,
      JSON.stringify([
        { optionId: 'opt-dish-bun-rieu-large', groupId: 'grp-size-dish-bun-rieu', groupName: 'Kích cỡ phần ăn', groupType: 'SINGLE_REQUIRED', name: 'Tô lớn (+ nhiều bún & riêu)', extraPrice: 10000 },
        { optionId: 'opt-dish-bun-rieu-cha', groupId: 'grp-top-dish-bun-rieu', groupName: 'Thêm món ăn kèm', groupType: 'MULTI_OPTIONAL', name: 'Thêm chả cá / chả lụa', extraPrice: 15000 }
      ]),
      25000,
      'Không hành',
      70000
    );

    db.prepare(`
      INSERT INTO order_items (
        id, order_id, dish_id, dish_name, base_price, quantity,
        selected_options_json, addons_unit_price, special_note, line_total
      ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
    `).run(
      'oi-hist-01b',
      'order-hist-01',
      'dish-bun-rieu',
      'Bún Riêu Cua Đầy Đủ',
      45000,
      1,
      JSON.stringify([
        { optionId: 'opt-dish-bun-rieu-regular', groupId: 'grp-size-dish-bun-rieu', groupName: 'Kích cỡ phần ăn', groupType: 'SINGLE_REQUIRED', name: 'Tô thường', extraPrice: 0 }
      ]),
      0,
      'Nhiều hành, ít cay',
      45000
    );

    db.prepare('INSERT INTO order_status_logs (id, order_id, status, message, created_at) VALUES (?, ?, ?, ?, ?)')
      .run('log-hist-01', 'order-hist-01', 'DELIVERED', 'Đơn hàng đã giao thành công!', hist1Time);

    db.prepare('INSERT INTO reviews (id, order_id, rating, comment, created_at) VALUES (?, ?, ?, ?, ?)')
      .run('rev-hist-01', 'order-hist-01', 5, 'Nước dùng rất ngọt thanh, tách ghi chú không hành chuẩn xác!', hist1Time);

    const hist2Time = new Date(Date.now() - 1 * 24 * 60 * 60 * 1000).toISOString();
    db.prepare(`
      INSERT INTO orders (
        id, order_code, customer_name, customer_phone,
        delivery_address, delivery_lat, delivery_lng, distance_km, shipping_partner,
        dish_subtotal, addon_subtotal, voucher_code, voucher_discount, shipping_fee, total_amount,
        payment_method, payment_status, cod_amount, delivery_note, order_status,
        driver_name, driver_phone, driver_plate, partner_tracking_code,
        dispatched_at, status_updated_at, created_at
      ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
    `).run(
      'order-hist-02',
      'BV-1002',
      'Vũ Giang Huy',
      '0907654321',
      'Lotte Mart Quận 7, Nguyễn Hữu Thọ, TP.HCM',
      10.7405,
      106.7024,
      1.2,
      'LALAMOVE',
      60000,
      15000,
      null,
      0,
      16000,
      91000,
      'PREPAID',
      'PAID',
      0,
      'Gửi bảo vệ sảnh A',
      'DELIVERED',
      'Lê Hoàng Nam',
      '0977554433',
      '59H1-602.77',
      'LLM-BV1002',
      hist2Time,
      hist2Time,
      hist2Time
    );

    db.prepare(`
      INSERT INTO order_items (
        id, order_id, dish_id, dish_name, base_price, quantity,
        selected_options_json, addons_unit_price, special_note, line_total
      ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
    `).run(
      'oi-hist-02a',
      'order-hist-02',
      'dish-bun-cha-ca',
      'Bún Chả Cá Nha Trang',
      48000,
      1,
      JSON.stringify([
        { optionId: 'opt-dish-bun-cha-ca-regular', groupId: 'grp-size-dish-bun-cha-ca', groupType: 'SINGLE_REQUIRED', groupName: 'Kích cỡ phần ăn', name: 'Tô thường', extraPrice: 0 },
        { optionId: 'opt-dish-bun-cha-ca-cha', groupId: 'grp-top-dish-bun-cha-ca', groupType: 'MULTI_OPTIONAL', groupName: 'Thêm món ăn kèm', name: 'Thêm chả cá / chả lụa', extraPrice: 15000 }
      ]),
      15000,
      'Không cay, dị ứng đậu phộng',
      63000
    );

    db.prepare(`
      INSERT INTO order_items (
        id, order_id, dish_id, dish_name, base_price, quantity,
        selected_options_json, addons_unit_price, special_note, line_total
      ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
    `).run(
      'oi-hist-02b',
      'order-hist-02',
      'dish-tra-chanh',
      'Trà Đá Chanh Tươi',
      12000,
      1,
      JSON.stringify([
        { optionId: 'opt-dish-tra-chanh-less', groupId: 'grp-ice-dish-tra-chanh', groupName: 'Mức đá', groupType: 'SINGLE_REQUIRED', name: 'Ít đá', extraPrice: 0 }
      ]),
      0,
      '',
      12000
    );

    db.prepare('INSERT INTO order_status_logs (id, order_id, status, message, created_at) VALUES (?, ?, ?, ?, ?)')
      .run('log-hist-02', 'order-hist-02', 'DELIVERED', 'Đơn hàng đã giao thành công!', hist2Time);
  });

  return true;
}

if (require.main === module) {
  const db = createDatabase();
  const force = process.argv.includes('--force');
  const seeded = seedDatabase(db, { force });
  console.log(seeded ? 'Database seeded successfully.' : 'Database already seeded (use --force to reset).');
  db.close();
}

module.exports = { seedDatabase };
