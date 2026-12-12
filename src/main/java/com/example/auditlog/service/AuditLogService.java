package com.example.auditlog.service;

import com.example.auditlog.api.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import jakarta.annotation.PostConstruct;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

@Service
public class AuditLogService {

    private static final String GENESIS = "GENESIS";
    private static final String REDACTED = "[REDACTED]";

    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    @Value("${audit.retention.days:365}")
    private int retentionDays;

    @Value("${audit.redaction.secret}")
    private String redactionSecret;

    public AuditLogService(JdbcTemplate jdbc, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    @PostConstruct
    public void validateRedactionSecret() {
        if (redactionSecret == null || redactionSecret.isBlank()) {
            throw new IllegalStateException(
                "AUDIT_REDACTION_SECRET must not be empty."
            );
        }

        byte[] secretBytes =
            redactionSecret.getBytes(StandardCharsets.UTF_8);

        if (secretBytes.length < 32) {
            throw new IllegalStateException(
                "AUDIT_REDACTION_SECRET must contain at least 32 bytes."
            );
        }
    }

    // Append an audit event with idempotency protection.
    @Transactional
    public AppendResult append(
            CreateAuditEventRequest r,
            String idempotencyKey) {

        if (idempotencyKey == null || idempotencyKey.isBlank()
                || idempotencyKey.length() > 100) {
            throw new IllegalArgumentException(
                "Idempotency key must contain 1 to 100 characters"
            );
        }

        Head h = jdbc.queryForObject(
            "SELECT last_sequence,last_hash FROM chain_state " +
            "WHERE id=1 FOR UPDATE",
            (rs, n) -> new Head(
                rs.getLong(1),
                rs.getString(2)
            )
        );

        String payload =
            CanonicalJson.canonicalize(r.payload(), mapper);

        Map<String, Object> requestData = new LinkedHashMap<>();
        requestData.put("eventType", r.eventType());
        requestData.put("actorId", r.actorId());
        requestData.put("resourceType", r.resourceType());
        requestData.put("resourceId", r.resourceId());
        requestData.put("payload", r.payload());
        requestData.put("timestamp", r.timestamp());

        String fingerprint;

        try {
            String canonicalRequest =
                CanonicalJson.canonicalize(requestData, mapper);

            byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(
                    canonicalRequest.getBytes(StandardCharsets.UTF_8)
                );

            fingerprint = HexFormat.of().formatHex(digest);

        } catch (Exception e) {
            throw new IllegalStateException(
                "Unable to create request fingerprint", e
            );
        }

        List<String> existingFingerprints = jdbc.query(
            "SELECT idempotency_fingerprint FROM audit_event " +
            "WHERE idempotency_key=?",
            (rs, n) -> rs.getString(1),
            idempotencyKey
        );

        if (!existingFingerprints.isEmpty()) {

            if (!fingerprint.equals(existingFingerprints.get(0))) {
                throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Idempotency-Key already used with different request data"
                );
            }

            AuditEventResponse existing = jdbc.queryForObject(
                "SELECT * FROM audit_event WHERE idempotency_key=?",
                eventMapper(),
                idempotencyKey
            );

            return new AppendResult(existing, false);
        }

        long seq = h.sequence + 1;
        String id = UUID.randomUUID().toString();

        Instant ts = (r.timestamp() == null
            ? Instant.now()
            : r.timestamp()).truncatedTo(ChronoUnit.MICROS);

        String time = ts.toString();

        String commitment = Hashing.payloadCommitment(
            payload, redactionSecret
        );

        // Initially, integrity matches the original payload commitment.
        String integrity = Hashing.payloadCommitment(
            payload, redactionSecret
        );

        String hash = Hashing.hashRecordWithCommitment(
            h.hash,
            seq,
            id,
            r.eventType(),
            r.actorId(),
            r.resourceType(),
            r.resourceId(),
            commitment,
            time
        );

        jdbc.update(
            "INSERT INTO audit_event(" +
            "sequence_no,event_id,event_type,actor_id," +
            "resource_type,resource_id,payload_json,occurred_at," +
            "previous_hash,record_hash,payload_commitment," +
            "payload_integrity,archived,idempotency_key," +
            "idempotency_fingerprint) " +
            "VALUES(?,?,?,?,?,?,?,?,?,?,?,?,FALSE,?,?)",
            seq,
            id,
            r.eventType(),
            r.actorId(),
            r.resourceType(),
            r.resourceId(),
            payload,
            Timestamp.from(ts),
            h.hash,
            hash,
            commitment,
            integrity,
            idempotencyKey,
            fingerprint
        );

        jdbc.update(
            "UPDATE chain_state SET last_sequence=?,last_hash=? WHERE id=1",
            seq,
            hash
        );

        AuditEventResponse response = new AuditEventResponse(
            seq,
            id,
            r.eventType(),
            r.actorId(),
            r.resourceType(),
            r.resourceId(),
            r.payload(),
            ts,
            h.hash,
            hash,
            integrity,
            false
        );

        return new AppendResult(response, true);
    }

