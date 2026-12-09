# Architecture
- `AuditController`: HTTP endpoints.
- `AuditLogService`: transactional append, query, verification, export.
- `JdbcTemplate`: SQL access to H2.
- `CanonicalJson` and `Hashing`: stable payload encoding and SHA-256.
- `chain_state`: singleton global chain head.
- `audit_event`: event rows with sequence and hash metadata.

The global chain gives straightforward ordering but serializes writes. H2 is a local assessment database, not a production recommendation. A database administrator can still tamper with rows; production needs restricted roles, signed checkpoints stored independently, monitoring, and separation of duties.
