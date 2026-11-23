const { v4: uuidv4 } = require('uuid');
const { withTransaction } = require('../db/database');
const { calculateOrderTotals } = require('./pricingService');
const { validateVoucher } = require('./voucherService');
const { evaluateStoreAvailability } = require('./storeScheduleService');
const { quoteShipping, dispatchOrder } = require('./shippingAdapter');

const SHIPPING_SEQUENCE = [
  'FINDING_DRIVER',
  'DRIVER_ARRIVED',
  'PICKED_UP',
  'DELIVERING',
  'DELIVERED'
];

const SHIPPING_STAGE_LABELS = {
  DRIVER_ARRIVED: 'Tài xế đã đến quán lấy món',
  PICKED_UP: 'Tài xế đã lấy món và rời quán',
  DELIVERING: 'Tài xế đang trên đường giao đến bạn',
  DELIVERED: 'Đơn hàng đã giao thành công!'
};

class DomainError extends Error {
  constructor(message, statusCode = 400, errorCode = 'BAD_REQUEST') {
    super(message);
    this.statusCode = statusCode;
    this.errorCode = errorCode;
  }
}

function generateOrderCode() {
  const num = Math.floor(1000 + Math.random() * 9000);
  const ts = String(Date.now()).slice(-4);
  return `BV-${ts}${num}`;
}

function hydrateOrder(db, orderRow) {
  if (!orderRow) return null;
  const items = db
    .prepare('SELECT * FROM order_items WHERE order_id = ?')
    .all(orderRow.id)
    .map((item) => ({
      id: item.id,
      dishId: item.dish_id,
      dishName: item.dish_name,
      basePrice: Number(item.base_price),
      quantity: Number(item.quantity),
      selectedOptions: JSON.parse(item.selected_options_json || '[]'),
      addonsUnitPrice: Number(item.addons_unit_price),
      specialNote: item.special_note || '',
      lineTotal: Number(item.line_total)
    }));

  const statusLogs = db
    .prepare('SELECT * FROM order_status_logs WHERE order_id = ? ORDER BY created_at ASC')
    .all(orderRow.id)
    .map((l) => ({
      id: l.id,
      status: l.status,
      message: l.message,
      createdAt: l.created_at
    }));

  const reviewRow = db.prepare('SELECT * FROM reviews WHERE order_id = ?').get(orderRow.id);
  const review = reviewRow
    ? {
        id: reviewRow.id,
        rating: Number(reviewRow.rating),
        comment: reviewRow.comment,
        createdAt: reviewRow.created_at
      }
    : null;

  const isActiveDelivery = ['DRIVER_ARRIVED', 'PICKED_UP', 'DELIVERING'].includes(orderRow.order_status);
  const elapsedMinutes = orderRow.dispatched_at
    ? Math.max(0, Math.round((Date.now() - new Date(orderRow.dispatched_at).getTime()) / 60000))
    : 0;
  const isDelayedRisk = isActiveDelivery && (Boolean(orderRow.simulate_delay) || elapsedMinutes >= 25);

  return {
    id: orderRow.id,
    orderCode: orderRow.order_code,
    customerName: orderRow.customer_name,
    customerPhone: orderRow.customer_phone,
    deliveryAddress: orderRow.delivery_address,
    deliveryLat: Number(orderRow.delivery_lat),
    deliveryLng: Number(orderRow.delivery_lng),
    distanceKm: Number(orderRow.distance_km),
    shippingPartner: orderRow.shipping_partner,
    dishSubtotal: Number(orderRow.dish_subtotal),
    addonSubtotal: Number(orderRow.addon_subtotal),
    voucherCode: orderRow.voucher_code,
    voucherDiscount: Number(orderRow.voucher_discount),
    shippingFee: Number(orderRow.shipping_fee),
    totalAmount: Number(orderRow.total_amount),
    paymentMethod: orderRow.payment_method,
    paymentStatus: orderRow.payment_status,
    codAmount: Number(orderRow.cod_amount),
    deliveryNote: orderRow.delivery_note || '',
    orderStatus: orderRow.order_status,
    rejectionReason: orderRow.rejection_reason,
    refundNote: orderRow.refund_note,
    driverName: orderRow.driver_name,
    driverPhone: orderRow.driver_phone,
    driverPlate: orderRow.driver_plate,
    partnerTrackingCode: orderRow.partner_tracking_code,
    simulateDelay: Boolean(orderRow.simulate_delay),
    isDelayedRisk,
    dispatchedAt: orderRow.dispatched_at,
    statusUpdatedAt: orderRow.status_updated_at,
    createdAt: orderRow.created_at,
    items,
    statusLogs,
    review
  };
}

