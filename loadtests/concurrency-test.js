import http from 'k6/http';
import { check } from 'k6';
import { Counter } from 'k6/metrics';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8081';
const STORE_ID = __ENV.STORE_ID || 's_conc';
const PRODUCT_ID = __ENV.PRODUCT_ID || 'p_conc';
const STOCK = Number(__ENV.STOCK || 10);
const USERS = Number(__ENV.USERS || 50);

const ok200 = new Counter('reserve_200');
const conflict409 = new Counter('reserve_409');
const other = new Counter('reserve_other');

export const options = {
  scenarios: {
    burst: {
      executor: 'per-vu-iterations',
      vus: USERS,
      iterations: 1,
      maxDuration: '30s',
    },
  },
  thresholds: {
    reserve_200: [`count==${STOCK}`],
    reserve_409: [`count==${USERS - STOCK}`],
    reserve_other: ['count==0'],
  },
};

export function setup() {
  const setupBody = JSON.stringify({
    store_id: STORE_ID,
    product_id: PRODUCT_ID,
    stock: STOCK,
    users: USERS,
  });

  const res = http.post(`${BASE_URL}/api/eval/setup`, setupBody, {
    headers: { 'Content-Type': 'application/json' },
  });

  if (res.status !== 200) {
    throw new Error(`setup failed: status=${res.status} body=${res.body}`);
  }

  const body = JSON.parse(res.body);
  const tokens = body.users.map((u) => u.token);
  if (tokens.length !== USERS) {
    throw new Error(`expected ${USERS} tokens, got ${tokens.length}`);
  }
  return { tokens };
}

export default function (data) {
  const token = data.tokens[__VU - 1];

  const payload = JSON.stringify({
    store_id: STORE_ID,
    product_id: PRODUCT_ID,
    qty: 1,
  });

  const res = http.post(`${BASE_URL}/api/cart/reserve`, payload, {
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${token}`,
    },
  });

  if (res.status === 200) ok200.add(1);
  else if (res.status === 409) conflict409.add(1);
  else other.add(1);

  check(res, {
    'status is 200 or 409': (r) => r.status === 200 || r.status === 409,
  });
}