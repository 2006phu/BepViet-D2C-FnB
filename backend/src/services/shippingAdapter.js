const STORE_ORIGIN = {
  lat: 10.7326,
  lng: 106.6997,
  address: '19 Nguyễn Hữu Thọ, P. Tân Phong, Quận 7, TP.HCM'
};

const KNOWN_LANDMARKS = [
  { keywords: ['tôn đức thắng', 'tdtu', '19 nguyễn hữu thọ'], lat: 10.7329, lng: 106.7095, label: 'ĐH Tôn Đức Thắng (Cổng Tân Phong)' },
  { keywords: ['lotte', 'lotte mart'], lat: 10.7405, lng: 106.7024, label: 'Lotte Mart Quận 7' },
  { keywords: ['crescent', 'phú mỹ hưng', 'tân phú'], lat: 10.7289, lng: 106.7218, label: 'Crescent Mall, Phú Mỹ Hưng' },
  { keywords: ['rmit', 'nguyễn văn linh'], lat: 10.7294, lng: 106.6939, label: 'ĐH RMIT Nam Sài Gòn' },
  { keywords: ['quận 4', 'bến vân đồn', 'hoàng diệu'], lat: 10.7582, lng: 106.7042, label: 'Quận 4' },
  { keywords: ['bến thành', 'quận 1', 'lê lợi'], lat: 10.7725, lng: 106.6980, label: 'Chợ Bến Thành, Quận 1' },
  { keywords: ['bitexco', 'nguyễn huệ', 'hàm nghi'], lat: 10.7717, lng: 106.7043, label: 'Bitexco Financial Tower, Quận 1' },
  { keywords: ['quận 8', 'tạ quang bửu', 'phạm hùng'], lat: 10.7398, lng: 106.6656, label: 'Quận 8' },
  { keywords: ['bình thạnh', 'landmark', 'điện biên phủ'], lat: 10.7949, lng: 106.7218, label: 'Bình Thạnh' },
  { keywords: ['tân bình', 'sân bay', 'cộng hòa'], lat: 10.8185, lng: 106.6588, label: 'Tân Bình' }
];

const SIMULATED_DRIVERS = {
  AHAMOVE: [
    { name: 'Nguyễn Văn Tài', phone: '0908123456', plate: '59X2-482.19' },
    { name: 'Trần Minh Khôi', phone: '0919223344', plate: '59C1-735.08' },
    { name: 'Phạm Quốc Bảo', phone: '0938667788', plate: '59T2-914.52' }
  ],
  LALAMOVE: [
    { name: 'Lê Hoàng Nam', phone: '0977554433', plate: '59H1-602.77' },
    { name: 'Đặng Hữu Phước', phone: '0966112299', plate: '59K1-318.64' },
    { name: 'Võ Thành Đạt', phone: '0983445566', plate: '59D2-509.13' }
  ]
};

function toRadians(deg) {
  return (deg * Math.PI) / 180;
}

function haversineDistanceKm(lat1, lng1, lat2, lng2) {
  const R = 6371;
  const dLat = toRadians(lat2 - lat1);
  const dLng = toRadians(lng2 - lng1);
  const a =
    Math.sin(dLat / 2) * Math.sin(dLat / 2) +
    Math.cos(toRadians(lat1)) * Math.cos(toRadians(lat2)) *
    Math.sin(dLng / 2) * Math.sin(dLng / 2);
  const c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
  // Multiply by 1.25 road-winding factor to approximate actual motorbike route km
  return Math.max(0.8, Number((R * c * 1.25).toFixed(1)));
}

function hashAddress(address) {
  let hash = 0;
  const s = String(address || '').toLowerCase();
  for (let i = 0; i < s.length; i += 1) {
    hash = (hash * 31 + s.charCodeAt(i)) % 1000003;
  }
  return hash;
}

