-- Product page views per launched style (Town Hall "Number of Viewers").
-- One counter row per style; the shop page adds one view per visit.
CREATE TABLE published_style_views (
    style_number varchar(20) PRIMARY KEY REFERENCES styles (style_number) ON DELETE CASCADE,
    views        bigint      NOT NULL DEFAULT 0 CHECK (views >= 0),
    updated_at   timestamptz NOT NULL DEFAULT now()
);
