# Final Engineering Summary — Audit Log Service

## 1. Executive Summary

The Audit Log Service is a Java-based backend application developed for the Audit Log Service engineering assessment.

The application provides a tamper-evident audit logging system using cryptographic hash chains, SHA-256 record hashing, and HMAC-SHA256 payload commitments.

The system supports:

- Audit event creation and storage.
- Sequential record numbering and unique event IDs.
- Hash-chain integrity verification.
- Audit event filtering and pagination.
- Detection of record and payload tampering.
- Retention-based record archiving.
- Structured payload redaction.
- Actor-based and resource-based audit exports.
- Account-access compliance reporting.
- HTTP Basic Authentication with separate READ and ADMIN roles.
- Idempotent audit event creation.
- Automated unit, integration, and security testing.

The implementation addresses the three assessment scenarios and documents its architecture, design decisions, assumptions, trade-offs, validation approach, and known limitations.

The application is a working engineering prototype and is not represented as a fully production-hardened audit platform.

---

## 2. Engineering Plan and Implementation Approach

The work was organized into the following stages:

1. **Requirement analysis**
   - Reviewed the three assessment scenarios.
   - Identified functional and security requirements.
   - Clarified the ambiguous compliance-reporting requirement.
   - Documented assumptions and implementation boundaries.

2. **Architecture and design**
   - Selected Java 21, Spring Boot, Maven, and H2.
   - Designed a layered controller, service, database, and security architecture.
   - Designed sequential audit records and hash-chain integrity.
   - Defined the retention, redaction, and export approach.

3. **Core implementation**
   - Implemented audit event creation and retrieval.
   - Implemented filtering and pagination.
   - Implemented SHA-256 hash-chain generation and verification.
   - Added HMAC-SHA256 payload commitments.
   - Added database locking for sequence and chain-state updates.

4. **Feature extensions**
   - Implemented retention-based archiving.
   - Implemented structured payload redaction.
   - Implemented actor and resource exports.
   - Implemented account-access compliance reporting.
   - Added idempotency-key handling for audit event creation.

5. **Security and validation**
   - Configured Spring Security and HTTP Basic Authentication.
   - Implemented separate READ and ADMIN roles.
   - Added request validation and security tests.
   - Reviewed error handling and application configuration.

6. **Documentation and final review**
   - Prepared architecture and scenario documentation.
   - Updated the README and engineering summary.
   - Maintained AI usage and individual attestation documentation.
   - Reviewed implementation files, configuration, schema, and tests before final execution.

---

## 3. Technology Stack

| Technology | Version / Details | Purpose |
|---|---|---|
| Java | 21 | Core programming language |
| Spring Boot | 3.4.3 | Backend application framework |
| Spring Web | Spring Boot dependency | REST API development |
| Spring Security | Spring Boot dependency | Authentication and authorization |
| Spring Validation | Spring Boot dependency | Request validation |
| Spring JDBC | Spring Boot dependency | Database operations |
| H2 Database | Project dependency | Embedded database |
| Maven | Project build tool | Dependency and build management |
| JUnit 5 | Project dependency | Automated testing |
| Spring Security Test | Project dependency | Security testing |
| Jackson | Project dependency | JSON serialization |
| SHA-256 | Java Cryptography APIs | Audit record hashing |
| HMAC-SHA256 | Java Cryptography APIs | Payload commitments and integrity |
| Git | Version control | Source code management |
| GitHub | Remote repository | Project hosting |
| Postman | API testing | Manual API validation |
| Eclipse IDE | Development environment | Java development |

---

## 4. Architecture and Main Components

The application follows a layered architecture.

### Controller Layer

`AuditController.java`

Responsible for:

- Receiving HTTP requests.
- Exposing REST API endpoints.
- Validating request parameters and request bodies.
- Passing requests to the service layer.
- Returning API responses.

### Service Layer

`AuditLogService.java`

Responsible for:

- Creating and storing audit events.
- Assigning sequential record numbers.
- Maintaining hash-chain integrity.
- Handling idempotency keys.
- Processing audit queries.
- Verifying records and payload integrity.
- Archiving expired records.
- Redacting selected payload fields.
- Generating actor-based and resource-based exports.
- Producing account-access reports.

### Hashing Component

`Hashing.java`

Responsible for:

- SHA-256 hashing.
- HMAC-SHA256 payload commitments.
- Length-prefixed field encoding.
- Record hash generation.
- Commitment-based record hash generation.

### Canonical JSON Component

`CanonicalJson.java`

Provides a consistent JSON representation by sorting object keys recursively while preserving array order.

This ensures that equivalent JSON objects produce consistent serialized representations for hashing.

### Security Component

`SecurityConfig.java`

Responsible for:

- HTTP Basic Authentication.
- BCrypt password encoding.
- READ and ADMIN role configuration.
- Endpoint-level authorization.
- Stateless session management.
- Rejecting missing or invalid security configuration.

### Database Layer

The application uses Spring JDBC and H2 to store audit events and chain state.

The database schema includes audit records, hash-chain information, payload commitments, payload-integrity values, archival status, and idempotency information.

---

## 5. Database Design

### Chain State Table

The `chain_state` table maintains the current hash-chain position.

Important fields:

- `id`
- `last_sequence`
- `last_hash`

The service locks the chain-state row during record creation to coordinate sequence assignment and hash-chain updates.

### Audit Event Table

The `audit_event` table stores the audit records.

Important fields include:

- `sequence_no`
- `event_id`
- `event_type`
- `actor_id`
- `resource_type`
- `resource_id`
- `payload_json`
- `occurred_at`
- `previous_hash`
- `record_hash`
- `payload_commitment`
- `payload_integrity`
- `archived`
- `idempotency_key`
- `idempotency_fingerprint`

Database indexes support idempotency-key uniqueness and common actor, resource, and event-type queries.

---

## 6. Hash-Chain and Integrity Design

The application uses a cryptographic hash chain to make unauthorized changes to audit records detectable.

Each record contains:

- A sequential record number.
- A reference to the previous record hash.
- Its own record hash.
- A payload commitment.

The first record uses the defined `GENESIS` value as its previous hash.

The implementation uses:

- SHA-256 for record hashing.
- HMAC-SHA256 for payload commitments and current payload integrity.
- Canonical JSON for consistent payload processing.
- Length-prefixed fields to preserve field boundaries.
- Database locking to coordinate concurrent writers.

### Integrity Verification

The verification operation checks:

1. Sequence continuity.
2. Previous-hash consistency.
3. Current stored payload integrity.
4. Record content hash integrity.
5. Final chain-state consistency.

The verification response reports whether the chain is intact and, when an inconsistency is detected, identifies the first invalid sequence and the violation type.

---

## 7. Payload Redaction Design

The application supports redaction of selected top-level payload fields.

A redaction request replaces the selected field values with:

`[REDACTED]`

The implementation separates the original payload commitment from the integrity value of the currently stored payload.

- `payload_commitment` preserves the original payload commitment used in the record hash.
- `payload_integrity` represents the integrity of the currently stored payload.
- The original record hash is preserved during redaction.
- The current payload-integrity value is recalculated after redaction.

This approach allows selected sensitive values to be removed from the stored representation without invalidating the existing hash chain.

### Redaction Limitations

- Redaction currently supports selected top-level payload fields.
- Nested-field redaction is not implemented.
- Independent verification of the original payload commitment requires access to the appropriate HMAC secret.
- The approach does not provide an independent external proof of the original redacted values.

---

## 8. Idempotency and Duplicate Request Handling

The audit creation API requires an `Idempotency-Key` request header.

The service calculates a request fingerprint and stores it with the idempotency key.

The behavior is:

- A new key creates a new audit event.
- Repeating the same key with the same request returns the existing audit event.
- Reusing the same key with a different request returns a conflict response.
- The database enforces uniqueness of the idempotency key.

This reduces duplicate audit-event creation when clients retry requests.

Idempotency protects against duplicate submissions using the same key. It is not a complete general-purpose replay-protection system.

---

## 9. Retention and Archiving

The application supports configurable retention-based archiving.

The default retention period is 365 days.

Records older than the configured retention period can be marked as archived.

Archiving is implemented as a soft-archive operation:

- Archived records are excluded from normal audit queries.
- Archived records remain stored in the database.
- Archived records remain included in hash-chain verification.
- The existing chain is preserved.

This avoids breaking the chain when records are archived.

---

## 10. Audit Export and Compliance Reporting

### Actor-Based Export

The application supports exporting audit records for a specified actor.

### Resource-Based Export

The application supports exporting audit records for a specified resource.

The export bundles include chain metadata and preceding records needed to provide verification context.

**Export privacy consideration:** The exported chain context can include records unrelated to the requested actor or resource. Export access and information sharing must therefore be reviewed carefully.

### Account-Access Compliance Report

The application provides:

`GET /audit/compliance/access-report`

The report uses `ACCOUNT_ACCESS` events associated with `ACCOUNT` resources.

It groups matching events by actor and account resource and provides:

- Access count.
- First access timestamp.
- Last access timestamp.

The endpoint is accessible to authenticated READ and ADMIN users.

The implementation is a partial compliance-reporting capability. It does not represent a complete regulatory audit solution.

---

## 11. Security Design

The application uses Spring Security with HTTP Basic Authentication and BCrypt password encoding.

Two separate roles are configured.

### READ Role

The READ role can access:

- `GET /audit`
- `GET /audit/verify`
- `GET /audit/compliance/access-report`

The READ role cannot create, redact, archive, or export audit records.

### ADMIN Role

The ADMIN role can access the audit operations, including:

- Creating audit events.
- Retrieving audit events.
- Verifying chain integrity.
- Exporting audit records.
- Archiving expired records.
- Redacting selected payload fields.
- Accessing compliance reports.

### Security Configuration

The implementation includes:

- Separate READ and ADMIN users.
- HTTP Basic Authentication.
- BCrypt password encoding.
- Stateless session management.
- CSRF disabled for the stateless API configuration.
- Validation of configured usernames and passwords.
- Minimum password-length checks.
- A required HMAC secret with a minimum length.
- Environment-based configuration for credentials and secrets.

The H2 Console is not exposed through the application's security configuration.

### Security Limitations

The current implementation is a prototype and has the following limitations:

- Authentication uses in-memory users.
- An external identity provider is not integrated.
- Resource-level ownership and tenant isolation are not implemented.
- Production TLS termination and deployment configuration remain necessary.
- Rate limiting is not implemented.
- Broader replay protection is not implemented.
- Production secret rotation and lifecycle management require additional work.

---

## 12. API Validation and Error Handling

The application uses Jakarta Bean Validation for request validation.

Validation includes:

- Required event fields.
- Maximum field lengths.
- Non-empty payload validation.
- Required idempotency key.
- Pagination boundaries.
- Positive sequence numbers.
- Redaction field validation.
- Export path parameter validation.

`ApiExceptionHandler.java` handles common validation and malformed-request errors and returns appropriate client error responses.

Idempotency conflicts are handled as conflict responses rather than being converted into generic validation errors.

---

## 13. Automated Testing

The project contains three automated JUnit test classes.

The following inventory reflects the latest reviewed test source files. The latest versions have not yet been executed in the final review cycle.

### AuditLogServiceTest.java

11 test methods covering:

1. Redaction without breaking the hash chain.
2. Archiving expired records and excluding them from normal queries.
3. Including archived records in hash-chain verification.
4. Actor-based and resource-based exports with chain metadata.
5. Rejecting negative page numbers.
6. Rejecting zero page size.
7. Rejecting page sizes above 200.
8. Detecting tampered records.
9. Detecting tampered payloads.
10. Detecting tampered chain state.
11. Grouping account-access events correctly.

### HashingTest.java

8 test methods covering:

1. SHA-256 stability.
2. Field-boundary handling.
3. Payload commitment stability.
4. Different secrets producing different commitments.
5. Different payloads producing different commitments.
6. Rejecting an empty secret.
7. Rejecting a null secret.
8. Commitment-based record hash stability.

### AuditSecurityTest.java

13 test methods covering:

1. Rejecting unauthenticated requests.
2. Allowing READ users to retrieve audit events.
3. Allowing READ users to verify the chain.
4. Rejecting READ users from creating audit events.
5. Rejecting READ users from exporting records.
6. Rejecting READ users from archiving records.
7. Allowing ADMIN users to create audit events.
8. Allowing ADMIN users to export records.
9. Rejecting a missing idempotency key.
10. Rejecting a blank idempotency key.
11. Handling duplicate requests with the same idempotency key.
12. Rejecting blank event types.
13. Rejecting null payloads.

### Reviewed Test Inventory

| Test Class | Reviewed Test Methods |
|---|---:|
| AuditLogServiceTest.java | 11 |
| HashingTest.java | 8 |
| AuditSecurityTest.java | 13 |
| **Total** | **32** |

**Important:** These are reviewed test-method counts, not a claim that all 32 tests have passed. Final execution results must be recorded after running the latest complete Maven test suite.

### Test Execution

The complete test suite can be executed in Eclipse:

1. Right-click the project.
2. Select **Run As → Maven test**.
3. Wait for Maven to complete.
4. Review the test summary and `BUILD SUCCESS` or failure output.

The final test result, including passed, failed, skipped, and error counts, must be documented after execution.

---

## 14. Manual API Validation

Postman was used during development to validate application behavior.

Previously performed manual checks included:

- Unauthenticated requests being rejected.
- Authenticated audit retrieval.
- Audit event creation.
- Hash-chain verification.
- Role-based access restrictions.
- Archive operation access restrictions.
- Export operation access restrictions.

These checks represent earlier development validation. Any additional checks performed after the latest code and documentation updates should be recorded separately with their actual results.

---

## 15. Design Decisions and Trade-offs

### H2 Database

H2 was selected to keep the prototype simple to run without requiring an external database installation.

A production deployment would require an appropriate database platform and operational configuration.

### Hash-Chain Design

SHA-256 hash chaining provides tamper-evident record linking and supports integrity verification.

### HMAC Payload Commitments

HMAC-SHA256 commitments allow the application to preserve the original payload commitment while supporting redaction of selected stored values.

### Canonical JSON

Canonical JSON provides consistent serialization for payload hashing and request fingerprinting.

### Database Locking

A singleton chain-state row is locked during record creation to coordinate sequence assignment and hash-chain updates.

### Idempotency

Idempotency keys reduce duplicate event creation when clients retry the same request.

### Archiving

Soft archiving hides expired records from normal queries while preserving them for verification.

### Authentication

Spring Security and HTTP Basic Authentication provide a straightforward authentication mechanism for the assessment prototype. Separate READ and ADMIN roles provide basic endpoint-level access separation.

---

## 16. Risks, Assumptions, and Limitations

The following assumptions and limitations apply to the current implementation.

### Assumptions

- Audit events are created through the application's API.
- Audit records are maintained in sequential order.
- The application uses a configured HMAC secret for payload commitments.
- The retention period is configurable, with a default of 365 days.
- Account-access reporting uses `ACCOUNT_ACCESS` events associated with `ACCOUNT` resources.
- READ users are permitted to retrieve audit events, verify chain integrity, and access the account-access report.
- ADMIN users are responsible for write and administrative operations.