function resolveAddressCoordinates(address, storeLat = STORE_ORIGIN.lat, storeLng = STORE_ORIGIN.lng, customLat = null, customLng = null) {
  if (customLat !== null && customLat !== undefined && customLng !== null && customLng !== undefined) {
    return { lat: Number(customLat), lng: Number(customLng), matchedLandmark: null };
  }

  const lower = String(address || '').toLowerCase();
  for (const lm of KNOWN_LANDMARKS) {
    if (lm.keywords.some((kw) => lower.includes(kw))) {
      return { lat: lm.lat, lng: lm.lng, matchedLandmark: lm.label };
    }
  }

  // Deterministic pseudo-coordinate inside HCMC (~1.6km - 7.5km from store)
  const h = hashAddress(lower);
  const latOffset = ((h % 90) - 35) * 0.00055;
  const lngOffset = (((Math.floor(h / 97)) % 90) - 45) * 0.00065;
  return {
    lat: Number((storeLat + (latOffset === 0 ? 0.015 : latOffset)).toFixed(6)),
    lng: Number((storeLng + (lngOffset === 0 ? 0.012 : lngOffset)).toFixed(6)),
    matchedLandmark: null
  };
}

function calculateShippingFee(partner, distanceKm) {
  const normalizedPartner = String(partner || 'AHAMOVE').toUpperCase();
  const km = Math.max(0.5, Number(distanceKm || 1));
  const extraKm = Math.max(0, km - 2);

  if (normalizedPartner === 'LALAMOVE') {
    const raw = 16000 + extraKm * 4500;
    return Math.ceil(raw / 1000) * 1000;
  }

  // Default AHAMOVE
  const raw = 15000 + extraKm * 5000;
  return Math.ceil(raw / 1000) * 1000;
}

function quoteShipping({
  storeLat = STORE_ORIGIN.lat,
  storeLng = STORE_ORIGIN.lng,
  deliveryAddress,
  deliveryLat = null,
  deliveryLng = null,
  partner = 'AHAMOVE'
}) {
  const normalizedPartner = String(partner || 'AHAMOVE').toUpperCase() === 'LALAMOVE' ? 'LALAMOVE' : 'AHAMOVE';
  const coords = resolveAddressCoordinates(deliveryAddress, storeLat, storeLng, deliveryLat, deliveryLng);
  const distanceKm = haversineDistanceKm(storeLat, storeLng, coords.lat, coords.lng);
  const shippingFee = calculateShippingFee(normalizedPartner, distanceKm);
  const etaMinutes = Math.max(12, Math.round(10 + distanceKm * 3.2));

  return {
    partner: normalizedPartner,
    partnerDisplayName: normalizedPartner === 'LALAMOVE' ? 'Lalamove Bike' : 'AhaMove Siêu Tốc',
    deliveryAddress: String(deliveryAddress || '').trim(),
    deliveryLat: coords.lat,
    deliveryLng: coords.lng,
    distanceKm,
    shippingFee,
    etaMinutes,
    pricingRule: normalizedPartner === 'LALAMOVE'
      ? '16.000đ cho 2 km đầu + 4.500đ/km tiếp theo'
      : '15.000đ cho 2 km đầu + 5.000đ/km tiếp theo'
  };
}

function dispatchOrder({ order, store, partnerOverride = null }) {
  const partner = (partnerOverride || order.shipping_partner || 'AHAMOVE').toUpperCase() === 'LALAMOVE'
    ? 'LALAMOVE'
    : 'AHAMOVE';

  const pool = SIMULATED_DRIVERS[partner];
  const idx = hashAddress(order.id || order.order_code) % pool.length;
  const driver = pool[idx];

  const trackingPrefix = partner === 'LALAMOVE' ? 'LLM' : 'AHA';
  const partnerTrackingCode = `${trackingPrefix}-${String(order.order_code).replace(/[^A-Z0-9]/gi, '')}`;

  const outboundPayload = {
    partner,
    serviceId: partner === 'LALAMOVE' ? 'MOTORCYCLE' : 'SGN-BIKE',
    pickup: {
      name: store.name,
      phone: store.phone,
      address: store.address,
      lat: store.lat,
      lng: store.lng
    },
    dropoff: {
      name: order.customer_name,
      phone: order.customer_phone,
      address: order.delivery_address,
      lat: order.delivery_lat,
      lng: order.delivery_lng
    },
    codAmount: Number(order.cod_amount || 0),
    deliveryNote: order.delivery_note || 'Giao tận tay khách hàng'
  };

  return {
    partner,
    partnerTrackingCode,
    driverName: driver.name,
    driverPhone: driver.phone,
    driverPlate: driver.plate,
    outboundPayload
  };
}

module.exports = {
  STORE_ORIGIN,
  haversineDistanceKm,
  resolveAddressCoordinates,
  calculateShippingFee,
  quoteShipping,
  dispatchOrder
};
