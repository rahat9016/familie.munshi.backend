-- H6 + M1 (database audit 2026-12-29)
--
-- H6: shop_orders money columns were only checked for >= 0.  ShopOrderService
--     computes total = max(subtotal - discount + shipping_cost, 0), discount is
--     capped at the subtotal (CouponService.discountOf), the only payment method
--     offered is COD (ShopOrderService.PAYMENT_METHODS_AVAILABLE) and currency
--     is an ISO-4217 code (default EUR).
--     Adding a payment gateway = add it to PAYMENT_METHODS_AVAILABLE and extend
--     ck_shop_orders_payment_method in the same release.
-- M1: a return could reference an item of another order.

SET LOCAL lock_timeout = '5s';

DO $$
DECLARE
    bad bigint;
BEGIN
    SELECT count(*) INTO bad FROM shop_orders
    WHERE total <> GREATEST(subtotal - discount + shipping_cost, 0)
       OR discount > subtotal
       OR payment_method NOT IN ('COD')
       OR currency !~ '^[A-Z]{3}$';
    IF bad > 0 THEN
        RAISE EXCEPTION 'V40: % shop_orders rows have inconsistent money, payment method or currency. Inspect: SELECT number, subtotal, discount, shipping_cost, total, payment_method, currency FROM shop_orders WHERE total <> GREATEST(subtotal - discount + shipping_cost, 0) OR discount > subtotal OR payment_method NOT IN (''COD'') OR currency !~ ''^[A-Z]{3}$''', bad;
    END IF;

    SELECT count(*) INTO bad FROM shop_order_returns r
    WHERE NOT EXISTS (SELECT 1 FROM shop_order_items i WHERE i.id = r.item_id AND i.order_number = r.order_number);
    IF bad > 0 THEN
        RAISE EXCEPTION 'V40: % returns reference an item of another order. Inspect: SELECT r.id, r.order_number, i.order_number FROM shop_order_returns r JOIN shop_order_items i ON i.id = r.item_id WHERE i.order_number <> r.order_number', bad;
    END IF;
END $$;

ALTER TABLE shop_orders
    ADD CONSTRAINT ck_shop_orders_total
        CHECK (total = GREATEST(subtotal - discount + shipping_cost, 0)) NOT VALID,
    ADD CONSTRAINT ck_shop_orders_discount
        CHECK (discount <= subtotal) NOT VALID,
    ADD CONSTRAINT ck_shop_orders_payment_method
        CHECK (payment_method IN ('COD')) NOT VALID,
    ADD CONSTRAINT ck_shop_orders_currency
        CHECK (currency ~ '^[A-Z]{3}$') NOT VALID;

ALTER TABLE shop_orders VALIDATE CONSTRAINT ck_shop_orders_total;
ALTER TABLE shop_orders VALIDATE CONSTRAINT ck_shop_orders_discount;
ALTER TABLE shop_orders VALIDATE CONSTRAINT ck_shop_orders_payment_method;
ALTER TABLE shop_orders VALIDATE CONSTRAINT ck_shop_orders_currency;

-- M1: the returned item must belong to the return's order.
ALTER TABLE shop_order_items
    ADD CONSTRAINT uq_shop_order_items_order_item UNIQUE (order_number, id);

ALTER TABLE shop_order_returns
    ADD CONSTRAINT fk_shop_order_returns_order_item
        FOREIGN KEY (order_number, item_id) REFERENCES shop_order_items (order_number, id)
        ON DELETE CASCADE NOT VALID;
ALTER TABLE shop_order_returns VALIDATE CONSTRAINT fk_shop_order_returns_order_item;

-- Rollback:
--   ALTER TABLE shop_order_returns DROP CONSTRAINT fk_shop_order_returns_order_item;
--   ALTER TABLE shop_order_items DROP CONSTRAINT uq_shop_order_items_order_item;
--   ALTER TABLE shop_orders DROP CONSTRAINT ck_shop_orders_total, DROP CONSTRAINT ck_shop_orders_discount,
--       DROP CONSTRAINT ck_shop_orders_payment_method, DROP CONSTRAINT ck_shop_orders_currency;
