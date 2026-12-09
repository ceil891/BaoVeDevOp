'use strict';
const express = require('express');
const { v4: uuidv4 } = require('uuid');
const http = require('http');
const client = require('prom-client');
const jwt = require('jsonwebtoken');

const app = express();
app.use(express.json());

const JWT_SECRET = process.env.JWT_SECRET || 'minimart-super-secret-jwt-key-2026-very-secure-minimart-token-key';

// ── Prometheus metrics ───────────────────────────────────────────────────────
const register = new client.Registry();
client.collectDefaultMetrics({ register });

const httpRequestsTotal = new client.Counter({
  name: 'gateway_http_requests_total',
  help: 'Total HTTP requests through gateway',
  labelNames: ['method', 'route', 'status'],
  registers: [register],
});

const httpRequestDuration = new client.Histogram({
  name: 'gateway_http_request_duration_seconds',
  help: 'HTTP request duration in seconds',
  labelNames: ['method', 'route'],
  buckets: [0.01, 0.05, 0.1, 0.3, 0.5, 1, 2, 5],
  registers: [register],
});

// ── Service hosts from env ───────────────────────────────────────────────────
const CATALOG_HOST   = process.env.CATALOG_HOST   || 'catalog-service';
const CATALOG_PORT   = parseInt(process.env.CATALOG_PORT   || '8081');
const CUSTOMER_HOST  = process.env.CUSTOMER_HOST  || 'customer-service';
const CUSTOMER_PORT  = parseInt(process.env.CUSTOMER_PORT  || '8082');
const ORDER_HOST     = process.env.ORDER_HOST     || 'order-service';
const ORDER_PORT     = parseInt(process.env.ORDER_PORT     || '8083');
const SHIPPING_HOST  = process.env.SHIPPING_HOST  || 'shipping-service';
const SHIPPING_PORT  = parseInt(process.env.SHIPPING_PORT  || '8084');

// ── Trace ID middleware ──────────────────────────────────────────────────────
app.use((req, res, next) => {
  req.traceId = req.headers['x-trace-id'] || uuidv4();
  res.setHeader('X-Trace-Id', req.traceId);
  next();
});

// ── Metrics middleware ───────────────────────────────────────────────────────
app.use((req, res, next) => {
  const end = httpRequestDuration.startTimer({ method: req.method, route: req.path });
  res.on('finish', () => {
    httpRequestsTotal.inc({ method: req.method, route: req.path, status: res.statusCode });
    end();
  });
  next();
});

// ── JWT Authentication Middleware ────────────────────────────────────────────
function authenticateToken(req, res, next) {
  const authHeader = req.headers['authorization'];
  const token = authHeader && authHeader.startsWith('Bearer ') ? authHeader.substring(7) : null;

  if (!token) {
    return res.status(401).json({
      error: 'UNAUTHORIZED',
      message: 'Authentication token required. Please login via /api/auth/login or register via /api/auth/register.'
    });
  }

  jwt.verify(token, JWT_SECRET, (err, decoded) => {
    if (err) {
      return res.status(403).json({
        error: 'FORBIDDEN',
        message: 'Invalid or expired authentication token'
      });
    }
    req.user = decoded;
    next();
  });
}

function optionalToken(req, res, next) {
  const authHeader = req.headers['authorization'];
  const token = authHeader && authHeader.startsWith('Bearer ') ? authHeader.substring(7) : null;
  if (token) {
    jwt.verify(token, JWT_SECRET, (err, decoded) => {
      if (!err && decoded) {
        req.user = decoded;
      }
      next();
    });
  } else {
    next();
  }
}

