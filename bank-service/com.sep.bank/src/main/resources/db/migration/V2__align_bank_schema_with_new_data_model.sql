-- Poravnanje šeme banke sa dijagramom podataka (SEP data model v2).
-- Banka ne čuva PAN (samo HMAC), CVV se izračunava, a datum isteka je jedan DATE.
-- Tabele su u ovom trenutku prazne, pa nema podataka koje treba prenositi.

-- bank_account: nema optimistic lock, rezervacija ide atomskim UPDATE-om
ALTER TABLE bank_account
    DROP COLUMN version;

-- card
ALTER TABLE card
    DROP COLUMN pan_encrypted,
    DROP COLUMN pan_masked,
    DROP COLUMN brand,
    DROP COLUMN cvv_hash,
    DROP COLUMN key_version,
    DROP COLUMN active,
    DROP COLUMN expiry_month,   -- povlači i chk_card_month
    DROP COLUMN expiry_year;

ALTER TABLE card
    ADD COLUMN expiry_date DATE NOT NULL;  -- poslednji dan meseca isteka (MM/YY sa forme)

-- bank_merchant
ALTER TABLE bank_merchant
    DROP COLUMN active;

-- bank_transaction: banka PSP-u vraća svoj id kao GLOBAL_TRANSACTION_ID
DROP INDEX IF EXISTS uk_bank_tx_global_id;
ALTER TABLE bank_transaction
    DROP COLUMN global_transaction_id;

ALTER TABLE bank_transaction
    ADD CONSTRAINT chk_bank_tx_type CHECK (payment_type IN ('CARD', 'QR'));
