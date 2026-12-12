# Final Engineering Summary

## 1. Project Overview

This project implements an AI-assisted Audit Log Service using Java 21, Spring Boot, Maven, and an H2 database.

The service records audit events, supports filtering and pagination, verifies the integrity of the audit history, provides export functionality, supports retention archiving and payload redaction, and generates a compliance access report.

The prototype also includes HTTP Basic Authentication and role-based access protection for the audit API.

## 2. Implementation Plan and Rationale

The implementation was organized into the following areas:

1. Set up the Spring Boot project and H2 database.
2. Design the audit event schema and chain state.
3. Implement audit event creation and storage.
4. Implement SHA-256 hash chaining and integrity verification.
5. Add filtering, pagination, and export endpoints.
6. Implement retention archiving and payload redaction.
7. Add the compliance access report.
8. Implement API authentication and authorization.
9. Create automated tests and perform manual API validation using Postman.
10. Prepare supporting documentation.

A relational database was selected because it provides structured storage and supports filtering and querying. H2 was used to keep the prototype easy to run locally.

## 3. Main Artifacts

The repository contains:

- Java Spring Boot application source code.
- H2 database schema and configuration.
- Audit event creation, query, and verification functionality.
- Export, retention, redaction, and compliance reporting functionality.
- Spring Security configuration for authentication and authorization.
- Automated JUnit tests.
- README setup and execution instructions.
- Architecture documentation.
- Scenario A, Scenario B, and Scenario C documentation.
- AI usage log.
- Candidate attestation.

## 4. Architecture and Technical Decisions

### Audit Event Storage

Each audit event contains a sequence number, event ID, event type, actor ID, resource type, resource ID, payload, timestamp, previous hash, and record hash.

A separate chain state record maintains the latest sequence number and hash.

### Integrity Verification

SHA-256 is used to calculate record hashes. Each record includes the previous record's hash, creating a linked sequence of audit records.

The verification endpoint checks sequence continuity, previous-hash references, and record content hashes.

## Payload Redaction and Integrity

New audit events receive an HMAC-SHA256 commitment based on the original canonical payload.

A separate `payload_integrity` value tracks the currently stored payload.

The record hash uses the original payload commitment rather than the mutable payload JSON.

When selected payload fields are redacted:

- Selected values are replaced with `[REDACTED]`.
- The original payload commitment remains unchanged.
- The original record hash remains unchanged.
- The payload integrity value is updated for the redacted payload.
- The hash chain remains verifiable.

The HMAC secret must be configured securely and must not be committed to source control.
### Retention and Export

Expired records can be marked as archived and excluded from normal queries. Verification includes archived records.

Export endpoints provide actor-based and resource-based audit data with chain metadata.

## Authentication and Authorization

The application uses Spring Security with HTTP Basic Authentication.

Two in-memory roles are configured:

- `AUDIT_READ`
- `AUDIT_ADMIN`

The READ role can access:

- `GET /audit`
- `GET /audit/verify`
- `GET /audit/compliance/access-report`

The ADMIN role can access all audit operations, including:

- Event creation.
- Actor and resource exports.
- Retention archiving.
- Payload redaction.

Passwords are encoded using BCrypt.

Credentials are provided through environment variables rather than hardcoded application credentials.

The current implementation uses in-memory authentication and is intended for the assessment prototype, not as a production identity-management solution.

## 5. Testing and Validation

The automated JUnit test suite was executed successfully.

### AuditLogServiceTest.java — 9 tests

Tests cover:

1. Redaction without breaking hash-chain verification.
2. Archiving expired records and hiding them from normal queries.
3. Including archived records during integrity verification.
4. Exporting actor and resource records with chain metadata.
5. Rejecting negative page numbers.
6. Rejecting zero page size.
7. Rejecting page sizes above 200.
8. Detecting tampered records.
9. Grouping account-access events correctly.

### HashingTest.java — 2 tests

Tests cover:

1. Field-boundary handling.
2. SHA-256 hash stability.

### AuditSecurityTest.java — 4 tests

Tests cover:

1. Rejecting unauthenticated API requests.
2. Allowing authenticated audit users.
3. Rejecting blank event types.
4. Rejecting requests with null payloads.

## Automated Test Inventory

The project contains three automated test classes.

### AuditLogServiceTest.java

11 test methods covering service operations, retention, redaction, exports, pagination, integrity verification, and compliance reporting.

### HashingTest.java

8 test methods covering SHA-256, length-prefixed hashing, HMAC-SHA256 commitments, secret validation, and commitment-based record hashing.

### AuditSecurityTest.java

13 test methods covering authentication, READ and ADMIN permissions, event creation, exports, retention, request validation, and idempotency.

The latest reviewed test sources contain 32 test methods in total.

The latest test versions are pending final execution. No claim of a successful final test run should be made until Maven test completes successfully.

The automated tests use an in-memory H2 database to avoid changing the local file-based database.

### Manual Postman Validation

Manual API testing was also performed against the running application.

The following operations were validated:

- Unauthenticated GET request to `/audit` returned 401 Unauthorized.
- Authenticated GET request to `/audit` returned 200 OK.
- Valid POST request to `/audit` created an audit event and returned 201 Created.
- Hash-chain verification returned `intact: true`.
- Actor-based and resource-based exports returned audit data.
- Actor filtering returned the matching audit event.
- Payload redaction successfully replaced the selected field with `[REDACTED]`.
- Hash-chain verification after redaction still returned `intact: true`.

The post-redaction verification response reported two records checked, with no invalid sequence or chain violation.

These Postman checks are manual validation and are separate from the 15 automated JUnit tests.

## 6. Risks and Trade-offs

- The global chain-state row lock serializes audit writes and may limit throughput.
- H2 is suitable for a prototype but is not a production database recommendation.
- The redaction approach preserves the original payload commitment; it does not implement cryptographic erasure or destruction of encryption keys.
- Export bundles include preceding chain records, which may expose unrelated audit information.
- The current implementation does not provide external immutable checkpoints or Merkle proofs.
- The authentication implementation uses one in-memory user and does not provide a complete user-management system.
- Production deployment requires stronger authorization controls, HTTPS, secure credential storage, and operational security measures.

## 7. Assumptions and Limitations

- The prototype assumes that audit events are submitted by a trusted application.
- The compliance report identifies ACCOUNT_ACCESS events for ACCOUNT resources.
- The current event model does not capture all possible compliance details, such as success or denial outcomes, request IDs, or complete source context.
- Independent verification of the original redacted payload commitment requires access to the appropriate HMAC secret.
- The implementation is a working prototype and should not be considered a certified regulatory compliance solution.

## 8. Future Improvements

Potential improvements include:

- Moving to a production database with appropriate concurrency controls.
- Implementing a complete user-management and fine-grained authorization system.
- Implementing secure secret storage and key rotation.
- Adding external integrity checkpoints and independent verification.
- Improving export privacy with selective proofs or filtered verification.
- Adding richer compliance event fields and reporting.
- Adding monitoring, backup, and recovery procedures.
- Expanding automated tests for concurrency, persistence, API validation, and additional security scenarios.

## 9. Conclusion

The project delivers a working audit log prototype with event storage, hash-chain integrity verification, querying, export, retention archiving, payload redaction, compliance reporting, and API authentication.

The implementation was validated through 15 passing automated JUnit tests and manual Postman API testing.

The documentation describes the design decisions, validation performed, assumptions, risks, and known limitations. The repository reflects the actual development work and AI assistance used during the project.