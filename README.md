# Audit Log Service — Java / Spring Boot / Maven / H2

## 1. Project Overview

The Audit Log Service is a Java-based audit logging application developed for the AI-Assisted Software Engineering assessment.

The application uses Spring Boot, Java 21, Maven, Spring Security, JDBC Template, and a file-backed H2 database.

It provides a tamper-evident audit logging mechanism using SHA-256 hash chains and HMAC-SHA256 payload commitments.

The main capabilities include:

- Audit event creation and storage.
- Idempotency protection against duplicate requests.
- Audit event filtering and pagination.
- Hash-chain integrity verification.
- Payload integrity verification.
- Retention-based archiving.
- Structured payload redaction.
- Actor-based and resource-based exports.
- Account-access compliance reporting.
- Role-based API authorization.

PostgreSQL installation is not required to run this prototype.

## 2. Requirements

- JDK 21
- Eclipse IDE
- Eclipse Maven Integration (m2e)
- Internet access for initial Maven dependency downloads
- Git (for repository management)

## 3. Import and Run in Eclipse

1. Extract or clone the project repository.
2. Open Eclipse.
3. Select **File → Import → Maven → Existing Maven Projects**.
4. Select the project folder containing `pom.xml`.
5. Click **Finish** and wait for Maven dependencies to download.
6. Configure the environment variables described in Section 4.
7. Open `src/main/java/com/example/auditlog/AuditLogApplication.java`.
8. Right-click the file and select **Run As → Java Application**.
9. The application runs at:

`http://localhost:8080`

## 4. Database and Security Configuration

### 4.1 H2 Database

The project uses a local file-backed H2 database.

| Setting | Value |
|---|---|
| Database | H2 |
| JDBC URL | `jdbc:h2:file:./data/auditdb` |
| Username | `sa` |
| Password | Blank (local development configuration) |

The database files are stored in the project's `data` directory.

The `data/` directory and database files are excluded from Git using `.gitignore`.

### 4.2 H2 Console

The H2 Console is not enabled for access in the current security configuration.

The `/h2-console` endpoint is blocked by the application's security rules.

### 4.3 HMAC Secret Configuration

The application uses the `AUDIT_REDACTION_SECRET` environment variable to generate HMAC-SHA256 payload commitments and payload-integrity values.

The secret must contain at least 32 UTF-8 bytes.

Configure this environment variable in Eclipse:

1. Open **Run → Run Configurations**.
2. Select the AuditLogApplication run configuration.
3. Open the **Environment** tab.
4. Add the variable:

`AUDIT_REDACTION_SECRET`

5. Provide a strong, locally generated secret.
6. Click **Apply** and run the application.

Keep the secret private. Never commit it to GitHub or include it in exported files.

### 4.4 Security Configuration

The application uses Spring Security with HTTP Basic Authentication and stateless session management.

Configure the following environment variables in the Eclipse application run configuration:

| Environment variable | Purpose |
|---|---|
| `AUDIT_READ_USERNAME` | Read-only API username |
| `AUDIT_READ_PASSWORD` | Read-only API password |
| `AUDIT_ADMIN_USERNAME` | Administrator username |
| `AUDIT_ADMIN_PASSWORD` | Administrator password |

The application provides two roles:

- `AUDIT_READ`
- `AUDIT_ADMIN`

Password requirements:

- At least 12 characters.
- Read and admin passwords must be different.
- Read and admin usernames must be different.

Passwords are encoded using BCrypt.

#### READ Role Permissions

The `AUDIT_READ` role can access:

- `GET /audit`
- `GET /audit/verify`
- `GET /audit/compliance/access-report`

#### ADMIN Role Permissions

The `AUDIT_ADMIN` role can access all audit operations, including:

- Event creation.
- Actor-based exports.
- Resource-based exports.
- Retention archiving.
- Payload redaction.
- Audit querying and verification.
- Account-access compliance reporting.

All other endpoints are denied unless explicitly authorized by the security configuration.

Do not commit actual credentials or secrets to GitHub.

