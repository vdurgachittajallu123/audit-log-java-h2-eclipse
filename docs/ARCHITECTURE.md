# Architecture – Audit Log Service

## 1. System Overview

The Audit Log Service is a Spring Boot application that provides an append-only audit event history with tamper-evident hash-chain verification.

The application uses Java, Spring Boot, JDBC Template, and an H2 database.

## 2. Architecture Components

### AuditController
- Exposes REST API endpoints under `/audit`.
- Handles event creation, querying, verification, retention, redaction, exports, and compliance reporting.
- Delegates business logic to AuditLogService.

### AuditLogService
- Implements the main business logic.
- Creates audit events transactionally.
- Queries events using filters and pagination.
- Verifies the complete hash chain.
- Archives expired records.
- Redacts selected payload fields.# Architecture – Audit Log Service

## 1. System Overview

The Audit Log Service is a Spring Boot application that provides an append-only audit event history with tamper-evident hash-chain verification.

The application uses Java 21, Spring Boot, JDBC Template, Spring Security, and an H2 database.

The service supports event creation, querying, integrity verification, retention archiving, payload redaction, actor-based and resource-based exports, and account-access compliance reporting.

## 2. Architecture Components

### AuditController

- Exposes REST API endpoints under `/audit`.
- Handles event creation, querying, verification, retention, redaction, exports, and compliance reporting.
- Validates incoming request parameters and payloads.
- Delegates business logic to AuditLogService.

### AuditLogService

- Implements the main business logic.
- Creates audit events transactionally.
- Supports idempotent event creation using an idempotency key.
- Queries events using filters and pagination.
- Verifies the complete hash chain.
- Checks the integrity of stored payloads.
- Archives expired records.
- Redacts selected payload fields.
- Generates actor-based and resource-based export bundles.
- Generates account-access compliance reports.

### JdbcTemplate

- Executes SQL queries and database updates.
- Reads and writes audit event records.
- Updates the global chain state.
- Supports transaction-controlled database operations.

### CanonicalJson

- Converts payload objects into JSON.
- Sorts object keys recursively.
- Preserves array order.
- Produces a consistent JSON representation before hashing.

### Hashing

- Uses SHA-256 to generate record hashes.
- Uses HMAC-SHA256 to create keyed commitments to original payloads.
- Uses HMAC-SHA256 to validate the currently stored payload.
- Uses length-prefixed fields when combining record data.
- Retains the original hash method for backward compatibility.

### SecurityConfig

- Configures HTTP Basic Authentication.
- Uses BCrypt password encoding.
- Defines separate `AUDIT_READ` and `AUDIT_ADMIN` roles.
- Restricts read operations to authorized users.
- Restricts administrative operations to the ADMIN role.
- Uses stateless session management.

## 3. Database Design

### chain_state

Stores the current global hash-chain position.

| Column | Purpose |
|---|---|
| id | Singleton row identifier |
| last_sequence | Latest sequence number |
| last_hash | Latest record hash |

The initial row uses sequence number `0` and hash value `GENESIS`.

### audit_event

Stores the audit event history.

| Column | Purpose |
|---|---|
| sequence_no | Sequential record number |
| event_id | Unique event identifier |
| event_type | Type of event |
| actor_id | Actor responsible for the event |
| resource_type | Type of affected resource |
| resource_id | Identifier of affected resource |
| payload_json | Structured event payload |
| occurred_at | Event timestamp |
| previous_hash | Hash of the preceding record |
| record_hash | Hash of the current record |
| payload_commitment | Keyed commitment to the original payload |
| payload_integrity | HMAC integrity value for the currently stored payload |
| archived | Indicates whether the record is archived |
| idempotency_key | Client-provided key used to prevent duplicate requests |
| idempotency_fingerprint | Fingerprint used to validate repeated requests |

Indexes are created for actor ID, resource type and resource ID, event type with timestamp, and idempotency key.

## 4. API Design

All endpoints use the `/audit` base path.

| Method | Endpoint | Description |
|---|---|---|
| POST | `/audit` | Create an audit event |
| GET | `/audit` | Query events using filters and pagination |
| GET | `/audit/verify` | Verify the complete hash chain |
| GET | `/audit/export/actor/{actorId}` | Export records for an actor |
| GET | `/audit/export/resource/{resourceId}` | Export records for a resource |
| POST | `/audit/retention/archive` | Archive expired records |
| POST | `/audit/{sequence}/redact` | Redact selected payload fields |
| GET | `/audit/compliance/access-report` | Generate account access report |

