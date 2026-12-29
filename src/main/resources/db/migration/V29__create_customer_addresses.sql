-- Address book of a signed-in customer (shop checkout / account pages).
CREATE TABLE customer_addresses (
    id            uuid         PRIMARY KEY,
    user_id       uuid         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    address_type  varchar(20)  NOT NULL DEFAULT 'HOME'
                  CHECK (address_type IN ('HOME', 'OFFICE', 'SHIPPING', 'BILLING')),
    first_name    varchar(120) NOT NULL,
    last_name     varchar(120) NOT NULL,
    phone         varchar(30)  NOT NULL,
    email         varchar(320),
    company       varchar(200),
    country       varchar(100) NOT NULL,
    city          varchar(100) NOT NULL,
    region        varchar(100),
    area          varchar(100),
    address_line1 varchar(300) NOT NULL,
    address_line2 varchar(300),
    zip_code      varchar(20),
    is_default    boolean      NOT NULL DEFAULT false,
    created_at    timestamptz  NOT NULL DEFAULT now(),
    updated_at    timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX idx_customer_addresses_user ON customer_addresses (user_id, created_at);
-- At most one default address per customer.
CREATE UNIQUE INDEX uq_customer_addresses_default ON customer_addresses (user_id) WHERE is_default;
