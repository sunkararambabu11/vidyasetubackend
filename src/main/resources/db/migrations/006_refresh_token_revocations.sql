CREATE TABLE IF NOT EXISTS refresh_token_revocations (
    token_hash TEXT PRIMARY KEY NOT NULL,
    expires_at INTEGER NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_refresh_token_revocations_expires_at
    ON refresh_token_revocations (expires_at);