Event creation requires an `Idempotency-Key` request header.

The same key and same request return the existing event instead of creating a duplicate. Reusing the same key with a different request returns a conflict.

## 5. Hash Chain Design

The service maintains a global ordered hash chain.

- The first record uses `GENESIS` as its previous hash.
- Each subsequent record references the preceding record's hash.
- Each record receives a sequential number.
- SHA-256 generates the record hash.
- Length-prefixed fields help prevent ambiguity when combining record values.

During event creation, the service locks the singleton chain state row using `SELECT ... FOR UPDATE`. This serializes concurrent appends and helps maintain a consistent sequence and hash chain.

The record hash uses the payload commitment rather than the mutable payload JSON.

## 6. Redaction Design

New records receive an HMAC-SHA256 commitment based on the original canonical payload.

A separate HMAC-SHA256 integrity value tracks the currently stored payload.

The record hash uses the original payload commitment rather than the mutable payload JSON.

When selected payload fields are redacted:

- The selected values are replaced with `[REDACTED]`.
- The original payload commitment remains unchanged.
- The existing record hash remains unchanged.
- The payload integrity value is updated for the redacted payload.
- The hash chain can still be verified.

The redaction secret must be configured securely. A recipient without the secret cannot independently recompute the original HMAC commitment from the original payload.

Older records without a payload commitment cannot be safely redacted by the current implementation.

## 7. Retention and Export

### Retention

Records older than the configured retention window are marked as archived.

Archived records are excluded from normal queries but remain included in full-chain verification.

The current implementation uses soft archiving and does not physically delete records.

### Export

Actor and resource export endpoints return matching records together with chain metadata.

The export includes preceding chain records through the last matching record so a recipient can recalculate the chain from `GENESIS`.

This design may expose unrelated audit records in the chain prefix. Export bundles must therefore be handled as confidential information.

## 8. Scenario C – Compliance Reporting

The compliance report groups account access events by actor and resource.

Current implementation assumptions:

- `eventType` is `ACCOUNT_ACCESS`.
- `resourceType` is `ACCOUNT`.
- Optional `from` and `to` timestamps filter the reporting period.

The report includes access counts, first access time, and last access time for each actor and account combination.

The endpoint is accessible to authorized `AUDIT_READ` and `AUDIT_ADMIN` users.

## 9. Design Decisions and Trade-offs

- **H2:** Selected as a lightweight local assessment database. It is not intended as a production database recommendation.
- **Global hash chain:** Provides a straightforward ordering and verification model, but serializes writes.
- **SHA-256:** Used for record integrity hashing.
- **HMAC-SHA256:** Used to support payload redaction while retaining a commitment to original data and validating the currently stored payload.
- **JDBC Template:** Provides direct SQL access and control over transaction operations.
- **Soft archiving:** Preserves historical records for chain verification.
- **Idempotency keys:** Help prevent duplicate event creation when clients retry requests.
- **Separate security roles:** Provide read-only and administrative API access.

## 10. Security and Production Considerations

The prototype uses HTTP Basic Authentication, BCrypt password encoding, and environment-based credentials.

The prototype does not by itself prevent a privileged database administrator from modifying stored records.

A production deployment would require:

- Restricted database roles and access controls.
- Secure secret management and key rotation.
- Signed checkpoints stored independently.
- Monitoring and alerting.
- Separation of duties.
- Production-grade identity management.
- HTTPS and secure transport.
- Protection and access controls for exported audit data.
- Rate limiting and additional operational controls.

## 11. Limitations

- H2 is used for the local prototype.
- A single global chain serializes writes.
- The redaction secret is required to create new payload commitments.
- Original redacted payload values cannot be recovered from the stored redacted payload.
- Export bundles may contain unrelated preceding records.
- The compliance report relies on the documented event naming assumptions.
- Production-grade access control, independent checkpoints, and key-management infrastructure remain future work.
- Generates actor-based and resource-based export bundles.
- Generates account access compliance reports.

### JdbcTemplate
- Executes SQL queries and database updates.
- Reads and writes audit event records.
- Updates the global chain state.

### CanonicalJson
- Converts payload objects into JSON.
- Sorts object keys recursively.
- Preserves array order.
- Produces a consistent JSON representation before hashing.

### Hashing
- Uses SHA-256 to generate record hashes.
- Uses HMAC-SHA256 to create keyed commitments to original payloads.
- Uses length-prefixed fields when combining record data.
- Retains the original hash method for backward compatibility.

## 3. Database Design

### chain_state

Stores the current global hash-chain position.

