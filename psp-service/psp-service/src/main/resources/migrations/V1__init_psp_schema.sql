CREATE TABLE merchant (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    merchant_id      VARCHAR(64)  NOT NULL UNIQUE,
    name             VARCHAR(255) NOT NULL,
    api_key_hash     VARCHAR(128) NOT NULL,
    callback_url     VARCHAR(512) NOT NULL,
    success_url      VARCHAR(512) NOT NULL,
    failed_url       VARCHAR(512) NOT NULL,
    error_url        VARCHAR(512) NOT NULL,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE payment_method (
    id    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code  VARCHAR(20)  NOT NULL UNIQUE,
    name  VARCHAR(100) NOT NULL
);

CREATE TABLE merchant_payment_method (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    merchant_id           UUID         NOT NULL REFERENCES merchant (id),
    payment_method_id     UUID         NOT NULL REFERENCES payment_method (id),
    provider_merchant_id  VARCHAR(64)  NOT NULL,
    config_ref            VARCHAR(255) NOT NULL,
    active                BOOLEAN      NOT NULL DEFAULT TRUE,
    CONSTRAINT uk_merchant_payment_method UNIQUE (merchant_id, payment_method_id)
);

CREATE TABLE psp_transaction (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    merchant_id             UUID           NOT NULL REFERENCES merchant (id),
    payment_method_id       UUID           REFERENCES payment_method (id),
    merchant_order_id       VARCHAR(64)    NOT NULL,
    merchant_timestamp      TIMESTAMPTZ    NOT NULL,
    amount                  NUMERIC(19, 4) NOT NULL,
    currency                CHAR(3)        NOT NULL,
    status                  VARCHAR(20)    NOT NULL DEFAULT 'CREATED',
    stan                    VARCHAR(32),
    psp_timestamp           TIMESTAMPTZ,
    payment_id              VARCHAR(64),
    payment_url             VARCHAR(512),
    payment_url_expires_at  TIMESTAMPTZ,
    global_transaction_id   VARCHAR(64),
    acquirer_timestamp      TIMESTAMPTZ,
    callback_status         VARCHAR(20)    NOT NULL DEFAULT 'PENDING',
    callback_attempts       INTEGER        NOT NULL DEFAULT 0,
    next_retry_at           TIMESTAMPTZ,
    callback_delivered_at   TIMESTAMPTZ,
    expires_at              TIMESTAMPTZ    NOT NULL,
    created_at              TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at              TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT uk_psp_tx_merchant_order UNIQUE (merchant_id, merchant_order_id),
    CONSTRAINT chk_psp_tx_amount_pos CHECK (amount > 0),
    CONSTRAINT chk_psp_tx_status CHECK (status IN
        ('CREATED', 'PENDING', 'SUCCESS', 'FAILED', 'ERROR', 'EXPIRED', 'REFUNDED')),
    CONSTRAINT chk_psp_tx_callback_status CHECK (callback_status IN ('PENDING', 'DELIVERED'))
);
CREATE UNIQUE INDEX uk_psp_tx_stan
    ON psp_transaction (stan) WHERE stan IS NOT NULL;
CREATE UNIQUE INDEX uk_psp_tx_payment_id
    ON psp_transaction (payment_id) WHERE payment_id IS NOT NULL;
CREATE INDEX idx_psp_tx_status_expiry ON psp_transaction (status, expires_at);
CREATE INDEX idx_psp_tx_callback_retry ON psp_transaction (callback_status, next_retry_at);

CREATE TABLE transaction_status_history (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    transaction_id  UUID         NOT NULL REFERENCES psp_transaction (id),
    old_status      VARCHAR(20),
    new_status      VARCHAR(20)  NOT NULL,
    source          VARCHAR(20)  NOT NULL,
    reason          VARCHAR(255),
    changed_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT chk_tx_hist_source CHECK (source IN ('CALLBACK', 'POLLER', 'USER', 'SYSTEM'))
);
CREATE INDEX idx_tx_hist_tx ON transaction_status_history (transaction_id);
