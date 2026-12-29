-- The signed-in customer's bag, wishlist and trial room, so they follow the
-- account across browsers. One jsonb document per list; the client sends
-- the whole list.
CREATE TABLE customer_lists (
    user_id    uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    kind       varchar(20) NOT NULL CHECK (kind IN ('cart', 'wishlist', 'trial-room')),
    items      jsonb       NOT NULL DEFAULT '[]' CHECK (jsonb_typeof(items) = 'array'),
    updated_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, kind)
);
