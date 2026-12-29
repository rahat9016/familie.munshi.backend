-- Care label catalog (Care Info + General Info) and languages added with "+".
CREATE SEQUENCE care_label_code_seq START WITH 1;
CREATE SEQUENCE care_general_info_code_seq START WITH 1;

CREATE TABLE care_labels
(
    id           UUID PRIMARY KEY,
    code         VARCHAR(20)   NOT NULL UNIQUE,
    name         VARCHAR(200)  NOT NULL,
    care_type    VARCHAR(40)   NOT NULL CHECK (care_type IN ('Wash', 'Bleach', 'Dry', 'Iron', 'Dry Clean', 'Wash Text',
                                                             'Dry Text', 'Iron Text', 'Dry Clean Text', 'Special Care Label')),
    purpose      VARCHAR(10)   NOT NULL CHECK (purpose IN ('Text', 'Icon')),
    symbol       VARCHAR(50)   NOT NULL DEFAULT '',
    german       VARCHAR(2000) NOT NULL DEFAULT '',
    english      VARCHAR(2000) NOT NULL DEFAULT '',
    languages    JSONB         NOT NULL DEFAULT '[]'::jsonb,
    translations JSONB         NOT NULL DEFAULT '{}'::jsonb,
    image_key    VARCHAR(500),
    active       BOOLEAN       NOT NULL DEFAULT TRUE,
    position     INT           NOT NULL DEFAULT 0,
    created_at   TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ   NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uq_care_labels_type_name ON care_labels (care_type, lower(name));
CREATE INDEX idx_care_labels_position ON care_labels (position);

CREATE TABLE care_general_infos
(
    id         UUID PRIMARY KEY,
    code       VARCHAR(20)  NOT NULL UNIQUE,
    name       VARCHAR(200) NOT NULL,
    info_type  VARCHAR(100) NOT NULL DEFAULT '',
    purpose    VARCHAR(10)  NOT NULL CHECK (purpose IN ('Text', 'Icon')),
    position   INT          NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uq_care_general_infos_name ON care_general_infos (lower(name));
CREATE INDEX idx_care_general_infos_position ON care_general_infos (position);

CREATE TABLE care_languages
(
    id         UUID PRIMARY KEY,
    name       VARCHAR(60) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uq_care_languages_name ON care_languages (lower(name));
