-- H4 + H5 (database audit 2026-12-29)
--
-- H4: product_classifications.code was unique only by an application check
--     (existsByCodeIgnoreCase), so two concurrent creates could store the same code.
-- H5: roles had no unique name and no rule tying scope to branch_id.
--     App rules (RoleService, BranchAdminProvisioner, SuperAdminBootstrapService):
--       PLATFORM role -> branch_id IS NULL, name unique per scope (case-insensitive)
--       BRANCH role   -> branch_id IS NOT NULL, name unique within its branch
--
-- Duplicates are NOT merged automatically: the migration stops and lists them,
-- because merging roles or classifications is a business decision.

SET LOCAL lock_timeout = '5s';

DO $$
DECLARE
    bad bigint;
BEGIN
    SELECT count(*) INTO bad FROM (
        SELECT lower(code) FROM product_classifications GROUP BY 1 HAVING count(*) > 1
    ) d;
    IF bad > 0 THEN
        RAISE EXCEPTION 'V39: % product classification codes are duplicated (case-insensitive). Inspect: SELECT lower(code), array_agg(id) FROM product_classifications GROUP BY 1 HAVING count(*) > 1', bad;
    END IF;

    SELECT count(*) INTO bad FROM roles
    WHERE NOT ((scope = 'PLATFORM' AND branch_id IS NULL) OR (scope = 'BRANCH' AND branch_id IS NOT NULL));
    IF bad > 0 THEN
        RAISE EXCEPTION 'V39: % roles break the scope/branch rule. Inspect: SELECT id, name, scope, branch_id FROM roles WHERE NOT ((scope = ''PLATFORM'' AND branch_id IS NULL) OR (scope = ''BRANCH'' AND branch_id IS NOT NULL))', bad;
    END IF;

    SELECT count(*) INTO bad FROM (
        SELECT 1 FROM roles GROUP BY scope, branch_id, lower(name) HAVING count(*) > 1
    ) d;
    IF bad > 0 THEN
        RAISE EXCEPTION 'V39: % role names are duplicated within one scope/branch. Inspect: SELECT scope, branch_id, lower(name), array_agg(id) FROM roles GROUP BY 1, 2, 3 HAVING count(*) > 1', bad;
    END IF;
END $$;

CREATE UNIQUE INDEX uq_product_classifications_code_lower
    ON product_classifications (lower(code));

-- NULLS NOT DISTINCT: all PLATFORM roles (branch_id NULL) share one namespace.
CREATE UNIQUE INDEX uq_roles_scope_branch_name
    ON roles (scope, branch_id, lower(name)) NULLS NOT DISTINCT;

ALTER TABLE roles
    ADD CONSTRAINT ck_roles_scope_branch CHECK (
        (scope = 'PLATFORM' AND branch_id IS NULL)
        OR (scope = 'BRANCH' AND branch_id IS NOT NULL)
    );

-- Rollback:
--   DROP INDEX uq_product_classifications_code_lower, uq_roles_scope_branch_name;
--   ALTER TABLE roles DROP CONSTRAINT ck_roles_scope_branch;
