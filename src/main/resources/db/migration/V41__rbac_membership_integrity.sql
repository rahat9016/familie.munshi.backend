-- M2 + M5 (database audit 2026-12-29)
--
-- M2: a branch role assignment (user_branch_roles) must
--       * belong to a branch membership of the same user (user_branches), and
--       * use a role of that same branch.
--     PermissionAuthorizationService already requires the membership at
--     runtime; until now UserService.createUserWithRole did not create it.
--     Removing a membership now also removes the user's roles in that branch.
-- M5: role_permissions had only a UNIQUE constraint; it becomes the primary key
--     (same columns, same uniqueness).
--
-- Rows that break M2 are NOT fixed automatically: creating memberships would
-- grant branch access, deleting assignments would remove it. Decide per row.

SET LOCAL lock_timeout = '5s';

DO $$
DECLARE
    bad bigint;
BEGIN
    SELECT count(*) INTO bad FROM user_branch_roles u
    WHERE NOT EXISTS (SELECT 1 FROM user_branches m WHERE m.user_id = u.user_id AND m.branch_id = u.branch_id);
    IF bad > 0 THEN
        RAISE EXCEPTION 'V41: % branch role assignments have no branch membership. Inspect: SELECT u.id, u.user_id, u.branch_id, u.role_id FROM user_branch_roles u WHERE NOT EXISTS (SELECT 1 FROM user_branches m WHERE m.user_id = u.user_id AND m.branch_id = u.branch_id). Then either INSERT the membership into user_branches or DELETE the assignment.', bad;
    END IF;

    SELECT count(*) INTO bad FROM user_branch_roles u JOIN roles r ON r.id = u.role_id
    WHERE r.branch_id IS DISTINCT FROM u.branch_id;
    IF bad > 0 THEN
        RAISE EXCEPTION 'V41: % branch role assignments use a role of another branch (or a PLATFORM role). Inspect: SELECT u.id, u.branch_id, r.id, r.scope, r.branch_id FROM user_branch_roles u JOIN roles r ON r.id = u.role_id WHERE r.branch_id IS DISTINCT FROM u.branch_id', bad;
    END IF;
END $$;

-- uk_user_branch (user_id, branch_id) on user_branches is the FK target.
ALTER TABLE user_branch_roles
    ADD CONSTRAINT fk_user_branch_roles_membership
        FOREIGN KEY (user_id, branch_id) REFERENCES user_branches (user_id, branch_id)
        ON DELETE CASCADE NOT VALID;

ALTER TABLE roles ADD CONSTRAINT uq_roles_id_branch UNIQUE (id, branch_id);

-- Both columns are NOT NULL here, so the referenced role must have exactly this
-- branch; PLATFORM roles (branch_id NULL) can never match.
ALTER TABLE user_branch_roles
    ADD CONSTRAINT fk_user_branch_roles_role_branch
        FOREIGN KEY (role_id, branch_id) REFERENCES roles (id, branch_id) NOT VALID;

ALTER TABLE user_branch_roles VALIDATE CONSTRAINT fk_user_branch_roles_membership;
ALTER TABLE user_branch_roles VALIDATE CONSTRAINT fk_user_branch_roles_role_branch;

-- M5
ALTER TABLE role_permissions
    DROP CONSTRAINT uk_role_permission,
    ADD CONSTRAINT pk_role_permissions PRIMARY KEY (role_id, permission_id);

-- Rollback:
--   ALTER TABLE role_permissions DROP CONSTRAINT pk_role_permissions,
--       ADD CONSTRAINT uk_role_permission UNIQUE (role_id, permission_id);
--   ALTER TABLE user_branch_roles DROP CONSTRAINT fk_user_branch_roles_role_branch,
--       DROP CONSTRAINT fk_user_branch_roles_membership;
--   ALTER TABLE roles DROP CONSTRAINT uq_roles_id_branch;
