const { computeVoucherDiscount } = require('./pricingService');

function formatVnd(amount) {
  return Number(amount || 0).toLocaleString('vi-VN');
}

function validateVoucher(db, rawCode, foodTotal, now = new Date()) {
  const code = String(rawCode || '').trim().toUpperCase();
  if (!code) {
    return {
      valid: false,
      errorCode: 'EMPTY_CODE',
      message: 'Vui lòng nhập mã giảm giá.'
    };
  }

  const voucher = db.prepare('SELECT * FROM vouchers WHERE UPPER(code) = ?').get(code);
  if (!voucher) {
    return {
      valid: false,
      errorCode: 'NOT_FOUND',
      message: `Mã giảm giá "${code}" không tồn tại.`
    };
  }

  if (!voucher.is_active) {
    return {
      valid: false,
      errorCode: 'INACTIVE',
      message: `Mã giảm giá "${code}" hiện đang tạm ngưng.`
    };
  }

  const expiresAt = new Date(voucher.expires_at);
  if (Number.isNaN(expiresAt.getTime()) || expiresAt.getTime() < now.getTime()) {
    return {
      valid: false,
      errorCode: 'EXPIRED',
      message: `Mã giảm giá "${code}" đã hết hạn sử dụng.`
    };
  }

  if (Number(voucher.used_count) >= Number(voucher.max_uses)) {
    return {
      valid: false,
      errorCode: 'MAX_USES_REACHED',
      message: `Mã giảm giá "${code}" đã hết lượt sử dụng (${voucher.used_count}/${voucher.max_uses}).`
    };
  }

  const minOrder = Number(voucher.min_order_amount || 0);
  if (Number(foodTotal) < minOrder) {
    return {
      valid: false,
      errorCode: 'MIN_ORDER_NOT_MET',
      message: `Đơn tối thiểu ${formatVnd(minOrder)}đ tiền món (chưa tính phí ship) để dùng mã "${code}".`
    };
  }

  const discountAmount = computeVoucherDiscount(Number(foodTotal), voucher);
  return {
    valid: true,
    voucher: formatVoucher(voucher),
    discountAmount
  };
}

function formatVoucher(row) {
  if (!row) return null;
  return {
    id: row.id,
    code: row.code,
    title: row.title,
    discountType: row.discount_type,
    discountValue: Number(row.discount_value),
    maxDiscountCap: row.max_discount_cap !== null ? Number(row.max_discount_cap) : null,
    minOrderAmount: Number(row.min_order_amount),
    expiresAt: row.expires_at,
    maxUses: Number(row.max_uses),
    usedCount: Number(row.used_count),
    isActive: Boolean(row.is_active)
  };
}

module.exports = {
  validateVoucher,
  formatVoucher
};
