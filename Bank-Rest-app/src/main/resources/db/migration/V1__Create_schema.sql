-- V1__Create_schema.sql
CREATE TABLE users (
    user_id BIGSERIAL PRIMARY KEY,
    username VARCHAR(50) UNIQUE NOT NULL,
    password VARCHAR(500) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP
);

CREATE TABLE user_roles (
    user_id BIGINT NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    role VARCHAR(20) NOT NULL,
    PRIMARY KEY (user_id, role)
);

CREATE TABLE cards (
    card_id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    card_number_encrypted VARCHAR(500) NOT NULL,
    card_number_hash VARCHAR(64) NOT NULL UNIQUE,
    expiry_date TIMESTAMP NOT NULL,
    status VARCHAR(20) DEFAULT 'ACTIVE',
    balance DECIMAL(15,2) DEFAULT 0,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP,
    UNIQUE(user_id, card_number_hash)
);

CREATE TABLE transactions (
    transaction_id BIGSERIAL PRIMARY KEY,
    transaction_uuid VARCHAR(36) UNIQUE NOT NULL,
    from_card_id BIGINT NOT NULL REFERENCES cards(card_id) ON DELETE RESTRICT,
    to_card_id BIGINT NOT NULL REFERENCES cards(card_id) ON DELETE RESTRICT,
    amount DECIMAL(15,2) NOT NULL,
    status VARCHAR(20) NOT NULL,
    description TEXT,
    created_at TIMESTAMP NOT NULL
);

CREATE INDEX idx_cards_user ON cards(user_id);
CREATE INDEX idx_cards_hash ON cards(card_number_hash);
CREATE INDEX idx_transactions_from ON transactions(from_card_id);
CREATE INDEX idx_transactions_to ON transactions(to_card_id);
CREATE INDEX idx_transactions_date ON transactions(created_at);

-- Тестовые данные
INSERT INTO users (username, password, created_at) VALUES
('admin', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', NOW()),
('user', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', NOW());

INSERT INTO user_roles (user_id, role) VALUES
(1, 'ADMIN'),
(2, 'USER');