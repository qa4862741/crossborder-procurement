-- Cross-border procurement platform schema, MySQL 8 / H2(MySQL mode) compatible.
-- Times are stored as UTC DATETIME(6); monetary amounts DECIMAL(18,4) to keep
-- unit prices exact while totals are rounded to 2 decimals in the service layer.

CREATE TABLE customer (
    id BIGINT NOT NULL AUTO_INCREMENT,
    code VARCHAR(32) NOT NULL,
    name VARCHAR(160) NOT NULL,
    contact_name VARCHAR(80),
    contact_channel VARCHAR(160),
    country VARCHAR(8) NOT NULL,
    segment VARCHAR(24) NOT NULL,
    timezone VARCHAR(64) NOT NULL,
    status VARCHAR(16) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_customer_code UNIQUE (code)
);

CREATE TABLE app_user (
    id BIGINT NOT NULL AUTO_INCREMENT,
    username VARCHAR(64) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    display_name VARCHAR(80) NOT NULL,
    role VARCHAR(16) NOT NULL,
    customer_id BIGINT,
    status VARCHAR(16) NOT NULL,
    last_login_at DATETIME(6),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_app_user_username UNIQUE (username)
);
CREATE INDEX idx_app_user_customer ON app_user (customer_id);

CREATE TABLE demand (
    id BIGINT NOT NULL AUTO_INCREMENT,
    demand_no VARCHAR(32) NOT NULL,
    customer_id BIGINT NOT NULL,
    status VARCHAR(24) NOT NULL,
    current_version_no INT NOT NULL,
    source VARCHAR(16) NOT NULL,
    created_by BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    row_version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uk_demand_no UNIQUE (demand_no)
);
CREATE INDEX idx_demand_customer_status ON demand (customer_id, status);
CREATE INDEX idx_demand_status_updated ON demand (status, updated_at);

CREATE TABLE demand_version (
    id BIGINT NOT NULL AUTO_INCREMENT,
    demand_id BIGINT NOT NULL,
    version_no INT NOT NULL,
    title VARCHAR(200) NOT NULL,
    description TEXT,
    spec TEXT,
    quantity DECIMAL(18,2) NOT NULL,
    unit VARCHAR(24) NOT NULL,
    destination_country VARCHAR(8),
    destination_city VARCHAR(80),
    destination_detail VARCHAR(300),
    created_by BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_demand_version UNIQUE (demand_id, version_no)
);

CREATE TABLE demand_message (
    id BIGINT NOT NULL AUTO_INCREMENT,
    demand_id BIGINT NOT NULL,
    author_type VARCHAR(16) NOT NULL,
    author_id BIGINT NOT NULL,
    author_name VARCHAR(80) NOT NULL,
    content TEXT NOT NULL,
    internal_only BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id)
);
CREATE INDEX idx_demand_message_demand ON demand_message (demand_id, created_at);

CREATE TABLE attachment (
    id BIGINT NOT NULL AUTO_INCREMENT,
    owner_type VARCHAR(24) NOT NULL,
    owner_id BIGINT NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    stored_name VARCHAR(80) NOT NULL,
    content_type VARCHAR(80) NOT NULL,
    size_bytes BIGINT NOT NULL,
    sha256 VARCHAR(64) NOT NULL,
    uploaded_by BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_attachment_stored UNIQUE (stored_name)
);
CREATE INDEX idx_attachment_owner ON attachment (owner_type, owner_id);

CREATE TABLE sourcing_record (
    id BIGINT NOT NULL AUTO_INCREMENT,
    demand_id BIGINT NOT NULL,
    sku_code VARCHAR(64),
    product_name VARCHAR(200) NOT NULL,
    spec TEXT,
    unit VARCHAR(24) NOT NULL,
    image_attachment_id BIGINT,
    supplier_ref VARCHAR(160),
    cost_amount DECIMAL(18,4),
    cost_currency VARCHAR(8),
    moq DECIMAL(18,2),
    supply_status VARCHAR(32),
    verified_at DATETIME(6),
    note TEXT,
    created_by BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_sourcing_demand UNIQUE (demand_id)
);

CREATE TABLE quote (
    id BIGINT NOT NULL AUTO_INCREMENT,
    quote_no VARCHAR(32) NOT NULL,
    demand_id BIGINT NOT NULL,
    status VARCHAR(16) NOT NULL,
    current_version_no INT NOT NULL DEFAULT 0,
    current_version_id BIGINT,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    row_version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uk_quote_no UNIQUE (quote_no),
    CONSTRAINT uk_quote_demand UNIQUE (demand_id)
);

