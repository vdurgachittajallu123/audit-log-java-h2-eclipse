# Audit Log Service — Java / Spring Boot / H2

## 1. Project Overview

The Audit Log Service is a Java-based backend application developed for the Audit Log Service engineering assessment.

The application provides a secure and tamper-evident audit logging system using cryptographic hash chains. It supports audit event creation, event retrieval, filtering, pagination, integrity verification, retention archiving, structured payload redaction, bulk exports, and account-access compliance reporting.

The primary objective is to maintain reliable audit records, detect unauthorized modifications, and provide verifiable audit information.

## 2. Technology Stack and Frameworks

The project uses the following technologies and frameworks:

| Technology / Framework | Version | Purpose |
|---|---|---|
| Java | 21 | Core programming language |
| Spring Boot | 3.4.3 | Backend application framework |
| Spring Web | Spring Boot 3.4.3 | REST API development |
| Spring Security | Spring Boot 3.4.3 | Authentication and authorization |
| Spring Validation | Spring Boot 3.4.3 | Request validation |
| Spring JDBC | Spring Boot 3.4.3 | Database operations |
| H2 Database | Project dependency | Embedded database |
| Maven | Project build tool | Dependency and build management |
| JUnit 5 | Project dependency | Automated testing |
| Spring Security Test | Project dependency | Security testing |
| Jackson | Project dependency | JSON serialization and processing |
| SHA-256 | Java Cryptography APIs | Audit record hashing |
| HMAC-SHA256 | Java Cryptography APIs | Payload integrity commitments |
| Git | Version control | Source code management |
| GitHub | Remote repository | Project hosting and development history |
| Postman | API testing tool | Manual API validation |
| Eclipse IDE | Development environment | Java application development |

## 3. Key Features

- Audit event creation and storage.
- Unique event IDs and sequential record numbers.
- Cryptographic SHA-256 hash-chain implementation.
- HMAC-SHA256 payload commitments.
- Audit event filtering and pagination.
- Hash-chain integrity verification.
- Detection of tampered audit records.
- Retention-based record archiving.
- Structured payload redaction.
- Actor-based and resource-based audit exports.
- Account-access compliance reporting.
- HTTP Basic Authentication.
- Role-based access protection.
- Automated JUnit testing.

## 4. Prerequisites

Install the following before running the application:

- JDK 21
- Eclipse IDE with Maven support
- Git
- Postman (for manual API testing)
- Internet access for Maven dependency downloads during the first build

Verify Java installation:

```bash
java -version
```

Verify Maven installation:

```bash
mvn -version
```

## 5. Project Structure

```text
audit-log-java-h2/
│
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── com/example/auditlog/
│   │   │       ├── config/
│   │   │       │   └── SecurityConfig.java
│   │   │       ├── controller/
│   │   │       │   └── AuditLogController.java
│   │   │       ├── service/
│   │   │       │   ├── AuditLogService.java
│   │   │       │   └── Hashing.java
│   │   │       └── ...
│   │   │
│   │   └── resources/
│   │       ├── application.yml
│   │       ├── application.properties
│   │       └── schema.sql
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
│   ├── AI_USAGE_LOG.md
│   └── FINAL_ENGINEERING_SUMMARY.md
│
├── ATTESTATION.md
├── README.md
└── pom.xml
```

## 6. Import and Run the Application in Eclipse

1. Extract the project ZIP file.
2. Open Eclipse IDE.
3. Select **File → Import → Maven → Existing Maven Projects**.
4. Select the project folder containing `pom.xml`.
5. Click **Finish**.
6. Wait for Maven dependencies to download.
7. Configure the required environment variables.
8. Open `AuditLogApplication.java`.
9. Right-click and select **Run As → Java Application**.
10. The application starts on port 8080.

Application URL:

```text
http://localhost:8080
```

## 7. Database Configuration

The project uses a file-backed H2 database.

Database configuration:

```text
JDBC URL: jdbc:h2:file:./data/auditdb;AUTO_SERVER=TRUE
Username: sa
Password: blank
```

### H2 Database Console

The H2 Console is available at:

```text
http://localhost:8080/h2-console
```

Use the configured JDBC URL and credentials to connect.

### HMAC Secret Configuration

The application uses the `AUDIT_REDACTION_SECRET` environment variable to generate HMAC-SHA256 payload commitments.

Configure the following environment variable in Eclipse:

1. Open **Run → Run Configurations**.
2. Select the application run configuration.
3. Open the **Environment** tab.
4. Add the variable:

```text
AUDIT_REDACTION_SECRET=your-strong-random-secret
```

5. Apply the changes and run the application.

Keep this secret private. Never commit the actual secret to GitHub.

A valid secret is required for operations that create new HMAC payload commitments.

