CREATE TABLE users (
    id              UUID         PRIMARY KEY,
    github_id       BIGINT       NOT NULL UNIQUE,
    github_username VARCHAR(255) NOT NULL,
    display_name    VARCHAR(255) NOT NULL,
    avatar_url      VARCHAR(500),
    access_token    TEXT         NOT NULL,
    token_scopes    VARCHAR(500),
    created_at      TIMESTAMPTZ  NOT NULL
);