    // Backward compatibility for existing service callers.
    @Transactional
    public AuditEventResponse append(CreateAuditEventRequest r) {
        return append(r, UUID.randomUUID().toString()).response();
    }

    // Query audit events.
    public List<AuditEventResponse> query(
            String actor,
            String rt,
            String rid,
            String type,
            Instant from,
            Instant to,
            int page,
            int size) {

        if (page < 0 || size < 1 || size > 200) {
            throw new IllegalArgumentException(
                "page must be >= 0 and size must be 1..200"
            );
        }

        StringBuilder q = new StringBuilder(
            "SELECT * FROM audit_event WHERE archived=FALSE"
        );

        List<Object> a = new ArrayList<>();

        filter(q, a, "actor_id", actor);
        filter(q, a, "resource_type", rt);
        filter(q, a, "resource_id", rid);
        filter(q, a, "event_type", type);

        if (from != null) {
            q.append(" AND occurred_at>=?");
            a.add(Timestamp.from(from));
        }

        if (to != null) {
            q.append(" AND occurred_at<=?");
            a.add(Timestamp.from(to));
        }

        q.append(" ORDER BY sequence_no DESC LIMIT ? OFFSET ?");
        a.add(size);
        a.add((long) page * size);

        return jdbc.query(q.toString(), eventMapper(), a.toArray());
    }

    private void filter(
            StringBuilder q,
            List<Object> a,
            String col,
            String v) {

        if (v != null && !v.isBlank()) {
            q.append(" AND ").append(col).append("=?");
            a.add(v);
        }
    }

    // Verify the hash chain and stored payload integrity.
    @Transactional(readOnly = true)
    public VerificationResponse verify() {

        List<Stored> rows = jdbc.query(
            "SELECT * FROM audit_event ORDER BY sequence_no",
            storedMapper()
        );

        String prev = GENESIS;
        long expected = 1;

        for (Stored e : rows) {

            if (e.seq != expected) {
                return new VerificationResponse(
                    false,
                    e.seq,
                    "SEQUENCE_GAP_OR_REORDER",
                    expected - 1
                );
            }

            if (!Objects.equals(e.prev, prev)) {
                return new VerificationResponse(
                    false,
                    e.seq,
                    "PREVIOUS_HASH_MISMATCH",
                    expected - 1
                );
            }

            // Verify the currently stored payload.
            // Legacy rows without integrity metadata receive
            // hash-chain verification only.
            if (e.integrity != null && !e.integrity.isBlank()) {

                String calculatedIntegrity =
                    Hashing.payloadCommitment(
                        e.payload,
                        redactionSecret
                    );

                boolean integrityMatches = MessageDigest.isEqual(
                    calculatedIntegrity.getBytes(StandardCharsets.UTF_8),
                    e.integrity.getBytes(StandardCharsets.UTF_8)
                );

                if (!integrityMatches) {
                    return new VerificationResponse(
                        false,
                        e.seq,
                        "PAYLOAD_INTEGRITY_MISMATCH",
                        expected - 1
                    );
                }
            }

            String calculatedHash;

            if (e.commitment != null && !e.commitment.isBlank()) {

                calculatedHash = Hashing.hashRecordWithCommitment(
                    e.prev,
                    e.seq,
                    e.id,
                    e.type,
                    e.actor,
                    e.rt,
                    e.rid,
                    e.commitment,
                    e.time.toString()
                );

            } else {

                calculatedHash = Hashing.hashRecord(
                    e.prev,
                    e.seq,
                    e.id,
                    e.type,
                    e.actor,
                    e.rt,
                    e.rid,
                    e.payload,
                    e.time.toString()
                );
            }

            if (!calculatedHash.equals(e.hash)) {
                return new VerificationResponse(
                    false,
                    e.seq,
                    "RECORD_CONTENT_HASH_MISMATCH",
                    expected - 1
                );
            }

            prev = e.hash;
            expected++;
        }

        // Verify that the chain state agrees with the final record.
        List<Head> heads = jdbc.query(
            "SELECT last_sequence,last_hash FROM chain_state WHERE id=1",
            (rs, n) -> new Head(
                rs.getLong("last_sequence"),
                rs.getString("last_hash")
            )
        );

        if (heads.isEmpty()) {
            return new VerificationResponse(
                false,
                expected - 1,
                "CHAIN_STATE_MISSING",
                rows.size()
            );
        }

        Head currentHead = heads.get(0);
        long actualLastSequence = expected - 1;

        if (currentHead.sequence != actualLastSequence
                || !Objects.equals(currentHead.hash, prev)) {
            return new VerificationResponse(
                false,
                actualLastSequence,
                "CHAIN_STATE_MISMATCH",
                rows.size()
            );
        }

        return new VerificationResponse(
            true,
            null,
            null,
            rows.size()
        );
    }

