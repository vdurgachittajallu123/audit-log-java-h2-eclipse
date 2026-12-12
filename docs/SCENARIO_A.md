# Scenario A — Audit Event Creation, Querying, and Integrity Verification

## 1. Scope

Scenario A covers audit event creation, storage, querying, pagination, and tamper detection using a SHA-256 hash chain.

The prototype uses Java 21, Spring Boot, Maven, Spring Security, and an H2 database.

## 2. Audit Event Creation

The service provides an endpoint to create audit events:

`POST /audit`

Event creation requires an `Idempotency-Key` request header.

Each audit event contains:

- Sequence number.
- Unique event ID.
- Event type.
- Actor ID.
- Resource type.
- Resource ID.
- Event payload.
- Event timestamp.
- Previous record hash.
- Current record hash.
- Payload commitment.
- Payload integrity value.

The service assigns a timestamp when the caller does not provide one.

Payloads are converted into canonical JSON before generating their HMAC-SHA256 commitments.

The idempotency key prevents duplicate event creation when a client retries the same request. Reusing the same key with a different request returns a conflict.

## 3. Audit Event Querying

The service provides:

`GET /audit`

Supported filters include:

- Actor ID.
- Resource type.
- Resource ID.
- Event type.
- Start and end timestamps.

Pagination is supported using page and size parameters.

Archived records are excluded from normal audit queries.

## 4. Hash-Chain Design

Each audit record is linked to the previous record through a SHA-256 hash chain.

- The first record uses `GENESIS` as its previous hash.
- Each subsequent record references the previous record's hash.
- Record fields are length-prefixed before hashing.
- The record hash includes the previous hash, sequence number, event ID, event details, payload commitment, and timestamp.
- A chain-state database row maintains the latest sequence number and hash.
- The chain-state row is locked during insertion to serialize concurrent writers.

This design helps identify unauthorized changes to stored audit records.

## 5. Integrity Verification and Tamper Detection

The service provides:

`GET /audit/verify`

The verification operation checks:

- Sequence continuity.
- Previous-hash consistency.
- Current stored payload integrity using HMAC-SHA256.
- Record-content hash validity.
- Final chain-state consistency.
- Integrity of the complete chain, including archived records.

The original payload commitment remains unchanged during redaction. The separate payload integrity value tracks the currently stored payload.

If a stored record or payload is modified, the verification operation can identify the affected sequence and report an integrity violation.

## 6. Validation

The project includes automated tests covering:

- Redaction without breaking the hash chain.
- Retention and archived-record handling.
- Verification of archived records.
- Actor-based and resource-based export metadata.
- Pagination validation.
- Tampered record detection.
- Tampered payload detection.
- Tampered chain-state detection.
- Idempotency behavior.
- Account-access reporting.

A separate manual tamper test is documented in the project README.

## 7. Design Considerations and Limitations

- The prototype uses a local H2 database.
- The global hash chain provides a straightforward ordering of records but serializes writes.
- A database administrator with sufficient privileges can still modify stored records.
- Independent immutable checkpoints and production-grade database access controls are not implemented.
- Secure HMAC secret management is required.
- Production deployment requires additional authentication, authorization, monitoring, and operational controls.

## 8. Summary

Scenario A provides an audit logging prototype with event creation, idempotency protection, filtering, pagination, SHA-256 hash-chain verification, payload-integrity verification, and tamper detection.