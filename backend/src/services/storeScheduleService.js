function getVietnamDateTimeParts(now = new Date()) {
  // Compute UTC+7 date/time parts reliably regardless of host OS timezone
  const vnMillis = now.getTime() + 7 * 60 * 60 * 1000;
  const vnDate = new Date(vnMillis);
  const year = vnDate.getUTCFullYear();
  const month = String(vnDate.getUTCMonth() + 1).padStart(2, '0');
  const day = String(vnDate.getUTCDate()).padStart(2, '0');
  const hours = String(vnDate.getUTCHours()).padStart(2, '0');
  const minutes = String(vnDate.getUTCMinutes()).padStart(2, '0');

  return {
    dateStr: `${year}-${month}-${day}`,
    timeStr: `${hours}:${minutes}`,
    dayOfWeek: vnDate.getUTCDay() // 0 = Sunday .. 6 = Saturday
  };
}

function formatTimeDisplay(isoString) {
  if (!isoString) return '';
  const d = new Date(isoString);
  if (Number.isNaN(d.getTime())) return '';
  const parts = getVietnamDateTimeParts(d);
  return `${parts.timeStr} (${parts.dateStr})`;
}

function isTimeWithinRange(currentHHMM, openHHMM, closeHHMM) {
  if (!openHHMM || !closeHHMM) return false;
  if (closeHHMM >= openHHMM) {
    return currentHHMM >= openHHMM && currentHHMM <= closeHHMM;
  }
  // Overnight window (e.g., 18:00 -> 02:00)
  return currentHHMM >= openHHMM || currentHHMM <= closeHHMM;
}

function evaluateStoreAvailability(db, now = new Date()) {
  const store = db.prepare('SELECT * FROM store_settings WHERE id = 1').get();
  if (!store) {
    return {
      isAcceptingOrders: false,
      status: 'CLOSED',
      manualStatus: 'CLOSED',
      displayLabel: 'Chưa cấu hình thông tin quán',
      reopenAt: null
    };
  }

  if (store.status === 'CLOSED') {
    return {
      isAcceptingOrders: false,
      status: 'CLOSED',
      manualStatus: 'CLOSED',
      displayLabel: 'Quán đang đóng cửa',
      reopenAt: null
    };
  }

  if (store.status === 'BUSY') {
    if (store.busy_until) {
      const busyUntilDate = new Date(store.busy_until);
      if (!Number.isNaN(busyUntilDate.getTime()) && busyUntilDate.getTime() > now.getTime()) {
        return {
          isAcceptingOrders: false,
          status: 'BUSY',
          manualStatus: 'BUSY',
          displayLabel: `Quán đang bận (${store.busy_label || 'tạm ngưng nhận đơn'}) • Mở lại lúc ${formatTimeDisplay(store.busy_until)}`,
          reopenAt: store.busy_until
        };
      }
      // Busy duration expired -> revert to OPEN automatically
      db.prepare("UPDATE store_settings SET status = 'OPEN', busy_until = NULL, busy_label = NULL WHERE id = 1").run();
    } else {
      return {
        isAcceptingOrders: false,
        status: 'BUSY',
        manualStatus: 'BUSY',
        displayLabel: 'Quán đang bận tạm thời',
        reopenAt: null
      };
    }
  }

  const { dateStr, timeStr, dayOfWeek } = getVietnamDateTimeParts(now);

  // 1. Custom schedule override for specific date takes precedence
  const custom = db.prepare('SELECT * FROM store_custom_schedules WHERE date = ?').get(dateStr);
  if (custom) {
    if (!custom.is_open) {
      return {
        isAcceptingOrders: false,
        status: 'CLOSED',
        manualStatus: 'OPEN',
        displayLabel: `Quán nghỉ theo lịch tùy chỉnh (${custom.note || dateStr})`,
        reopenAt: null
      };
    }
    const withinCustom = isTimeWithinRange(timeStr, custom.open_time, custom.close_time);
    if (!withinCustom) {
      return {
        isAcceptingOrders: false,
        status: 'CLOSED',
        manualStatus: 'OPEN',
        displayLabel: `Ngoài giờ mở cửa hôm nay (${custom.open_time} - ${custom.close_time})`,
        reopenAt: null
      };
    }
    return {
      isAcceptingOrders: true,
      status: 'OPEN',
      manualStatus: 'OPEN',
      displayLabel: `Đang mở cửa (${custom.open_time} - ${custom.close_time})`,
      reopenAt: null
    };
  }

  // 2. Fallback to regular weekly schedule
  const regular = db.prepare('SELECT * FROM store_regular_schedules WHERE day_of_week = ?').get(dayOfWeek);
  if (regular) {
    if (!regular.is_open) {
      return {
        isAcceptingOrders: false,
        status: 'CLOSED',
        manualStatus: 'OPEN',
        displayLabel: 'Quán nghỉ định kỳ hôm nay',
        reopenAt: null
      };
    }
    const withinRegular = isTimeWithinRange(timeStr, regular.open_time, regular.close_time);
    if (!withinRegular) {
      return {
        isAcceptingOrders: false,
        status: 'CLOSED',
        manualStatus: 'OPEN',
        displayLabel: `Ngoài giờ hoạt động (${regular.open_time} - ${regular.close_time})`,
        reopenAt: null
      };
    }
    return {
      isAcceptingOrders: true,
      status: 'OPEN',
      manualStatus: 'OPEN',
      displayLabel: `Đang mở cửa (${regular.open_time} - ${regular.close_time})`,
      reopenAt: null
    };
  }

  return {
    isAcceptingOrders: true,
    status: 'OPEN',
    manualStatus: 'OPEN',
    displayLabel: 'Đang mở cửa',
    reopenAt: null
  };
}

function getBusyDurationConfig(durationKey) {
  const map = {
    '15m': { minutes: 15, label: '15 phút' },
    '30m': { minutes: 30, label: '30 phút' },
    '1h': { minutes: 60, label: '1 tiếng' },
    '1d': { minutes: 24 * 60, label: '1 ngày' }
  };
  return map[durationKey] || null;
}

module.exports = {
  getVietnamDateTimeParts,
  evaluateStoreAvailability,
  getBusyDurationConfig,
  isTimeWithinRange
};