    // Export records by actor.
    public Map<String, Object> exportActor(String actor) {

        List<Map<String, Object>> rows = jdbc.query(
            "SELECT * FROM audit_event WHERE actor_id=? ORDER BY sequence_no",
            exportMapper(),
            actor
        );

        return bundle("actorId", actor, rows);
    }

    // Export records by resource.
    public Map<String, Object> exportResource(String rid) {

        List<Map<String, Object>> rows = jdbc.query(
            "SELECT * FROM audit_event WHERE resource_id=? ORDER BY sequence_no",
            exportMapper(),
            rid
        );

        return bundle("resourceId", rid, rows);
    }

    // Build a self-contained chain export.
    private Map<String, Object> bundle(
            String field,
            String value,
            List<Map<String, Object>> matchingRows) {

        Map<String, Object> b = new LinkedHashMap<>();

        b.put("formatVersion", 3);
        b.put("hashAlgorithm", "SHA-256");
        b.put("commitmentAlgorithm", "HMAC-SHA256");
        b.put("payloadIntegrityAlgorithm", "HMAC-SHA256");
        b.put("filter", Map.of("field", field, "value", value));
        b.put("records", matchingRows);

        List<Map<String, Object>> chainRecords = new ArrayList<>();

        if (!matchingRows.isEmpty()) {

            long maxSequence = matchingRows.stream()
                .mapToLong(row ->
                    ((Number) row.get("sequence")).longValue())
                .max()
                .orElse(0);

            chainRecords = jdbc.query(
                "SELECT * FROM audit_event WHERE sequence_no<=? " +
                "ORDER BY sequence_no",
                exportMapper(),
                maxSequence
            );
        }

        b.put("chainRecords", chainRecords);

        b.put(
            "verificationNote",
            "Verify chainRecords from GENESIS through the last matching " +
            "record using previousHash, recordHash and payloadCommitment. " +
            "Where payloadIntegrity is present, verify the currently stored " +
            "payload using the configured HMAC secret. The bundle includes " +
            "preceding records because omitted records cannot be independently " +
            "verified using hashes alone."
        );

        b.put(
            "privacyLimitation",
            "The chainRecords section may contain unrelated audit data. " +
            "Protect this export as confidential information."
        );

        return b;
    }

    // Archive records older than the retention period.
    @Transactional
    public int archiveExpired() {

        if (retentionDays < 1) {
            throw new IllegalArgumentException(
                "Retention days must be at least 1"
            );
        }

        Instant cutoff = Instant.now().minus(
            retentionDays,
            ChronoUnit.DAYS
        );

        return jdbc.update(
            "UPDATE audit_event SET archived=TRUE " +
            "WHERE occurred_at < ? AND archived=FALSE",
            Timestamp.from(cutoff)
        );
    }

    // Redact selected top-level payload fields.
    @Transactional
    public AuditEventResponse redactPayload(
            long sequence,
            List<String> fields) {

        if (fields == null || fields.isEmpty()) {
            throw new IllegalArgumentException(
                "At least one field must be provided for redaction"
            );
        }

        List<Stored> rows = jdbc.query(
            "SELECT * FROM audit_event WHERE sequence_no=?",
            storedMapper(),
            sequence
        );

        if (rows.isEmpty()) {
            throw new IllegalArgumentException(
                "Audit record not found: " + sequence
            );
        }

        Stored event = rows.get(0);

        if (event.commitment == null || event.commitment.isBlank()) {
            throw new IllegalStateException(
                "This older record has no payload commitment and cannot " +
                "be safely redacted by this implementation."
            );
        }

        Map<String, Object> payload = parse(event.payload);

        for (String field : fields) {

            if (field == null || field.isBlank()) {
                throw new IllegalArgumentException(
                    "Redaction field must not be empty"
                );
            }

            if (!payload.containsKey(field)) {
                throw new IllegalArgumentException(
                    "Payload field not found: " + field
                );
            }

            payload.put(field, REDACTED);
        }

        String updatedPayload =
            CanonicalJson.canonicalize(payload, mapper);

        // Update payload and its integrity HMAC together.
        String updatedIntegrity = Hashing.payloadCommitment(
            updatedPayload,
            redactionSecret
        );

        jdbc.update(
            "UPDATE audit_event " +
            "SET payload_json=?, payload_integrity=? " +
            "WHERE sequence_no=?",
            updatedPayload,
            updatedIntegrity,
            sequence
        );

        return jdbc.queryForObject(
            "SELECT * FROM audit_event WHERE sequence_no=?",
            eventMapper(),
            sequence
        );
    }

