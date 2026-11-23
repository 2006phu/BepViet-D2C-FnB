const test = require('node:test');
const assert = require('node:assert/strict');
const { createDatabase } = require('../src/db/database');
const { seedDatabase } = require('../src/db/seed');
const { buildCartItemKey, calculateOrderTotals } = require('../src/services/pricingService');
const { validateVoucher } = require('../src/services/voucherService');
const { evaluateStoreAvailability } = require('../src/services/storeScheduleService');
const { quoteShipping } = require('../src/services/shippingAdapter');
const {
  DomainError,
  createOrder,
  confirmOrder,
  rejectOrder,
  callShipper,
  advanceShippingStatus,
  submitReview,
  buildReorderPayload
} = require('../src/services/orderService');

function setupTestDb() {
  const db = createDatabase(':memory:');
  seedDatabase(db);
  return db;
}

test('Cart line separation: same dish with different notes or options produces distinct keys', () => {
  const keyNoOnion = buildCartItemKey('dish-bun-rieu', ['opt-dish-bun-rieu-regular'], 'không hành');
  const keyExtraOnion = buildCartItemKey('dish-bun-rieu', ['opt-dish-bun-rieu-regular'], 'nhiều hành');
  const keyNoOnionTrimmed = buildCartItemKey('dish-bun-rieu', ['opt-dish-bun-rieu-regular'], '  Không   hành  ');
  const keyWithTopping = buildCartItemKey(
    'dish-bun-rieu',
    ['opt-dish-bun-rieu-cha', 'opt-dish-bun-rieu-regular'],
    'không hành'
  );

  assert.notEqual(keyNoOnion, keyExtraOnion);
  assert.equal(keyNoOnion, keyNoOnionTrimmed);
  assert.notEqual(keyNoOnion, keyWithTopping);
});

test('Pricing formula: (dish + addon) - voucher + shipping, voucher NEVER reduces shipping fee', () => {
  const totals = calculateOrderTotals({
    items: [
      { basePrice: 45000, addonsUnitPrice: 15000, quantity: 1 },
      { basePrice: 45000, addonsUnitPrice: 0, quantity: 1 }
    ],
    voucher: { discount_type: 'FIXED', discount_value: 20000 },
    shippingFee: 18000
  });

  assert.equal(totals.dishSubtotal, 90000);
  assert.equal(totals.addonSubtotal, 15000);
  assert.equal(totals.foodTotal, 105000);
  assert.equal(totals.voucherDiscount, 20000);
  assert.equal(totals.shippingFee, 18000);
  assert.equal(totals.totalAmount, 103000);

  // Edge case: Fixed voucher exceeds foodTotal (50,000 > 45,000) -> shippingFee 20,000 must remain intact
  const cappedTotals = calculateOrderTotals({
    items: [{ basePrice: 45000, addonsUnitPrice: 0, quantity: 1 }],
    voucher: { discount_type: 'FIXED', discount_value: 50000 },
    shippingFee: 20000
  });

  assert.equal(cappedTotals.voucherDiscount, 45000);
  assert.equal(cappedTotals.totalAmount, 20000);
});

test('Voucher validation enforces expiry, max uses, and minimum order amount (foodTotal only)', () => {
  const db = setupTestDb();
  const now = new Date('2026-11-21T12:00:00+07:00');

  // Valid 10% voucher
  const ok10 = validateVoucher(db, 'giam10', 100000, now);
  assert.equal(ok10.valid, true);
  assert.equal(ok10.discountAmount, 10000);

  // Below minimum order (GIAM20K requires 100,000đ)
  const lowOrder = validateVoucher(db, 'GIAM20K', 95000, now);
  assert.equal(lowOrder.valid, false);
  assert.equal(lowOrder.errorCode, 'MIN_ORDER_NOT_MET');

  // Expired voucher
  const expired = validateVoucher(db, 'HETHAN', 200000, now);
  assert.equal(expired.valid, false);
  assert.equal(expired.errorCode, 'EXPIRED');

  // Max uses reached
  const maxUsed = validateVoucher(db, 'HETLUOT', 200000, now);
  assert.equal(maxUsed.valid, false);
  assert.equal(maxUsed.errorCode, 'MAX_USES_REACHED');

  db.close();
});

test('Store availability handles BUSY expiry, CLOSED, and custom holiday overrides', () => {
  const db = setupTestDb();
  const noon = new Date('2026-11-21T12:00:00+07:00');

  // Initially OPEN during 06:00 - 23:30
  let avail = evaluateStoreAvailability(db, noon);
  assert.equal(avail.isAcceptingOrders, true);
  assert.equal(avail.status, 'OPEN');

  // Set BUSY until 12:30
  db.prepare("UPDATE store_settings SET status = 'BUSY', busy_until = ?, busy_label = '30 phút' WHERE id = 1")
    .run('2026-11-21T12:30:00+07:00');

  avail = evaluateStoreAvailability(db, noon);
  assert.equal(avail.isAcceptingOrders, false);
  assert.equal(avail.status, 'BUSY');

  // After busy_until passes, automatically reverts to OPEN
  const afterBusy = new Date('2026-11-21T12:35:00+07:00');
  avail = evaluateStoreAvailability(db, afterBusy);
  assert.equal(avail.isAcceptingOrders, true);
  assert.equal(avail.status, 'OPEN');

  // Custom holiday date blocks orders
  const tetHoliday = new Date('2027-02-05T12:00:00+07:00');
  avail = evaluateStoreAvailability(db, tetHoliday);
  assert.equal(avail.isAcceptingOrders, false);
  assert.equal(avail.status, 'CLOSED');

  db.close();
});

