-- Development playbook: time schedules (milestone dates) and custom option lists.
CREATE TABLE time_schedules
(
    id              UUID PRIMARY KEY,
    name            VARCHAR(200)  NOT NULL,
    collection_type VARCHAR(40)   NOT NULL CHECK (collection_type IN ('Main Collection', 'NOOS', 'Capsule Collection', 'Pre Collection')),
    quarter         VARCHAR(2)    NOT NULL DEFAULT '' CHECK (quarter IN ('', 'Q1', 'Q2', 'Q3', 'Q4')),
    description     VARCHAR(2000) NOT NULL DEFAULT '',
    dates           JSONB         NOT NULL DEFAULT '{}'::jsonb,
    position        INT           NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ   NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uq_time_schedules_name ON time_schedules (lower(name));
CREATE INDEX idx_time_schedules_position ON time_schedules (position);

CREATE TABLE playbook_options
(
    id               UUID PRIMARY KEY,
    name             VARCHAR(200)  NOT NULL,
    type             VARCHAR(100)  NOT NULL,
    application_area VARCHAR(40)   NOT NULL CHECK (application_area IN ('Style', 'Material', 'Color Way', 'Size Chart Template',
                                                                        'Care Label Info', 'Supplier', 'General')),
    description      VARCHAR(2000) NOT NULL DEFAULT '',
    image_keys       JSONB         NOT NULL DEFAULT '[]'::jsonb,
    position         INT           NOT NULL DEFAULT 0,
    created_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ   NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uq_playbook_options_type_name ON playbook_options (lower(type), lower(name));
CREATE INDEX idx_playbook_options_position ON playbook_options (position);
