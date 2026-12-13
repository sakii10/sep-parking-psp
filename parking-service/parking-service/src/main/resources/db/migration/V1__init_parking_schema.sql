CREATE TABLE app_user (
                          id                     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                          email                  VARCHAR(255) NOT NULL UNIQUE,
                          password_hash          VARCHAR(255) NOT NULL,
                          full_name              VARCHAR(255) NOT NULL,
                          notify_minutes_before  INTEGER      NOT NULL DEFAULT 5,
                          created_at             TIMESTAMPTZ  NOT NULL DEFAULT now(),
                          CONSTRAINT chk_user_notify_nonneg CHECK (notify_minutes_before >= 0)
);

CREATE TABLE vehicle (
                         id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                         user_id       UUID         NOT NULL REFERENCES app_user (id),
                         plate_number  VARCHAR(16)  NOT NULL,
                         label         VARCHAR(100),
                         active        BOOLEAN      NOT NULL DEFAULT TRUE,
                         CONSTRAINT uk_vehicle_user_plate UNIQUE (user_id, plate_number)
);

CREATE TABLE parking_zone (
                              id                     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                              name                   VARCHAR(255) NOT NULL,
                              location               VARCHAR(255) NOT NULL,
                              min_duration_minutes   INTEGER      NOT NULL,
                              max_duration_minutes   INTEGER      NOT NULL,
                              duration_step_minutes  INTEGER      NOT NULL,
                              extension_allowed      BOOLEAN      NOT NULL DEFAULT TRUE,
                              max_extensions         INTEGER      NOT NULL DEFAULT 0,
                              charge_days            VARCHAR(50)  NOT NULL,
                              charge_start_time      TIME         NOT NULL,
                              charge_end_time        TIME         NOT NULL,
                              currency               CHAR(3)      NOT NULL,
                              active                 BOOLEAN      NOT NULL DEFAULT TRUE,
                              CONSTRAINT chk_zone_min_pos CHECK (min_duration_minutes > 0),
                              CONSTRAINT chk_zone_max_ge_min CHECK (max_duration_minutes >= min_duration_minutes),
                              CONSTRAINT chk_zone_step_pos CHECK (duration_step_minutes > 0),
                              CONSTRAINT chk_zone_max_ext_nonneg CHECK (max_extensions >= 0)
);

CREATE TABLE zone_price (
                            id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                            zone_id          UUID           NOT NULL REFERENCES parking_zone (id),
                            valid_from_time  TIME           NOT NULL,
                            valid_to_time    TIME           NOT NULL,
                            unit_minutes     INTEGER        NOT NULL,
                            price_per_unit   NUMERIC(19, 4) NOT NULL,
                            CONSTRAINT chk_zone_price_unit_pos CHECK (unit_minutes > 0),
                            CONSTRAINT chk_zone_price_nonneg CHECK (price_per_unit >= 0)
);
CREATE INDEX idx_zone_price_zone ON zone_price (zone_id);

CREATE TABLE parking_session (
                                 id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                                 user_id           UUID           NOT NULL REFERENCES app_user (id),
                                 vehicle_id        UUID           NOT NULL REFERENCES vehicle (id),
                                 zone_id           UUID           NOT NULL REFERENCES parking_zone (id),
                                 plate_number      VARCHAR(16)    NOT NULL,
                                 status            VARCHAR(20)    NOT NULL DEFAULT 'PENDING_PAYMENT',
                                 start_time        TIMESTAMPTZ,
                                 end_time          TIMESTAMPTZ,
                                 total_amount      NUMERIC(19, 4) NOT NULL DEFAULT 0,
                                 currency          CHAR(3)        NOT NULL,
                                 extensions_count  INTEGER        NOT NULL DEFAULT 0,
                                 created_at        TIMESTAMPTZ    NOT NULL DEFAULT now(),
                                 CONSTRAINT chk_session_status CHECK (status IN
                                                                      ('PENDING_PAYMENT', 'ACTIVE', 'EXPIRED', 'CANCELLED')),
                                 CONSTRAINT chk_session_amount_nonneg CHECK (total_amount >= 0)
);
CREATE UNIQUE INDEX uk_session_active_vehicle_zone
    ON parking_session (vehicle_id, zone_id) WHERE status = 'ACTIVE';
CREATE INDEX idx_session_user ON parking_session (user_id);
CREATE INDEX idx_session_status_end ON parking_session (status, end_time);

CREATE TABLE parking_order (
                               id                     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                               session_id             UUID           NOT NULL REFERENCES parking_session (id),
                               order_type             VARCHAR(10)    NOT NULL DEFAULT 'INITIAL',
                               merchant_order_id      VARCHAR(64)    NOT NULL UNIQUE,
                               merchant_timestamp     TIMESTAMPTZ    NOT NULL,
                               duration_minutes       INTEGER        NOT NULL,
                               amount                 NUMERIC(19, 4) NOT NULL,
                               currency               CHAR(3)        NOT NULL,
                               payment_method         VARCHAR(10),
                               status                 VARCHAR(20)    NOT NULL DEFAULT 'CREATED',
                               global_transaction_id  VARCHAR(64),
                               expires_at             TIMESTAMPTZ    NOT NULL,
                               paid_at                TIMESTAMPTZ,
                               created_at             TIMESTAMPTZ    NOT NULL DEFAULT now(),
                               updated_at             TIMESTAMPTZ    NOT NULL DEFAULT now(),
                               CONSTRAINT chk_order_type CHECK (order_type IN ('INITIAL', 'EXTENSION')),
                               CONSTRAINT chk_order_amount_pos CHECK (amount > 0),
                               CONSTRAINT chk_order_duration_pos CHECK (duration_minutes > 0),
                               CONSTRAINT chk_order_status CHECK (status IN
                                                                  ('CREATED', 'PENDING', 'PAID', 'FAILED', 'EXPIRED', 'REFUND_PENDING', 'REFUNDED'))
);
CREATE INDEX idx_order_session ON parking_order (session_id);
CREATE INDEX idx_order_status_expiry ON parking_order (status, expires_at);

CREATE TABLE parking_order_status_history (
                                              id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                                              order_id    UUID         NOT NULL REFERENCES parking_order (id),
                                              old_status  VARCHAR(20),
                                              new_status  VARCHAR(20)  NOT NULL,
                                              reason      VARCHAR(255),
                                              changed_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_order_hist_order ON parking_order_status_history (order_id);