# Audit Log Service — Java / Maven / H2

This project is a Java-based audit logging service developed for the audit-log assessment. It uses a local file-backed H2 database. PostgreSQL installation is not required.

## Requirements

- JDK 21
- Eclipse IDE with Maven support (m2e)
- Internet access for Maven dependency downloads on the first build

## Import into Eclipse

1. Extract the project ZIP file.
2. In Eclipse, select **File → Import → Maven → Existing Maven Projects**.
3. Select the extracted project folder containing `pom.xml`.
4. Click **Finish** and wait for Maven dependencies to download.
5. Run `src/main/java/com/example/auditlog/AuditLogApplication.java` using **Run As → Java Application**.
6. The application runs on `http://localhost:8080`.

## Database Configuration

The project uses a file-backed H2 database.

- JDBC URL: `jdbc:h2:file:./data/auditdb`
- Username: `sa`
- Password: blank (local development configuration)

The H2 Console is available at:

`http://localhost:8080/h2-console`

## API Examples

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

## Design Choices

- The server assigns a timestamp if the caller does not provide one. A caller-supplied timestamp is accepted.
- A SHA-256 hash chain links each record to the previous record.
- The record hash covers the previous hash, sequence number, UUID, event fields, canonical JSON payload, and timestamp.
- Fields are length-prefixed before hashing to preserve field boundaries.
- A chain-head row is locked using `SELECT ... FOR UPDATE` in the same transaction as the insert to serialize writers.
- No update or delete API is exposed for audit records.

## Assessment Coverage and Limitations

### Scenario A

- Audit event creation and storage.
- Filtering and pagination.
- SHA-256 hash-chain verification.
- Tamper detection through hash-chain verification.

### Scenario B

- **Retention:** Expired records are archived and excluded from normal queries while remaining available for chain verification.
- **Structured Redaction:** Selected payload fields can be redacted without changing the existing record hash.
- **Bulk Export:** Actor-based and resource-based exports include chain metadata for verification.

### Scenario C

- The project includes an account-access audit reporting implementation.
- Assumptions and design considerations for regulatory auditing are documented separately.

### Limitations

- H2 is used for the prototype database.
- Production deployment requires secure secret management.
- Independent verification of redacted original payloads requires access to the appropriate HMAC secret.
- Export bundles include chain metadata, but recipients need the relevant verification material to independently validate all aspects of the records.
- Authentication, authorization, production key management, and external immutable checkpoints require further development.

## Testing

The project includes automated tests covering:

1. Redaction without breaking the hash chain.
2. Archiving expired records and excluding them from normal queries.
3. Including archived records in hash-chain verification.
4. Actor-based and resource-based exports with chain metadata.

The automated tests use an in-memory H2 database to avoid modifying the local file-backed development database.

Run the tests using **Run As → JUnit Test** in Eclipse, or use Maven:

```bash
mvn test
```

## Direct Database Tamper Test

The following procedure can be used to demonstrate hash-chain tamper detection. Perform it only against a test database or a backed-up database copy.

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

## Security and Production Considerations

This project is a prototype and is not production-ready.

Production deployment would require:

- Authentication and role-based authorization.
- Secure storage and rotation of HMAC secrets.
- Restrictive database permissions.
- Encryption-at-rest configuration.
- External immutable checkpoints.
- Backup and restore validation.
- Monitoring, logging, and operational controls.

## AI Usage and Engineering Responsibility

AI tools were used as development assistance during implementation, debugging, test preparation, and documentation.

All generated suggestions and code must be reviewed and validated by the developer. AI usage and the final implementation should be accurately documented as part of the assessment submission.

## Final Project Status

The prototype demonstrates audit event creation, querying, hash-chain verification, retention, structured redaction, bulk export, and account-access reporting.

The limitations listed above identify areas that require further engineering before production deployment.