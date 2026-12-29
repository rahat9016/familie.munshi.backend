-- Styles (articles): the PLM core. Created fields are columns; the Properties
-- page values live in `properties` (merged key by key). Each workspace section
-- (samples, BOMs, spec sheets, SKUs, POs, ...) is one jsonb document per style,
-- saved whole with an optimistic version.

CREATE SEQUENCE style_number_seq START WITH 214001;

CREATE TABLE styles (
    id                   uuid PRIMARY KEY,
    style_number         varchar(20)  NOT NULL UNIQUE,
    style_type           varchar(40)  NOT NULL DEFAULT '',
    size_chart_template  varchar(200) NOT NULL DEFAULT '',
    delivery_month       varchar(20)  NOT NULL DEFAULT '',
    collection_type      varchar(60)  NOT NULL DEFAULT '',
    -- Route ids (season / department / style category); older demo slugs are allowed.
    season_id            varchar(80)  NOT NULL DEFAULT '',
    department_id        varchar(80)  NOT NULL DEFAULT '',
    category_id          varchar(80)  NOT NULL DEFAULT '',
    category_name        varchar(200) NOT NULL DEFAULT '',
    supplier_id          varchar(200) NOT NULL DEFAULT '',
    assigned_branch_id   varchar(80)  NOT NULL DEFAULT '',
    assigned_branch_name varchar(200) NOT NULL DEFAULT '',
    carry_over           boolean      NOT NULL DEFAULT false,
    auto_proto_sr        boolean      NOT NULL DEFAULT false,
    auto_sms_sr          boolean      NOT NULL DEFAULT false,
    auto_ffp_sr          boolean      NOT NULL DEFAULT false,
    classification       jsonb        NOT NULL DEFAULT '[]',
    copied_from          varchar(20)  NOT NULL DEFAULT '',
    promote_status       varchar(60)  NOT NULL DEFAULT 'Concept'
        CHECK (promote_status IN ('Concept', 'Tech Pack(TP) Published', 'Proto Ex', 'Proto Comment Published',
                                  'SMS Ex', 'Catalogue Published', 'Production Tech Pack(TP) Published',
                                  'Free For Production', 'Free For Branch', 'Box Ex', 'Free For Website',
                                  'Product Launched')),
    properties           jsonb        NOT NULL DEFAULT '{}',
    created_by           uuid,
    created_at           timestamptz  NOT NULL DEFAULT now(),
    updated_at           timestamptz  NOT NULL DEFAULT now()
);

CREATE INDEX idx_styles_route ON styles (season_id, department_id, category_id);
CREATE INDEX idx_styles_created_at ON styles (created_at DESC);

CREATE TABLE style_sections (
    id         uuid PRIMARY KEY,
    style_id   uuid        NOT NULL REFERENCES styles (id) ON DELETE CASCADE,
    section    varchar(40) NOT NULL
        CHECK (section IN ('samples', 'reviews', 'quotes', 'pos', 'supplierRequests', 'salesContract',
                           'inspections', 'issues', 'imageSheets', 'boms', 'specSheets', 'documents',
                           'styleSkus', 'sizeCharts', 'colorwayComments', 'colorwayOrder', 'canvases')),
    data       jsonb       NOT NULL,
    version    integer     NOT NULL DEFAULT 0,
    updated_by uuid,
    updated_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (style_id, section)
);

-- SKU lookup by Variant # Production / Sample / Style SKU (order lines, stock moves).
CREATE INDEX idx_style_sections_skus ON style_sections USING gin (data jsonb_path_ops) WHERE section = 'styleSkus';
