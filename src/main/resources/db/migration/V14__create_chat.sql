-- =====================================================================
-- V14: website chat between visitors (guest or logged in) and staff
-- Not tied to a branch: super admins and users whose platform role holds
-- CHAT_READ see every conversation.
-- A conversation belongs either to an account (user_id) or to a guest, who
-- proves ownership with a secret token. Only the token's hash is stored.
-- =====================================================================

CREATE TABLE chat_conversations (
    id                uuid                        NOT NULL,
    user_id           uuid,
    guest_token_hash  varchar(64),
    name              varchar(250)                NOT NULL,
    email             varchar(255)                NOT NULL,
    phone             varchar(20),
    ip_address        varchar(45)                 NOT NULL,
    user_agent        varchar(512),
    status            varchar(20)                 NOT NULL,
    last_sender       varchar(20)                 NOT NULL,
    last_message_at   timestamp(6) with time zone NOT NULL,
    created_at        timestamp(6) with time zone NOT NULL,
    CONSTRAINT chat_conversations_pkey PRIMARY KEY (id),
    CONSTRAINT uk_chat_conversations_guest_token UNIQUE (guest_token_hash),
    CONSTRAINT chk_chat_conversations_owner
        CHECK ((user_id IS NULL) <> (guest_token_hash IS NULL)),
    CONSTRAINT fk_chat_conversations_user FOREIGN KEY (user_id)
        REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX idx_chat_conversations_last ON chat_conversations (last_message_at);
CREATE INDEX idx_chat_conversations_user ON chat_conversations (user_id);
CREATE INDEX idx_chat_conversations_ip_created ON chat_conversations (ip_address, created_at);

CREATE TABLE chat_messages (
    id               uuid                        NOT NULL,
    conversation_id  uuid                        NOT NULL,
    sender_type      varchar(20)                 NOT NULL,
    sender_user_id   uuid,
    sender_name      varchar(250)                NOT NULL,
    body             text                        NOT NULL,
    created_at       timestamp(6) with time zone NOT NULL,
    CONSTRAINT chat_messages_pkey PRIMARY KEY (id),
    CONSTRAINT fk_chat_messages_conversation FOREIGN KEY (conversation_id)
        REFERENCES chat_conversations (id) ON DELETE CASCADE,
    CONSTRAINT fk_chat_messages_sender FOREIGN KEY (sender_user_id)
        REFERENCES users (id) ON DELETE SET NULL
);

CREATE INDEX idx_chat_messages_conversation_created ON chat_messages (conversation_id, created_at);

-- Super admins can only assign permissions they hold themselves, so an existing
-- super admin role needs these before it can give them to other platform roles.
INSERT INTO permissions (id, name, description, created_at, updated_at)
VALUES (gen_random_uuid(), 'CHAT_READ', 'View website chats', now(), now()),
       (gen_random_uuid(), 'CHAT_REPLY', 'Reply to and close website chats', now(), now())
ON CONFLICT (name) DO NOTHING;

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
CROSS JOIN permissions p
WHERE r.name = 'SYS_SUPER_ADMIN'
  AND r.scope = 'PLATFORM'
  AND r.is_system = true
  AND p.name IN ('CHAT_READ', 'CHAT_REPLY')
ON CONFLICT DO NOTHING;
