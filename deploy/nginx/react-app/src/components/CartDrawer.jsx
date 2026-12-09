import React from 'react';
import { X, Trash2, ShoppingCart } from 'lucide-react';
import { formatVnd } from '../api';

export default function CartDrawer({ open, cart, onClose, onRemove, onClear, onCheckout, busy }) {
  if (!open) return null;
  const items = cart?.items || [];

  return (
    <div className="drawer-backdrop" onClick={(e) => e.target === e.currentTarget && onClose()}>
      <div className="drawer">
        <div>
          <div className="row between" style={{ paddingBottom: 12, borderBottom: '1px solid var(--border)' }}>
            <h3 style={{ margin: 0, display: 'flex', alignItems: 'center', gap: 8 }}>
              <ShoppingCart size={20} /> Giỏ Hàng Của Bạn
            </h3>
            <button className="btn btn-sm" onClick={onClose}><X size={16} /></button>
          </div>
        </div>

        <div className="drawer-items">
          {items.length === 0 ? (
            <div style={{ color: 'var(--muted)', textAlign: 'center', paddingTop: 48 }}>
              Giỏ hàng đang trống.<br />Hãy chọn thêm sản phẩm bạn thích!
            </div>
          ) : (
            items.map((it) => (
              <div className="cart-row" key={it.productId}>
                <div>
                  <div style={{ fontWeight: 700, fontSize: '0.9rem' }}>{it.productName}</div>
                  <div style={{ color: 'var(--muted)', fontSize: '0.8rem' }}>
                    {it.quantity} × {formatVnd(it.unitPrice)}
                  </div>
                </div>
                <div className="row">
                  <b>{formatVnd(it.subtotal)}</b>
                  <button className="btn btn-sm" onClick={() => onRemove(it.productId)} title="Xóa">
                    <Trash2 size={14} />
                  </button>
                </div>
              </div>
            ))
          )}
        </div>

        {items.length > 0 && (
          <div style={{ borderTop: '1px solid var(--border)', paddingTop: 14 }}>
            <div className="row between" style={{ marginBottom: 12 }}>
              <span style={{ color: 'var(--muted)' }}>Tổng thanh toán:</span>
              <b style={{ fontSize: '1.2rem', color: 'var(--primary)' }}>
                {formatVnd(cart.totalAmount)}
              </b>
            </div>
            <div className="row">
              <button className="btn btn-sm" onClick={onClear} disabled={busy}>Xóa hết</button>
              <button
                className="btn btn-primary"
                style={{ flex: 1 }}
                onClick={onCheckout}
                disabled={busy}
              >
                {busy ? 'Đang xử lý...' : 'Thanh toán ngay'}
              </button>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
