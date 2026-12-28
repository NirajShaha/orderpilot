CREATE TABLE stock_reservations (
    id          UUID        PRIMARY KEY,
    order_id    UUID        NOT NULL,
    product_id  BIGINT      NOT NULL,
    quantity    INT         NOT NULL,
    status      VARCHAR(20) NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT stock_reservations_order_product_key UNIQUE (order_id, product_id),
    CONSTRAINT stock_reservations_quantity_positive CHECK (quantity > 0),
    CONSTRAINT stock_reservations_status_check CHECK (status IN ('RESERVED', 'RELEASED', 'COMMITTED'))
);

CREATE INDEX idx_stock_reservations_order_id ON stock_reservations (order_id);