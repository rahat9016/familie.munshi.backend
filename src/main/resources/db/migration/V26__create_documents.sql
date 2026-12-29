-- Document library (Product Development → Document): company and personnel
-- documents. File bytes are PLM files "document-file:<id>" / "document-image:<id>".
CREATE TABLE documents (
    id             uuid PRIMARY KEY,
    section        varchar(20)   NOT NULL CHECK (section IN ('company', 'personnel')),
    name           varchar(300)  NOT NULL,
    description    varchar(4000) NOT NULL DEFAULT '',
    document_type  varchar(60)   NOT NULL,
    person_name    varchar(200)  NOT NULL DEFAULT '',
    certificate_no varchar(60)   NOT NULL DEFAULT '',
    file           jsonb,
    image_key      varchar(500)  NOT NULL DEFAULT '',
    position       integer       NOT NULL DEFAULT 0,
    created_at     timestamptz   NOT NULL DEFAULT now(),
    updated_at     timestamptz   NOT NULL DEFAULT now(),
    CONSTRAINT ck_documents_type CHECK (
        (section = 'company' AND document_type IN ('General Training', 'Training for Supplier', 'Training for Branch',
                                                    'General', 'Company Certificate'))
        OR (section = 'personnel' AND document_type IN ('Training Certificate', 'Certificate of Completion',
                                                        'Certificate of Achievement', 'Certificate of Appreciation',
                                                        'Personal Document')))
);
CREATE INDEX idx_documents_section ON documents (section, position);
CREATE UNIQUE INDEX ux_documents_certificate_no ON documents (certificate_no) WHERE certificate_no <> '';
