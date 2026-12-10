# Audit Log Service — Java / Maven / H2

## 1. Project Overview

This project is a Java-based audit logging service developed for the audit-log assessment. It uses Spring Boot, Maven, and a local file-backed H2 database. PostgreSQL installation is not required.

## 2. Requirements

- JDK 21
- Eclipse IDE with Maven support (m2e)
- Internet access for Maven dependency downloads during the first build

## 3. Import into Eclipse

1. Extract the project ZIP file.
2. In Eclipse, select **File → Import → Maven → Existing Maven Projects**.
3. Select the extracted project folder containing `pom.xml`.
4. Click **Finish** and wait for Maven dependencies to download.
5. Configure the environment variable described in the Database Configuration section.
6. Run `src/main/java/com/example/auditlog/AuditLogApplication.java` using **Run As → Java Application**.
7. The application runs at `http://localhost:8080`.

## 4. Database Configuration

The project uses a file-backed H2 database.

- JDBC URL: `jdbc:h2:file:./data/auditdb`
- Username: `sa`
- Password: blank (local development configuration)

### H2 Console

The H2 Console is available at:

`http://localhost:8080/h2-console`

Use the JDBC URL and credentials listed above.

### HMAC Secret Configuration

The application uses the `AUDIT_REDACTION_SECRET` environment variable to generate HMAC-SHA256 payload commitments.

Before running the application:

1. In Eclipse, open **Run → Run Configurations**.
2. Select the Spring Boot or Java application run configuration.
3. Open the **Environment** tab.
4. Add a variable named `AUDIT_REDACTION_SECRET`.
5. Set its value to a strong, locally generated secret.
6. Apply the changes and run the application.

Keep this secret private. Do not commit it to GitHub or include it in exported files.

The application property has an empty default. A valid secret is required for operations that create new HMAC payload commitments.

## 5. API Examples

### Create an audit event

```http
POST http://localhost:8080/audit
Content-Type: application/json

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

### Query and paginate audit events

```http
GET http://localhost:8080/audit?actorId=user-101&page=0&size=20

GET http://localhost:8080/audit?resourceType=CLIENT_ACCOUNT&resourceId=account-9001

GET http://localhost:8080/audit?eventType=USER_LOGIN&from=2026-01-01T00:00:00Z&to=2026-12-31T23:59:59Z
```

### Verify the hash chain

```http
GET http://localhost:8080/audit/verify
```

### Export audit events

```http
GET http://localhost:8080/audit/export/actor/user-101

GET http://localhost:8080/audit/export/resource/account-9001
```

### Retention and redaction

```http
POST http://localhost:8080/audit/retention/archive

POST http://localhost:8080/audit/3/redact
Content-Type: application/json

["accountNumber"]
```

### Account-access compliance report

```http
GET http://localhost:8080/audit/compliance/access-report