function resolveAndValidateOrderItems(db, rawItems) {
  if (!Array.isArray(rawItems) || rawItems.length === 0) {
    throw new DomainError('Giỏ hàng trống, vui lòng chọn ít nhất 1 món.', 400, 'EMPTY_CART');
  }

  const resolvedItems = [];

  for (const rawItem of rawItems) {
    const dish = db.prepare('SELECT * FROM dishes WHERE id = ?').get(rawItem.dishId);
    if (!dish) {
      throw new DomainError(`Không tìm thấy món ăn (${rawItem.dishId}).`, 404, 'DISH_NOT_FOUND');
    }
    if (!dish.is_available) {
      throw new DomainError(`Món "${dish.name}" hiện đang tạm hết hàng.`, 400, 'DISH_UNAVAILABLE');
    }

    const quantity = Math.max(1, Number(rawItem.quantity || 1));
    const requestedOptionIds = Array.isArray(rawItem.selectedOptionIds)
      ? rawItem.selectedOptionIds.map((id) => String(id))
      : [];

    const groups = db
      .prepare('SELECT * FROM option_groups WHERE dish_id = ? ORDER BY sort_order ASC')
      .all(dish.id);

    const selectedOptions = [];
    let addonsUnitPrice = 0;

    for (const group of groups) {
      const groupOptions = db.prepare('SELECT * FROM option_items WHERE group_id = ?').all(group.id);
      const chosenInGroup = groupOptions.filter((opt) => requestedOptionIds.includes(opt.id));

      if (group.type === 'SINGLE_REQUIRED') {
        if (chosenInGroup.length !== 1) {
          throw new DomainError(
            `Món "${dish.name}" yêu cầu chọn đúng 1 mục cho "${group.name}".`,
            400,
            'MISSING_REQUIRED_OPTION'
          );
        }
      }

      for (const opt of chosenInGroup) {
        if (!opt.is_available) {
          throw new DomainError(
            `Tùy chọn "${opt.name}" của món "${dish.name}" hiện đã hết.`,
            400,
            'OPTION_UNAVAILABLE'
          );
        }
        selectedOptions.push({
          optionId: opt.id,
          groupId: group.id,
          groupName: group.name,
          groupType: group.type,
          name: opt.name,
          extraPrice: Number(opt.extra_price)
        });
        addonsUnitPrice += Number(opt.extra_price);
      }
    }

    const specialNote = String(rawItem.specialNote || '').trim();
    const lineTotal = (Number(dish.base_price) + addonsUnitPrice) * quantity;

    resolvedItems.push({
      dishId: dish.id,
      dishName: dish.name,
      basePrice: Number(dish.base_price),
      quantity,
      selectedOptions,
      addonsUnitPrice,
      specialNote,
      lineTotal
    });
  }

  return resolvedItems;
}