### Known Limitations

- H2 is used for the prototype database.
- In-memory authentication is not a production identity-management solution.
- Resource-level authorization and tenant isolation are not implemented.
- Rate limiting is not implemented.
- Broader replay protection is not implemented.
- Nested payload redaction is not implemented.
- Export bundles can contain preceding records unrelated to the requested actor or resource.
- Independent verification of the original redacted payload commitment requires the appropriate HMAC secret.
- External immutable checkpoints and signed boundary proofs are not implemented.
- Production backup, restore, monitoring, and disaster-recovery procedures require further work.
- Concurrency, transaction-contention, and database-failure testing require further expansion.
- Formal line, branch, and endpoint coverage evidence has not yet been produced.

### Future Improvements

Before production deployment, the following improvements should be considered:

- Integrate a production identity provider.
- Implement resource-level authorization and tenant isolation.
- Add rate limiting and request-size controls.
- Add broader replay and abuse protection.
- Expand negative and boundary testing.
- Add concurrency and database-failure tests.
- Add code coverage reporting.
- Review export privacy and authorization requirements.
- Add external immutable checkpoints or signed verification proofs.
- Establish secure secret rotation and operational key management.
- Define production backup, monitoring, and recovery procedures.

---

## 17. AI Usage and Engineering Responsibility

AI assistance was used during development for:

- Requirement analysis and decomposition.
- Architecture and implementation guidance.
- Code development and debugging.
- Test preparation and validation support.
- Documentation preparation and review.

Generated suggestions and code were reviewed and modified where necessary.

The developer remains responsible for understanding, reviewing, validating, testing, and maintaining the final implementation.

The AI usage log is maintained separately in:

`docs/AI_USAGE_LOG.md`

It records the use of AI assistance and the associated human review process. It is a development summary, not a verbatim conversation transcript.

---

## 18. Supporting Project Documentation

| File | Description |
|---|---|
| `README.md` | Project overview, setup, configuration, and API usage |
| `docs/ARCHITECTURE.md` | Architecture, components, database design, and technical decisions |
| `docs/SCENARIO_A.md` | Core audit logging implementation |
| `docs/SCENARIO_B.md` | Retention, redaction, and export implementation |
| `docs/SCENARIO_C.md` | Compliance reporting requirement analysis and implementation scope |
| `docs/AI_USAGE_LOG.md` | AI assistance and human review history |
| `docs/FINAL_ENGINEERING_SUMMARY.md` | Overall engineering summary, decisions, risks, and limitations |
| `ATTESTATION.md` | Individual work and authorship attestation |

---

## 19. GitHub Repository

Repository:

https://github.com/vdurgachittajallu123/audit-log-java-h2-eclipse

The repository contains the application source code, database scripts, tests, configuration, and supporting engineering documentation.

The final reviewed commit and test execution evidence should be recorded in the attestation after the remaining review and validation work is complete.

---

## 20. Final Project Summary

The Audit Log Service demonstrates a Spring Boot-based audit logging prototype with cryptographic hash-chain integrity, HMAC-SHA256 payload commitments, secure API access, event filtering, pagination, idempotent event creation, retention archiving, structured payload redaction, verifiable exports, and account-access compliance reporting.

The implementation includes:

- Java 21 and Spring Boot.
- H2 database integration.
- REST API endpoints.
- SHA-256 and HMAC-SHA256 integrity mechanisms.
- Canonical JSON processing.
- Spring Security authentication and authorization.
- Separate READ and ADMIN roles.
- Idempotency-key handling.
- Automated JUnit test coverage.
- Manual Postman validation during development.
- Architecture and scenario documentation.
- AI usage documentation.
- Individual work attestation.

The project addresses the three assessment scenarios and documents its engineering decisions, assumptions, trade-offs, risks, and production limitations.

The prototype demonstrates an engineer-led, AI-assisted development process for building a tamper-evident audit logging service.