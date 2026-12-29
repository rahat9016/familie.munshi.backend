-- Style canvas "My Uploads": each user's own recently uploaded pictures (keys from /plm-images).
CREATE TABLE canvas_uploads (
    id         uuid         PRIMARY KEY,
    user_id    uuid         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    image_key  varchar(500) NOT NULL,
    created_at timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX idx_canvas_uploads_user ON canvas_uploads (user_id, created_at DESC);