// ── Proxy helper ─────────────────────────────────────────────────────────────
function proxyRequest(targetHost, targetPort, req, res) {
  const bodyStr = req.body && Object.keys(req.body).length ? JSON.stringify(req.body) : '';
  const headers = {
    'Content-Type': 'application/json',
    'X-Trace-Id': req.traceId,
  };

  // Nếu người dùng đã xác thực, truyền danh tính qua Header nội bộ
  if (req.user) {
    if (req.user.userId) headers['X-User-Id'] = String(req.user.userId);
    if (req.user.email) headers['X-User-Email'] = String(req.user.email);
    if (req.user.role) headers['X-User-Role'] = String(req.user.role);
    if (req.user.name) headers['X-User-Name'] = encodeURIComponent(req.user.name);
  }

  if (bodyStr) {
    headers['Content-Length'] = Buffer.byteLength(bodyStr);
  }

  const options = {
    hostname: targetHost,
    port: targetPort,
    path: req.originalUrl,
    method: req.method,
    headers,
  };

  const proxyReq = http.request(options, (proxyRes) => {
    res.status(proxyRes.statusCode);
    Object.entries(proxyRes.headers).forEach(([k, v]) => res.setHeader(k, v));
    res.setHeader('X-Trace-Id', req.traceId);
    proxyRes.pipe(res);
  });

  proxyReq.on('error', (err) => {
    console.error(JSON.stringify({
      '@timestamp': new Date().toISOString(),
      'log.level': 'ERROR',
      'service.name': 'gateway',
      'trace.id': req.traceId,
      message: `Proxy error to ${targetHost}:${targetPort} - ${err.message}`,
    }));
    res.status(502).json({ error: 'BAD_GATEWAY', message: err.message });
  });

  if (bodyStr) proxyReq.write(bodyStr);
  proxyReq.end();
}

// ── Chặn truy cập trực tiếp từ Internet vào các endpoint nội bộ nhạy cảm ─────
app.put('/api/customers/:id/deduct', (req, res) => res.status(403).json({ error: 'FORBIDDEN', message: 'Internal service endpoint only' }));
app.put('/api/customers/:id/refund', (req, res) => res.status(403).json({ error: 'FORBIDDEN', message: 'Internal service endpoint only' }));
app.put('/api/catalog/products/:id/reserve', (req, res) => res.status(403).json({ error: 'FORBIDDEN', message: 'Internal service endpoint only' }));
app.put('/api/catalog/products/:id/release', (req, res) => res.status(403).json({ error: 'FORBIDDEN', message: 'Internal service endpoint only' }));

// ── Auth routes (Công khai: Đăng ký & Đăng nhập) ─────────────────────────────
app.use('/api/auth', (req, res) => proxyRequest(CUSTOMER_HOST, CUSTOMER_PORT, req, res));

// ── Customer routes ──────────────────────────────────────────────────────────
// Lấy thông tin cá nhân & nạp tiền của chính mình yêu cầu Token
app.get('/api/customers/me', authenticateToken, (req, res) => proxyRequest(CUSTOMER_HOST, CUSTOMER_PORT, req, res));
app.post('/api/customers/me/topup', authenticateToken, (req, res) => proxyRequest(CUSTOMER_HOST, CUSTOMER_PORT, req, res));
app.use('/api/customers', (req, res) => proxyRequest(CUSTOMER_HOST, CUSTOMER_PORT, req, res));

// ── Catalog routes (Công khai xem sản phẩm) ──────────────────────────────────
app.use('/api/catalog', (req, res) => proxyRequest(CATALOG_HOST, CATALOG_PORT, req, res));

// ── Order & Cart routes (Yêu cầu xác thực JWT) ──────────────────────────────
app.get('/api/orders/my', authenticateToken, (req, res) => proxyRequest(ORDER_HOST, ORDER_PORT, req, res));
app.use('/api/orders/cart', authenticateToken, (req, res) => proxyRequest(ORDER_HOST, ORDER_PORT, req, res));
app.post('/api/orders/checkout', authenticateToken, (req, res) => proxyRequest(ORDER_HOST, ORDER_PORT, req, res));
app.post('/api/orders', authenticateToken, (req, res) => proxyRequest(ORDER_HOST, ORDER_PORT, req, res));
app.use('/api/orders', optionalToken, (req, res) => proxyRequest(ORDER_HOST, ORDER_PORT, req, res));

// ── Shipping routes ──────────────────────────────────────────────────────────
app.use('/api/shipping', (req, res) => proxyRequest(SHIPPING_HOST, SHIPPING_PORT, req, res));

// ── Health & Metrics ─────────────────────────────────────────────────────────
app.get('/health', (req, res) => {
  res.json({ status: 'UP', service: 'gateway', timestamp: new Date().toISOString() });
});

app.get('/actuator/prometheus', async (req, res) => {
  res.set('Content-Type', register.contentType);
  res.end(await register.metrics());
});

const PORT = parseInt(process.env.PORT || '8080');
app.listen(PORT, () => {
  console.log(JSON.stringify({
    '@timestamp': new Date().toISOString(),
    'log.level': 'INFO',
    'service.name': 'gateway',
    message: `Gateway running on port ${PORT}`,
  }));
});
