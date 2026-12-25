CREATE TABLE chat_sessions (
    id            UUID         PRIMARY KEY,
    user_id       UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    repository_id UUID         NOT NULL REFERENCES repositories (id) ON DELETE CASCADE,
    title         VARCHAR(200) NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL
);

CREATE INDEX idx_chat_sessions_user_repo ON chat_sessions (user_id, repository_id, created_at DESC);

CREATE TABLE chat_messages (
    id         UUID        PRIMARY KEY,
    session_id UUID        NOT NULL REFERENCES chat_sessions (id) ON DELETE CASCADE,
    role       VARCHAR(20) NOT NULL,
    content    TEXT        NOT NULL,
    citations  TEXT,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_chat_messages_session ON chat_messages (session_id, created_at);
