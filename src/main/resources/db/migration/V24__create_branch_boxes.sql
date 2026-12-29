-- Branch storage boxes, the style pieces in them and the stock ledger.
CREATE TABLE branch_boxes (
    id         uuid PRIMARY KEY,
    branch_id  uuid         NOT NULL REFERENCES branches (id) ON DELETE CASCADE,
    code       varchar(40)  NOT NULL,
    name       varchar(200) NOT NULL DEFAULT '',
    note       varchar(2000) NOT NULL DEFAULT '',
    created_by varchar(200) NOT NULL DEFAULT '',
    created_at timestamptz  NOT NULL DEFAULT now(),
    updated_at timestamptz  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_branch_boxes_code ON branch_boxes (branch_id, lower(code));

CREATE TABLE box_items (
    box_id       uuid        NOT NULL REFERENCES branch_boxes (id) ON DELETE CASCADE,
    style_number varchar(20) NOT NULL,
    colorway     varchar(60) NOT NULL,
    size         varchar(40) NOT NULL,
    qty          integer     NOT NULL CHECK (qty > 0),
    PRIMARY KEY (box_id, style_number, colorway, size)
);
CREATE INDEX idx_box_items_style ON box_items (style_number);

CREATE TABLE stock_moves (
    id           uuid PRIMARY KEY,
    box_id       uuid         NOT NULL REFERENCES branch_boxes (id) ON DELETE CASCADE,
    branch_id    uuid         NOT NULL,
    style_number varchar(20)  NOT NULL,
    colorway     varchar(60)  NOT NULL,
    size         varchar(40)  NOT NULL,
    qty          integer      NOT NULL CHECK (qty <> 0),
    reason       varchar(20)  NOT NULL CHECK (reason IN ('PUT_IN', 'RETURN', 'DELIVERY', 'TAKE_OUT')),
    reference    varchar(200) NOT NULL DEFAULT '',
    moved_by     varchar(200) NOT NULL DEFAULT '',
    moved_at     timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX idx_stock_moves_box ON stock_moves (box_id, moved_at);
CREATE INDEX idx_stock_moves_style ON stock_moves (style_number);
