-- V4: fan chat. Blocked messages are kept (status BLOCKED) for review but never broadcast or listed.
CREATE TABLE chat_messages (
    id         bigserial   PRIMARY KEY,
    match_id   text        NOT NULL REFERENCES matches (id),
    user_id    bigint      NOT NULL REFERENCES users (id),
    text       text        NOT NULL,
    status     text        NOT NULL CHECK (status IN ('VISIBLE', 'BLOCKED')),
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX idx_chat_match_recent ON chat_messages (match_id, id DESC);
