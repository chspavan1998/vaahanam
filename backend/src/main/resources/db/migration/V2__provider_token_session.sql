ALTER TABLE provider_token
    ADD COLUMN IF NOT EXISTS external_user_id VARCHAR(64),
    ADD COLUMN IF NOT EXISTS session_headers_enc TEXT;