audit-log-java-h2/
│
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── com/example/auditlog/
│   │   │       ├── api/
│   │   │       │   ├── AuditController.java
│   │   │       │   ├── AuditEventResponse.java
│   │   │       │   ├── CreateAuditEventRequest.java
│   │   │       │   └── ...
│   │       │
│   │       ├── config/
│   │       │   └── SecurityConfig.java
│   │       │
│   │       └── service/
│   │           ├── AuditLogService.java
│   │           ├── Hashing.java
│   │           ├── CanonicalJson.java
│   │           ├── AppendResult.java
│   │           └── ...
│   │
│   ├── main/
│   │   └── resources/
│   │       ├── application.properties
│   │       ├── schema.sql
│   │       └── migration.sql
│   │
│   └── test/
│       └── java/
│           └── com/example/auditlog/
│               ├── service/
│               │   ├── AuditLogServiceTest.java
│               │   └── HashingTest.java
│               └── ...
│
├── docs/
│   ├── ARCHITECTURE.md
│   ├── SCENARIO_A.md
│   ├── SCENARIO_B.md
│   ├── SCENARIO_C.md
│   ├── AI_USAGE_LOG.md
│   └── FINAL_ENGINEERING_SUMMARY.md
│
├── ATTESTATION.md
├── README.md
└── pom.xml

## 5. API Endpoints and Examples

Base URL:

`http://localhost:8080`

All audit endpoints require HTTP Basic Authentication according to the configured role permissions.

### 5.1 Create an Audit Event

**Endpoint**

`POST /audit`

**Required Header**

`Idempotency-Key: user-login-001`

**Example Request**

```http
POST http://localhost:8080/audit
Content-Type: application/json
Idempotency-Key: user-login-001
Authorization: Basic <credentials>
```

Request body:

```json
{
  "eventType": "USER_LOGIN",
  "actorId": "user-101",
  "resourceType": "CLIENT_ACCOUNT",
  "resourceId": "account-9001",
  "payload": {
    "ipAddress": "192.0.2.10",
    "result": "SUCCESS"
  }
}
```

**Expected behavior**

- A new audit event is created.
- A unique event ID and sequence number are assigned.
- The payload is converted into canonical JSON.
- An HMAC-SHA256 payload commitment is generated.
- A payload-integrity value is generated.
- A record hash is calculated and linked to the previous record.
- The chain state is updated transactionally.

A successful new event returns HTTP `201 Created`.

### 5.2 Idempotency Protection

The `Idempotency-Key` header prevents duplicate event creation when clients retry requests.

Behavior:

- Same key and same request: returns the existing event without creating another record.
- Same key and different request: returns HTTP `409 Conflict`.
- Missing or blank key: returns HTTP `400 Bad Request`.

This protects event creation from duplicate requests caused by retries.

### 5.3 Query and Paginate Audit Events

**Endpoint**

`GET /audit`

Supported filters:

- `actorId`
- `resourceType`
- `resourceId`
- `eventType`
- `from`
- `to`
- `page`
- `size`

Examples:

```http
GET http://localhost:8080/audit?actorId=user-101&page=0&size=20
```

```http
GET http://localhost:8080/audit?resourceType=CLIENT_ACCOUNT&resourceId=account-9001
```

```http
GET http://localhost:8080/audit?eventType=USER_LOGIN&from=2026-01-01T00:00:00Z&to=2026-12-31T23:59:59Z
```

Pagination rules:

- Page numbers start at 0.
- Page size must be between 1 and 200.
- Archived records are excluded from normal queries.

### 5.4 Verify the Hash Chain

**Endpoint**

`GET /audit/verify`

Example:

```http
GET http://localhost:8080/audit/verify
```

The verification operation checks:

- Sequence continuity.
- Previous-hash consistency.
- Current stored payload integrity.
- Record-content hash validity.
- Final chain-state consistency.
- Archived records as part of the complete chain.

Example successful response:

```json
{
  "intact": true,
  "firstInvalidSequence": null,
  "violation": null,
  "recordsChecked": 3
}
```

The `recordsChecked` value depends on the number of records in the database.

### 5.5 Export Audit Events

Actor-based export:

```http
GET http://localhost:8080/audit/export/actor/user-101
```

Resource-based export:

```http
GET http://localhost:8080/audit/export/resource/account-9001
```

Exports include:

- Matching audit records.
- Chain metadata.
- Previous hashes.
- Record hashes.
- Payload commitments.
- Payload-integrity information.
- Format version and integrity metadata.

The export includes preceding chain records through the last matching record so that the chain can be recalculated from `GENESIS`.

**Privacy consideration:** Export bundles may include unrelated audit records in the chain prefix. Exported data must be treated as confidential.

### 5.6 Retention and Archiving

**Endpoint**

`POST /audit/retention/archive`

Example:

```http
POST http://localhost:8080/audit/retention/archive
```

The retention period is configured using:

`audit.retention.days`

The default retention period is 365 days.

Expired records are marked as archived.

Archived records:

- Are excluded from normal queries.
- Remain stored in the database.
- Remain included in hash-chain verification.

The current implementation uses soft archiving and does not physically delete audit records.

### 5.7 Payload Redaction

**Endpoint**

`POST /audit/{sequence}/redact`

Example:

