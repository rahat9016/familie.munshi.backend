-- Files the PLM screens address by a client-made id (full-size images, videos,
-- generated PDFs, style document bytes, canvas pictures). The JSON documents
-- (style sections, properties) keep only the id.
CREATE TABLE plm_files (
    id           varchar(120) PRIMARY KEY CHECK (id ~ '^[A-Za-z0-9_.:-]{1,120}$'),
    file_key     varchar(500) NOT NULL,
    content_type varchar(150) NOT NULL DEFAULT 'application/octet-stream',
    size_bytes   bigint       NOT NULL CHECK (size_bytes >= 0),
    created_by   uuid,
    created_at   timestamptz  NOT NULL DEFAULT now(),
    updated_at   timestamptz  NOT NULL DEFAULT now()
);