### Security Configuration

The application uses Spring Security with HTTP Basic Authentication.

Configure these environment variables in Eclipse:

```text
AUDIT_SECURITY_USERNAME=audituser
AUDIT_SECURITY_PASSWORD=your-secure-password
```

The configured user is assigned the `AUDIT` role.

Requests to `/audit/**` require authentication and the appropriate role.

The application uses BCrypt password encoding and stateless session management.

Do not commit actual credentials to GitHub.

## 8. Application Architecture

The application follows a layered architecture.

### Controller Layer

Responsible for:

- Receiving HTTP requests.
- Handling API endpoints.
- Validating request data.
- Returning API responses.

### Service Layer

Responsible for:

- Creating audit events.
- Maintaining hash-chain integrity.
- Processing audit queries.
- Archiving expired records.
- Redacting payload fields.
- Generating audit exports.
- Producing account-access reports.
- Verifying audit records.

### Database Layer

Responsible for storing:

- Audit events.
- Chain state.
- Record sequence numbers.
- Previous hashes.
- Record hashes.
- Payload commitments.
- Archival status.

### Security Layer

Responsible for:

- HTTP Basic Authentication.
- Password encoding.
- Role-based API access.
- Stateless security configuration.

## 9. API Endpoints

Base URL:

```text
http://localhost:8080
```

All `/audit/**` API endpoints require valid Basic Authentication credentials and the `AUDIT` role.

### 9.1 Create an Audit Event

**Method:** POST

**Endpoint:**

```text
/audit
```

Example request:

```json
{
  "eventType": "USER_LOGIN",
  "actorId": "user001",
  "resourceType": "ACCOUNT",
  "resourceId": "acc001",
  "payload": {
    "action": "login",
    "status": "SUCCESS"
  }
}
```

The endpoint creates a new audit event and adds it to the hash chain.

### 9.2 Retrieve Audit Events

**Method:** GET

**Endpoint:**

```text
/audit
```

Supported query parameters:

- `actorId`
- `resourceType`
- `resourceId`
- `eventType`
- `from`
- `to`
- `page`
- `size`

Example:

```text
GET /audit?actorId=user001&page=0&size=10
```

The API supports filtering and pagination.

Page numbering starts from zero. Page size must be between 1 and 200.

### 9.3 Verify Hash-Chain Integrity

**Method:** GET

**Endpoint:**

```text
/audit/verify
```

This endpoint verifies:

- Sequence continuity.
- Previous-hash consistency.
- Record-hash integrity.
- Payload commitment integrity.

Example successful response:

```json
{
  "intact": true,
  "firstInvalidSequence": null,
  "violation": null,
  "recordsChecked": 2
}
```

### 9.4 Export Audit Events by Actor

**Method:** GET

**Endpoint:**

```text
/audit/export/actor/{actorId}
```

Example:

```text
GET /audit/export/actor/user001
```

The export includes matching audit records and the required chain metadata for verification.

### 9.5 Export Audit Events by Resource

**Method:** GET

**Endpoint:**

```text
/audit/export/resource/{resourceId}
```

Example:

```text
GET /audit/export/resource/acc001
```

The export includes matching records and chain information.

**Export consideration:** The verifiable chain information can include records unrelated to the requested actor or resource. Review privacy implications before sharing exported information.

### 9.6 Archive Expired Audit Records

**Method:** POST

**Endpoint:**

```text
/audit/retention/archive
```

The endpoint archives records older than the configured retention period.

Default retention period:

```text
365 days
```

Archived records are excluded from normal queries but remain available for hash-chain verification.

### 9.7 Redact Sensitive Payload Fields

**Method:** POST

**Endpoint:**

```text
/audit/{sequence}/redact
```

Example:

```text
POST /audit/2/redact
```

Request body:

```json
[
  "status"
]
```

The requested top-level payload fields are replaced with:

```text
[REDACTED]
```

The original payload commitment and record hash are preserved so that redaction does not break the existing hash chain.

### 9.8 Generate Account-Access Compliance Report

**Method:** GET

**Endpoint:**

```text
/audit/compliance/access-report
```

Optional query parameters:

- `from`
- `to`

Example:

```text
GET /audit/compliance/access-report?from=2026-01-01T00:00:00Z&to=2026-12-31T23:59:59Z
```

The report uses `ACCOUNT_ACCESS` events associated with `ACCOUNT` resources.

It groups events by actor and account resource and provides:

- Access count.
- First access timestamp.
- Last access timestamp.

## 10. Hash-Chain Integrity

The application uses a cryptographic hash chain to make audit records tamper-evident.

Each audit record is linked to the previous record through its hash.

Conceptual representation:

```text
Record 1
   |
   v
Record 2
   |
   v
Record 3
   |
   v
Record 4
```

The record hash depends on the previous hash and the current record's relevant audit information.

The implementation uses:

- SHA-256 for record hashing.
- HMAC-SHA256 for payload commitments.
- Canonical JSON representation for consistent payload processing.
- Sequence numbers to maintain record order.
- Length-prefixed fields to preserve field boundaries.
- Database locking to coordinate concurrent writers.

If a record is modified without following the integrity rules, the verification endpoint can detect the inconsistency.

## 11. Payload Redaction and Integrity

Sensitive payload fields can be redacted without changing the original hash-chain commitment.

The service uses an HMAC-based payload commitment to separate the integrity verification of the original payload from its displayed representation.

During redaction:

1. The requested top-level payload fields are identified.
2. Their values are replaced with `[REDACTED]`.
3. The original payload commitment is retained.
4. The existing record hash remains unchanged.
5. Hash-chain verification can still succeed.

The current implementation supports top-level payload field redaction. It does not provide arbitrary nested-field redaction.

## 12. Assessment Scenario Coverage

### Scenario A — Core Audit Logging

Implemented functionality:

- Audit event creation and storage.
- Event retrieval.
- Filtering by actor, resource, event type, and time.
- Pagination.
- SHA-256 hash-chain implementation.
- Hash-chain integrity verification.
- Tamper detection.

### Scenario B — Retention and Privacy

Implemented functionality:

- Retention-based record archiving.
- Exclusion of archived records from normal queries.
- Inclusion of archived records in integrity verification.
- Structured payload redaction.
- Actor-based audit exports.
- Resource-based audit exports.
- Export verification metadata.

### Scenario C — Compliance Reporting

Implemented functionality:

- Account-access event filtering.
- Grouping records by actor and account resource.
- Access count calculation.
- First and last access timestamps.
- Date-range filtering.

The compliance-reporting implementation reflects the interpretation and assumptions used during development.

## 13. Automated Testing

The project includes three automated JUnit test classes.

### AuditLogServiceTest.java — 9 Tests

1. `redactionDoesNotBreakHashChain`
2. `expiredRecordsAreArchivedAndHiddenFromQueries`
3. `archivedRecordsAreIncludedInVerification`
4. `actorAndResourceExportsContainChainMetadata`
5. `negativePageNumberIsRejected`
6. `zeroPageSizeIsRejected`
7. `pageSizeAbove200IsRejected`
8. `tamperedRecordIsDetectedByVerification`
9. `accountAccessReportGroupsEventsCorrectly`

### HashingTest.java — 2 Tests

1. `sha256IsStable`
2. `fieldBoundariesMatter`

### AuditSecurityTest.java — 4 Tests

1. `unauthenticatedUserCannotAccessAuditApi`
2. `authenticatedUserCanAccessAuditApi`
3. `blankEventTypeIsRejected`
4. `nullPayloadIsRejected`

### Automated Test Execution Summary

| Test Class | Tests |
|---|---:|
| AuditLogServiceTest.java | 9 |
| HashingTest.java | 2 |
| AuditSecurityTest.java | 4 |
| **Total** | **15** |

Reported local development test result:

```text
Tests run: 15
Failures: 0
Errors: 0
```

The automated tests use an in-memory H2 database to avoid modifying the local file-backed development database.

Run automated tests using Eclipse **Run As → JUnit Test**, or execute:

```bash
mvn test
```

Run the test command locally to verify the current project state.

## 14. Manual API Testing Using Postman

The following API operations were manually tested using Postman against the running application.

| Test | Expected Result | Actual Result |
|---|---|---|
| GET `/audit` without authentication | 401 Unauthorized | Passed |
| GET `/audit` with valid authentication | 200 OK | Passed |
| POST `/audit` with valid data | 201 Created | Passed |
| GET `/audit/verify` | Hash chain intact | Passed |
| GET `/audit/export/actor/user001` | Actor export returned | Passed |
| GET `/audit/export/resource/acc001` | Resource export returned | Passed |
| GET `/audit?actorId=user001` | Filtered records returned | Passed |
| POST `/audit/2/redact` | 200 OK | Passed |
| GET `/audit/verify` after redaction | Hash chain remains intact | Passed |

### Postman Redaction Validation

A test audit event was created with this payload:

```json
{
  "action": "login",
  "status": "success"
}
```

The redaction request replaced the `status` value with `[REDACTED]`.

The resulting record retained its original record hash and previous hash.

The subsequent hash-chain verification returned:

```json
{
  "intact": true,
  "firstInvalidSequence": null,
  "violation": null,
  "recordsChecked": 2
}
```