GET http://localhost:8080/audit/compliance/access-report?from=2026-01-01T00:00:00Z&to=2026-12-31T23:59:59Z
```

## 6. Design Choices

- The server assigns a timestamp if the caller does not provide one. A caller-supplied timestamp is accepted.
- A SHA-256 hash chain links each record to the previous record.
- Payloads are converted to canonical JSON with sorted object keys.
- An HMAC-SHA256 commitment is generated for the canonical payload using the configured secret.
- The record hash covers the previous hash, sequence number, event ID, event fields, payload commitment, and timestamp.
- Fields are length-prefixed before hashing to preserve field boundaries.
- A chain-head row is locked using `SELECT ... FOR UPDATE` in the same transaction as the insert to serialize writers.
- No general-purpose update or delete API is exposed for audit records.

## 7. Assessment Coverage and Limitations

### Scenario A

- Audit event creation and storage.
- Filtering and pagination.
- SHA-256 hash-chain verification.
- Tamper detection through hash-chain verification.

### Scenario B

- **Retention:** Expired records are marked as archived and excluded from normal queries while remaining available for chain verification.
- **Structured Redaction:** Selected payload fields can be redacted without changing the existing record hash.
- **Bulk Export:** Actor-based and resource-based exports include preceding chain records and chain metadata for verification.

### Scenario C

- The project includes an account-access audit reporting implementation.
- The report groups matching account-access events by actor and account/resource.
- Assumptions and design considerations for regulatory auditing are documented separately.

### Limitations

- H2 is used for the prototype database.
- Production deployment requires secure secret management.
- Independent verification of the original redacted payload commitment requires access to the appropriate HMAC secret.
- Export bundles include preceding chain records, which may contain unrelated audit information.
- Signed boundary checkpoints and Merkle proofs are not implemented.
- Authentication, authorization, production key management, and external immutable checkpoints require further development.

## 8. Testing

The project includes two automated JUnit test classes.

### AuditLogServiceTest.java

Tests covering:

1. Redaction without breaking the hash chain.
2. Archiving expired records and excluding them from normal queries.
3. Including archived records in hash-chain verification.
4. Actor-based and resource-based exports with chain metadata.

### HashingTest.java

Two automated tests covering the hashing functionality.

### Test Execution Summary

Total automated test cases: 6

AuditLogServiceTest.java: 4 passed

HashingTest.java: 2 passed

Total Passed: 6

Failed: 0

Test Result: All six automated JUnit test cases passed successfully.

The automated tests use an in-memory H2 database to avoid modifying the local file-backed development database.

Run the tests using **Run As → JUnit Test** in Eclipse, or use Maven:

```bash
mvn test
```

## 9. Direct Database Tamper Test

The following procedure demonstrates hash-chain tamper detection. Perform it only against a test database or a backed-up database copy.

1. Create audit events and verify that the chain reports `intact: true`.
2. Stop the application.
3. Open the H2 database using an H2-compatible SQL client.
4. Execute:

```sql
UPDATE audit_event
SET actor_id = 'tampered-user'
WHERE sequence_no = 1;
```

5. Restart the application and call `/audit/verify`.
6. Check the verification response for the first invalid sequence and the reported violation.

## 10. Security and Production Considerations

This project is a prototype and is not production-ready.

Production deployment would require:

- Authentication and role-based authorization.
- Secure storage and rotation of HMAC secrets.
- Restrictive database permissions.
- Encryption-at-rest configuration.
- External immutable checkpoints.
- Backup and restore validation.
- Monitoring, logging, and operational controls.

## 11. AI Usage and Engineering Responsibility

AI tools were used as development assistance during implementation, debugging, test preparation, and documentation.

Generated suggestions and code were reviewed and modified where necessary. The developer is responsible for the final implementation, testing, validation, and submission. AI usage is documented separately in `docs/AI_USAGE_LOG.md`.

## 12. Final Project Status

The prototype demonstrates audit event creation, querying, hash-chain verification, retention, structured redaction, bulk export, and account-access reporting.

The limitations listed above identify areas requiring further engineering before production deployment.# Audit Log Service — Java / Maven / H2

## 1. Project Overview

This project is a Java-based audit logging service developed for the audit-log assessment. It uses Spring Boot, Maven, and a local file-backed H2 database. PostgreSQL installation is not required.

## 2. Requirements

- JDK 21
- Eclipse IDE with Maven support (m2e)
- Internet access for Maven dependency downloads during the first build

## 3. Import into Eclipse

1. Extract the project ZIP file.
2. In Eclipse, select **File → Import → Maven → Existing Maven Projects**.
3. Select the extracted project folder containing `pom.xml`.
4. Click **Finish** and wait for Maven dependencies to download.
5. Configure the environment variables described in the Database and Security Configuration sections.
6. Run `src/main/java/com/example/auditlog/AuditLogApplication.java`.
7. The application runs at `http://localhost:8080`.

## 4. Database Configuration

The project uses a file-backed H2 database.

- JDBC URL: `jdbc:h2:file:./data/auditdb`
- Username: `sa`
- Password: blank (local development configuration)

