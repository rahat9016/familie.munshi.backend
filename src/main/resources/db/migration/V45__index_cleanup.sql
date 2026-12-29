-- L1 + L2 (database audit 2026-12-29)
--
-- L1: each dropped index is a leading-column prefix of a UNIQUE index on the
--     same table (same btree ordering), so every query it served is served by
--     that index; it only cost write time and space.
--       idx_user_email               -> uk_user_email (email)
--       idx_branch_code              -> uk_branch_code (code)
--       idx_branch_name              -> uk_branch_name (name)
--       idx_categories_department_id -> uk_categories_department_name_lower (department_id, lower(name))
--       idx_cell_comments_owner      -> uk_cell_comments_cell (owner_type, owner_id, row_key, column_key)
--       idx_ubr_user_branch          -> uk_user_branch_role (user_id, branch_id, role_id)
-- L2: foreign keys whose referencing column had no leading index, so a parent
--     delete / FK check scanned the child table.
--
-- Tables are small today, so plain (transactional) CREATE INDEX is used. On a
-- large production table use CREATE INDEX CONCURRENTLY in its own migration
-- with Flyway executeInTransaction=false (see README "Database deployment").
--
-- L3 (boolean indexes) intentionally untouched: no pg_stat_user_indexes data
-- from production yet.

SET LOCAL lock_timeout = '5s';

DROP INDEX IF EXISTS idx_user_email;
DROP INDEX IF EXISTS idx_branch_code;
DROP INDEX IF EXISTS idx_branch_name;
DROP INDEX IF EXISTS idx_categories_department_id;
DROP INDEX IF EXISTS idx_cell_comments_owner;
DROP INDEX IF EXISTS idx_ubr_user_branch;

CREATE INDEX idx_role_permissions_permission ON role_permissions (permission_id);
CREATE INDEX idx_user_branch_roles_role ON user_branch_roles (role_id);
CREATE INDEX idx_chat_messages_sender ON chat_messages (sender_user_id) WHERE sender_user_id IS NOT NULL;
CREATE INDEX idx_shop_order_returns_item ON shop_order_returns (item_id);
CREATE INDEX idx_shop_orders_teamwear ON shop_orders (teamwear_order_number) WHERE teamwear_order_number IS NOT NULL;

-- Rollback:
--   DROP INDEX idx_role_permissions_permission, idx_user_branch_roles_role, idx_chat_messages_sender,
--       idx_shop_order_returns_item, idx_shop_orders_teamwear;
--   CREATE INDEX idx_user_email ON users (email);  CREATE INDEX idx_branch_code ON branches (code);
--   CREATE INDEX idx_branch_name ON branches (name);
--   CREATE INDEX idx_categories_department_id ON categories (department_id);
--   CREATE INDEX idx_cell_comments_owner ON cell_comments (owner_type, owner_id);
--   CREATE INDEX idx_ubr_user_branch ON user_branch_roles (user_id, branch_id);
