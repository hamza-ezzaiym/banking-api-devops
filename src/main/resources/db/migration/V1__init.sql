CREATE TABLE account (
    id         BINARY(16)     NOT NULL PRIMARY KEY,
    owner      VARCHAR(100)   NOT NULL,
    balance    DECIMAL(19, 2) NOT NULL,
    created_at DATETIME(6)    NOT NULL,
    CONSTRAINT balance_not_negative CHECK (balance >= 0)
);

CREATE TABLE transfer (
    id              BINARY(16)     NOT NULL PRIMARY KEY,
    idempotency_key VARCHAR(64)    NOT NULL,
    source_id       BINARY(16)     NOT NULL,
    target_id       BINARY(16)     NOT NULL,
    amount          DECIMAL(19, 2) NOT NULL,
    created_at      DATETIME(6)    NOT NULL,
    CONSTRAINT uk_idempotency UNIQUE (idempotency_key),
    CONSTRAINT amount_positive CHECK (amount > 0),
    CONSTRAINT fk_source FOREIGN KEY (source_id) REFERENCES account (id),
    CONSTRAINT fk_target FOREIGN KEY (target_id) REFERENCES account (id),
    INDEX idx_source_date (source_id, created_at),
    INDEX idx_target_date (target_id, created_at)
);
