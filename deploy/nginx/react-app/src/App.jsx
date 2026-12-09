import React, { useCallback, useEffect, useMemo, useState } from 'react';
import {
  ShoppingBag,
  Search,
  ShoppingCart,
  LogOut,
  RefreshCw,
  Laptop,
  Smartphone,
  Keyboard,
  Mouse,
  Monitor,
  Package,
  Plus,
  X,
  Copy,
  CheckCircle2,
  XCircle,
  Wallet,
} from 'lucide-react';
import { apiFetch, formatVnd, genUuid, translateReason } from './api';
import AuthGate from './components/AuthGate';
import CartDrawer from './components/CartDrawer';
import OrdersPage from './components/OrdersPage';

function getProductMeta(name) {
  const s = (name || '').toLowerCase();
  if (s.includes('laptop')) return { Icon: Laptop, art: 'art-laptop', cat: 'laptop' };
  if (s.includes('màn hình') || s.includes('dell')) return { Icon: Monitor, art: 'art-monitor', cat: 'laptop' };
  if (s.includes('iphone') || s.includes('điện thoại')) return { Icon: Smartphone, art: 'art-phone', cat: 'phone' };
  if (s.includes('bàn phím') || s.includes('keyboard')) return { Icon: Keyboard, art: 'art-kb', cat: 'gear' };
  if (s.includes('chuột') || s.includes('mouse')) return { Icon: Mouse, art: 'art-mouse', cat: 'gear' };
  return { Icon: Package, art: 'art-laptop', cat: 'gear' };
}