CREATE TABLE quote_version (
    id BIGINT NOT NULL AUTO_INCREMENT,
    quote_id BIGINT NOT NULL,
    version_no INT NOT NULL,
    demand_version_id BIGINT NOT NULL,
    quote_type VARCHAR(12) NOT NULL,
    product_name VARCHAR(200) NOT NULL,
    spec TEXT,
    image_attachment_id BIGINT,
    quantity DECIMAL(18,2) NOT NULL,
    unit VARCHAR(24) NOT NULL,
    unit_price DECIMAL(18,4) NOT NULL,
    subtotal DECIMAL(18,2) NOT NULL,
    shipping_fee DECIMAL(18,2) NOT NULL,
    tax_fee DECIMAL(18,2) NOT NULL,
    service_fee DECIMAL(18,2) NOT NULL,
    discount DECIMAL(18,2) NOT NULL,
    total_amount DECIMAL(18,2) NOT NULL,
    currency VARCHAR(8) NOT NULL,
    customer_moq DECIMAL(18,2),
    has_unknown_cost BOOLEAN NOT NULL DEFAULT FALSE,
    fees_verified BOOLEAN NOT NULL DEFAULT FALSE,
    destination VARCHAR(300) NOT NULL,
    delivery_terms TEXT,
    lead_time_days INT,
    valid_until DATETIME(6) NOT NULL,
    valid_timezone VARCHAR(64) NOT NULL,
    terms_text TEXT,
    status VARCHAR(16) NOT NULL,
    withdraw_reason VARCHAR(300),
    published_at DATETIME(6),
    superseded_at DATETIME(6),
    accepted_at DATETIME(6),
    created_by BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_quote_version UNIQUE (quote_id, version_no)
);

CREATE TABLE quote_fee (
    id BIGINT NOT NULL AUTO_INCREMENT,
    quote_version_id BIGINT NOT NULL,
    name VARCHAR(80) NOT NULL,
    amount DECIMAL(18,4) NOT NULL,
    inclusion VARCHAR(16) NOT NULL,
    payer VARCHAR(24),
    note VARCHAR(200),
    sort_order INT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id)
);
CREATE INDEX idx_quote_fee_version ON quote_fee (quote_version_id, sort_order);

CREATE TABLE quote_acceptance (
    id BIGINT NOT NULL AUTO_INCREMENT,
    quote_id BIGINT NOT NULL,
    quote_version_id BIGINT NOT NULL,
    demand_id BIGINT NOT NULL,
    customer_id BIGINT NOT NULL,
    accepted_by BIGINT NOT NULL,
    accepted_at DATETIME(6) NOT NULL,
    snapshot_json LONGTEXT NOT NULL,
    follow_up_id BIGINT,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_acceptance_version UNIQUE (quote_version_id),
    CONSTRAINT uk_acceptance_demand UNIQUE (demand_id)
);

CREATE TABLE group_buy (
    id BIGINT NOT NULL AUTO_INCREMENT,
    group_no VARCHAR(32) NOT NULL,
    title VARCHAR(200) NOT NULL,
    status VARCHAR(28) NOT NULL,
    sku_code VARCHAR(64),
    product_name VARCHAR(200) NOT NULL,
    spec TEXT,
    image_attachment_id BIGINT,
    unit VARCHAR(24) NOT NULL,
    step_qty DECIMAL(18,2) NOT NULL,
    moq DECIMAL(18,2) NOT NULL,
    min_participant_qty DECIMAL(18,2) NOT NULL,
    price_amount DECIMAL(18,4) NOT NULL,
    currency VARCHAR(8) NOT NULL,
    price_terms TEXT,
    destination_country VARCHAR(8) NOT NULL,
    destination_detail VARCHAR(300),
    deadline_at DATETIME(6) NOT NULL,
    deadline_timezone VARCHAR(64) NOT NULL,
    exit_rule TEXT,
    failure_rule TEXT,
    service_terms TEXT,
    terms_version INT NOT NULL DEFAULT 1,
    published_at DATETIME(6),
    closed_at DATETIME(6),
    frozen_total_qty DECIMAL(18,2),
    frozen_participant_count INT,
    frozen_snapshot LONGTEXT,
    moq_reached BOOLEAN,
    result VARCHAR(16),
    result_reason VARCHAR(500),
    procurement_paused BOOLEAN NOT NULL DEFAULT FALSE,
    pause_reason VARCHAR(300),
    current_effective_qty DECIMAL(18,2),
    created_by BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    row_version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uk_group_no UNIQUE (group_no)
);
CREATE INDEX idx_group_status_deadline ON group_buy (status, deadline_at);

CREATE TABLE group_participation (
    id BIGINT NOT NULL AUTO_INCREMENT,
    group_buy_id BIGINT NOT NULL,
    customer_id BIGINT NOT NULL,
    demand_id BIGINT NOT NULL,
    demand_version_id BIGINT NOT NULL,
    quantity DECIMAL(18,2) NOT NULL,
    terms_version INT NOT NULL,
    status VARCHAR(24) NOT NULL,
    joined_at DATETIME(6) NOT NULL,
    withdrawn_at DATETIME(6),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    row_version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uk_participation_customer UNIQUE (group_buy_id, customer_id)
);
CREATE INDEX idx_participation_group_status ON group_participation (group_buy_id, status);

