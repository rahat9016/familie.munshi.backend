-- Website: "Product Launched" styles as the shop shows them, and Custom-Teamwear bulk orders.
CREATE TABLE published_styles (
    style_number varchar(20) PRIMARY KEY REFERENCES styles (style_number) ON DELETE CASCADE,
    data         jsonb       NOT NULL,
    published_at timestamptz NOT NULL DEFAULT now(),
    updated_at   timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_published_styles_published_at ON published_styles (published_at DESC);

CREATE TABLE teamwear_orders (
    number      varchar(40)  PRIMARY KEY,
    customer_id uuid,
    email       varchar(320) NOT NULL,
    status      varchar(20)  NOT NULL DEFAULT 'PLACED' CHECK (status IN ('PLACED', 'CANCELLED')),
    target_date varchar(10)  NOT NULL DEFAULT '',
    customer    jsonb        NOT NULL,
    lines       jsonb        NOT NULL,
    created_at  timestamptz  NOT NULL DEFAULT now(),
    updated_at  timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX idx_teamwear_orders_customer ON teamwear_orders (customer_id, created_at DESC);
CREATE INDEX idx_teamwear_orders_email ON teamwear_orders (lower(email));
