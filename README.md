# Audit Log Service — Java / Maven / H2

This is an importable starter project for the audit-log assessment. It uses a local file-backed H2 database; PostgreSQL installation is not required.

## Requirements
- JDK 21
- Eclipse IDE with Maven support (m2e)
- Internet access for Maven dependency downloads on first build

## Import into Eclipse
1. Extract the ZIP.
2. In Eclipse select **File → Import → Maven → Existing Maven Projects**.
3. Select the extracted project folder containing `pom.xml`.
4. Finish and wait for Maven dependencies.
5. Run `src/main/java/com/example/auditlog/AuditLogApplication.java` using **Run As → Java Application**.
6. Open `http://localhost:8080`.

## API examples

Create event:
```http
POST http://localhost:8080/audit
Content-Type: application/json

{"eventType":"USER_LOGIN","actorId":"user-101","resourceType":"CLIENT_ACCOUNT","resourceId":"account-9001","payload":{"ipAddress":"192.0.2.10","result":"SUCCESS"}}
```

Query and paginate:
```http
GET http://localhost:8080/audit?actorId=user-101&page=0&size=20
GET http://localhost:8080/audit?resourceType=CLIENT_ACCOUNT&resourceId=account-9001
GET http://localhost:8080/audit?eventType=USER_LOGIN&from=2026-01-01T00:00:00Z&to=2026-12-31T23:59:59Z
```

Verify and export:
```http
GET http://localhost:8080/audit/verify
GET http://localhost:8080/audit/export/actor/user-101
GET http://localhost:8080/audit/export/resource/account-9001
```

## Direct database tamper test
1. Create two events and verify `intact: true`.
2. Stop the app.
3. Open the H2 database with an H2-compatible SQL client. JDBC URL: `jdbc:h2:file:./data/auditdb`; username `sa`; blank password.
4. Run `UPDATE audit_event SET actor_id='tampered-user' WHERE sequence_no=1;`.
5. Restart and call `/audit/verify`; the first changed record should report `RECORD_CONTENT_HASH_MISMATCH`.

## Design choices
- Server assigns timestamp if caller omits it; a caller-supplied timestamp is accepted.
- SHA-256 hash chain. Hash covers previous hash, sequence, UUID, event fields, canonical JSON payload, and timestamp. Each field is length-prefixed before hashing.
- A single chain-head row is locked with `SELECT ... FOR UPDATE` in the same transaction as insert to serialize writers.
- No update/delete API is exposed. This is not a complete security boundary; production requires restrictive database permissions and independent checkpoints.

## Assessment coverage and limitations
- Scenario A starter: append, filter query, pagination, chain verification, and tamper demonstration.
- Scenario B: actor/resource export endpoints are scaffolded. Filtered exports retain original sequence and hash metadata, but cannot independently prove omitted links. Complete with full contiguous chain segments plus signed boundary checkpoints, or Merkle proofs. Retention is not implemented. Redaction is not implemented; a defensible design is per-record envelope encryption, hashing immutable ciphertext/metadata, and destroying the data-encryption key on approved redaction while appending a redaction event.
- Scenario C: see `docs/SCENARIO_C.md` for ambiguities and a proposed normalized requirement. The prototype maps the core event fields but does not implement a full regulatory workflow.
- Not production-ready: no authentication/authorization, production key management, encryption-at-rest configuration, rate limits, observability, backup/restore tests, multi-node sequencing, or immutable external checkpoints.

## Your assessment work
This is a starter, not a finished submission. Review and run it, add integration and concurrency tests, implement and validate remaining scope, maintain your own progressive private Git commits, and honestly record AI use. Complete `ATTESTATION_TEMPLATE.md` only if its statement is accurate for your work.
