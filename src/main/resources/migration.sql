ALTER TABLE audit_event
ADD COLUMN IF NOT EXISTS idempotency_key VARCHAR(100);

CREATE UNIQUE INDEX IF NOT EXISTS idx_audit_idempotency
ON audit_event(idempotency_key);
