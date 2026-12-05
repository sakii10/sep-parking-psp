CREATE TABLE bank_account (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    account_number  VARCHAR(34)    NOT NULL UNIQUE,
    owner_name      VARCHAR(255)   NOT NULL,
    currency        CHAR(3)        NOT NULL,
    balance         NUMERIC(19, 4) NOT NULL DEFAULT 0,
    reserved        NUMERIC(19, 4) NOT NULL DEFAULT 0,
    version         INTEGER        NOT NULL DEFAULT 0,  -- optimistic lock
    CONSTRAINT chk_account_balance_nonneg  CHECK (balance >= 0),
    CONSTRAINT chk_account_reserved_nonneg CHECK (reserved >= 0),
    CONSTRAINT chk_account_reserved_le_bal CHECK (reserved <= balance)
);

CREATE TABLE card (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    account_id       UUID         NOT NULL REFERENCES bank_account (id),
    pan_encrypted    BYTEA        NOT NULL,
    pan_hash         VARCHAR(128) NOT NULL UNIQUE,      -- HMAC(PAN)
    pan_masked       VARCHAR(19)  NOT NULL,             -- npr. 4111 **** **** 1111
    card_holder_name VARCHAR(255) NOT NULL,
    brand            VARCHAR(20)  NOT NULL,
    expiry_month     SMALLINT     NOT NULL,
    expiry_year      SMALLINT     NOT NULL,
    cvv_hash         VARCHAR(128) NOT NULL,             -- HMAC(CVV), CVV se nikad ne čuva u čistom obliku
    key_version      INTEGER      NOT NULL DEFAULT 1,   -- verzija ključa za šifrovanje
    active           BOOLEAN      NOT NULL DEFAULT TRUE,
    CONSTRAINT chk_card_month CHECK (expiry_month BETWEEN 1 AND 12)
);
CREATE INDEX idx_card_account ON card (account_id);

-- Prodavac (merchant) u banci; ovo je "ugovoreni trgovac" kog identifikuje PSP
CREATE TABLE bank_merchant (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    bank_merchant_id  VARCHAR(64)  NOT NULL UNIQUE,
    name              VARCHAR(255) NOT NULL,
    account_id        UUID         NOT NULL REFERENCES bank_account (id),
    hmac_secret_ref   VARCHAR(255) NOT NULL,            -- referenca na tajnu, ne sama tajna
    active            BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE TABLE bank_transaction (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    bank_merchant_id        UUID           NOT NULL REFERENCES bank_merchant (id),
    stan                    VARCHAR(32)    NOT NULL,
    psp_timestamp           TIMESTAMPTZ    NOT NULL,
    amount                  NUMERIC(19, 4) NOT NULL,
    currency                CHAR(3)        NOT NULL,
    payment_type            VARCHAR(10)    NOT NULL DEFAULT 'CARD',
    payment_id              VARCHAR(64)    NOT NULL UNIQUE,
    payment_url_expires_at  TIMESTAMPTZ    NOT NULL,
    attempt_used            BOOLEAN        NOT NULL DEFAULT FALSE,
    payer_account_id        UUID           REFERENCES bank_account (id),
    card_id                 UUID           REFERENCES card (id),
    status                  VARCHAR(20)    NOT NULL DEFAULT 'CREATED',
    global_transaction_id   VARCHAR(64),
    acquirer_timestamp      TIMESTAMPTZ,
    created_at              TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at              TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT uk_bank_tx_stan UNIQUE (bank_merchant_id, stan, psp_timestamp),
    CONSTRAINT chk_bank_tx_amount_pos CHECK (amount > 0),
    CONSTRAINT chk_bank_tx_status CHECK (status IN
        ('CREATED', 'RESERVED', 'FAILED', 'EXPIRED', 'ERROR', 'REFUNDED'))
);
CREATE UNIQUE INDEX uk_bank_tx_global_id
    ON bank_transaction (global_transaction_id) WHERE global_transaction_id IS NOT NULL;
CREATE INDEX idx_bank_tx_status_expiry ON bank_transaction (status, payment_url_expires_at);


CREATE TABLE bank_transaction_status_history (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    transaction_id  UUID         NOT NULL REFERENCES bank_transaction (id),
    old_status      VARCHAR(20),
    new_status      VARCHAR(20)  NOT NULL,
    reason          VARCHAR(255),
    changed_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_bank_tx_hist_tx ON bank_transaction_status_history (transaction_id);
