# Scenario A — Audit Event Creation, Querying, and Integrity Verification

## 1. Scope

Scenario A covers audit event creation, storage, querying, pagination, and tamper detection using a SHA-256 hash chain.

The prototype uses Java Spring Boot, Maven, and an H2 database.

## 2. Audit Event Creation

The service provides an endpoint to create audit events:

`POST /audit`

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

The service assigns a timestamp when the caller does not provide one.

Payloads are converted into canonical JSON before generating their HMAC-SHA256 commitments.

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
- Record-content hash validity.
- Integrity of the complete chain, including archived records.

If a stored record is modified, the verification operation can identify the affected sequence and report an integrity violation.

## 6. Validation

The project includes automated tests covering:

- Redaction without breaking the hash chain.
- Retention and archived-record handling.
- Verification of archived records.
- Actor-based and resource-based export metadata.

A separate manual tamper test is documented in the project README.

## 7. Design Considerations and Limitations

- The prototype uses a local H2 database.
- The global hash chain provides a straightforward ordering of records but serializes writes.
- A database administrator with sufficient privileges can still modify stored records.
- Independent immutable checkpoints and production-grade database access controls are not implemented.
- Secure HMAC secret management is required.
- Production deployment requires additional authentication, authorization, monitoring, and operational controls.

## 8. Summary

Scenario A provides a working audit logging prototype with event creation, filtering, pagination, SHA-256 hash-chain verification, and tamper detection.

The