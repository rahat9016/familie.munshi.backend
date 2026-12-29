-- Retail web-shop orders (checkout of launched styles), their status timeline,
-- return requests and discount coupons. Prices are computed on the server
-- from published_styles; the client never sets them.

CREATE TABLE coupons (
    id               uuid          PRIMARY KEY,
    code             varchar(40)   NOT NULL,
    discount_type    varchar(20)   NOT NULL CHECK (discount_type IN ('PERCENTAGE', 'FIXED')),
    discount_value   numeric(12,2) NOT NULL CHECK (discount_value > 0),
    min_order_amount numeric(12,2) NOT NULL DEFAULT 0 CHECK (min_order_amount >= 0),
    max_discount     numeric(12,2) CHECK (max_discount IS NULL OR max_discount > 0),
    usage_limit      integer       CHECK (usage_limit IS NULL OR usage_limit > 0),
    used_count       integer       NOT NULL DEFAULT 0 CHECK (used_count >= 0),
    expires_at       date,
    is_active        boolean       NOT NULL DEFAULT true,
    created_at       timestamptz   NOT NULL DEFAULT now(),
    updated_at       timestamptz   NOT NULL DEFAULT now(),
    CONSTRAINT ck_coupons_percentage CHECK (discount_type <> 'PERCENTAGE' OR discount_value <= 100)
);
CREATE UNIQUE INDEX uq_coupons_code ON coupons (upper(code));

CREATE TABLE shop_orders (
    number                varchar(40)   PRIMARY KEY,
    customer_id           uuid          REFERENCES users (id) ON DELETE SET NULL,
    email                 varchar(320)  NOT NULL,
    phone                 varchar(30)   NOT NULL,
    first_name            varchar(120)  NOT NULL,
    last_name             varchar(120)  NOT NULL,
    shipping_address      jsonb         NOT NULL,
    status                varchar(20)   NOT NULL DEFAULT 'PLACED'
                          CHECK (status IN ('PLACED', 'CONFIRMED', 'PROCESSING', 'SHIPPED', 'DELIVERED',
                                            'CANCELLED', 'RETURNED')),
    payment_method        varchar(20)   NOT NULL DEFAULT 'COD',
    payment_status        varchar(20)   NOT NULL DEFAULT 'PENDING'
                          CHECK (payment_status IN ('PENDING', 'PAID', 'FAILED', 'REFUNDED')),
    currency              varchar(3)    NOT NULL DEFAULT 'EUR',
    subtotal              numeric(12,2) NOT NULL CHECK (subtotal >= 0),
    discount              numeric(12,2) NOT NULL DEFAULT 0 CHECK (discount >= 0),
    shipping_cost         numeric(12,2) NOT NULL DEFAULT 0 CHECK (shipping_cost >= 0),
    total                 numeric(12,2) NOT NULL CHECK (total >= 0),
    coupon_code           varchar(40),
    note                  varchar(1000),
    tracking_number       varchar(100),
    cancel_reason         varchar(500),
    teamwear_order_number varchar(40)   REFERENCES teamwear_orders (number) ON DELETE SET NULL,
    created_at            timestamptz   NOT NULL DEFAULT now(),
    updated_at            timestamptz   NOT NULL DEFAULT now(),
    delivered_at          timestamptz
);
CREATE INDEX idx_shop_orders_customer ON shop_orders (customer_id, created_at DESC);
CREATE INDEX idx_shop_orders_email ON shop_orders (lower(email));
CREATE INDEX idx_shop_orders_created ON shop_orders (created_at DESC);
CREATE INDEX idx_shop_orders_status ON shop_orders (status, created_at DESC);

CREATE TABLE shop_order_items (
    id           uuid          PRIMARY KEY,
    order_number varchar(40)   NOT NULL REFERENCES shop_orders (number) ON DELETE CASCADE,
    style_number varchar(20)   NOT NULL,
    slug         varchar(300)  NOT NULL,
    title        varchar(300)  NOT NULL,
    color_code   varchar(60)   NOT NULL DEFAULT '',
    colorway     varchar(60)   NOT NULL DEFAULT '',
    color_label  varchar(200)  NOT NULL DEFAULT '',
    size         varchar(40)   NOT NULL DEFAULT '',
    image        varchar(2000) NOT NULL DEFAULT '',
    unit_price   numeric(12,2) NOT NULL CHECK (unit_price >= 0),
    list_price   numeric(12,2) NOT NULL CHECK (list_price >= 0),
    qty          integer       NOT NULL CHECK (qty BETWEEN 1 AND 1000),
    position     integer       NOT NULL DEFAULT 0
);
CREATE INDEX idx_shop_order_items_order ON shop_order_items (order_number, position);
CREATE INDEX idx_shop_order_items_style ON shop_order_items (style_number);

CREATE TABLE shop_order_events (
    id           uuid         PRIMARY KEY,
    order_number varchar(40)  NOT NULL REFERENCES shop_orders (number) ON DELETE CASCADE,
    kind         varchar(20)  NOT NULL CHECK (kind IN ('STATUS', 'PAYMENT', 'RETURN', 'NOTE')),
    value        varchar(40)  NOT NULL,
    note         varchar(1000),
    actor_id     uuid         REFERENCES users (id) ON DELETE SET NULL,
    created_at   timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX idx_shop_order_events_order ON shop_order_events (order_number, created_at);

CREATE TABLE shop_order_returns (
    id           uuid         PRIMARY KEY,
    order_number varchar(40)  NOT NULL REFERENCES shop_orders (number) ON DELETE CASCADE,
    item_id      uuid         NOT NULL REFERENCES shop_order_items (id) ON DELETE CASCADE,
    qty          integer      NOT NULL CHECK (qty >= 1),
    reason       varchar(500) NOT NULL,
    status       varchar(20)  NOT NULL DEFAULT 'REQUESTED'
                 CHECK (status IN ('REQUESTED', 'APPROVED', 'REJECTED', 'RECEIVED', 'REFUNDED')),
    created_at   timestamptz  NOT NULL DEFAULT now(),
    updated_at   timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX idx_shop_order_returns_order ON shop_order_returns (order_number);
CREATE INDEX idx_shop_order_returns_status ON shop_order_returns (status, created_at DESC);
