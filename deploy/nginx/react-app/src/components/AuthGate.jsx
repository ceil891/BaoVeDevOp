import React, { useState } from 'react';
import { ShoppingBag, ShieldCheck, Truck, Wallet } from 'lucide-react';
import { apiFetch } from '../api';

export default function AuthGate({ onAuthenticated }) {
  const [mode, setMode] = useState('login');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [name, setName] = useState('');
  const [address, setAddress] = useState('');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      const url = mode === 'login' ? '/api/auth/login' : '/api/auth/register';
      const body =
        mode === 'login'
          ? { email: email.trim(), password }
          : {
              name: name.trim() || 'Khách hàng mới',
              email: email.trim(),
              password,
              address: address.trim() || 'HoChiMinh',
            };

      const { ok, status, data } = await apiFetch(url, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(body),
      });

      if (!ok) {
        throw new Error(data.message || data.error || `HTTP ${status}`);
      }
      onAuthenticated(data);
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  const fillDemo = (demoEmail, demoPass) => {
    setMode('login');
    setEmail(demoEmail);
    setPassword(demoPass);
    setError('');
  };

  return (
    <div className="auth-page">
      <div className="auth-shell">
        <div className="auth-hero">
          <div>
            <div className="brand-icon" style={{ width: 48, height: 48 }}>
              <ShoppingBag size={24} />
            </div>
            <h1>MiniMart</h1>
            <p>Siêu thị công nghệ trực tuyến vận hành trên kiến trúc Microservices.</p>

            <div style={{ marginTop: 24 }}>
              <div className="auth-feature">
                <ShieldCheck size={18} style={{ flexShrink: 0, marginTop: 2 }} />
                <span>Xác thực JWT bảo mật &amp; ví điện tử riêng tư</span>
              </div>
              <div className="auth-feature">
                <Truck size={18} style={{ flexShrink: 0, marginTop: 2 }} />
                <span>Hỗ trợ giao nhanh: Hà Nội, TP.HCM, Đà Nẵng, Huế, Cần Thơ</span>
              </div>
              <div className="auth-feature">
                <Wallet size={18} style={{ flexShrink: 0, marginTop: 2 }} />
                <span>Tự động hoàn tiền 100% nếu đơn ngoài vùng giao hàng</span>
              </div>
            </div>
          </div>
          <div style={{ fontSize: '0.78rem', color: '#c7d2fe' }}>
            HTTPS Secured · Gateway + 4 Microservices
          </div>
        </div>

        <div className="auth-form-pane">
          <div className="tabs">
            <button
              type="button"
              className={`tab-btn ${mode === 'login' ? 'active' : ''}`}
              onClick={() => { setMode('login'); setError(''); }}
            >
              Đăng nhập
            </button>
            <button
              type="button"
              className={`tab-btn ${mode === 'register' ? 'active' : ''}`}
              onClick={() => { setMode('register'); setError(''); }}
            >
              Đăng ký
            </button>
          </div>

          <form onSubmit={handleSubmit}>
            {mode === 'register' && (
              <div className="field">
                <label>Họ và tên</label>
                <input
                  className="input"
                  type="text"
                  placeholder="Nguyễn Văn Mới"
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                />
              </div>
            )}

            <div className="field">
              <label>Email</label>
              <input
                className="input"
                type="email"
                required
                placeholder="email@minimart.vn"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
              />
            </div>

            <div className="field">
              <label>Mật khẩu</label>
              <input
                className="input"
                type="password"
                required
                placeholder="Nhập mật khẩu"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
              />
            </div>

            {mode === 'register' && (
              <div className="field">
                <label>Địa chỉ giao hàng</label>
                <input
                  className="input"
                  type="text"
                  placeholder="VD: 123 Le Loi, HoChiMinh (hoặc Trường Sa)"
                  value={address}
                  onChange={(e) => setAddress(e.target.value)}
                />
              </div>
            )}

            {error && <div className="alert alert-err" style={{ marginBottom: 12 }}>{error}</div>}

            <button type="submit" disabled={loading} className="btn btn-primary btn-lg" style={{ width: '100%' }}>
              {loading
                ? 'Đang xử lý...'
                : mode === 'login'
                  ? 'Đăng nhập vào MiniMart'
                  : 'Tạo tài khoản (+1.000.000đ)'}
            </button>
          </form>

          {mode === 'login' && (
            <div style={{ marginTop: 18, paddingTop: 14, borderTop: '1px dashed var(--border)' }}>
              <div style={{ fontSize: '0.78rem', color: 'var(--muted)', marginBottom: 8 }}>
                Điền nhanh tài khoản mẫu (mật khẩu 123456):
              </div>
              <div className="row">
                <button
                  type="button"
                  className="btn btn-sm btn-soft"
                  onClick={() => fillDemo('an.nguyen@minimart.vn', '123456')}
                >
                  Khách 1 (TP.HCM)
                </button>
                <button
                  type="button"
                  className="btn btn-sm"
                  onClick={() => fillDemo('bich.tran@minimart.vn', '123456')}
                >
                  Khách 2 (Trường Sa)
                </button>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
