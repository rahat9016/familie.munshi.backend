-- Style → Colorways: which library colorways a style uses, in the style's own order.
CREATE TABLE style_colorways (
    style_id    uuid        NOT NULL REFERENCES styles (id) ON DELETE CASCADE,
    colorway_id uuid        NOT NULL REFERENCES colorways (id) ON DELETE CASCADE,
    position    integer     NOT NULL DEFAULT 0,
    created_at  timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (style_id, colorway_id)
);
CREATE INDEX idx_style_colorways_colorway ON style_colorways (colorway_id);
