-- Shipping standard uploaded by operations after the customer accepts a quote.
-- One quote has at most one current standard; attachments are linked through
-- the existing attachment.owner_type/owner_id mechanism
-- (owner_type = QUOTE_SHIPPING_STANDARD, owner_id = quote_shipping_standard.id).
CREATE TABLE quote_shipping_standard (
    id BIGINT NOT NULL AUTO_INCREMENT,
    quote_id BIGINT NOT NULL,
    note TEXT,
    uploaded_by BIGINT NOT NULL,
    uploaded_by_name VARCHAR(80) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_quote_shipping_standard_quote UNIQUE (quote_id)
);
