CREATE TABLE notifications (
    id          UUID         PRIMARY KEY,
    order_id    UUID         NOT NULL,
    user_id     UUID         NULL,
    event_type  VARCHAR(40)  NOT NULL,
    recipient   VARCHAR(255) NOT NULL,
    subject     VARCHAR(255) NOT NULL,
    body        TEXT         NOT NULL,
    status      VARCHAR(20)  NOT NULL,
    attempts    INT          NOT NULL DEFAULT 0,
    last_error  VARCHAR(500) NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT notifications_order_event_key UNIQUE (order_id, event_type),
    CONSTRAINT notifications_status_check CHECK (status IN ('PENDING', 'RETRYING', 'SENT', 'DLQ'))
);

CREATE INDEX idx_notifications_created_at ON notifications (created_at DESC);