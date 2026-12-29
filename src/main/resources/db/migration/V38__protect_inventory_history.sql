-- H2 + H3 (database audit 2026-12-29)
--
-- H2: deleting a branch cascaded to its boxes and the whole stock ledger, and
--     deleting an (empty) box removed its stock_moves history.
-- H3: stock_moves.branch_id had no FK and could disagree with the box's branch.
--
-- After this migration:
--   * a branch that still has boxes cannot be deleted (RESTRICT);
--   * deleting an empty box keeps its ledger: stock_moves.box_id becomes NULL,
--     box_code keeps the box code it had when the move was booked;
--   * every move references an existing branch, and while its box exists the
--     move's branch must equal the box's branch (composite FK).
--
-- Recovery: see the rollback block at the end of this file.

SET LOCAL lock_timeout = '5s';

-- Preflight: refuse to change anything when existing data is inconsistent.
DO $$
DECLARE
    bad bigint;
BEGIN
    SELECT count(*) INTO bad
    FROM stock_moves m JOIN branch_boxes b ON b.id = m.box_id
    WHERE m.branch_id <> b.branch_id;
    IF bad > 0 THEN
        RAISE EXCEPTION 'V38: % stock_moves rows record another branch than their box. Inspect: SELECT m.id, m.branch_id, b.branch_id FROM stock_moves m JOIN branch_boxes b ON b.id = m.box_id WHERE m.branch_id <> b.branch_id', bad;
    END IF;

    SELECT count(*) INTO bad
    FROM stock_moves m
    WHERE NOT EXISTS (SELECT 1 FROM branches x WHERE x.id = m.branch_id);
    IF bad > 0 THEN
        RAISE EXCEPTION 'V38: % stock_moves rows point at a branch that does not exist', bad;
    END IF;
END $$;

-- Box code snapshot so history still names the box after the box is deleted.
ALTER TABLE stock_moves ADD COLUMN box_code varchar(40) NOT NULL DEFAULT '';
UPDATE stock_moves m SET box_code = b.code FROM branch_boxes b WHERE b.id = m.box_id;

-- Branch delete must never remove boxes (or, through them, the ledger).
ALTER TABLE branch_boxes
    DROP CONSTRAINT branch_boxes_branch_id_fkey,
    ADD CONSTRAINT fk_branch_boxes_branch
        FOREIGN KEY (branch_id) REFERENCES branches (id) ON DELETE RESTRICT;

-- Target for the composite FK below.
ALTER TABLE branch_boxes ADD CONSTRAINT uq_branch_boxes_id_branch UNIQUE (id, branch_id);

ALTER TABLE stock_moves ALTER COLUMN box_id DROP NOT NULL;
ALTER TABLE stock_moves DROP CONSTRAINT stock_moves_box_id_fkey;

ALTER TABLE stock_moves
    ADD CONSTRAINT fk_stock_moves_branch
        FOREIGN KEY (branch_id) REFERENCES branches (id) ON DELETE RESTRICT NOT VALID;

-- ON DELETE SET NULL (box_id) only clears box_id; branch_id stays (PostgreSQL 15+).
ALTER TABLE stock_moves
    ADD CONSTRAINT fk_stock_moves_box_branch
        FOREIGN KEY (box_id, branch_id) REFERENCES branch_boxes (id, branch_id)
        ON DELETE SET NULL (box_id) NOT VALID;

ALTER TABLE stock_moves VALIDATE CONSTRAINT fk_stock_moves_branch;
ALTER TABLE stock_moves VALIDATE CONSTRAINT fk_stock_moves_box_branch;

-- Rollback (manual, only if needed; moves of deleted boxes must be removed or
-- re-pointed first because box_id becomes NOT NULL again):
--   ALTER TABLE stock_moves DROP CONSTRAINT fk_stock_moves_box_branch, DROP CONSTRAINT fk_stock_moves_branch;
--   DELETE FROM stock_moves WHERE box_id IS NULL;           -- loses detached history
--   ALTER TABLE stock_moves ALTER COLUMN box_id SET NOT NULL,
--       ADD CONSTRAINT stock_moves_box_id_fkey FOREIGN KEY (box_id) REFERENCES branch_boxes (id) ON DELETE CASCADE;
--   ALTER TABLE stock_moves DROP COLUMN box_code;
--   ALTER TABLE branch_boxes DROP CONSTRAINT uq_branch_boxes_id_branch, DROP CONSTRAINT fk_branch_boxes_branch,
--       ADD CONSTRAINT branch_boxes_branch_id_fkey FOREIGN KEY (branch_id) REFERENCES branches (id) ON DELETE CASCADE;
--   DELETE FROM flyway_schema_history WHERE version = '38';