test('Shipping adapter quotes accurate distance/fee for AhaMove and Lalamove', () => {
  const quoteAha = quoteShipping({
    deliveryAddress: 'Chợ Bến Thành, Quận 1, TP.HCM',
    partner: 'AHAMOVE'
  });
  const quoteLala = quoteShipping({
    deliveryAddress: 'Chợ Bến Thành, Quận 1, TP.HCM',
    partner: 'LALAMOVE'
  });

  assert.equal(quoteAha.partner, 'AHAMOVE');
  assert.equal(quoteLala.partner, 'LALAMOVE');
  assert.ok(quoteAha.distanceKm > 2);
  assert.ok(quoteAha.shippingFee > 15000);
  assert.ok(quoteLala.shippingFee > 16000);
});

test('Order lifecycle: separate items, reject prepaid triggers auto refund, full shipping + review + reorder', () => {
  const db = setupTestDb();
  const now = new Date('2026-11-21T14:00:00+07:00');

  // 1. Prepaid order that gets rejected for out-of-stock -> automatic REFUNDED
  const prepaidOrder = createOrder(
    db,
    {
      customerName: 'Nguyễn An',
      customerPhone: '0909998877',
      deliveryAddress: 'Lotte Mart Quận 7, TP.HCM',
      shippingPartner: 'AHAMOVE',
      paymentMethod: 'PREPAID',
      items: [
        {
          dishId: 'dish-bun-cha-ca',
          quantity: 1,
          selectedOptionIds: ['opt-dish-bun-cha-ca-regular'],
          specialNote: 'Không cay'
        }
      ]
    },
    null,
    now
  );

  assert.equal(prepaidOrder.paymentMethod, 'PREPAID');
  assert.equal(prepaidOrder.paymentStatus, 'PAID');
  assert.equal(prepaidOrder.codAmount, 0);

  const rejected = rejectOrder(db, prepaidOrder.id, 'Hết chả cá', null, now);
  assert.equal(rejected.orderStatus, 'REJECTED');
  assert.equal(rejected.rejectionReason, 'Hết chả cá');
  assert.equal(rejected.paymentStatus, 'REFUNDED');
  assert.ok(rejected.refundNote.includes('hoàn tiền'));

  // 2. Full order with 2 separated lines of same dish + voucher + shipper dispatch + 4 stages + review + reorder
  const mainOrder = createOrder(
    db,
    {
      customerName: 'Lê Phú',
      customerPhone: '0901234567',
      deliveryAddress: 'ĐH Tôn Đức Thắng, 19 Nguyễn Hữu Thọ, Quận 7',
      shippingPartner: 'LALAMOVE',
      paymentMethod: 'COD',
      voucherCode: 'GIAM20K',
      deliveryNote: 'Gọi khi tới cổng A',
      items: [
        {
          dishId: 'dish-bun-rieu',
          quantity: 1,
          selectedOptionIds: ['opt-dish-bun-rieu-large', 'opt-dish-bun-rieu-cha'],
          specialNote: 'Không hành'
        },
        {
          dishId: 'dish-bun-rieu',
          quantity: 1,
          selectedOptionIds: ['opt-dish-bun-rieu-regular'],
          specialNote: 'Nhiều hành'
        }
      ]
    },
    null,
    now
  );

  assert.equal(mainOrder.items.length, 2);
  assert.equal(mainOrder.items[0].specialNote, 'Không hành');
  assert.equal(mainOrder.items[1].specialNote, 'Nhiều hành');
  assert.equal(mainOrder.dishSubtotal, 90000);
  assert.equal(mainOrder.addonSubtotal, 25000);
  assert.equal(mainOrder.voucherDiscount, 20000);
  assert.equal(mainOrder.totalAmount, (115000 - 20000) + mainOrder.shippingFee);

  // Confirm -> Call Shipper -> Advance 3 steps to DELIVERED
  const confirmed = confirmOrder(db, mainOrder.id, null, now);
  assert.equal(confirmed.orderStatus, 'CONFIRMED');

  // Review before DELIVERED must fail
  assert.throws(() => submitReview(db, mainOrder.id, { rating: 5, comment: 'Sớm quá' }), DomainError);

  const dispatched = callShipper(db, mainOrder.id, null, null, now);
  assert.equal(dispatched.order.orderStatus, 'DRIVER_ARRIVED');
  assert.ok(dispatched.order.driverName);
  assert.ok(dispatched.order.driverPhone);
  assert.ok(dispatched.order.driverPlate);
  assert.equal(dispatched.outboundPayload.codAmount, mainOrder.codAmount);

  const picked = advanceShippingStatus(db, mainOrder.id, null, null, now);
  assert.equal(picked.orderStatus, 'PICKED_UP');

  const delivering = advanceShippingStatus(db, mainOrder.id, null, null, now);
  assert.equal(delivering.orderStatus, 'DELIVERING');

  const delivered = advanceShippingStatus(db, mainOrder.id, null, null, now);
  assert.equal(delivered.orderStatus, 'DELIVERED');
  assert.equal(delivered.paymentStatus, 'PAID');

  // Review after DELIVERED succeeds
  const reviewed = submitReview(db, mainOrder.id, { rating: 5, comment: 'Rất ngon!' }, now);
  assert.equal(reviewed.review.rating, 5);

  // Disable one topping and verify reorder returns warning while preserving other valid options/notes
  db.prepare("UPDATE option_items SET is_available = 0 WHERE id = 'opt-dish-bun-rieu-cha'").run();
  const reorder = buildReorderPayload(db, mainOrder.id);
  assert.equal(reorder.availableItems.length, 2);
  assert.equal(reorder.availableItems[0].specialNote, 'Không hành');
  assert.equal(reorder.availableItems[1].specialNote, 'Nhiều hành');
  assert.equal(reorder.unavailableWarnings.length, 1);

  db.close();
});
