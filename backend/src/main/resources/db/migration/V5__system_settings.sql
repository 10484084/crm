CREATE TABLE system_setting (
    setting_key VARCHAR(100) PRIMARY KEY,
    setting_value TEXT,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by BIGINT
);

CREATE TABLE todo_push_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    success TINYINT NOT NULL DEFAULT 0,
    message VARCHAR(1000),
    recipient_count INT NOT NULL DEFAULT 0,
    pushed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_todo_push_log_time ON todo_push_log (pushed_at);

ALTER TABLE nav_group MODIFY COLUMN name VARCHAR(100) NOT NULL;
ALTER TABLE nav_link MODIFY COLUMN name VARCHAR(100) NOT NULL;
ALTER TABLE nav_link MODIFY COLUMN url VARCHAR(1000) NOT NULL;
