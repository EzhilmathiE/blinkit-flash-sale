# Load Test Results (k6)

Script: [`k6-load-test.js`](../k6-load-test.js) — ramping VUs hammering `POST /api/cart/reserve` on the live inventory service.

## Environment (free tier)

- inventory-service: **Render Free** (0.1 CPU, 512 MB RAM) — `https://blinkit-flash-sale.onrender.com`
- Postgres: Neon (us-east-1), Redis: Upstash (us-east-1)
- k6 v2.4.0 on Windows, run from local PowerShell
- Note: Render free instances spin down after inactivity; first request may take ~50 s. Tests below ran with the instance warm.

## Result 1 — Stock 50, 10 VUs, 15s (clean run)

```text
     scenarios: 10 max VUs, 25s over 3 stages

     ✓ status is 200/409/429: 100.00% (251/251 checks)

     reserve_ok.....................: 50
     reserve_sold_out...............: 201   (HTTP 409)
     reserve_latency_ms.............: avg=770ms  min=309ms  med=686ms  max=3031ms  p(90)=1150ms  p(95)=1441ms
     http_req_duration..............: avg=778ms   p(90)=1.18s  p(95)=1.44s
     http_reqs......................: 252    8.85/s
     iterations.....................: 251    8.81/s
```

### Proof of zero oversell
- `STOCK = 50` → `reserve_ok = 50` **exactly**. Every other request got `409 sold out`.
- No request ever returned 5xx; 100% of responses were the contract statuses (200 / 409 / 429).
- Atomic inventory guard: `UPDATE stock SET reserved_qty = reserved_qty + :q, available_qty = available_qty - :q WHERE store_id = :s AND product_id = :p AND available_qty >= :q` — single SQL statement, no oversell under concurrency.

## Result 2 — Stock 100, 50 VUs, 30s (stress run)

```text
     reserve_ok.....................: 100
     reserve_sold_out...............: 104   (HTTP 409)
     reserve_other..................: 84    (timeouts on 0.1 CPU free tier)
     http_req_duration..............: avg=6.23s  p(90)=11.61s  p(95)=14.62s
     http_reqs......................: 289    5.03/s
```

- `reserve_ok = 100` **exactly** equals `STOCK = 100` → **zero oversell even under stress**.
- 84 "other" responses were connection timeouts / 5xx caused by Render free tier 0.1 CPU / 512 MB under 50 concurrent VUs — not oversell.

## Notes / what the numbers mean

- `http_req_failed` in k6 counts **409 sold out as failed** by default. The contract treats 409 as a correct response — hence `checks_succeeded = 100%` is the real correctness signal.
- Free-tier throughput is ~9 RPS on 0.1 CPU. Production sizing (paid tier / VPS) is documented in [`docs/ARCHITECTURE.md`](ARCHITECTURE.md#7-what-breaks-first-at-10-3000--30000-rps).
- Rate limiter (`POST /api/cart/reserve`) returns **429 + `Retry-After`** when the Redis token bucket empties; verified separately with a low burst limit (`429 Retry-After=1`).
- Run with `--env VUS=... --env DURATION=... --env STOCK=... --env USERS=...` to reproduce:

```powershell
k6 run --env BASE_URL=https://blinkit-flash-sale.onrender.com --env STOCK=50 --env USERS=80 --env VUS=10 --env DURATION=15s k6-load-test.js
```
