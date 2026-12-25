CREATE TABLE stock_view (
    store_id        TEXT NOT NULL,
    product_id      TEXT NOT NULL,
    total_qty       INTEGER NOT NULL DEFAULT 0,
    reserved_qty    INTEGER NOT NULL DEFAULT 0,
    available_qty   INTEGER NOT NULL DEFAULT 0,
    last_event_type TEXT,
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (store_id, product_id)
);

CREATE INDEX idx_stock_view_store ON stock_view (store_id);

CREATE TABLE processed_events (
    event_id     TEXT PRIMARY KEY,
    event_type   TEXT NOT NULL,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT now()
);