### H2 Console

The H2 Console is available at:

`http://localhost:8080/h2-console`

Use the JDBC URL and credentials listed above.

### HMAC Secret Configuration

The application uses the `AUDIT_REDACTION_SECRET` environment variable to generate HMAC-SHA256 payload commitments.

Before running the application:

1. In Eclipse, open **Run → Run Configurations**.
2. Select the application run configuration.
3. Open the **Environment** tab.
4. Add a variable named `AUDIT_REDACTION_SECRET`.
5. Set its value to a strong, locally generated secret.
6. Apply the changes.

Keep this secret private. Do not commit it to GitHub or include it in exported files.

A valid secret is required for operations that create new HMAC payload commitments.

### Security Configuration

The API uses Spring Security with HTTP Basic Authentication.

Configure these environment variables in the Eclipse run configuration:

- `AUDIT_SECURITY_USERNAME` — audit API username.
- `AUDIT_SECURITY_PASSWORD` — strong private password.

The configured user is assigned the `AUDIT` role. Requests to `/audit/**` require authentication and this role.

The application uses BCrypt password encoding and stateless session management.

Do not commit credentials to GitHub.

## 5. API Examples

### Create an audit event

```http
POST http://localhost:8080/audit
Content-Type: application/json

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

### Query and paginate audit events

```http
GET http://localhost:8080/audit?actorId=user-101&page=0&size=20

GET http://localhost:8080/audit?resourceType=CLIENT_ACCOUNT&resourceId=account-9001

GET http://localhost:8080/audit?eventType=USER_LOGIN&from=2026-01-01T00:00:00Z&to=2026-12-31T23:59:59Z
```

### Verify the hash chain

```http
GET http://localhost:8080/audit/verify
```

### Export audit events

```http
GET http://localhost:8080/audit/export/actor/user-101

GET http://localhost:8080/audit/export/resource/account-9001
```

### Retention and redaction

```http
POST http://localhost:8080/audit/retention/archive

POST http://localhost:8080/audit/3/redact
Content-Type: application/json

["accountNumber"]
```

### Account-access compliance report

```http
GET http://localhost:8080/audit/compliance/access-report

