# Scenario B — Retention, Redaction, and Export

## 1. Scope and implementation status

Scenario B covers audit-record retention, payload redaction, and filtered exports while preserving the integrity of the global audit hash chain.

The current implementation provides a working prototype of these capabilities. It does not implement production-grade immutable archive storage, cryptographic key destruction, or independently signed export checkpoints.

## 2. Retention

### Implementation

- Expired audit records are identified using the configured retention period.
- The retention operation marks eligible records with `archived = TRUE`.
- Archived records are excluded from normal audit queries.
- Archived records are retained in the database and included in full-chain verification.
- Records are not physically deleted, so the existing hash chain remains available for verification.

### Design considerations and limitations

The current implementation uses a database archive flag. It does not move encrypted event bodies to separate immutable storage or generate an integrity-protected archive manifest.

A production implementation should consider immutable archive storage, protected archive manifests, backup retention, and controlled restoration procedures.

## 3. Redaction

### Implementation

- Payload redaction is supported for selected top-level fields.
- The original payload is protected by an HMAC-SHA256 commitment using a configured secret.
- During redaction, selected payload values are replaced with `[REDACTED]`.
- The original payload commitment and record hash are retained.
- This allows the existing audit hash chain to remain valid after redaction.

### Design considerations and limitations

The current implementation preserves the original payload commitment rather than using per-record encryption keys.

It does not implement DEK destruction, key-replica deletion, or backup-level cryptographic erasure.

The HMAC secret must be configured securely. A party without the secret cannot independently verify that the original hidden payload matches its HMAC commitment.

A production implementation should consider per-record encryption keys, authorized key destruction, backup and key-replica handling, and a separate redaction audit event.

## 4. Filtered export

### Implementation

The project provides export endpoints for:
- A specific actor.
- A specific resource.

The export includes matching records and the preceding records required to reconstruct the global chain from `GENESIS` up to the last matching record.

The export contains chain metadata and hash information so that a recipient can recalculate and verify the included chain.

### Design considerations and limitations

The current implementation includes the preceding chain records rather than only the filtered records. This supports chain reconstruction but may disclose unrelated audit information.

Signed boundary checkpoints and Merkle inclusion proofs are not implemented.

A production export design should consider minimizing unrelated data while providing independently verifiable signed checkpoints or Merkle proofs.

## 5. Validation

The automated test suite covers:

- Archived records are excluded from normal queries.
- Archived records remain included in chain verification.
- Redaction does not break the hash chain.
- Actor and resource exports include chain metadata.

## 6. Summary

Scenario B is implemented as a working prototype covering retention, redaction, and filtered export while preserving the global hash chain.

The main production gaps are immutable external archive storage, cryptographic key destruction, backup and key-replica management, signed export checkpoints, and privacy-preserving independent verification.