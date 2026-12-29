-- Colorway grid: user-dragged row order (comments use the generic cell_comments table).
ALTER TABLE colorways ADD COLUMN position integer NOT NULL DEFAULT 0;

-- Keep the current newest-first order.
UPDATE colorways c
SET position = o.rn
FROM (SELECT id, row_number() OVER (ORDER BY created_at DESC, id) AS rn FROM colorways) o
WHERE c.id = o.id;

CREATE INDEX idx_colorways_position ON colorways (position, created_at DESC);