GET http://localhost:8080/audit/compliance/access-report?from=2026-01-01T00:00:00Z&to=2026-12-31T23:59:59Z
```

## 6. Design Choices

- The server assigns a timestamp if the caller does not provide one. A caller-supplied timestamp is accepted.
- A SHA-256 hash chain links each record to the previous record.
- Payloads are converted to canonical JSON with sorted object keys.
- An HMAC-SHA256 commitment is generated for the canonical payload using the configured secret.
- The record hash covers the previous hash, sequence number, event ID, event fields, payload commitment, and timestamp.
- Fields are length-prefixed before hashing to preserve field boundaries.
- A chain-head row is locked using `SELECT ... FOR UPDATE` in the same transaction as the insert to serialize writers.
- No general-purpose update or delete API is exposed for audit records.
- HTTP Basic Authentication protects the audit API, with role-based access restricted to the `AUDIT` role.

## 7. Assessment Coverage and Limitations

### Scenario A

- Audit event creation and storage.
- Filtering and pagination.
- SHA-256 hash-chain verification.
- Tamper detection through hash-chain verification.

### Scenario B

- **Retention:** Expired records are marked as archived and excluded from normal queries while remaining available for chain verification.
- **Structured Redaction:** Selected payload fields can be redacted without changing the existing record hash.
- **Bulk Export:** Actor-based and resource-based exports include preceding chain records and chain metadata for verification.

### Scenario C

- The project includes an account-access audit reporting implementation.
- The report groups matching account-access events by actor and account/resource.
- Assumptions and design considerations for regulatory auditing are documented separately.

### Limitations

- H2 is used for the prototype database.
- Production deployment requires secure secret management.
- Independent verification of the original redacted payload commitment requires access to the appropriate HMAC secret.
- Export bundles include preceding chain records, which may contain unrelated audit information.
- Signed boundary checkpoints and Merkle proofs are not implemented.
- The current authentication implementation uses one in-memory user and requires a more complete user-management and authorization solution for production.

## 8. Testing

The project includes three automated JUnit test classes.

### AuditLogServiceTest.java

Nine automated tests covering:

1. Redaction without breaking the hash chain.
2. Archiving expired records and excluding them from normal queries.
3. Including archived records in hash-chain verification.
4. Actor-based and resource-based exports with chain metadata.
5. Rejecting negative page numbers.
6. Rejecting zero page size.
7. Rejecting page sizes above 200.
8. Detecting tampered records.
9. Grouping account-access events correctly.

### HashingTest.java

Two automated tests covering:

1. Field-boundary handling.
2. SHA-256 hash stability.

### AuditSecurityTest.java

Four automated tests covering:

1. Rejecting unauthenticated API requests.
2. Allowing authenticated audit users.
3. Rejecting blank event types.
4. Rejecting requests with null payloads.

### Automated Test Execution Summary

- AuditLogServiceTest.java: 9 passed
- HashingTest.java: 2 passed
- AuditSecurityTest.java: 4 passed

**Total automated tests: 15**

**Passed: 15**

**Failed: 0**

The automated tests use an in-memory H2 database to avoid modifying the local file-backed development database.

Run the tests using **Run As → JUnit Test** in Eclipse, or use Maven:

```bash
mvn test
```

### Manual API Testing Using Postman

The following API operations were manually tested using Postman against the running application.

| Test | Expected result | Actual result |
|---|---|---|
| GET `/audit` without authentication | 401 Unauthorized | Passed |
| GET `/audit` with authentication | 200 OK | Passed |
| POST `/audit` with valid data | 201 Created | Passed |
| GET `/audit/verify` | Hash chain intact | Passed |
| GET `/audit/export/actor/user001` | Actor export returned | Passed |
| GET `/audit/export/resource/acc001` | Resource export returned | Passed |
| GET `/audit?actorId=user001` | Filtered records returned | Passed |
| POST `/audit/2/redact` | 200 OK | Passed |
| GET `/audit/verify` after redaction | Hash chain remains intact | Passed |

**Postman Redaction Validation**

A test audit event was created with the following payload:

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

## 9. Direct Database Tamper Test

The following procedure demonstrates hash-chain tamper detection. Perform it only against a test database or a backed-up database copy.

1. Create audit events and verify that the chain reports `intact: true`.
2. Stop the application.
3. Open the H2 database using an H2-compatible SQL client.
4. Execute:

```sql
UPDATE audit_event
SET actor_id = 'tampered-user'
WHERE sequence_no = 1;
```

5. Restart the application and call `/audit/verify`.
6. Check the verification response for the first invalid sequence and the reported violation.

## 10. Security and Production Considerations

This project is a prototype and is not production-ready.

The prototype includes:

- HTTP Basic Authentication.
- Role-based authorization for the audit API.
- BCrypt password encoding.
- Stateless session management.
- Environment-based security credentials and HMAC secret configuration.

Production deployment would additionally require:

- HTTPS.
- A complete user-management and authorization system.
- Secure storage and rotation of HMAC secrets.
- Restrictive database permissions.
- Encryption-at-rest configuration.
- External immutable checkpoints.
- Backup and restore validation.
- Monitoring, logging, and operational controls.

## 11. AI Usage and Engineering Responsibility

AI tools were used as development assistance during implementation, debugging, test preparation, and documentation.

Generated suggestions and code were reviewed and modified where necessary. The developer is responsible for the final implementation, testing, validation, and submission. AI usage is documented separately in `docs/AI_USAGE_LOG.md`.

## 12. Final Project Status

The prototype demonstrates audit event creation, querying, hash-chain verification, retention, structured redaction, bulk export, account-access reporting, and API authentication.

Automated JUnit testing and manual Postman validation were performed.

The limitations listed above identify areas requiring further engineering before production deployment.