export default function App() {
  const [token, setToken] = useState(() => localStorage.getItem('minimart_token') || '');
  const [user, setUser] = useState(null);
  const [products, setProducts] = useState([]);
  const [loadingProducts, setLoadingProducts] = useState(false);
  const [productsError, setProductsError] = useState('');
  const [search, setSearch] = useState('');
  const [category, setCategory] = useState('all');
  const [quantities, setQuantities] = useState({});

  const [cart, setCart] = useState({ items: [], totalAmount: 0, totalQuantity: 0 });
  const [cartOpen, setCartOpen] = useState(false);
  const [busy, setBusy] = useState(false);

  const [topUpOpen, setTopUpOpen] = useState(false);
  const [topUpAmount, setTopUpAmount] = useState(10000000);
  const [topUpError, setTopUpError] = useState('');

  const [orderModal, setOrderModal] = useState(null);
  const [orders, setOrders] = useState([]);
  const [loadingOrders, setLoadingOrders] = useState(false);
  const [activePage, setActivePage] = useState('store');
  const [rejectMode, setRejectMode] = useState(false);
  const [lastTrace, setLastTrace] = useState({ id: '', json: null });
  const [toast, setToast] = useState('');

  const showToast = useCallback((msg) => {
    setToast(msg);
    clearTimeout(window.__mmToast);
    window.__mmToast = setTimeout(() => setToast(''), 3000);
  }, []);

  const logout = useCallback(() => {
    localStorage.removeItem('minimart_token');
    setToken('');
    setUser(null);
    setCart({ items: [], totalAmount: 0, totalQuantity: 0 });
    setCartOpen(false);
    showToast('Đã đăng xuất');
  }, [showToast]);

  const refreshCustomer = useCallback(async (activeToken = token) => {
    if (!activeToken) return;
    const { ok, data } = await apiFetch('/api/customers/me', {
      headers: { Authorization: `Bearer ${activeToken}` },
    });
    if (!ok) {
      logout();
      return;
    }
    setUser(data);
  }, [token, logout]);

  const loadProducts = useCallback(async () => {
    setLoadingProducts(true);
    setProductsError('');
    try {
      const { ok, status, data } = await apiFetch('/api/catalog/products');
      if (!ok) throw new Error(data.message || `HTTP ${status}`);
      setProducts(Array.isArray(data) ? data : []);
    } catch (err) {
      setProductsError(err.message);
    } finally {
      setLoadingProducts(false);
    }
  }, []);

  const loadCart = useCallback(async (activeToken = token) => {
    if (!activeToken) return;
    const { ok, data } = await apiFetch('/api/orders/cart', {
      headers: { Authorization: `Bearer ${activeToken}` },
    });
    if (ok && data) setCart(data);
  }, [token]);

  const loadRejectMode = useCallback(async () => {
    const { ok, data } = await apiFetch('/api/shipping/reject-mode');
    if (ok) setRejectMode(Boolean(data.rejectMode));
  }, []);

  const loadMyOrders = useCallback(async (activeToken = token) => {
    if (!activeToken) return;
    setLoadingOrders(true);
    try {
      const { ok, data } = await apiFetch('/api/orders/my', {
        headers: { Authorization: `Bearer ${activeToken}` },
      });
      if (ok && Array.isArray(data)) setOrders(data);
    } finally {
      setLoadingOrders(false);
    }
  }, [token]);

  useEffect(() => {
    if (!token) return;
    refreshCustomer(token);
    loadProducts();
    loadCart(token);
    loadMyOrders(token);
    loadRejectMode();
  }, [token, refreshCustomer, loadProducts, loadCart, loadMyOrders, loadRejectMode]);

  const handleAuthenticated = (authData) => {
    localStorage.setItem('minimart_token', authData.token);
    setToken(authData.token);
    setUser(authData);
    showToast(`Xin chào, ${authData.name}!`);
  };

  const filteredProducts = useMemo(() => {
    const q = search.trim().toLowerCase();
    return products.filter((p) => {
      const meta = getProductMeta(p.name);
      const matchCat = category === 'all' || meta.cat === category;
      const matchQ = !q || p.name.toLowerCase().includes(q) || (p.description || '').toLowerCase().includes(q);
      return matchCat && matchQ;
    });
  }, [products, search, category]);

  const getQty = (id) => quantities[id] || 1;
  const stepQty = (id, delta, maxStock) => {
    setQuantities((prev) => {
      const next = Math.max(1, Math.min(Math.max(1, maxStock), (prev[id] || 1) + delta));
      return { ...prev, [id]: next };
    });
  };

  const handleAddToCart = async (productId) => {
    setBusy(true);
    try {
      const { ok, status, data } = await apiFetch('/api/orders/cart', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${token}`,
        },
        body: JSON.stringify({ productId, quantity: getQty(productId) }),
      });
      if (!ok) throw new Error(data.message || data.error || `HTTP ${status}`);
      setCart(data);
      showToast('Đã thêm sản phẩm vào giỏ hàng!');
    } catch (err) {
      showToast(`Lỗi thêm giỏ: ${err.message}`);
    } finally {
      setBusy(false);
    }
  };

  const handleRemoveCart = async (productId) => {
    const { ok, data } = await apiFetch(`/api/orders/cart/${productId}`, {
      method: 'DELETE',
      headers: { Authorization: `Bearer ${token}` },
    });
    if (ok) setCart(data);
  };

  const handleClearCart = async () => {
    const { ok } = await apiFetch('/api/orders/cart', {
      method: 'DELETE',
      headers: { Authorization: `Bearer ${token}` },
    });
    if (ok) {
      setCart({ items: [], totalAmount: 0, totalQuantity: 0 });
      showToast('Đã xóa sạch giỏ hàng');
    }
  };

  const executeOrder = async (url, payload) => {
    const traceId = genUuid();
    const walletBefore = user?.walletBalance;
    setBusy(true);
    setOrderModal({ loading: true });

    try {
      const { ok, status, data, traceId: respTrace } = await apiFetch(url, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${token}`,
          'X-Trace-Id': traceId,
        },
        body: JSON.stringify(payload),
      });

      const finalTrace = respTrace || traceId;
      setLastTrace({ id: finalTrace, json: data });

      if (!ok) {
        setOrderModal({
          loading: false,
          httpError: true,
          title: `Không thể đặt hàng (${data.error || `HTTP ${status}`})`,
          message: data.message || 'Máy chủ gặp sự cố khi xử lý yêu cầu.',
        });
        return;
      }

      // Refresh customer & products so walletAfter is accurate
      const custRes = await apiFetch('/api/customers/me', {
        headers: { Authorization: `Bearer ${token}` },
      });
      const walletAfter = custRes.ok ? custRes.data.walletBalance : walletBefore;
      if (custRes.ok) setUser(custRes.data);
      await loadProducts();

      const confirmed = data.status === 'CONFIRMED';
      const refunded = !confirmed && walletBefore !== undefined && Number(walletBefore) === Number(walletAfter);

      setOrderModal({
        loading: false,
        httpError: false,
        order: data,
        confirmed,
        refunded,
        walletBefore,
        walletAfter,
      });

      setOrders((prev) => [data, ...prev.filter((o) => o.id !== data.id)]);
      loadMyOrders();
    } catch (err) {
      setOrderModal({
        loading: false,
        httpError: true,
        title: 'Lỗi kết nối máy chủ',
        message: err.message,
      });
    } finally {
      setBusy(false);
    }
  };

  const handleCheckout = async () => {
    setCartOpen(false);
    await executeOrder('/api/orders/checkout', {});
    await loadCart();
  };

  const handleTopUp = async (e) => {
    e.preventDefault();
    setTopUpError('');
    const amount = Number(topUpAmount);
    if (!amount || amount <= 0) {
      setTopUpError('Số tiền nạp phải lớn hơn 0');
      return;
    }
    setBusy(true);
    try {
      const { ok, status, data } = await apiFetch('/api/customers/me/topup', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${token}`,
          'X-Trace-Id': genUuid(),
        },
        body: JSON.stringify({ amount }),
      });
      if (!ok) throw new Error(data.message || data.error || `HTTP ${status}`);
      setUser(data);
      setTopUpOpen(false);
      showToast(`Đã nạp +${formatVnd(amount)} vào ví!`);
    } catch (err) {
      setTopUpError(err.message);
    } finally {
      setBusy(false);
    }
  };

  const handleToggleReject = async (enabled) => {
    await apiFetch(`/api/shipping/reject-mode?enabled=${enabled}`, { method: 'PUT' });
    await loadRejectMode();
    showToast(enabled ? 'Đã BẬT từ chối giao hàng (Reject ON)' : 'Đã TẮT từ chối giao hàng (Reject OFF)');
  };

  if (!token || !user) {
    return <AuthGate onAuthenticated={handleAuthenticated} />;
  }

  const inZone = !/trường sa|truong sa|hoàng sa|hoang sa|unknown/i.test(user.address || '');

  return (
    <>
      <nav className="navbar">
        <div className="nav-inner">
          <div className="brand" onClick={() => window.scrollTo({ top: 0, behavior: 'smooth' })}>
            <div className="brand-icon"><ShoppingBag size={20} /></div>
            <div>
              <div className="brand-name">MiniMart</div>
              <div className="brand-sub">Siêu thị công nghệ · Giao hàng toàn quốc</div>
            </div>
          </div>

          <div className="search-wrap">
            <Search size={16} className="search-icon" />
            <input
              className="search-input"
              type="text"
              placeholder="Tìm laptop, iPhone, bàn phím, màn hình..."
              value={search}
              onChange={(e) => setSearch(e.target.value)}
            />
          </div>

          <div className="row">
            <button
              className={`btn btn-sm ${activePage === 'store' ? 'btn-primary' : 'btn-ghost'}`}
              onClick={() => setActivePage('store')}
            >
              Cửa hàng
            </button>
            <button
              className={`btn btn-sm ${activePage === 'orders' ? 'btn-primary' : 'btn-ghost'}`}
              onClick={() => { setActivePage('orders'); loadMyOrders(); }}
            >
              <Package size={15} />
              <span>Đơn hàng</span>
              {orders.length > 0 && <span className="cart-badge" style={{ background: '#3b82f6' }}>{orders.length}</span>}
            </button>

            <div className="wallet-pill">
              <Wallet size={15} />
              <span>{formatVnd(user.walletBalance)}</span>
              <button
                className="btn btn-primary btn-sm"
                style={{ padding: '3px 9px', fontSize: '0.74rem' }}
                onClick={() => { setTopUpError(''); setTopUpOpen(true); }}
              >
                <Plus size={12} /> Nạp
              </button>
            </div>

            <button className="btn btn-ghost btn-sm" onClick={() => { loadCart(); setCartOpen(true); }}>
              <ShoppingCart size={16} />
              <span>Giỏ hàng</span>
              <span className="cart-badge">{cart.totalQuantity || 0}</span>
            </button>

            <button className="btn btn-ghost btn-sm" onClick={logout} title="Đăng xuất">
              <LogOut size={15} />
              <span>Đăng xuất</span>
            </button>
          </div>
        </div>
      </nav>

      {activePage === 'orders' ? (
        <div style={{ marginTop: 22 }}>
          <OrdersPage
            orders={orders}
            loading={loadingOrders}
            onRefresh={() => loadMyOrders()}
            onBackToStore={() => setActivePage('store')}
          />
        </div>
      ) : (
      <main className="container">
        <section className="hero-banner">
          <div>
            <h2>Mua sắm thiết bị công nghệ chính hãng</h2>
            <p>
              Thanh toán nhanh bằng ví điện tử MiniMart. Tự động hoàn tiền 100% nếu đơn hàng nằm ngoài vùng hỗ trợ giao hàng.
            </p>
          </div>
          <div className="row">
            <span className="badge" style={{ background: 'rgba(255,255,255,0.16)', color: '#fff', padding: '6px 12px' }}>
              ✓ Giao nhanh: Hà Nội, TP.HCM, Đà Nẵng, Huế, Cần Thơ
            </span>
          </div>
        </section>

        <section className="user-strip row between">
          <div>
            <b>👤 {user.name}</b> <span style={{ color: 'var(--muted)', fontSize: '0.86rem' }}>({user.email})</span>
            <div style={{ fontSize: '0.85rem', color: 'var(--muted)', marginTop: 3 }}>
              📍 Địa chỉ: <b>{user.address}</b>
              <span className={`badge ${inZone ? 'badge-ok' : 'badge-warn'}`} style={{ marginLeft: 8 }}>
                {inZone ? '✓ Trong vùng giao hàng' : '⚠ Ngoài vùng giao hàng'}
              </span>
            </div>
          </div>
          <div className="row">
            <button className="btn btn-success btn-sm" onClick={() => { setTopUpError(''); setTopUpOpen(true); }}>
              <Wallet size={14} /> Nạp tiền vào ví
            </button>
            <button className="btn btn-sm" onClick={() => refreshCustomer()} title="Cập nhật số dư">
              <RefreshCw size={14} />
            </button>
          </div>
        </section>

        <div className="row between" style={{ marginBottom: 4 }}>
          <div className="cat-pills">
            {[
              { id: 'all', label: 'Tất cả' },
              { id: 'laptop', label: '💻 Laptop & Màn hình' },
              { id: 'phone', label: '📱 Điện thoại' },
              { id: 'gear', label: '⌨️ Phụ kiện' },
            ].map((c) => (
              <button
                key={c.id}
                className={`cat-pill ${category === c.id ? 'active' : ''}`}
                onClick={() => setCategory(c.id)}
              >
                {c.label}
              </button>
            ))}
          </div>
          <button className="btn btn-sm" onClick={loadProducts} disabled={loadingProducts}>
            <RefreshCw size={14} /> Làm mới kho
          </button>
        </div>

        {productsError && <div className="alert alert-err" style={{ marginTop: 12 }}>Lỗi tải sản phẩm: {productsError}</div>}

        <div className="products-grid">
          {filteredProducts.map((p) => {
            const { Icon, art } = getProductMeta(p.name);
            const outOfStock = p.stock <= 0;
            const qty = getQty(p.id);
            return (
              <div className="product-card" key={p.id}>
                <div>
                  <div className={`product-art ${art}`}>
                    <Icon size={48} strokeWidth={1.6} />
                    <span className="stock-tag">{outOfStock ? 'Hết hàng' : `Còn ${p.stock}`}</span>
                  </div>
                  <h3 className="product-title" style={{ marginTop: 12 }}>{p.name}</h3>
                  <p className="product-desc">{p.description}</p>
                </div>

                <div>
                  <div className="product-price">{formatVnd(p.price)}</div>
                  <div className="row" style={{ marginTop: 12 }}>
                    <div className="qty-stepper">
                      <button type="button" onClick={() => stepQty(p.id, -1, p.stock)} disabled={outOfStock}>-</button>
                      <span>{qty}</span>
                      <button type="button" onClick={() => stepQty(p.id, 1, p.stock)} disabled={outOfStock}>+</button>
                    </div>
                    <button className="btn btn-soft btn-sm" disabled={outOfStock || busy} onClick={() => handleAddToCart(p.id)}>
                      + Giỏ
                    </button>
                    <button
                      className="btn btn-primary btn-sm"
                      style={{ flex: 1 }}
                      disabled={outOfStock || busy}
                      onClick={() => executeOrder('/api/orders', { productId: p.id, quantity: qty })}
                    >
                      Mua ngay
                    </button>
                  </div>
                </div>
              </div>
            );
          })}
        </div>

        {orders.length > 0 && (
          <section className="section-card">
            <div className="row between" style={{ marginBottom: 10 }}>
              <h3 style={{ margin: 0, fontSize: '1.02rem' }}>📦 Đơn Hàng Gần Đây</h3>
              <button className="btn btn-sm btn-soft" onClick={() => setActivePage('orders')}>Xem tất cả ({orders.length}) →</button>
            </div>
            {orders.slice(0, 4).map((o, idx) => (
              <div className="row between" key={`${o.id}-${idx}`} style={{ padding: '10px 0', borderBottom: '1px solid var(--border)', fontSize: '0.88rem' }}>
                <div>
                  <b>Đơn #{o.id}</b> · <b>{formatVnd(o.totalAmount ?? o.total)}</b>
                  {(o.cancelReason || o.reason) && (
                    <span style={{ color: 'var(--muted)', fontSize: '0.82rem' }}> — {translateReason(o.cancelReason || o.reason)}</span>
                  )}
                </div>
                <span className={`badge ${o.status === 'CONFIRMED' ? 'badge-ok' : 'badge-err'}`}>{o.status}</span>
              </div>
            ))}
          </section>
        )}
      </main>
      )}

      <footer>
        <div className="row between" style={{ paddingTop: 14, borderTop: '1px solid var(--border)' }}>
          <span>© 2026 MiniMart Microservices · Gateway + Catalog + Customer + Order + Shipping</span>
          <details>
            <summary style={{ cursor: 'pointer', fontWeight: 600 }}>⚙️ Công cụ Demo &amp; Observability</summary>
            <div className="dev-box">
              <div className="row between" style={{ marginBottom: 10 }}>
                <div>
                  <b>Trạng thái Shipping Reject-Mode:</b>{' '}
                  <span className={`badge ${rejectMode ? 'badge-err' : 'badge-ok'}`}>
                    {rejectMode ? 'ĐANG BẬT (ON)' : 'Bình thường (OFF)'}
                  </span>
                </div>
                <div className="row">
                  <button className="btn btn-danger btn-sm" onClick={() => handleToggleReject(true)}>Bật từ chối (ON)</button>
                  <button className="btn btn-success btn-sm" onClick={() => handleToggleReject(false)}>Tắt từ chối (OFF)</button>
                </div>
              </div>

              <div className="row between" style={{ paddingTop: 8, borderTop: '1px solid var(--border)' }}>
                <b>Liên kết kiểm tra hệ thống:</b>
                <div className="row">
                  <a href="/health" target="_blank" rel="noreferrer" className="btn btn-sm">Gateway /health</a>
                  <a href="/grafana/" target="_blank" rel="noreferrer" className="btn btn-sm">📊 Grafana Dashboard</a>
                </div>
              </div>

              {lastTrace.id && (
                <div style={{ marginTop: 10, paddingTop: 10, borderTop: '1px solid var(--border)' }}>
                  <div className="row between">
                    <span>
                      <b>Trace ID đơn gần nhất (Kibana):</b>{' '}
                      <span className="trace-pill">{lastTrace.id}</span>
                    </span>
                    <button
                      className="btn btn-sm"
                      onClick={() => {
                        navigator.clipboard.writeText(lastTrace.id);
                        showToast('Đã copy trace.id');
                      }}
                    >
                      <Copy size={13} /> Copy
                    </button>
                  </div>
                  <pre>{JSON.stringify(lastTrace.json, null, 2)}</pre>
                </div>
              )}
            </div>
          </details>
        </div>
      </footer>

      <CartDrawer
        open={cartOpen}
        cart={cart}
        busy={busy}
        onClose={() => setCartOpen(false)}
        onRemove={handleRemoveCart}
        onClear={handleClearCart}
        onCheckout={handleCheckout}
      />

      {/* Modal Nạp Tiền */}
      {topUpOpen && (
        <div className="backdrop" onClick={(e) => e.target === e.currentTarget && setTopUpOpen(false)}>
          <div className="modal">
            <div className="row between" style={{ marginBottom: 14 }}>
              <h3 style={{ margin: 0 }}>💳 Nạp Tiền Vào Ví</h3>
              <button className="btn btn-sm" onClick={() => setTopUpOpen(false)}><X size={16} /></button>
            </div>
            <div className="row" style={{ marginBottom: 12 }}>
              {[5000000, 20000000, 50000000].map((v) => (
                <button key={v} type="button" className="btn btn-soft btn-sm" onClick={() => setTopUpAmount(v)}>
                  + {(v / 1000000)}tr
                </button>
              ))}
            </div>
            <form onSubmit={handleTopUp}>
              <div className="field">
                <label>Số tiền muốn nạp (VNĐ)</label>
                <input
                  className="input"
                  type="number"
                  min="1000"
                  step="1000"
                  value={topUpAmount}
                  onChange={(e) => setTopUpAmount(e.target.value)}
                />
              </div>
              {topUpError && <div className="alert alert-err" style={{ marginBottom: 12 }}>{topUpError}</div>}
              <button type="submit" disabled={busy} className="btn btn-success" style={{ width: '100%' }}>
                {busy ? 'Đang nạp...' : 'Xác nhận nạp tiền'}
              </button>
            </form>
          </div>
        </div>
      )}

      {/* Modal Kết Quả Đặt Hàng */}
      {orderModal && (
        <div className="backdrop" onClick={(e) => e.target === e.currentTarget && setOrderModal(null)}>
          <div className="modal">
            <div className="row between" style={{ marginBottom: 12 }}>
              <h3 style={{ margin: 0 }}>Thông Báo Đơn Hàng</h3>
              <button className="btn btn-sm" onClick={() => setOrderModal(null)}><X size={16} /></button>
            </div>

            {orderModal.loading ? (
              <div style={{ textAlign: 'center', padding: '20px 0' }}>⏳ Đang xử lý đơn hàng...</div>
            ) : orderModal.httpError ? (
              <div className="alert alert-err">
                <b>{orderModal.title}</b>
                <div style={{ marginTop: 6 }}>{orderModal.message}</div>
              </div>
            ) : orderModal.confirmed ? (
              <div className="alert alert-ok">
                <div className="row" style={{ fontWeight: 800, fontSize: '1.04rem', marginBottom: 6 }}>
                  <CheckCircle2 size={20} /> Đặt hàng thành công!
                </div>
                <div>Mã đơn hàng: <b>#{orderModal.order.id}</b> · <span className="badge badge-ok">CONFIRMED</span></div>
                <div>Tổng thanh toán: <b>{formatVnd(orderModal.order.totalAmount)}</b></div>
                <div>Số dư ví còn lại: <b>{formatVnd(orderModal.walletAfter)}</b></div>
              </div>
            ) : (
              <div className="alert alert-err">
                <div className="row" style={{ fontWeight: 800, fontSize: '1.02rem', marginBottom: 6 }}>
                  <XCircle size={20} /> Đơn hàng #{orderModal.order.id} đã bị hủy
                </div>
                <div><b>Lý do:</b> {translateReason(orderModal.order.cancelReason)}</div>
                <div style={{ marginTop: 8 }}>
                  Ví trước: {formatVnd(orderModal.walletBefore)} ➔ Ví sau: <b>{formatVnd(orderModal.walletAfter)}</b>
                  {orderModal.refunded && <span className="badge badge-ok" style={{ marginLeft: 6 }}>Đã hoàn tiền 100%</span>}
                </div>
                {(orderModal.order.cancelReason || '').includes('Insufficient balance') && (
                  <div style={{ marginTop: 10 }}>
                    <button
                      className="btn btn-success btn-sm"
                      onClick={() => { setOrderModal(null); setTopUpError(''); setTopUpOpen(true); }}
                    >
                      💳 Nạp thêm tiền ngay
                    </button>
                  </div>
                )}
              </div>
            )}

            <div className="row" style={{ marginTop: 14, justifyContent: 'flex-end' }}>
              <button className="btn btn-primary btn-sm" onClick={() => setOrderModal(null)}>Đóng</button>
            </div>
          </div>
        </div>
      )}

      {toast && <div className="toast">{toast}</div>}
    </>
  );
}
