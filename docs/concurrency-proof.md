# M2 Zero-Oversell Concurrency Proof

## Setup
- Store: `s_conc`, Product: `p_conc`, Stock: `10`, Users: `50`
- Tool: k6 (`loadtests/concurrency-test.js`), `per-vu-iterations` 50 VUs × 1 iteration
- Endpoint: `POST /api/cart/reserve`, `qty=1`

## Results
- `reserve_200` = 10
- `reserve_409` = 40
- `reserve_other` = 0
- k6 thresholds passed (`reserve_200 count==10`, `reserve_409 count==40`, `reserve_other count==0`)

## Postgres verification
```sql
SELECT store_id, product_id, total_qty, reserved_qty
FROM inventory_stock
WHERE store_id='s_conc' AND product_id='p_conc';
-- total_qty = 10, reserved_qty = 10

SELECT COUNT(*) AS reserved_rows
FROM reservations
WHERE store_id='s_conc' AND product_id='p_conc' AND status='RESERVED';
-- reserved_rows = 10