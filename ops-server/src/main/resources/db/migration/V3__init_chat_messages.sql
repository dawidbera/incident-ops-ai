CREATE TABLE chat_messages (
    id UUID PRIMARY KEY,
    session_id VARCHAR(255) NOT NULL,
    role VARCHAR(32) NOT NULL,
    content TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_chat_messages_session_created
    ON chat_messages (session_id, created_at);
