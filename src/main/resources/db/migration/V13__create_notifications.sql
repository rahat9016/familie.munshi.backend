-- =====================================================================
-- V13: notifications
-- Audience of a row (super admins always see every row):
--   branch_id set     -> staff of that branch (holding required_permission, if any)
--   recipient_id set  -> that single user
--   neither           -> super admins only
-- Order notifications must always belong to a branch.
-- =====================================================================

CREATE TABLE notifications (
    id                   uuid                        NOT NULL,
    category             varchar(30)                 NOT NULL,
    type                 varchar(50)                 NOT NULL,
    branch_id            uuid,
    recipient_id         uuid,
    required_permission  varchar(255),
    title                varchar(200)                NOT NULL,
    body                 text,
    reference_id         uuid,
    created_at           timestamp(6) with time zone NOT NULL,
    CONSTRAINT notifications_pkey PRIMARY KEY (id),
    CONSTRAINT chk_notifications_single_audience
        CHECK (branch_id IS NULL OR recipient_id IS NULL),
    CONSTRAINT chk_notifications_order_has_branch
        CHECK (category <> 'ORDER' OR branch_id IS NOT NULL),
    CONSTRAINT fk_notifications_branch FOREIGN KEY (branch_id)
        REFERENCES branches (id) ON DELETE CASCADE,
    CONSTRAINT fk_notifications_recipient FOREIGN KEY (recipient_id)
        REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX idx_notifications_created_at ON notifications (created_at);
CREATE INDEX idx_notifications_branch_created_at ON notifications (branch_id, created_at);
CREATE INDEX idx_notifications_recipient_created_at ON notifications (recipient_id, created_at);

-- One row per user who has read a notification. No row = unread.
CREATE TABLE notification_reads (
    notification_id  uuid                        NOT NULL,
    user_id          uuid                        NOT NULL,
    read_at          timestamp(6) with time zone NOT NULL,
    CONSTRAINT notification_reads_pkey PRIMARY KEY (notification_id, user_id),
    CONSTRAINT fk_notification_reads_notification FOREIGN KEY (notification_id)
        REFERENCES notifications (id) ON DELETE CASCADE,
    CONSTRAINT fk_notification_reads_user FOREIGN KEY (user_id)
        REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX idx_notification_reads_user ON notification_reads (user_id);
