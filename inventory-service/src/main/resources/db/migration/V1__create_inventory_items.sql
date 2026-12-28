CREATE TABLE inventory_items (
    product_id         BIGINT      NOT NULL,
    available_quantity INT         NOT NULL DEFAULT 0,
    reserved_quantity  INT         NOT NULL DEFAULT 0,
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (product_id),
    CONSTRAINT inventory_available_non_negative CHECK (available_quantity >= 0),
    CONSTRAINT inventory_reserved_non_negative CHECK (reserved_quantity >= 0)
);