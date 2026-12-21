-- New Era Logistics - Initial Schema Migration
-- Creates admin_users, shipments, and shipment_tracking_history tables.

CREATE TABLE admin_users (
    id              BIGSERIAL PRIMARY KEY,
    username        VARCHAR(100) NOT NULL,
    password_hash   VARCHAR(255) NOT NULL,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_admin_users_username UNIQUE (username)
);

CREATE TABLE shipments (
    id               BIGSERIAL PRIMARY KEY,
    tracking_id      VARCHAR(40) NOT NULL,
    customer_name    VARCHAR(150) NOT NULL,
    phone_number     VARCHAR(25) NOT NULL,
    source           VARCHAR(150) NOT NULL,
    destination      VARCHAR(150) NOT NULL,
    material         VARCHAR(200) NOT NULL,
    weight           NUMERIC(12, 2) NOT NULL,
    current_location VARCHAR(200) NOT NULL,
    status           VARCHAR(30) NOT NULL,
    created_at       TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_shipments_tracking_id UNIQUE (tracking_id),
    CONSTRAINT chk_shipments_weight_positive CHECK (weight > 0),
    CONSTRAINT chk_shipments_status CHECK (status IN (
        'BOOKED',
        'PICKED_UP',
        'IN_TRANSIT',
        'ARRIVED_AT_HUB',
        'OUT_FOR_DELIVERY',
        'DELIVERED',
        'DELAYED',
        'CANCELLED',
        'FAILED_DELIVERY',
        'RETURNED'
    ))
);

CREATE INDEX idx_shipments_customer_name ON shipments (customer_name);
CREATE INDEX idx_shipments_status ON shipments (status);
CREATE INDEX idx_shipments_created_at ON shipments (created_at DESC);

CREATE TABLE shipment_tracking_history (
    id          BIGSERIAL PRIMARY KEY,
    shipment_id BIGINT NOT NULL,
    location    VARCHAR(200) NOT NULL,
    status      VARCHAR(30) NOT NULL,
    description VARCHAR(500) NOT NULL,
    updated_at  TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_tracking_history_shipment
        FOREIGN KEY (shipment_id)
        REFERENCES shipments (id)
        ON DELETE CASCADE,
    CONSTRAINT chk_tracking_history_status CHECK (status IN (
        'BOOKED',
        'PICKED_UP',
        'IN_TRANSIT',
        'ARRIVED_AT_HUB',
        'OUT_FOR_DELIVERY',
        'DELIVERED',
        'DELAYED',
        'CANCELLED',
        'FAILED_DELIVERY',
        'RETURNED'
    ))
);

CREATE INDEX idx_tracking_history_shipment_updated
    ON shipment_tracking_history (shipment_id, updated_at ASC, id ASC);
