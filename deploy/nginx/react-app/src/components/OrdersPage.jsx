import React, { useState } from 'react';
import { Package, RefreshCw, CheckCircle2, XCircle, Clock } from 'lucide-react';
import { formatVnd, translateReason } from '../api';

export default function OrdersPage({ orders, loading, onRefresh, onBackToStore }) {
  const [filter, setFilter] = useState('ALL');

  const filtered = orders.filter((o) => filter === 'ALL' || o.status === filter);

  return (
    <section className="container" style={{ paddingTop: 0 }}>
      <div className="section-card" style={{ marginTop: 0 }}>
        <div className="row between" style={{ marginBottom: 16 }}>
          <div>
            <h2 style={{ margin: 0, fontSize: '1.25rem', display: 'flex', alignItems: 'center', gap: 8 }}>
              <Package size={22} /> Đơn Hàng Của Tôi
            </h2>
            <div style={{ fontSize: '0.84rem', color: 'var(--muted)', marginTop: 2 }}>
              Theo dõi toàn bộ đơn hàng đã đặt và trạng thái xử lý từ hệ thống.
            </div>
          </div>
          <div className="row">
            <button className="btn btn-sm" onClick={onRefresh} disabled={loading}>
              <RefreshCw size={14} /> {loading ? 'Đang tải...' : 'Làm mới'}
            </button>
            <button className="btn btn-primary btn-sm" onClick={onBackToStore}>
              ← Tiếp tục mua sắm
            </button>
          </div>
        </div>

        <div className="cat-pills" style={{ marginBottom: 16 }}>
          {[
            { id: 'ALL', label: `Tất cả (${orders.length})` },
            { id: 'CONFIRMED', label: `Thành công (${orders.filter((o) => o.status === 'CONFIRMED').length})` },
            { id: 'CANCELLED', label: `Đã hủy / Hoàn tiền (${orders.filter((o) => o.status === 'CANCELLED').length})` },
          ].map((t) => (
            <button
              key={t.id}
              className={`cat-pill ${filter === t.id ? 'active' : ''}`}
              onClick={() => setFilter(t.id)}
            >
              {t.label}
            </button>
          ))}
        </div>

        {filtered.length === 0 ? (
          <div style={{ textAlign: 'center', padding: '42px 16px', color: 'var(--muted)' }}>
            Chưa có đơn hàng nào trong mục này.
          </div>
        ) : (
          <div style={{ display: 'grid', gap: 12 }}>
            {filtered.map((o) => {
              const isOk = o.status === 'CONFIRMED';
              const isPending = o.status === 'PENDING';
              return (
                <div
                  key={o.id}
                  style={{
                    border: '1px solid var(--border)',
                    borderRadius: 12,
                    padding: 16,
                    background: '#fff',
                  }}
                >
                  <div className="row between" style={{ marginBottom: 10 }}>
                    <div className="row">
                      <b style={{ fontSize: '1rem' }}>Đơn hàng #{o.id}</b>
                      {o.createdAt && (
                        <span style={{ fontSize: '0.78rem', color: 'var(--muted)' }}>
                          · {new Date(o.createdAt).toLocaleString('vi-VN')}
                        </span>
                      )}
                    </div>
                    <span className={`badge ${isOk ? 'badge-ok' : isPending ? 'badge-warn' : 'badge-err'}`}>
                      {isOk ? <CheckCircle2 size={13} /> : isPending ? <Clock size={13} /> : <XCircle size={13} />}
                      {o.status}
                    </span>
                  </div>

                  {Array.isArray(o.items) && o.items.length > 0 && (
                    <div style={{ borderTop: '1px dashed var(--border)', paddingTop: 8, marginBottom: 8 }}>
                      {o.items.map((it, i) => (
                        <div key={i} className="row between" style={{ fontSize: '0.86rem', padding: '3px 0' }}>
                          <span>
                            {it.productName || `Sản phẩm #${it.productId}`} × <b>{it.quantity}</b>
                          </span>
                          <span>{formatVnd(it.subtotal)}</span>
                        </div>
                      ))}
                    </div>
                  )}

                  {o.cancelReason && (
                    <div className="alert alert-err" style={{ padding: '8px 12px', marginBottom: 8, fontSize: '0.82rem' }}>
                      <b>Lý do hủy:</b> {translateReason(o.cancelReason)}
                    </div>
                  )}

                  <div className="row between" style={{ paddingTop: 8, borderTop: '1px solid var(--border)' }}>
                    <span style={{ fontSize: '0.84rem', color: 'var(--muted)' }}>
                      {isOk ? 'Thanh toán thành công' : 'Tiền ví đã được hoàn lại 100%'}
                    </span>
                    <b style={{ fontSize: '1.05rem', color: 'var(--primary)' }}>
                      Tổng: {formatVnd(o.totalAmount)}
                    </b>
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </div>
    </section>
  );
}