CREATE TABLE follow_up_order (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_no VARCHAR(32) NOT NULL,
    customer_id BIGINT NOT NULL,
    demand_id BIGINT NOT NULL,
    source_type VARCHAR(12) NOT NULL,
    source_id BIGINT NOT NULL,
    group_buy_id BIGINT,
    snapshot_json LONGTEXT NOT NULL,
    stage VARCHAR(24) NOT NULL,
    procurement_policy_ok BOOLEAN NOT NULL DEFAULT FALSE,
    payment_verified BOOLEAN NOT NULL DEFAULT FALSE,
    goods_locked BOOLEAN NOT NULL DEFAULT FALSE,
    procurement_released BOOLEAN NOT NULL DEFAULT FALSE,
    qc_result VARCHAR(16),
    qc_checked_at DATETIME(6),
    qc_note TEXT,
    qc_attachment_id BIGINT,
    carrier VARCHAR(80),
    tracking_no VARCHAR(120),
    shipped_at DATETIME(6),
    delivery_note TEXT,
    delivered_at DATETIME(6),
    closed_at DATETIME(6),
    cancelled_at DATETIME(6),
    cancel_reason VARCHAR(300),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    row_version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uk_follow_up_no UNIQUE (order_no),
    CONSTRAINT uk_follow_up_source UNIQUE (source_type, source_id)
);
CREATE INDEX idx_follow_up_customer_stage ON follow_up_order (customer_id, stage);
CREATE INDEX idx_follow_up_group ON follow_up_order (group_buy_id);

CREATE TABLE follow_up_event (
    id BIGINT NOT NULL AUTO_INCREMENT,
    follow_up_id BIGINT NOT NULL,
    action VARCHAR(32) NOT NULL,
    from_stage VARCHAR(24),
    to_stage VARCHAR(24),
    note TEXT,
    operator_id BIGINT NOT NULL,
    operator_name VARCHAR(80) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id)
);
CREATE INDEX idx_follow_up_event_order ON follow_up_event (follow_up_id, created_at);

CREATE TABLE exception_case (
    id BIGINT NOT NULL AUTO_INCREMENT,
    case_no VARCHAR(32) NOT NULL,
    customer_id BIGINT NOT NULL,
    demand_id BIGINT,
    follow_up_id BIGINT,
    group_buy_id BIGINT,
    type VARCHAR(24) NOT NULL,
    description TEXT NOT NULL,
    status VARCHAR(16) NOT NULL,
    proposed_solution TEXT,
    solution_changed_terms BOOLEAN NOT NULL DEFAULT FALSE,
    customer_feedback TEXT,
    customer_decision VARCHAR(16),
    owner_id BIGINT,
    owner_name VARCHAR(80),
    resolution TEXT,
    resolved_at DATETIME(6),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    row_version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uk_exception_no UNIQUE (case_no)
);
CREATE INDEX idx_exception_status ON exception_case (status, created_at);

CREATE TABLE notification (
    id BIGINT NOT NULL AUTO_INCREMENT,
    recipient_user_id BIGINT NOT NULL,
    type VARCHAR(32) NOT NULL,
    title VARCHAR(160) NOT NULL,
    body TEXT,
    biz_type VARCHAR(24),
    biz_id BIGINT,
    action_path VARCHAR(200),
    status VARCHAR(16) NOT NULL,
    read_at DATETIME(6),
    retry_count INT NOT NULL DEFAULT 0,
    last_error VARCHAR(300),
    sent_at DATETIME(6),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id)
);
CREATE INDEX idx_notification_recipient ON notification (recipient_user_id, status, created_at);

CREATE TABLE audit_log (
    id BIGINT NOT NULL AUTO_INCREMENT,
    actor_id BIGINT,
    actor_name VARCHAR(80),
    action VARCHAR(48) NOT NULL,
    object_type VARCHAR(32) NOT NULL,
    object_id BIGINT,
    before_json TEXT,
    after_json TEXT,
    extra VARCHAR(500),
    ip VARCHAR(64),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id)
);
CREATE INDEX idx_audit_object ON audit_log (object_type, object_id, created_at);

CREATE TABLE idempotency_record (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    scope VARCHAR(48) NOT NULL,
    idem_key VARCHAR(80) NOT NULL,
    request_hash VARCHAR(64),
    response_json LONGTEXT,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_idempotency UNIQUE (user_id, scope, idem_key)
);

CREATE TABLE system_setting (
    setting_key VARCHAR(80) NOT NULL,
    setting_value TEXT,
    updated_at DATETIME(6) NOT NULL,
    updated_by BIGINT,
    PRIMARY KEY (setting_key)
);

CREATE TABLE biz_sequence (
    seq_name VARCHAR(32) NOT NULL,
    next_val BIGINT NOT NULL,
    PRIMARY KEY (seq_name)
);