**Result:** Manual Postman validation confirmed successful authentication, event creation, querying, exports, payload redaction, and hash-chain verification.

Manual Postman checks are separate from the automated JUnit test methods.

## 15. Direct Database Tamper Test

The following procedure demonstrates hash-chain tamper detection.

Perform this test only against a test database or a backed-up database copy.

1. Create audit events and verify that the chain reports `intact: true`.
2. Stop the application.
3. Open the H2 database using an H2-compatible SQL client.
4. Execute the following SQL:

```sql
UPDATE audit_event
SET actor_id = 'tampered-user'
WHERE sequence_no = 1;
```

5. Restart the application.
6. Call `/audit/verify`.
7. Check the verification response for the first invalid sequence and the reported violation.

## 16. Security and Production Considerations

The project is an assessment prototype and is not production-ready.

### Implemented Security Features

- HTTP Basic Authentication.
- Role-based authorization for the audit API.
- BCrypt password encoding.
- Stateless session management.
- Environment-based security credentials.
- Environment-based HMAC secret configuration.
- Required authentication for audit API endpoints.

### Production Improvements

Production deployment would additionally require:

- HTTPS.
- A complete user-management and authorization system.
- More granular resource-level access control.
- Secure storage and rotation of HMAC secrets.
- Rate limiting and request-size restrictions.
- Restrictive database permissions.
- Encryption-at-rest configuration.
- External immutable checkpoints.
- Backup and restore validation.
- Monitoring and operational controls.
- Additional security and authorization tests.

## 17. Design Decisions and Trade-offs

### H2 Database

H2 was selected to keep the prototype easy to run without requiring an external database installation.

### Hash-Chain Design

The hash chain provides tamper-evident record linking and supports integrity verification.

### Database Locking

A singleton chain-state row is locked during record creation to coordinate sequence assignment and hash-chain updates.

### Payload Commitments

HMAC-SHA256 commitments allow displayed payload fields to be redacted while retaining the original integrity commitment.

### Archiving

Archiving hides expired records from normal queries while preserving them for verification.

### Authentication

Spring Security and HTTP Basic Authentication provide a simple authentication mechanism for the assessment prototype.

## 18. Known Limitations and Future Improvements

The following improvements would be appropriate before production deployment:

- Replace in-memory authentication with a production identity provider.
- Add granular resource-level authorization.
- Add rate limiting and request-size limits.
- Add additional validation for timestamps, date ranges, and payload sizes.
- Extend redaction to nested payload fields if required.
- Add more security tests for invalid credentials and unauthorized roles.
- Add additional tests for export, archive, and redaction authorization.
- Consider an external database for production use.
- Define operational backup, monitoring, and recovery procedures.
- Review export privacy requirements and access controls.
- Implement external immutable checkpoints if required.

## 19. AI Usage and Engineering Documentation

The project includes the following supporting documentation:

| File | Description |
|---|---|
| `ATTESTATION.md` | Individual work and authorship attestation |
| `docs/AI_USAGE_LOG.md` | Summary of AI assistance and human review |
| `docs/FINAL_ENGINEERING_SUMMARY.md` | Architecture, implementation, testing, decisions, and limitations |

AI assistance was used during development for:

- Requirement analysis and decomposition.
- Architecture and implementation guidance.
- Code development and debugging.
- Test preparation and validation support.
- Documentation preparation.

Generated suggestions and code were reviewed and modified where necessary.

The developer remains responsible for the final implementation, testing, validation, and submission.

The AI usage log is a development summary, not a verbatim conversation transcript.

## 20. Git Commands

Check the current branch and working-tree status:

```bash
git status
```

Stage project changes:

```bash
git add .
```

Commit changes:

```bash
git commit -m "Update audit log service documentation"
```

Push changes to GitHub:

```bash
git push origin main
```

Check recent commits:

```bash
git log --oneline -5
```

## 21. GitHub Repository

Repository:

https://github.com/vdurgachittajallu123/audit-log-java-h2-eclipse

## 22. Final Project Summary

The Audit Log Service demonstrates a Spring Boot-based audit logging prototype with cryptographic hash-chain integrity, secure API access, event filtering, pagination, retention archiving, payload redaction, verifiable exports, and account-access compliance reporting.

The project includes:

- Java and Spring Boot implementation.
- H2 database integration.
- REST API endpoints.
- SHA-256 and HMAC-SHA256 integrity mechanisms.
- Spring Security authentication and authorization.
- Automated JUnit tests.
- Manual Postman validation.
- Architecture and engineering documentation.
- AI usage documentation.
- Individual work attestation.

The implementation addresses the three assessment scenarios and documents its design decisions, trade-offs, and production limitations.

The prototype demonstrates the development process and engineering decisions required to build a tamper-evident audit logging service.