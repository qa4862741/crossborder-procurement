CREATE TABLE product (
    id BIGINT NOT NULL AUTO_INCREMENT,
    product_no VARCHAR(32) NOT NULL,
    name VARCHAR(200) NOT NULL,
    subtitle VARCHAR(240),
    description TEXT,
    category VARCHAR(80) NOT NULL,
    brand VARCHAR(80),
    sku VARCHAR(64),
    spec TEXT,
    unit VARCHAR(24) NOT NULL,
    moq DECIMAL(18,2) NOT NULL,
    price_amount DECIMAL(18,4) NOT NULL,
    currency VARCHAR(8) NOT NULL,
    price_note VARCHAR(300),
    image_attachment_id BIGINT,
    status VARCHAR(16) NOT NULL,
    published_at DATETIME(6),
    created_by BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    row_version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uk_product_no UNIQUE (product_no)
);
CREATE INDEX idx_product_status ON product (status, published_at);
CREATE INDEX idx_product_category ON product (category);
