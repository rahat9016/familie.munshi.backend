-- M4 (database audit 2026-12-29)
--
-- cell_comments and attachments point at their owner with (owner_type, owner_id)
-- and therefore cannot have a foreign key. Remaining integrity rules:
--   * owner_type must be a CellCommentOwnerType value (this CHECK; the test
--     DatabaseIntegrityTest fails when the enum and this list drift apart);
--   * the owner must exist on create (PlmOwnerRegistry resolvers);
--   * every owner delete removes its comments and attachments
--     (CellCommentService / AttachmentService.deleteForOwners).
-- Adding a CellCommentOwnerType value = extend both CHECKs in a new migration.

SET LOCAL lock_timeout = '5s';

DO $$
DECLARE
    bad bigint;
BEGIN
    SELECT (SELECT count(*) FROM cell_comments WHERE owner_type NOT IN ('SUPPLIER', 'SUPPLIER_DOCUMENT', 'SIZE', 'SIZE_RANGE', 'POM', 'SIZE_CHART_TEMPLATE', 'CARE_LABEL', 'CARE_GENERAL_INFO', 'TIME_SCHEDULE', 'PLAYBOOK_OPTION', 'MATERIAL', 'MATERIAL_CLASS', 'MATERIAL_SUB_CLASS', 'COLORWAY', 'STYLE', 'DOCUMENT'))
         + (SELECT count(*) FROM attachments WHERE owner_type NOT IN ('SUPPLIER', 'SUPPLIER_DOCUMENT', 'SIZE', 'SIZE_RANGE', 'POM', 'SIZE_CHART_TEMPLATE', 'CARE_LABEL', 'CARE_GENERAL_INFO', 'TIME_SCHEDULE', 'PLAYBOOK_OPTION', 'MATERIAL', 'MATERIAL_CLASS', 'MATERIAL_SUB_CLASS', 'COLORWAY', 'STYLE', 'DOCUMENT')) INTO bad;
    IF bad > 0 THEN
        RAISE EXCEPTION 'V43: % comment/attachment rows have an unknown owner_type. Inspect: SELECT owner_type, count(*) FROM cell_comments GROUP BY 1; SELECT owner_type, count(*) FROM attachments GROUP BY 1', bad;
    END IF;
END $$;

ALTER TABLE cell_comments
    ADD CONSTRAINT ck_cell_comments_owner_type CHECK (owner_type IN (
        'SUPPLIER', 'SUPPLIER_DOCUMENT', 'SIZE', 'SIZE_RANGE', 'POM', 'SIZE_CHART_TEMPLATE', 'CARE_LABEL', 'CARE_GENERAL_INFO', 'TIME_SCHEDULE', 'PLAYBOOK_OPTION', 'MATERIAL', 'MATERIAL_CLASS', 'MATERIAL_SUB_CLASS', 'COLORWAY', 'STYLE', 'DOCUMENT')) NOT VALID;
ALTER TABLE cell_comments VALIDATE CONSTRAINT ck_cell_comments_owner_type;

ALTER TABLE attachments
    ADD CONSTRAINT ck_attachments_owner_type CHECK (owner_type IN (
        'SUPPLIER', 'SUPPLIER_DOCUMENT', 'SIZE', 'SIZE_RANGE', 'POM', 'SIZE_CHART_TEMPLATE', 'CARE_LABEL', 'CARE_GENERAL_INFO', 'TIME_SCHEDULE', 'PLAYBOOK_OPTION', 'MATERIAL', 'MATERIAL_CLASS', 'MATERIAL_SUB_CLASS', 'COLORWAY', 'STYLE', 'DOCUMENT')) NOT VALID;
ALTER TABLE attachments VALIDATE CONSTRAINT ck_attachments_owner_type;

-- Rollback:
--   ALTER TABLE cell_comments DROP CONSTRAINT ck_cell_comments_owner_type;
--   ALTER TABLE attachments DROP CONSTRAINT ck_attachments_owner_type;