function createOrder(db, payload, io = null, now = new Date()) {
  const availability = evaluateStoreAvailability(db, now);
  if (!availability.isAcceptingOrders) {
    throw new DomainError(
      `Hiện tại quán không thể nhận đơn: ${availability.displayLabel}`,
      400,
      'STORE_NOT_ACCEPTING_ORDERS'
    );
  }

  const customerName = String(payload.customerName || '').trim();
  const customerPhone = String(payload.customerPhone || '').trim();
  const deliveryAddress = String(payload.deliveryAddress || '').trim();

  if (!customerName || !customerPhone || !deliveryAddress) {
    throw new DomainError('Vui lòng nhập đầy đủ Tên, Số điện thoại và Địa chỉ nhận hàng.', 400, 'MISSING_CUSTOMER_INFO');
  }

  const store = db.prepare('SELECT * FROM store_settings WHERE id = 1').get();
  const quote = quoteShipping({
    storeLat: store.lat,
    storeLng: store.lng,
    deliveryAddress,
    deliveryLat: payload.deliveryLat,
    deliveryLng: payload.deliveryLng,
    partner: payload.shippingPartner || 'AHAMOVE'
  });

  const paymentMethod = String(payload.paymentMethod || 'COD').toUpperCase() === 'PREPAID' ? 'PREPAID' : 'COD';
  const paymentStatus = paymentMethod === 'PREPAID' ? 'PAID' : 'UNPAID';

  const createdOrder = withTransaction(db, () => {
    const resolvedItems = resolveAndValidateOrderItems(db, payload.items);
    const provisionalFoodTotal = resolvedItems.reduce((sum, i) => sum + i.lineTotal, 0);

    let validatedVoucher = null;
    if (payload.voucherCode && String(payload.voucherCode).trim()) {
      const check = validateVoucher(db, payload.voucherCode, provisionalFoodTotal, now);
      if (!check.valid) {
        throw new DomainError(check.message, 400, check.errorCode);
      }
      validatedVoucher = check.voucher;
      db.prepare('UPDATE vouchers SET used_count = used_count + 1 WHERE code = ?').run(validatedVoucher.code);
    }

    const totals = calculateOrderTotals({
      items: resolvedItems,
      voucher: validatedVoucher
        ? {
            discount_type: validatedVoucher.discountType,
            discount_value: validatedVoucher.discountValue,
            max_discount_cap: validatedVoucher.maxDiscountCap
          }
        : null,
      shippingFee: quote.shippingFee
    });

    const orderId = uuidv4();
    const orderCode = generateOrderCode();
    const nowIso = now.toISOString();
    const codAmount = paymentMethod === 'COD' ? totals.totalAmount : 0;

    db.prepare(`
      INSERT INTO orders (
        id, order_code, customer_name, customer_phone,
        delivery_address, delivery_lat, delivery_lng, distance_km, shipping_partner,
        dish_subtotal, addon_subtotal, voucher_code, voucher_discount, shipping_fee, total_amount,
        payment_method, payment_status, cod_amount, delivery_note, order_status,
        status_updated_at, created_at
      ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
    `).run(
      orderId,
      orderCode,
      customerName,
      customerPhone,
      quote.deliveryAddress,
      quote.deliveryLat,
      quote.deliveryLng,
      quote.distanceKm,
      quote.partner,
      totals.dishSubtotal,
      totals.addonSubtotal,
      validatedVoucher ? validatedVoucher.code : null,
      totals.voucherDiscount,
      totals.shippingFee,
      totals.totalAmount,
      paymentMethod,
      paymentStatus,
      codAmount,
      String(payload.deliveryNote || '').trim(),
      'PENDING',
      nowIso,
      nowIso
    );

    const insertItemStmt = db.prepare(`
      INSERT INTO order_items (
        id, order_id, dish_id, dish_name, base_price, quantity,
        selected_options_json, addons_unit_price, special_note, line_total
      ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
    `);

    for (const item of resolvedItems) {
      insertItemStmt.run(
        uuidv4(),
        orderId,
        item.dishId,
        item.dishName,
        item.basePrice,
        item.quantity,
        JSON.stringify(item.selectedOptions),
        item.addonsUnitPrice,
        item.specialNote,
        item.lineTotal
      );
    }

    db.prepare(`
      INSERT INTO order_status_logs (id, order_id, status, message, created_at)
      VALUES (?, ?, ?, ?, ?)
    `).run(uuidv4(), orderId, 'PENDING', 'Khách hàng vừa đặt đơn mới — đang chờ quán xác nhận', nowIso);

    return hydrateOrder(db, db.prepare('SELECT * FROM orders WHERE id = ?').get(orderId));
  });

  if (io) {
    io.to('merchant').emit('new_order', createdOrder);
    io.to(`order:${createdOrder.id}`).emit('order_status_updated', createdOrder);
  }

  return createdOrder;
}

