-- M3 (database audit 2026-12-29)
--
-- teamwear_orders.target_date was varchar(10) with '' meaning "no date"; it
-- becomes a real DATE (NULL = no date). The API keeps sending / returning the
-- same "yyyy-MM-dd" or "" string (TeamwearOrderService maps it).
-- teamwear_orders.customer_id gets the FK to users that shop_orders already
-- has (ON DELETE SET NULL: the order stays when the customer account goes).
--
-- Business-safe backfill: customer ids that no longer exist are set to NULL,
-- exactly what ON DELETE SET NULL would have done. Invalid date text stops the
-- migration instead of being guessed.

SET LOCAL lock_timeout = '5s';

DO $$
DECLARE
    r   record;
    bad bigint := 0;
BEGIN
    FOR r IN SELECT number, target_date FROM teamwear_orders WHERE target_date <> '' LOOP
        BEGIN
            IF r.target_date !~ '^\d{4}-\d{2}-\d{2}$' OR to_char(r.target_date::date, 'YYYY-MM-DD') <> r.target_date THEN
                bad := bad + 1;
            END IF;
        EXCEPTION WHEN others THEN
            bad := bad + 1;
        END;
    END LOOP;
    IF bad > 0 THEN
        RAISE EXCEPTION 'V42: % teamwear_orders.target_date values are not valid yyyy-MM-dd dates. Inspect: SELECT number, target_date FROM teamwear_orders WHERE target_date <> ''''', bad;
    END IF;
END $$;

UPDATE teamwear_orders o SET customer_id = NULL
WHERE customer_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM users u WHERE u.id = o.customer_id);

ALTER TABLE teamwear_orders
    ALTER COLUMN target_date DROP DEFAULT,
    ALTER COLUMN target_date DROP NOT NULL,
    ALTER COLUMN target_date TYPE date USING NULLIF(target_date, '')::date;

ALTER TABLE teamwear_orders
    ADD CONSTRAINT fk_teamwear_orders_customer
        FOREIGN KEY (customer_id) REFERENCES users (id) ON DELETE SET NULL NOT VALID;
ALTER TABLE teamwear_orders VALIDATE CONSTRAINT fk_teamwear_orders_customer;

-- Rollback (customer ids nulled by the backfill cannot be restored):
--   ALTER TABLE teamwear_orders DROP CONSTRAINT fk_teamwear_orders_customer;
--   ALTER TABLE teamwear_orders ALTER COLUMN target_date TYPE varchar(10)
--       USING COALESCE(to_char(target_date, 'YYYY-MM-DD'), ''),
--       ALTER COLUMN target_date SET DEFAULT '', ALTER COLUMN target_date SET NOT NULL;
