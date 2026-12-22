-- Inventory truth tables for Blinkit Flash Sale (M2: zero oversell)

CREATE TABLE inventory_stock (
    store_id     VARCHAR(100) NOT NULL,
    product_id   VARCHAR(100) NOT NULL,
    total_qty    INTEGER      NOT NULL CHECK (total_qty >= 0),
    reserved_qty INTEGER      NOT NULL DEFAULT 0 CHECK (reserved_qty >= 0),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    PRIMARY KEY (store_id, product_id),
    CHECK (reserved_qty <= total_qty)
);

CREATE TABLE eval_users (
    user_id    VARCHAR(100) PRIMARY KEY,
    token      VARCHAR(200) NOT NULL UNIQUE,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE reservations (
    id         UUID         PRIMARY KEY,
    store_id   VARCHAR(100) NOT NULL,
    product_id VARCHAR(100) NOT NULL,
    user_id    VARCHAR(100) NOT NULL,
    qty        INTEGER      NOT NULL CHECK (qty > 0),
    status     VARCHAR(20)  NOT NULL,
    expires_at TIMESTAMPTZ  NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_reservation_stock
        FOREIGN KEY (store_id, product_id)
        REFERENCES inventory_stock (store_id, product_id)
);

CREATE INDEX idx_reservations_expiry
    ON reservations (status, expires_at);

CREATE INDEX idx_reservations_user
    ON reservations (user_id);