function confirmOrder(db, orderId, io = null, now = new Date()) {
  const order = db.prepare('SELECT * FROM orders WHERE id = ?').get(orderId);
  if (!order) throw new DomainError('Không tìm thấy đơn hàng.', 404, 'ORDER_NOT_FOUND');
  if (order.order_status !== 'PENDING') {
    throw new DomainError('Chỉ có thể xác nhận đơn đang ở trạng thái Chờ xác nhận.', 400, 'INVALID_STATUS');
  }

  const nowIso = now.toISOString();
  withTransaction(db, () => {
    db.prepare("UPDATE orders SET order_status = 'CONFIRMED', status_updated_at = ? WHERE id = ?").run(nowIso, orderId);
    db.prepare('INSERT INTO order_status_logs (id, order_id, status, message, created_at) VALUES (?, ?, ?, ?, ?)')
      .run(uuidv4(), orderId, 'CONFIRMED', 'Quán đang chuẩn bị món', nowIso);
  });

  const updated = hydrateOrder(db, db.prepare('SELECT * FROM orders WHERE id = ?').get(orderId));
  if (io) {
    io.to('customer').emit('order_status_updated', updated);
    io.to('merchant').emit('order_status_updated', updated);
  }
  return updated;
}

function rejectOrder(db, orderId, reason, io = null, now = new Date()) {
  const order = db.prepare('SELECT * FROM orders WHERE id = ?').get(orderId);
  if (!order) throw new DomainError('Không tìm thấy đơn hàng.', 404, 'ORDER_NOT_FOUND');
  if (!['PENDING', 'CONFIRMED'].includes(order.order_status)) {
    throw new DomainError('Không thể từ chối đơn sau khi đã gọi tài xế.', 400, 'INVALID_STATUS');
  }

  const cleanReason = String(reason || '').trim() || 'Quán đột ngột hết nguyên liệu';
  const nowIso = now.toISOString();
  const isPrepaid = order.payment_method === 'PREPAID' && order.payment_status === 'PAID';
  const nextPaymentStatus = isPrepaid ? 'REFUNDED' : order.payment_status;
  const refundNote = isPrepaid
    ? `Đã tự động hoàn tiền ${Number(order.total_amount).toLocaleString('vi-VN')}đ về phương thức thanh toán trước.`
    : null;

  const logMessage = isPrepaid
    ? `Quán từ chối đơn (${cleanReason}). ${refundNote}`
    : `Quán từ chối đơn (${cleanReason}).`;

  withTransaction(db, () => {
    db.prepare(`
      UPDATE orders
      SET order_status = 'REJECTED',
          rejection_reason = ?,
          payment_status = ?,
          refund_note = ?,
          status_updated_at = ?
      WHERE id = ?
    `).run(cleanReason, nextPaymentStatus, refundNote, nowIso, orderId);

    db.prepare('INSERT INTO order_status_logs (id, order_id, status, message, created_at) VALUES (?, ?, ?, ?, ?)')
      .run(uuidv4(), orderId, 'REJECTED', logMessage, nowIso);
  });

  const updated = hydrateOrder(db, db.prepare('SELECT * FROM orders WHERE id = ?').get(orderId));
  if (io) {
    io.to('customer').emit('order_status_updated', updated);
    io.to('merchant').emit('order_status_updated', updated);
  }
  return updated;
}

