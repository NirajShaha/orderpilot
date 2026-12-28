CREATE TABLE payments (
    id                 UUID          PRIMARY KEY,
    order_id           UUID          NOT NULL UNIQUE,
    amount             NUMERIC(12,2) NOT NULL,
    currency           VARCHAR(3)    NOT NULL,
    status             VARCHAR(20)   NOT NULL,
    provider_reference VARCHAR(64)   NOT NULL UNIQUE,
    failure_reason     VARCHAR(255)  NULL,
    created_at         TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT payments_amount_positive CHECK (amount > 0),
    CONSTRAINT payments_status_check CHECK (status IN ('PENDING', 'SUCCEEDED', 'FAILED'))
);