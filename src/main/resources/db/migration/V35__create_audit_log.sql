-- Who changed what in the admin: one row per signed-in write request
-- (POST / PUT / PATCH / DELETE). Request bodies are not stored.
CREATE TABLE audit_log (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    actor_id    uuid,
    actor_name  varchar(300) NOT NULL DEFAULT '',
    method      varchar(10)  NOT NULL,
    path        varchar(500) NOT NULL,
    -- First path segment below the API base, e.g. "styles", "shop-orders".
    resource    varchar(100) NOT NULL DEFAULT '',
    status      integer      NOT NULL,
    ip          varchar(64)  NOT NULL DEFAULT '',
    created_at  timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX idx_audit_log_created ON audit_log (created_at DESC, id DESC);
CREATE INDEX idx_audit_log_actor ON audit_log (actor_id, created_at DESC);
CREATE INDEX idx_audit_log_resource ON audit_log (resource, created_at DESC);