```http
POST http://localhost:8080/audit/3/redact
Content-Type: application/json
```

Request body:

```json
[
  "accountNumber"
]
```

The request identifies the top-level payload fields to redact.

After redaction:

- Selected values are replaced with `[REDACTED]`.
- The original payload commitment remains unchanged.
- The original record hash remains unchanged.
- The payload-integrity value is recalculated for the currently stored payload.
- The hash chain remains verifiable.

Redaction is supported for records that have an original payload commitment.

### 5.8 Account-Access Compliance Report

**Endpoint**

`GET /audit/compliance/access-report`

Example:

```http
GET http://localhost:8080/audit/compliance/access-report
```

Date-filtered example:

```http
GET http://localhost:8080/audit/compliance/access-report?from=2026-01-01T00:00:00Z&to=2026-12-31T23:59:59Z
```

The report groups matching account-access events by actor and account/resource.

The current implementation uses these event criteria:

- `eventType = ACCOUNT_ACCESS`
- `resourceType = ACCOUNT`

The report provides access counts and first and last access timestamps.

The endpoint is available to both authorized READ and ADMIN users.

## 6. Design Choices

### 6.1 Canonical JSON

Payloads are converted into canonical JSON before hashing.

Object keys are sorted recursively to ensure consistent serialization.

Array order is preserved.

### 6.2 SHA-256 Hash Chain

A SHA-256 hash chain links each record to the previous record.

The record hash covers:

- Previous hash.
- Sequence number.
- Event ID.
- Event type.
- Actor ID.
- Resource type.
- Resource ID.
- Payload commitment.
- Timestamp.

Fields are length-prefixed before hashing to preserve field boundaries.

### 6.3 HMAC-SHA256 Payload Commitment

An HMAC-SHA256 commitment is generated from the original canonical payload using the configured secret.

This allows selected payload fields to be redacted while retaining the original commitment used by the record hash.

### 6.4 Payload Integrity

A separate HMAC-SHA256 value tracks the currently stored payload.

When redaction occurs, this value is recalculated for the redacted payload.

The original payload commitment and record hash remain unchanged.

### 6.5 Database Locking

The service locks the singleton `chain_state` row using:

`SELECT ... FOR UPDATE`

The lock is used in the same transaction as the audit-event insertion to coordinate sequence assignment and hash-chain updates.

### 6.6 Idempotency

An idempotency key and request fingerprint are stored to prevent duplicate event creation.

Repeated requests with the same key and same request return the existing record.

### 6.7 No General-Purpose Update or Delete API

The application does not expose a general-purpose update or delete endpoint for audit records.

Redaction is a controlled operation that updates selected payload fields while retaining the original commitment and record hash.

## 7. Assessment Coverage and Limitations

### Scenario A — Audit Event Creation and Integrity Verification

Implemented capabilities:

- Audit event creation and storage.
- Idempotency protection.
- Filtering and pagination.
- Canonical JSON serialization.
- SHA-256 hash-chain verification.
- HMAC-SHA256 payload commitments.
- Payload-integrity verification.
- Tamper detection.

### Scenario B — Retention, Redaction, and Export

Implemented capabilities:

- Retention-based soft archiving.
- Excluding archived records from normal queries.
- Including archived records in verification.
- Structured payload redaction.
- Preservation of original payload commitment and record hash.
- Actor-based exports.
- Resource-based exports.
- Export chain metadata.

### Scenario C — Account-Access Compliance Reporting

Implemented capabilities:

- Account-access report generation.
- Actor-based grouping.
- Account/resource-based grouping.
- Access counts.
- First and last access timestamps.
- Optional date filters.
- READ and ADMIN authorization for the report endpoint.

The current report is a prototype and does not implement the complete normalized compliance requirement.

### Known Limitations

- H2 is used for the prototype database.
- Production deployment requires secure secret management and key rotation.
- Original redacted payload values cannot be recovered from the stored redacted payload.
- Independent recomputation of the original payload commitment requires the original payload and appropriate HMAC secret.
- Export bundles may contain unrelated preceding audit records.
- Signed boundary checkpoints are not implemented.
- Merkle proofs are not implemented.
- Authentication uses in-memory users.
- External identity-provider integration is not implemented.
- Resource-level ownership authorization is not implemented.
- Rate limiting and broader replay protections require further work.
- HTTPS and production transport configuration are deployment requirements.
- Production monitoring, alerting, backup, and recovery controls require further development.

## 8. Automated Testing

The project contains three automated test classes.

### 8.1 AuditLogServiceTest.java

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

### 8.2 HashingTest.java

8 test methods covering:

