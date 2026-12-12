
ALTER TABLE audit_event
ADD COLUMN IF NOT EXISTS idempotency_key VARCHAR(100);

ALTER TABLE audit_event
ADD COLUMN IF NOT EXISTS idempotency_fingerprint VARCHAR(64);

ALTER TABLE audit_event
ADD COLUMN IF NOT EXISTS payload_integrity VARCHAR(64);

CREATE UNIQUE INDEX IF NOT EXISTS idx_audit_idempotency
ON audit_event(idempotency_key);