| Column | Purpose |
|---|---|
| id | Singleton row identifier |
| last_sequence | Latest sequence number |
| last_hash | Latest record hash |

The initial row uses sequence number `0` and hash value `GENESIS`.

### audit_event

Stores the audit event history.

| Column | Purpose |
|---|---|
| sequence_no | Sequential record number |
| event_id | Unique event identifier |
| event_type | Type of event |
| actor_id | Actor responsible for the event |
| resource_type | Type of affected resource |
| resource_id | Identifier of affected resource |
| payload_json | Structured event payload |
| occurred_at | Event timestamp |
| previous_hash | Hash of the preceding record |
| record_hash | Hash of the current record |
| payload_commitment | Keyed commitment to the original payload |
| archived | Indicates whether the record is archived |

Indexes are created for actor ID, resource type and resource ID, and event type with timestamp.

## 4. API Design

All endpoints use the `/audit` base path.

| Method | Endpoint | Description |
|---|---|---|
| POST | `/audit` | Create an audit event |
| GET | `/audit` | Query events using filters and pagination |
| GET | `/audit/verify` | Verify the complete hash chain |
| GET | `/audit/export/actor/{actorId}` | Export records for an actor |
| GET | `/audit/export/resource/{resourceId}` | Export records for a resource |
| POST | `/audit/retention/archive` | Archive expired records |
| POST | `/audit/{sequence}/redact` | Redact selected payload fields |
| GET | `/audit/compliance/access-report` | Generate account access report |

## 5. Hash Chain Design

The service maintains a global ordered hash chain.

- The first record uses `GENESIS` as its previous hash.
- Each subsequent record references the preceding record's hash.
- Each record receives a sequential number.
- SHA-256 generates the record hash.
- Length-prefixed fields help prevent ambiguity when combining record values.

During event creation, the service locks the singleton chain state row using `SELECT ... FOR UPDATE`. This serializes concurrent appends and helps maintain a consistent sequence and hash chain.

## 6. Redaction Design

New records receive an HMAC-SHA256 commitment based on the original canonical payload.

The record hash uses this commitment rather than the mutable payload JSON.

When selected payload fields are redacted:
- The selected values are replaced with `[REDACTED]`.
- The original payload commitment remains unchanged.
- The existing record hash remains unchanged.
- The hash chain can still be verified.

The redaction secret must be configured securely. A recipient without the secret cannot independently recompute the original HMAC commitment from the original payload.

Older records without a payload commitment cannot be safely redacted by the current implementation.

## 7. Retention and Export

### Retention
Records older than the configured retention window are marked as archived.

Archived records are excluded from normal queries but remain included in full-chain verification.

### Export
Actor and resource export endpoints return matching records together with chain metadata.

The export includes preceding chain records through the last matching record so a recipient can recalculate the chain from `GENESIS`.

This design may expose unrelated audit records in the chain prefix. Export bundles must therefore be handled as confidential information.

## 8. Scenario C – Compliance Reporting

The compliance report groups account access events by actor and resource.

Current implementation assumptions:
- `eventType` is `ACCOUNT_ACCESS`.
- `resourceType` is `ACCOUNT`.
- Optional `from` and `to` timestamps filter the reporting period.

The report includes access counts, first access time, and last access time for each actor and account combination.

## 9. Design Decisions and Trade-offs

- **H2:** Selected as a lightweight local assessment database. It is not intended as a production database recommendation.
- **Global hash chain:** Provides a straightforward ordering and verification model, but serializes writes.
- **SHA-256:** Used for record integrity hashing.
- **HMAC-SHA256:** Used to support payload redaction while retaining a commitment to original data.
- **JDBC Template:** Provides direct SQL access and control over transaction operations.
- **Soft archiving:** Preserves historical records for chain verification.

## 10. Security and Production Considerations

The prototype does not by itself prevent a privileged database administrator from modifying stored records.

A production deployment would require:
- Restricted database roles and access controls.
- Secure secret management and key rotation.
- Signed checkpoints stored independently.
- Monitoring and alerting.
- Separation of duties.
- Authentication and authorization for sensitive APIs.
- Protection and access controls for exported audit data.

## 11. Limitations

- H2 is used for the local prototype.
- A single global chain serializes writes.
- The redaction secret is required to create new payload commitments.
- Original redacted payload values cannot be recovered from the stored redacted payload.
- Export bundles may contain unrelated preceding records.
- The compliance report relies on the documented event naming assumptions.
- Production-grade access control, independent checkpoints, and key-management infrastructure remain future work.