function normalizeNote(note) {
  return String(note || '')
    .trim()
    .replace(/\s+/g, ' ')
    .toLowerCase();
}

function buildCartItemKey(dishId, selectedOptionIds = [], specialNote = '') {
  const sortedIds = [...new Set(selectedOptionIds.map((id) => String(id).trim()).filter(Boolean))].sort();
  return `${String(dishId).trim()}::${sortedIds.join(',')}::${normalizeNote(specialNote)}`;
}

function computeVoucherDiscount(foodTotal, voucher) {
  if (!voucher || foodTotal <= 0) return 0;

  const discountType = voucher.discount_type || voucher.discountType;
  const discountValue = Number(voucher.discount_value ?? voucher.discountValue ?? 0);
  const maxCap = voucher.max_discount_cap ?? voucher.maxDiscountCap ?? null;

  let rawDiscount = 0;
  if (discountType === 'PERCENT') {
    rawDiscount = Math.round((foodTotal * discountValue) / 100);
    if (maxCap !== null && maxCap !== undefined && Number(maxCap) > 0) {
      rawDiscount = Math.min(rawDiscount, Number(maxCap));
    }
  } else if (discountType === 'FIXED') {
    rawDiscount = discountValue;
  }

  // Strictly cap discount at foodTotal so vouchers NEVER subtract from shippingFee.
  return Math.max(0, Math.min(foodTotal, Math.round(rawDiscount)));
}

/**
 * Transparent billing formula:
 * totalAmount = (dishSubtotal + addonSubtotal) - voucherDiscount + shippingFee
 * Note: voucherDiscount never exceeds (dishSubtotal + addonSubtotal).
 */
function calculateOrderTotals({ items = [], voucher = null, shippingFee = 0 }) {
  let dishSubtotal = 0;
  let addonSubtotal = 0;

  for (const item of items) {
    const qty = Number(item.quantity || 1);
    const basePrice = Number(item.basePrice ?? item.base_price ?? 0);
    const addonsUnitPrice = Number(item.addonsUnitPrice ?? item.addons_unit_price ?? 0);

    dishSubtotal += basePrice * qty;
    addonSubtotal += addonsUnitPrice * qty;
  }

  const foodTotal = dishSubtotal + addonSubtotal;
  const voucherDiscount = computeVoucherDiscount(foodTotal, voucher);
  const normalizedShippingFee = Math.max(0, Math.round(Number(shippingFee || 0)));
  const totalAmount = (foodTotal - voucherDiscount) + normalizedShippingFee;

  return {
    dishSubtotal,
    addonSubtotal,
    foodTotal,
    voucherDiscount,
    shippingFee: normalizedShippingFee,
    totalAmount
  };
}

module.exports = {
  normalizeNote,
  buildCartItemKey,
  computeVoucherDiscount,
  calculateOrderTotals
};