function callShipper(db, orderId, partnerOverride = null, io = null, now = new Date()) {
  const order = db.prepare('SELECT * FROM orders WHERE id = ?').get(orderId);
  if (!order) throw new DomainError('Không tìm thấy đơn hàng.', 404, 'ORDER_NOT_FOUND');
  if (order.order_status !== 'CONFIRMED') {
    throw new DomainError('Chỉ có thể gọi Shipper khi bếp đã xác nhận chuẩn bị xong món.', 400, 'INVALID_STATUS');
  }

  const store = db.prepare('SELECT * FROM store_settings WHERE id = 1').get();
  const dispatch = dispatchOrder({ order, store, partnerOverride });
  const nowIso = now.toISOString();

  withTransaction(db, () => {
    db.prepare(`
      UPDATE orders
      SET shipping_partner = ?,
          order_status = 'DRIVER_ARRIVED',
          driver_name = ?,
          driver_phone = ?,
          driver_plate = ?,
          partner_tracking_code = ?,
          dispatched_at = ?,
          status_updated_at = ?
      WHERE id = ?
    `).run(
      dispatch.partner,
      dispatch.driverName,
      dispatch.driverPhone,
      dispatch.driverPlate,
      dispatch.partnerTrackingCode,
      nowIso,
      nowIso,
      orderId
    );

    db.prepare('INSERT INTO order_status_logs (id, order_id, status, message, created_at) VALUES (?, ?, ?, ?, ?)')
      .run(
        uuidv4(),
        orderId,
        'FINDING_DRIVER',
        `Đã gửi yêu cầu sang ${dispatch.partner} (${dispatch.partnerTrackingCode}) • Thu hộ: ${Number(order.cod_amount).toLocaleString('vi-VN')}đ`,
        nowIso
      );

    db.prepare('INSERT INTO order_status_logs (id, order_id, status, message, created_at) VALUES (?, ?, ?, ?, ?)')
      .run(
        uuidv4(),
        orderId,
        'DRIVER_ARRIVED',
        `Tài xế ${dispatch.driverName} (${dispatch.driverPlate}) đã nhận đơn & đến quán`,
        nowIso
      );
  });

  const updated = hydrateOrder(db, db.prepare('SELECT * FROM orders WHERE id = ?').get(orderId));
  if (io) {
    io.to('customer').emit('driver_assigned', updated);
    io.to('customer').emit('shipping_progress', updated);
    io.to('merchant').emit('driver_assigned', updated);
    io.to('merchant').emit('shipping_progress', updated);
  }
  return { order: updated, outboundPayload: dispatch.outboundPayload };
}

function advanceShippingStatus(db, orderId, targetStatus = null, io = null, now = new Date()) {
  const order = db.prepare('SELECT * FROM orders WHERE id = ?').get(orderId);
  if (!order) throw new DomainError('Không tìm thấy đơn hàng.', 404, 'ORDER_NOT_FOUND');

  const currentIdx = SHIPPING_SEQUENCE.indexOf(order.order_status);
  if (currentIdx === -1) {
    throw new DomainError('Đơn hàng chưa được gọi tài xế giao hàng.', 400, 'NOT_DISPATCHED');
  }
  if (order.order_status === 'DELIVERED') {
    throw new DomainError('Đơn hàng đã giao hoàn thành.', 400, 'ALREADY_DELIVERED');
  }

  let nextStatus = SHIPPING_SEQUENCE[currentIdx + 1];
  if (targetStatus) {
    const requestedIdx = SHIPPING_SEQUENCE.indexOf(targetStatus);
    if (requestedIdx <= currentIdx) {
      throw new DomainError('Trạng thái giao hàng tiếp theo không hợp lệ.', 400, 'INVALID_TRANSITION');
    }
    nextStatus = targetStatus;
  }

  const nowIso = now.toISOString();
  const stageMsg = SHIPPING_STAGE_LABELS[nextStatus] || `Cập nhật trạng thái: ${nextStatus}`;

  withTransaction(db, () => {
    const nextPaymentStatus = nextStatus === 'DELIVERED' ? 'PAID' : order.payment_status;
    db.prepare(`
      UPDATE orders
      SET order_status = ?,
          payment_status = ?,
          status_updated_at = ?
      WHERE id = ?
    `).run(nextStatus, nextPaymentStatus, nowIso, orderId);

    db.prepare('INSERT INTO order_status_logs (id, order_id, status, message, created_at) VALUES (?, ?, ?, ?, ?)')
      .run(uuidv4(), orderId, nextStatus, stageMsg, nowIso);
  });

  const updated = hydrateOrder(db, db.prepare('SELECT * FROM orders WHERE id = ?').get(orderId));
  if (io) {
    io.to('customer').emit('shipping_progress', updated);
    io.to('merchant').emit('shipping_progress', updated);
  }
  return updated;
}

