-- Checkout schema: orders, idempotency, event dedupe, outbox, payment event log.
-- Runs in the same Postgres database as inventory, but its own history table
-- (flyway_schema_history_checkout) so the two services migrate independently.

-- 1) Orders: the commercial record of a checkout attempt.
CREATE TABLE orders (
    id                 UUID PRIMARY KEY,
    user_id            TEXT        NOT NULL,
    store_id           TEXT        NOT NULL,
    product_id         TEXT        NOT NULL,
    qty                INTEGER     NOT NULL CHECK (qty > 0),
    reservation_id     UUID        NOT NULL,
    status             TEXT        NOT NULL CHECK (status IN ('PENDING_PAYMENT', 'CONFIRMED', 'CANCELLED')),
    amount_cents       INTEGER     NOT NULL CHECK (amount_cents >= 0),
    idempotency_key    TEXT        NOT NULL,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_orders_user_created ON orders (user_id, created_at DESC);
CREATE INDEX idx_orders_reservation ON orders (reservation_id);
CREATE INDEX idx_orders_status ON orders (status);

-- 2) Idempotency keys: one row per Idempotency-Key header value.
-- The UNIQUE constraint is the whole mechanism: two concurrent POST /api/checkout
-- with the same key -> one INSERT wins, the other gets a unique violation and
-- we return the already-created order instead of creating a second one.
CREATE TABLE idempotency_keys (
    key            TEXT PRIMARY KEY,
    user_id        TEXT NOT NULL,
    order_id       UUID NOT NULL REFERENCES orders (id),
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 3) Processed events: dedupe table for consumers/webhooks.
-- Insert event_id inside the same transaction as the side effect; if the INSERT
-- hits the PK conflict, we already handled this event -> skip.
CREATE TABLE processed_events (
    event_id       TEXT PRIMARY KEY,
    event_type     TEXT NOT NULL,
    processed_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 4) Outbox: transactional publish. We write the domain change AND the event row
-- in one DB transaction; a relay later publishes and marks published_at.
-- Same shape as common's OutboxEvent entity (jsonb payload, attempts counter).
CREATE TABLE outbox_events (
    id             UUID PRIMARY KEY,
    aggregate_type TEXT NOT NULL,
    aggregate_id   TEXT NOT NULL,
    event_type     TEXT NOT NULL,
    partition_key  TEXT NOT NULL,
    payload        JSONB NOT NULL,
    published_at   TIMESTAMPTZ,
    attempts       INTEGER NOT NULL DEFAULT 0,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_outbox_unpublished ON outbox_events (created_at)
    WHERE published_at IS NULL;

-- 5) Payment events: raw log of every webhook we accepted (after signature check).
-- Kept for audit/replay and for the "why did checkout errors spike" question.
CREATE TABLE payment_events (
    id             UUID PRIMARY KEY,
    event_id       TEXT NOT NULL,
    event_type     TEXT NOT NULL,
    order_id       UUID,
    payload        JSONB NOT NULL,
    received_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_payment_events_order ON payment_events (order_id);
CREATE INDEX idx_payment_events_received ON payment_events (received_at DESC);