    // Basic account-access compliance report.
    @Transactional(readOnly = true)
    public Map<String, Object> accountAccessReport(
            Instant from,
            Instant to) {

        StringBuilder sql = new StringBuilder(
            "SELECT actor_id, resource_id, COUNT(*) AS access_count, " +
            "MIN(occurred_at) AS first_access, " +
            "MAX(occurred_at) AS last_access " +
            "FROM audit_event " +
            "WHERE UPPER(event_type)='ACCOUNT_ACCESS' " +
            "AND UPPER(resource_type)='ACCOUNT'"
        );

        List<Object> args = new ArrayList<>();

        if (from != null) {
            sql.append(" AND occurred_at>=?");
            args.add(Timestamp.from(from));
        }

        if (to != null) {
            sql.append(" AND occurred_at<=?");
            args.add(Timestamp.from(to));
        }

        sql.append(
            " GROUP BY actor_id, resource_id ORDER BY actor_id, resource_id"
        );

        List<Map<String, Object>> results =
            jdbc.queryForList(sql.toString(), args.toArray());

        Map<String, Object> report = new LinkedHashMap<>();

        report.put("reportType", "ACCOUNT_ACCESS");
        report.put("generatedAt", Instant.now().toString());
        report.put("from", from);
        report.put("to", to);

        report.put(
            "assumption",
            "Only ACCOUNT_ACCESS events with resourceType ACCOUNT are included."
        );

        report.put("results", results);

        return report;
    }

    // Map database rows for exports.
    private RowMapper<Map<String, Object>> exportMapper() {

        return (rs, n) -> {

            Map<String, Object> row = new LinkedHashMap<>();

            row.put("sequence", rs.getLong("sequence_no"));
            row.put("eventId", rs.getString("event_id"));
            row.put("eventType", rs.getString("event_type"));
            row.put("actorId", rs.getString("actor_id"));
            row.put("resourceType", rs.getString("resource_type"));
            row.put("resourceId", rs.getString("resource_id"));
            row.put("payload", parse(rs.getString("payload_json")));

            row.put(
                "timestamp",
                rs.getTimestamp("occurred_at").toInstant()
            );

            row.put("previousHash", rs.getString("previous_hash"));
            row.put("recordHash", rs.getString("record_hash"));

            row.put(
                "payloadCommitment",
                rs.getString("payload_commitment")
            );

            row.put(
                "payloadIntegrity",
                rs.getString("payload_integrity")
            );

            row.put("archived", rs.getBoolean("archived"));

            return row;
        };
    }

    // Map database rows to API responses.
    private RowMapper<AuditEventResponse> eventMapper() {

        return (rs, n) -> new AuditEventResponse(
            rs.getLong("sequence_no"),
            rs.getString("event_id"),
            rs.getString("event_type"),
            rs.getString("actor_id"),
            rs.getString("resource_type"),
            rs.getString("resource_id"),
            parse(rs.getString("payload_json")),
            rs.getTimestamp("occurred_at").toInstant(),
            rs.getString("previous_hash"),
            rs.getString("record_hash"),
            rs.getString("payload_integrity"),
            rs.getBoolean("archived")
        );
    }

    // Map database rows for verification.
    private RowMapper<Stored> storedMapper() {

        return (rs, n) -> new Stored(
            rs.getLong("sequence_no"),
            rs.getString("event_id"),
            rs.getString("event_type"),
            rs.getString("actor_id"),
            rs.getString("resource_type"),
            rs.getString("resource_id"),
            rs.getString("payload_json"),
            rs.getTimestamp("occurred_at").toInstant(),
            rs.getString("previous_hash"),
            rs.getString("record_hash"),
            rs.getString("payload_commitment"),
            rs.getString("payload_integrity")
        );
    }

    private Map<String, Object> parse(String s) {

        try {
            return mapper.readValue(
                s,
                new TypeReference<Map<String, Object>>() {}
            );

        } catch (Exception e) {
            throw new IllegalStateException(
                "Unable to parse stored audit payload", e
            );
        }
    }

    private record Head(
        long sequence,
        String hash
    ) {}

    private record Stored(
        long seq,
        String id,
        String type,
        String actor,
        String rt,
        String rid,
        String payload,
        Instant time,
        String prev,
        String hash,
        String commitment,
        String integrity
    ) {}
}