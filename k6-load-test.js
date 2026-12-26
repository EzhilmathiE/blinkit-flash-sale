import http from 'k6/http';
import { check, sleep } from 'k6';
import { Counter, Trend } from 'k6/metrics';

const BASE = __ENV.BASE_URL || 'https://blinkit-flash-sale.onrender.com';
const STORE_ID = __ENV.STORE_ID || 'store-load-1';
const PRODUCT_ID = __ENV.PRODUCT_ID || 'prod-load-1';
const STOCK = Number(__ENV.STOCK || '100');
const USERS = Number(__ENV.USERS || '200');
const VUS = Number(__ENV.VUS || '50');
const DURATION = __ENV.DURATION || '30s';

const reserveOk = new Counter('reserve_ok');
const reserveSoldOut = new Counter('reserve_sold_out');
const reserveRateLimited = new Counter('reserve_rate_limited');
const reserveOther = new Counter('reserve_other');
const reserveLatency = new Trend('reserve_latency_ms');

export const options = {
  scenarios: {
    reserve_spike: {
      executor: 'ramping-vus',
      startVUs: 1,
      stages: [
        { duration: '5s', target: VUS },
        { duration: DURATION, target: VUS },
        { duration: '5s', target: 0 },
      ],
      gracefulRampDown: '5s',
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.99'],
  },
};

export function setup() {
  const body = JSON.stringify({
    store_id: STORE_ID,
    product_id: PRODUCT_ID,
    stock: STOCK,
    users: USERS,
  });
  const res = http.post(`${BASE}/api/eval/setup`, body, {
    headers: { 'Content-Type': 'application/json' },
  });
  if (res.status !== 200) {
    throw new Error(`eval/setup failed: ${res.status} ${res.body}`);
  }
  const json = res.json();
  return { tokens: json.users.map((u) => u.token) };
}

export default function (data) {
  const token = data.tokens[(__VU - 1) % data.tokens.length];
  const payload = JSON.stringify({
    store_id: STORE_ID,
    product_id: PRODUCT_ID,
    qty: 1,
  });
  const t0 = Date.now();
  const res = http.post(`${BASE}/api/cart/reserve`, payload, {
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${token}`,
    },
    tags: { name: 'reserve' },
  });
  reserveLatency.add(Date.now() - t0);

  if (res.status === 200) reserveOk.add(1);
  else if (res.status === 409) reserveSoldOut.add(1);
  else if (res.status === 429) reserveRateLimited.add(1);
  else reserveOther.add(1);

  check(res, {
    'status is 200/409/429': (r) => [200, 409, 429].includes(r.status),
  });

  sleep(0.05);
}