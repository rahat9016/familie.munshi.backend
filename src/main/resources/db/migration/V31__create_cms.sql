-- Website content managed in the admin panel.

-- Home page banner bands (Hero Management).
CREATE TABLE hero_banners (
    id          uuid         PRIMARY KEY,
    title       varchar(100) NOT NULL,
    description varchar(500) NOT NULL DEFAULT '',
    cta_label   varchar(60)  NOT NULL DEFAULT '',
    cta_href    varchar(500) NOT NULL DEFAULT '',
    image_key   varchar(500),
    bg_color    varchar(30)  NOT NULL DEFAULT '',
    text_color  varchar(30)  NOT NULL DEFAULT '',
    is_active   boolean      NOT NULL DEFAULT true,
    position    integer      NOT NULL DEFAULT 0,
    created_at  timestamptz  NOT NULL DEFAULT now(),
    updated_at  timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX idx_hero_banners_position ON hero_banners (position, created_at);

-- Media Gallery: uploaded pictures for reuse across the website.
CREATE TABLE media_items (
    id          uuid         PRIMARY KEY,
    name        varchar(255) NOT NULL,
    category    varchar(20)  NOT NULL DEFAULT 'other' CHECK (category IN ('product', 'category', 'other')),
    image_key   varchar(500) NOT NULL,
    size_bytes  bigint       NOT NULL DEFAULT 0,
    width       integer,
    height      integer,
    uploaded_by uuid         REFERENCES users (id) ON DELETE SET NULL,
    created_at  timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX idx_media_items_created ON media_items (created_at DESC);

-- Banner / Poster designer: saved designs (template + text layers as JSON).
CREATE TABLE banner_designs (
    id          uuid         PRIMARY KEY,
    name        varchar(200) NOT NULL,
    template_id varchar(100) NOT NULL DEFAULT '',
    data        jsonb        NOT NULL DEFAULT '{}'::jsonb,
    preview_key varchar(500),
    created_by  uuid         REFERENCES users (id) ON DELETE SET NULL,
    created_at  timestamptz  NOT NULL DEFAULT now(),
    updated_at  timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX idx_banner_designs_updated ON banner_designs (updated_at DESC);
