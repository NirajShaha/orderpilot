CREATE TABLE products (
    id          BIGINT        NOT NULL AUTO_INCREMENT,
    name        VARCHAR(160)  NOT NULL,
    description VARCHAR(2000) NOT NULL,
    price       DECIMAL(12,2) NOT NULL,
    currency    VARCHAR(3)    NOT NULL DEFAULT 'INR',
    image_key   VARCHAR(255)  NULL,
    active      BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at  DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at  DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT products_price_check CHECK (price >= 0),
    INDEX idx_products_active (active)
);