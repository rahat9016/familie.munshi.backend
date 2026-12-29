-- =====================================================================
-- V16: suppliers (factories), supplier bank accounts, supplier documents,
--      and generic grid cell comments (reused by every PLM grid).
-- code: 7-digit supplier ID from supplier_code_seq (5000001, 5000002, ...).
-- position: manual row order of the supplier grid (ascending).
-- bank account numbers / IBAN are AES-GCM encrypted by the application.
-- =====================================================================

CREATE SEQUENCE IF NOT EXISTS supplier_code_seq START WITH 5000001 INCREMENT BY 1;

CREATE TABLE IF NOT EXISTS suppliers (
    id                    uuid                        NOT NULL,
    code                  varchar(20)                 NOT NULL,
    name                  varchar(200)                NOT NULL,
    email                 varchar(255),
    contact_number        varchar(50),
    address               varchar(1000),
    address1              varchar(1000),
    state                 varchar(20)                 NOT NULL DEFAULT 'PENDING',
    country               varchar(100),
    port_of_origin        varchar(200),
    type_of_product       varchar(500),
    business_partner_type varchar(50),
    has_plm_access        boolean                     NOT NULL DEFAULT false,
    is_agent              boolean                     NOT NULL DEFAULT false,
    is_supplier           boolean                     NOT NULL DEFAULT true,
    compliant             boolean                     NOT NULL DEFAULT false,
    branch                varchar(200),
    currency              varchar(100),
    commission            numeric(5, 2)               NOT NULL DEFAULT 0,
    min_order_quantity    integer                     NOT NULL DEFAULT 0,
    min_order_surcharge   numeric(12, 2)              NOT NULL DEFAULT 0,
    payment_terms         varchar(100),
    volume_capacity       integer                     NOT NULL DEFAULT 0,
    lead_time             varchar(100),
    initial_moq           integer                     NOT NULL DEFAULT 0,
    reorder_moq           integer                     NOT NULL DEFAULT 0,
    position              integer                     NOT NULL DEFAULT 0,
    created_by            uuid,
    created_by_name       varchar(200),
    created_at            timestamp(6) with time zone NOT NULL,
    updated_at            timestamp(6) with time zone NOT NULL,
    CONSTRAINT suppliers_pkey PRIMARY KEY (id),
    CONSTRAINT uk_suppliers_code UNIQUE (code),
    CONSTRAINT ck_suppliers_state CHECK (state IN ('APPROVED', 'PENDING', 'INACTIVE')),
    CONSTRAINT ck_suppliers_commission CHECK (commission >= 0 AND commission <= 100),
    CONSTRAINT ck_suppliers_non_negative CHECK (
        min_order_quantity >= 0 AND min_order_surcharge >= 0 AND volume_capacity >= 0
        AND initial_moq >= 0 AND reorder_moq >= 0)
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_suppliers_name_lower ON suppliers (LOWER(name));
CREATE INDEX IF NOT EXISTS idx_suppliers_position ON suppliers (position);
CREATE INDEX IF NOT EXISTS idx_suppliers_state ON suppliers (state);

CREATE TABLE IF NOT EXISTS supplier_bank_accounts (
    supplier_id        uuid                        NOT NULL,
    account_holder     varchar(200),
    account_number_enc varchar(512),
    bank_number        varchar(100),
    bank_name          varchar(200),
    iban_enc           varchar(512),
    swift              varchar(50),
    saved_at           timestamp(6) with time zone,
    saved_by           varchar(200),
    CONSTRAINT supplier_bank_accounts_pkey PRIMARY KEY (supplier_id),
    CONSTRAINT fk_supplier_bank_accounts_supplier FOREIGN KEY (supplier_id)
        REFERENCES suppliers (id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS supplier_documents (
    id           uuid                        NOT NULL,
    supplier_id  uuid                        NOT NULL,
    file_key     varchar(500)                NOT NULL,
    file_name    varchar(255)                NOT NULL,
    content_type varchar(150)                NOT NULL,
    size_bytes   bigint                      NOT NULL,
    position     integer                     NOT NULL DEFAULT 0,
    added_by     varchar(200),
    created_at   timestamp(6) with time zone NOT NULL,
    updated_at   timestamp(6) with time zone NOT NULL,
    CONSTRAINT supplier_documents_pkey PRIMARY KEY (id),
    CONSTRAINT fk_supplier_documents_supplier FOREIGN KEY (supplier_id)
        REFERENCES suppliers (id) ON DELETE CASCADE,
    CONSTRAINT ck_supplier_documents_size CHECK (size_bytes >= 0)
);

CREATE INDEX IF NOT EXISTS idx_supplier_documents_supplier ON supplier_documents (supplier_id, position);

-- Generic cell comments: one row per (owner, sub-row, column).
-- owner_type is validated by the application (CellCommentOwnerType).
CREATE TABLE IF NOT EXISTS cell_comments (
    id          uuid                        NOT NULL,
    owner_type  varchar(50)                 NOT NULL,
    owner_id    uuid                        NOT NULL,
    row_key     varchar(100)                NOT NULL DEFAULT '',
    column_key  varchar(100)                NOT NULL,
    html        text                        NOT NULL,
    color       varchar(7)                  NOT NULL,
    created_at  timestamp(6) with time zone NOT NULL,
    updated_at  timestamp(6) with time zone NOT NULL,
    CONSTRAINT cell_comments_pkey PRIMARY KEY (id),
    CONSTRAINT uk_cell_comments_cell UNIQUE (owner_type, owner_id, row_key, column_key),
    CONSTRAINT ck_cell_comments_color CHECK (color = '' OR color ~ '^#[0-9A-Fa-f]{6}$'),
    CONSTRAINT ck_cell_comments_html_length CHECK (length(html) <= 20000)
);

CREATE INDEX IF NOT EXISTS idx_cell_comments_owner ON cell_comments (owner_type, owner_id);
