'use strict';
const express = require('express');
const { v4: uuidv4 } = require('uuid');
const http = require('http');
const client = require('prom-client');

const app = express();
app.use(express.json());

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

// ── Proxy helper ─────────────────────────────────────────────────────────────
function proxyRequest(targetHost, targetPort, req, res) {
  const bodyStr = req.body && Object.keys(req.body).length ? JSON.stringify(req.body) : '';
  const headers = {
    'Content-Type': 'application/json',
    'X-Trace-Id': req.traceId,
  };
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

// ── Routes ───────────────────────────────────────────────────────────────────
app.use('/api/catalog',   (req, res) => proxyRequest(CATALOG_HOST,  CATALOG_PORT,  req, res));
app.use('/api/customers', (req, res) => proxyRequest(CUSTOMER_HOST, CUSTOMER_PORT, req, res));
app.use('/api/orders',    (req, res) => proxyRequest(ORDER_HOST,    ORDER_PORT,    req, res));
app.use('/api/shipping',  (req, res) => proxyRequest(SHIPPING_HOST, SHIPPING_PORT, req, res));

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
