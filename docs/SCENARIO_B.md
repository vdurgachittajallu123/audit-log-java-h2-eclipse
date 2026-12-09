# Scenario B — scope and design

Retention is not implemented. Do not physically delete a row in the global chain. Archive the encrypted event body to immutable storage while retaining a minimal chain envelope and an integrity-protected archive manifest. Verification must include the retained commitments.

Redaction is not implemented. Recommended approach: encrypt each payload with a per-record data-encryption key (DEK), hash the immutable ciphertext and metadata, and destroy the DEK after an authorized redaction request. Append a separate redaction event. Account for backups and key replicas. Replacing payload values directly with `[REDACTED]` would invalidate the original hash.

Export endpoints exist, but filtered exports omit intervening chain records. For independent verification, add complete chain segments with signed boundary checkpoints or Merkle inclusion proofs anchored to signed checkpoints.
