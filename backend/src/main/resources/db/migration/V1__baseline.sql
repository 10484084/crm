-- 安付 CRM 数据库基线 V1
-- 说明：MySQL 8 与 H2(MODE=MySQL) 均可执行；不使用引擎、注释与 ON UPDATE 等方言。
-- 金额统一 DECIMAL(12,2)，时间统一 DATETIME，布尔统一 TINYINT(0/1)。

CREATE TABLE sys_user (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    phone VARCHAR(32) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    name VARCHAR(50) NOT NULL,
    role VARCHAR(20) NOT NULL DEFAULT 'SALES',
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    real_name VARCHAR(50),
    id_card_cipher VARCHAR(255),
    id_verified TINYINT NOT NULL DEFAULT 0,
    token_version INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE UNIQUE INDEX uk_sys_user_phone ON sys_user (phone);
CREATE INDEX idx_sys_user_role_status ON sys_user (role, status);

CREATE TABLE customer (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    owner_id BIGINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    contact VARCHAR(50),
    phone VARCHAR(20),
    province VARCHAR(50),
    city VARCHAR(50),
    district VARCHAR(50),
    address VARCHAR(255),
    lat DECIMAL(10,6),
    lng DECIMAL(10,6),
    source VARCHAR(50),
    status VARCHAR(20) NOT NULL DEFAULT 'FOLLOWING',
    summary VARCHAR(255),
    next_follow_at DATETIME,
    remark VARCHAR(500),
    version INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT,
    updated_by BIGINT
);
CREATE INDEX idx_customer_owner_status ON customer (owner_id, status);
CREATE INDEX idx_customer_name ON customer (name);
CREATE INDEX idx_customer_phone ON customer (phone);
CREATE INDEX idx_customer_district ON customer (district);

CREATE TABLE customer_follow (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_id BIGINT NOT NULL,
    content TEXT NOT NULL,
    operator_id BIGINT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_follow_customer_time ON customer_follow (customer_id, created_at);

CREATE TABLE lead (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    credit_code VARCHAR(50),
    contact VARCHAR(50),
    phone VARCHAR(20),
    province VARCHAR(50),
    city VARCHAR(50),
    district VARCHAR(50),
    address VARCHAR(255),
    raw_address VARCHAR(500),
    source VARCHAR(50),
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    import_batch_id BIGINT,
    claimed_by BIGINT,
    claimed_at DATETIME,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_lead_credit_code ON lead (credit_code);
CREATE INDEX idx_lead_status ON lead (status);
CREATE INDEX idx_lead_district ON lead (district);

CREATE TABLE import_batch (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    file_name VARCHAR(255) NOT NULL,
    total_count INT NOT NULL DEFAULT 0,
    success_count INT NOT NULL DEFAULT 0,
    duplicate_count INT NOT NULL DEFAULT 0,
    invalid_count INT NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    preview_json TEXT,
    created_by BIGINT,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_import_batch_created ON import_batch (created_at);

CREATE TABLE product_group (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(50) NOT NULL,
    sort INT NOT NULL DEFAULT 0,
    deleted TINYINT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE UNIQUE INDEX uk_product_group_name ON product_group (name);

CREATE TABLE product (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    group_id BIGINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    brand_cn VARCHAR(50),
    brand_en VARCHAR(50),
    model VARCHAR(100),
    tag VARCHAR(50),
    mode VARCHAR(20) NOT NULL DEFAULT 'ONE_TIME',
    unit VARCHAR(20),
    cost DECIMAL(12,2) NOT NULL DEFAULT 0,
    price DECIMAL(12,2) NOT NULL DEFAULT 0,
    channel_price DECIMAL(12,2),
    status VARCHAR(20) NOT NULL DEFAULT 'ENABLED',
    image_url VARCHAR(500),
    remark VARCHAR(500),
    sort INT NOT NULL DEFAULT 0,
    deleted TINYINT NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_product_group_status ON product (group_id, status);
CREATE INDEX idx_product_name ON product (name);

CREATE TABLE product_vas (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_id BIGINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    payer VARCHAR(20) NOT NULL DEFAULT 'ME',
    billing VARCHAR(50),
    price DECIMAL(12,2) NOT NULL DEFAULT 0,
    sort INT NOT NULL DEFAULT 0
);
CREATE INDEX idx_product_vas_product ON product_vas (product_id);

CREATE TABLE product_spec (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_id BIGINT NOT NULL,
    name VARCHAR(50) NOT NULL,
    spec_value VARCHAR(255),
    sort INT NOT NULL DEFAULT 0
);
CREATE INDEX idx_product_spec_product ON product_spec (product_id);

CREATE TABLE quote (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    quote_no VARCHAR(32) NOT NULL,
    owner_id BIGINT NOT NULL,
    customer_id BIGINT NOT NULL,
    customer_name VARCHAR(100),
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    goods_amount DECIMAL(12,2) NOT NULL DEFAULT 0,
    vas_me_amount DECIMAL(12,2) NOT NULL DEFAULT 0,
    vas_self_amount DECIMAL(12,2) NOT NULL DEFAULT 0,
    discount_amount DECIMAL(12,2) NOT NULL DEFAULT 0,
    total_amount DECIMAL(12,2) NOT NULL DEFAULT 0,
    cost_amount DECIMAL(12,2) NOT NULL DEFAULT 0,
    profit_amount DECIMAL(12,2) NOT NULL DEFAULT 0,
    remark VARCHAR(500),
    version INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT,
    updated_by BIGINT
);
CREATE UNIQUE INDEX uk_quote_no ON quote (quote_no);
CREATE INDEX idx_quote_owner_status ON quote (owner_id, status);
CREATE INDEX idx_quote_customer ON quote (customer_id);

CREATE TABLE quote_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    quote_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    product_name VARCHAR(100) NOT NULL,
    brand VARCHAR(50),
    model VARCHAR(100),
    mode VARCHAR(20),
    unit VARCHAR(20),
    qty INT NOT NULL DEFAULT 1,
    sale_price DECIMAL(12,2) NOT NULL DEFAULT 0,
    cost_price DECIMAL(12,2) NOT NULL DEFAULT 0,
    line_amount DECIMAL(12,2) NOT NULL DEFAULT 0
);
CREATE INDEX idx_quote_item_quote ON quote_item (quote_id);

CREATE TABLE quote_item_vas (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    quote_item_id BIGINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    payer VARCHAR(20) NOT NULL DEFAULT 'ME',
    billing VARCHAR(50),
    price DECIMAL(12,2) NOT NULL DEFAULT 0,
    qty INT NOT NULL DEFAULT 1
);
CREATE INDEX idx_quote_item_vas_item ON quote_item_vas (quote_item_id);

CREATE TABLE quote_change_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    quote_id BIGINT NOT NULL,
    old_total DECIMAL(12,2) NOT NULL DEFAULT 0,
    new_total DECIMAL(12,2) NOT NULL DEFAULT 0,
    operator_id BIGINT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_quote_change_quote ON quote_change_log (quote_id, created_at);

CREATE TABLE contract (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    contract_no VARCHAR(32) NOT NULL,
    owner_id BIGINT NOT NULL,
    customer_id BIGINT NOT NULL,
    quote_id BIGINT NOT NULL,
    customer_name VARCHAR(100),
    total_amount DECIMAL(12,2) NOT NULL DEFAULT 0,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING_CUSTOMER',
    signer_name VARCHAR(50),
    signer_id_card_cipher VARCHAR(255),
    signer_phone VARCHAR(20),
    signer_address VARCHAR(255),
    pay_type VARCHAR(50),
    pay_amount DECIMAL(12,2),
    sign_code_hash VARCHAR(255),
    client_signed_at DATETIME,
    sales_signed_at DATETIME,
    voided_at DATETIME,
    voided_by BIGINT,
    void_reason VARCHAR(255),
    version INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE UNIQUE INDEX uk_contract_no ON contract (contract_no);
CREATE INDEX idx_contract_owner_status ON contract (owner_id, status);
CREATE INDEX idx_contract_customer ON contract (customer_id);
CREATE INDEX idx_contract_sign_code ON contract (sign_code_hash);

CREATE TABLE contract_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    contract_id BIGINT NOT NULL,
    product_name VARCHAR(100) NOT NULL,
    brand VARCHAR(50),
    model VARCHAR(100),
    mode VARCHAR(20),
    unit VARCHAR(20),
    qty INT NOT NULL DEFAULT 1,
    sale_price DECIMAL(12,2) NOT NULL DEFAULT 0,
    cost_price DECIMAL(12,2) NOT NULL DEFAULT 0,
    line_amount DECIMAL(12,2) NOT NULL DEFAULT 0
);
CREATE INDEX idx_contract_item_contract ON contract_item (contract_id);

CREATE TABLE contract_sign_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    contract_id BIGINT NOT NULL,
    role VARCHAR(20) NOT NULL,
    signature_url VARCHAR(500),
    ip VARCHAR(64),
    user_agent VARCHAR(255),
    signed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_sign_record_contract ON contract_sign_record (contract_id);

CREATE TABLE todo (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    owner_id BIGINT NOT NULL,
    title VARCHAR(200) NOT NULL,
    source VARCHAR(50),
    due_at DATETIME NOT NULL,
    done TINYINT NOT NULL DEFAULT 0,
    completed_at DATETIME,
    memo VARCHAR(500),
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_todo_owner_due ON todo (owner_id, due_at);
CREATE INDEX idx_todo_owner_done ON todo (owner_id, done);

CREATE TABLE operation_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    actor_id BIGINT,
    actor_name VARCHAR(50),
    actor_type VARCHAR(20),
    type VARCHAR(50) NOT NULL,
    target VARCHAR(255),
    detail VARCHAR(1000),
    ip VARCHAR(64),
    archived TINYINT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_operation_log_time ON operation_log (created_at);
CREATE INDEX idx_operation_log_type ON operation_log (type);
CREATE INDEX idx_operation_log_actor ON operation_log (actor_id);

CREATE TABLE sys_setting (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    setting_key VARCHAR(50) NOT NULL,
    value_json TEXT,
    updated_by BIGINT,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE UNIQUE INDEX uk_sys_setting_key ON sys_setting (setting_key);

CREATE TABLE nav_group (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(50) NOT NULL,
    sort INT NOT NULL DEFAULT 0,
    deleted TINYINT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE UNIQUE INDEX uk_nav_group_name ON nav_group (name);

CREATE TABLE nav_link (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    group_id BIGINT NOT NULL,
    name VARCHAR(50) NOT NULL,
    url VARCHAR(500) NOT NULL,
    sort INT NOT NULL DEFAULT 0,
    enabled TINYINT NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_nav_link_group_sort ON nav_link (group_id, sort);

CREATE TABLE biz_sequence (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    prefix VARCHAR(10) NOT NULL,
    seq_date VARCHAR(8) NOT NULL,
    current_value INT NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX uk_biz_sequence_prefix_date ON biz_sequence (prefix, seq_date);
