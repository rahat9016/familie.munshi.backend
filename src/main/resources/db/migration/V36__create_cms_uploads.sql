-- Website pictures uploaded but maybe never saved into a banner, job or
-- design. A nightly job deletes the ones still unused after a day.
CREATE TABLE cms_uploads (
    image_key   varchar(300) PRIMARY KEY,
    uploaded_at timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX idx_cms_uploads_uploaded ON cms_uploads (uploaded_at);
