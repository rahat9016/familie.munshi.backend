-- Module data that earlier app versions kept only in a browser (IndexedDB),
-- uploaded as-is so nothing is lost. The file itself is in private storage.
CREATE TABLE browser_data_backups (
    id          uuid         PRIMARY KEY,
    module      varchar(60)  NOT NULL,
    storage_key varchar(300) NOT NULL,
    filename    varchar(300) NOT NULL,
    size_bytes  bigint       NOT NULL CHECK (size_bytes >= 0),
    uploaded_by uuid         REFERENCES users (id) ON DELETE SET NULL,
    created_at  timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX idx_browser_data_backups_created ON browser_data_backups (created_at DESC);

CREATE TABLE browser_data_backup_files (
    backup_id  uuid         PRIMARY KEY REFERENCES browser_data_backups (id) ON DELETE CASCADE,
    object_key varchar(500) NOT NULL
);
