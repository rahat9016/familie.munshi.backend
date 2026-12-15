-- Guests can start a chat without giving a name or email.
-- A missing name is stored as 'Guest'.
ALTER TABLE chat_conversations ALTER COLUMN email DROP NOT NULL;
