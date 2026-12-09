export function formatVnd(n) {
  if (n === null || n === undefined || Number.isNaN(Number(n))) return '0 VNĐ';
  return Number(n).toLocaleString('vi-VN') + ' VNĐ';
}

export function genUuid() {
  if (window.crypto && crypto.randomUUID) return crypto.randomUUID();
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (c) => {
    const r = (Math.random() * 16) | 0;
    return (c === 'x' ? r : (r & 0x3) | 0x8).toString(16);
  });
}

export function translateReason(reason) {
  if (!reason) return 'Đơn hàng không thể xử lý.';
  if (reason.includes('Address out of delivery zone')) return 'Địa chỉ nằm ngoài vùng giao hàng hỗ trợ.';
  if (reason.includes('Reject mode')) return 'Hệ thống đang bật chế độ tạm ngưng giao hàng (Reject Mode ON).';
  if (reason.includes('Insufficient balance')) return 'Số dư ví không đủ để thanh toán đơn hàng này.';
  if (reason.includes('Insufficient stock')) return 'Sản phẩm trong kho không đủ số lượng.';
  return reason;
}

export async function apiFetch(url, options = {}) {
  const res = await fetch(url, options);
  const traceId = res.headers.get('X-Trace-Id') || '';
  const text = await res.text();
  let data = {};
  try {
    data = text ? JSON.parse(text) : {};
  } catch {
    data = { message: text };
  }
  return { ok: res.ok, status: res.status, data, traceId };
}
