
CREATE TABLE IF NOT EXISTS chain_state (
    id INT PRIMARY KEY,
    last_sequence BIGINT NOT NULL,
    last_hash VARCHAR(64) NOT NULL
);

-- Create the initial chain state only if it does not already exist.
INSERT INTO chain_state (id, last_sequence, last_hash)
SELECT 1, 0, 'GENESIS'
WHERE NOT EXISTS (
    SELECT 1 FROM chain_state WHERE id = 1
);

CREATE TABLE IF NOT EXISTS audit_event (
    sequence_no BIGINT PRIMARY KEY,
    event_id VARCHAR(36) NOT NULL UNIQUE,
    event_type VARCHAR(120) NOT NULL,
    actor_id VARCHAR(200) NOT NULL,
    resource_type VARCHAR(120) NOT NULL,
    resource_id VARCHAR(200) NOT NULL,
    payload_json CLOB NOT NULL,
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL,
    previous_hash VARCHAR(64) NOT NULL,
    record_hash VARCHAR(64) NOT NULL,
    payload_commitment VARCHAR(64),
    archived BOOLEAN NOT NULL DEFAULT FALSE,
    idempotency_key VARCHAR(100),
    idempotency_fingerprint VARCHAR(64)

);

-- Add the column to an existing database if it is missing.
ALTER TABLE audit_event
ADD COLUMN IF NOT EXISTS idempotency_key VARCHAR(100);

-- Prevent duplicate idempotency keys.
CREATE UNIQUE INDEX IF NOT EXISTS idx_audit_idempotency
ON audit_event(idempotency_key);

-- Add the request fingerprint column if missing
ALTER TABLE audit_event
ADD COLUMN IF NOT EXISTS idempotency_fingerprint VARCHAR(64);

CREATE INDEX IF NOT EXISTS idx_audit_actor
    ON audit_event(actor_id);

CREATE INDEX IF NOT EXISTS idx_audit_resource
    ON audit_event(resource_type, resource_id);

CREATE INDEX IF NOT EXISTS idx_audit_type_time
    ON audit_event(event_type, occurred_at);