function submitReview(db, orderId, { rating, comment }, now = new Date()) {
  const order = db.prepare('SELECT * FROM orders WHERE id = ?').get(orderId);
  if (!order) throw new DomainError('Không tìm thấy đơn hàng.', 404, 'ORDER_NOT_FOUND');
  if (order.order_status !== 'DELIVERED') {
    throw new DomainError('Chỉ có thể đánh giá sau khi đơn hàng đã Giao thành công.', 400, 'NOT_DELIVERED');
  }

  const numRating = Number(rating);
  if (!Number.isInteger(numRating) || numRating < 1 || numRating > 5) {
    throw new DomainError('Số sao đánh giá phải từ 1 đến 5.', 400, 'INVALID_RATING');
  }

  const existing = db.prepare('SELECT * FROM reviews WHERE order_id = ?').get(orderId);
  if (existing) {
    throw new DomainError('Đơn hàng này đã được đánh giá trước đó.', 400, 'ALREADY_REVIEWED');
  }

  const nowIso = now.toISOString();
  db.prepare(`
    INSERT INTO reviews (id, order_id, rating, comment, created_at)
    VALUES (?, ?, ?, ?, ?)
  `).run(uuidv4(), orderId, numRating, String(comment || '').trim(), nowIso);

  return hydrateOrder(db, db.prepare('SELECT * FROM orders WHERE id = ?').get(orderId));
}

function buildReorderPayload(db, orderId) {
  const order = hydrateOrder(db, db.prepare('SELECT * FROM orders WHERE id = ?').get(orderId));
  if (!order) throw new DomainError('Không tìm thấy đơn hàng lịch sử.', 404, 'ORDER_NOT_FOUND');

  const availableItems = [];
  const unavailableWarnings = [];

  for (const oldItem of order.items) {
    const currentDish = db.prepare('SELECT * FROM dishes WHERE id = ?').get(oldItem.dishId);
    if (!currentDish || !currentDish.is_available) {
      unavailableWarnings.push(`Món "${oldItem.dishName}" hiện đã ngừng bán hoặc hết hàng.`);
      continue;
    }

    const validOptions = [];
    for (const opt of oldItem.selectedOptions) {
      const currentOpt = db.prepare('SELECT * FROM option_items WHERE id = ?').get(opt.optionId);
      if (!currentOpt || !currentOpt.is_available) {
        unavailableWarnings.push(`Tùy chọn "${opt.name}" của món "${currentDish.name}" hiện không khả dụng.`);
        continue;
      }
      validOptions.push({
        optionId: currentOpt.id,
        groupId: currentOpt.group_id,
        groupName: opt.groupName,
        groupType: opt.groupType,
        name: currentOpt.name,
        extraPrice: Number(currentOpt.extra_price)
      });
    }

    availableItems.push({
      dishId: currentDish.id,
      dishName: currentDish.name,
      basePrice: Number(currentDish.base_price),
      quantity: oldItem.quantity,
      selectedOptions: validOptions,
      selectedOptionIds: validOptions.map((o) => o.optionId),
      addonsUnitPrice: validOptions.reduce((sum, o) => sum + o.extraPrice, 0),
      specialNote: oldItem.specialNote || ''
    });
  }

  return {
    sourceOrderCode: order.orderCode,
    deliveryAddress: order.deliveryAddress,
    shippingPartner: order.shippingPartner,
    deliveryNote: order.deliveryNote,
    availableItems,
    unavailableWarnings
  };
}

module.exports = {
  DomainError,
  SHIPPING_SEQUENCE,
  SHIPPING_STAGE_LABELS,
  hydrateOrder,
  createOrder,
  confirmOrder,
  rejectOrder,
  callShipper,
  advanceShippingStatus,
  submitReview,
  buildReorderPayload
};
