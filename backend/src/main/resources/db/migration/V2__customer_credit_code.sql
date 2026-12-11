ALTER TABLE customer ADD COLUMN credit_code VARCHAR(50);
CREATE INDEX idx_customer_credit_code ON customer (credit_code);