1. SHA-256 stability.
2. Field-boundary handling.
3. Payload-commitment stability.
4. Different secrets producing different commitments.
5. Different payloads producing different commitments.
6. Empty-secret validation.
7. Null-secret validation.
8. Commitment-based record-hash stability.

### 8.3 AuditSecurityTest.java

13 test methods covering:

1. Rejecting unauthenticated API requests.
2. Allowing authorized READ access.
3. Allowing READ access to verification.
4. Rejecting READ access to event creation.
5. Rejecting READ access to exports.
6. Rejecting READ access to archiving.
7. Allowing ADMIN event creation.
8. Allowing ADMIN exports.
9. Rejecting missing idempotency keys.
10. Rejecting blank idempotency keys.
11. Handling duplicate requests.
12. Rejecting blank event types.
13. Rejecting null payloads.

### 8.4 Current Test Inventory

| Test class | Reviewed test methods |
|---|---:|
| AuditLogServiceTest.java | 11 |
| HashingTest.java | 8 |
| AuditSecurityTest.java | 13 |
| **Total** | **32** |

The latest reviewed test sources contain 32 test methods.

The latest versions are pending final execution. This README does not claim that all 32 tests have passed.

### 8.5 Test Execution in Eclipse

1. Right-click the project in Eclipse.
2. Select **Run As**.
3. Select **Maven test**.
4. Wait for Maven to complete.
5. Confirm `BUILD SUCCESS`.
6. Review the test count, failures, errors, and skipped tests.

The automated tests use an in-memory H2 database where configured, avoiding changes to the local file-backed development database.

## 9. Direct Database Tamper Test

The following procedure demonstrates hash-chain tamper detection.

Perform this test only against a test database or a backed-up database copy.

1. Create audit events.
2. Call `/audit/verify` and confirm that the chain reports `intact: true`.
3. Stop the application.
4. Open the H2 database using an H2-compatible SQL client.
5. Execute the following SQL:

```sql
UPDATE audit_event
SET actor_id = 'tampered-user'
WHERE sequence_no = 1;
```

6. Restart the application.
7. Call `/audit/verify`.
8. Check the response for the first invalid sequence and the reported integrity violation.

This test demonstrates how unauthorized database modifications can be detected through hash-chain verification.

## 10. Security and Production Considerations

The prototype includes:

- HTTP Basic Authentication.
- Separate READ and ADMIN roles.
- Endpoint-level authorization.
- BCrypt password encoding.
- Stateless session management.
- Environment-based credentials.
- Environment-based HMAC secret configuration.
- Request validation.
- Bounded pagination.
- Idempotency-key validation.
- HMAC-SHA256 payload commitments.
- Payload-integrity verification.

Production deployment would additionally require:

- HTTPS.
- A production identity provider.
- Stronger resource-level authorization.
- Secure secret storage and key rotation.
- Restrictive database permissions.
- Encryption-at-rest configuration.
- Independent immutable checkpoints.
- Rate limiting and broader replay protections.
- Security-event monitoring and alerting.
- Backup and restore validation.
- Operational monitoring and incident-response procedures.

The current implementation is an assessment prototype and is not production-ready.

## 11. AI Usage and Engineering Responsibility

AI tools were used as development assistance during:

- Requirement analysis and decomposition.
- Architecture and implementation guidance.
- Code development and debugging.
- Test preparation and validation support.
- Documentation preparation.

Generated suggestions and code were reviewed and modified where necessary.

The developer remains responsible for the final implementation, testing, validation, and submission.

AI assistance and human review are documented separately in:

`docs/AI_USAGE_LOG.md`

## 12. Git and Repository

GitHub repository:

https://github.com/vdurgachittajallu123/audit-log-java-h2-eclipse

Check the current branch and working-tree status:

```bash
git status
```

Review recent commits:

```bash
git log --oneline -5
```

Stage and commit project changes only after final review and successful testing.

## 13. Final Project Summary

The Audit Log Service demonstrates a Spring Boot-based audit logging prototype with:

- Java 21 and Spring Boot.
- Maven project management.
- H2 database integration.
- REST API endpoints.
- SHA-256 hash-chain integrity.
- HMAC-SHA256 payload commitments.
- Payload-integrity verification.
- Spring Security authentication and authorization.
- READ and ADMIN roles.
- Idempotent event creation.
- Event filtering and pagination.
- Retention archiving.
- Structured payload redaction.
- Actor-based and resource-based exports.
- Account-access compliance reporting.
- Automated JUnit tests.
- Architecture and scenario documentation.
- AI usage documentation.
- Individual work attestation.

The implementation addresses the three assessment scenarios and documents its design decisions, trade-offs, and production limitations.