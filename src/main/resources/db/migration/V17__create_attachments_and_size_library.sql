-- Generic file attachments (size chart template documents, style documents, …).
-- Owner rows live in other tables; owner_type names which one (see CellCommentOwnerType).
CREATE TABLE attachments
(
    id           UUID PRIMARY KEY,
    owner_type   VARCHAR(50)  NOT NULL,
    owner_id     UUID         NOT NULL,
    file_key     VARCHAR(500) NOT NULL,
    file_name    VARCHAR(255) NOT NULL,
    content_type VARCHAR(150) NOT NULL,
    size_bytes   BIGINT       NOT NULL CHECK (size_bytes >= 0),
    version      INT          NOT NULL DEFAULT 1 CHECK (version >= 1),
    description  VARCHAR(2000) NOT NULL DEFAULT '',
    position     INT          NOT NULL DEFAULT 0,
    added_by     VARCHAR(200),
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_attachments_owner ON attachments (owner_type, owner_id, position);

-- ── Size library ───────────────────────────────────────────────────────

CREATE TABLE sizes
(
    id             UUID PRIMARY KEY,
    name           VARCHAR(50) NOT NULL,
    dimension_type VARCHAR(10) NOT NULL CHECK (dimension_type IN ('Size', 'Length')),
    size_types     JSONB       NOT NULL DEFAULT '{}'::jsonb,
    price_tag      BOOLEAN     NOT NULL DEFAULT FALSE,
    position       INT         NOT NULL DEFAULT 0,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uq_sizes_dimension_name ON sizes (dimension_type, lower(name));
CREATE INDEX idx_sizes_position ON sizes (position);

CREATE TABLE size_ranges
(
    id             UUID PRIMARY KEY,
    name           VARCHAR(200) NOT NULL,
    image_key      VARCHAR(500),
    default_size   VARCHAR(50)  NOT NULL DEFAULT '',
    grading        BOOLEAN      NOT NULL DEFAULT FALSE,
    dimensional    SMALLINT CHECK (dimensional IN (1, 2, 3)),
    selection      JSONB        NOT NULL DEFAULT '{"Size":[],"Length":[]}'::jsonb,
    enabled_cells  JSONB        NOT NULL DEFAULT '[]'::jsonb,
    approved_sizes JSONB        NOT NULL DEFAULT '[]'::jsonb,
    approved_at    TIMESTAMPTZ,
    rows           JSONB        NOT NULL DEFAULT '[]'::jsonb,
    position       INT          NOT NULL DEFAULT 0,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uq_size_ranges_name ON size_ranges (lower(name));
CREATE INDEX idx_size_ranges_position ON size_ranges (position);

CREATE TABLE poms
(
    id          UUID PRIMARY KEY,
    code        VARCHAR(50)   NOT NULL,
    description VARCHAR(1000) NOT NULL DEFAULT '',
    image_key   VARCHAR(500),
    active      BOOLEAN       NOT NULL DEFAULT TRUE,
    position    INT           NOT NULL DEFAULT 0,
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ   NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uq_poms_code ON poms (lower(code));
CREATE INDEX idx_poms_position ON poms (position);

CREATE TABLE size_chart_templates
(
    id                   UUID PRIMARY KEY,
    name                 VARCHAR(200)  NOT NULL,
    category             VARCHAR(200)  NOT NULL DEFAULT '',
    fit                  VARCHAR(200)  NOT NULL DEFAULT '',
    division             VARCHAR(50)   NOT NULL DEFAULT '',
    image_key            VARCHAR(500),
    additional_image_key VARCHAR(500),
    gpr_description      VARCHAR(4000) NOT NULL DEFAULT '',
    gpr_history          VARCHAR(4000) NOT NULL DEFAULT '',
    size_range_id        UUID          NOT NULL REFERENCES size_ranges (id),
    status               VARCHAR(20)   NOT NULL DEFAULT 'Draft' CHECK (status IN ('Draft', 'In Review', 'Approved')),
    unit                 VARCHAR(10)   NOT NULL DEFAULT 'CM' CHECK (unit IN ('CM', 'INCH')),
    info                 JSONB         NOT NULL DEFAULT '{}'::jsonb,
    rows                 JSONB         NOT NULL DEFAULT '[]'::jsonb,
    position             INT           NOT NULL DEFAULT 0,
    created_at           TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ   NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uq_size_chart_templates_name ON size_chart_templates (lower(name));
CREATE INDEX idx_size_chart_templates_range ON size_chart_templates (size_range_id);
CREATE INDEX idx_size_chart_templates_position ON size_chart_templates (position);
