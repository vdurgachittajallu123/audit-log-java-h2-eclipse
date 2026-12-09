
package com.example.auditlog.service;

import com.example.auditlog.api.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.jdbc.core.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Value;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class AuditLogService {

    private static final String GENESIS = "GENESIS";
    private static final String REDACTED = "[REDACTED]";

    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    @Value("${audit.retention.days:365}")
    private int retentionDays;

    @Value("${audit.redaction.secret:}")
    private String redactionSecret;

    public AuditLogService(JdbcTemplate jdbc, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    // SCENARIO 1: Append a new audit event
    @Transactional
    public AuditEventResponse append(CreateAuditEventRequest r) {

        Head h = jdbc.queryForObject(
            "SELECT last_sequence,last_hash FROM chain_state WHERE id=1 FOR UPDATE",
            (rs, n) -> new Head(rs.getLong(1), rs.getString(2))
        );

        long seq = h.sequence + 1;
        String id = UUID.randomUUID().toString();

        Instant ts = (r.timestamp() == null ? Instant.now() : r.timestamp())
            .truncatedTo(ChronoUnit.MICROS);

        String payload = CanonicalJson.canonicalize(r.payload(), mapper);
        String time = ts.toString();

        // Create a keyed commitment to the original payload.
        String commitment = Hashing.payloadCommitment(
            payload, redactionSecret
        );

        String hash = Hashing.hashRecordWithCommitment(
            h.hash, seq, id, r.eventType(), r.actorId(),
            r.resourceType(), r.resourceId(), commitment, time
        );

        jdbc.update(
            "INSERT INTO audit_event(sequence_no,event_id,event_type,actor_id," +
            "resource_type,resource_id,payload_json,occurred_at,previous_hash," +
            "record_hash,payload_commitment,archived) " +
            "VALUES(?,?,?,?,?,?,?,?,?,?,?,FALSE)",
            seq, id, r.eventType(), r.actorId(),
            r.resourceType(), r.resourceId(), payload,
            Timestamp.from(ts), h.hash, hash, commitment
        );

        jdbc.update(
            "UPDATE chain_state SET last_sequence=?,last_hash=? WHERE id=1",
            seq, hash
        );

        return new AuditEventResponse(
            seq, id, r.eventType(), r.actorId(), r.resourceType(),
            r.resourceId(), r.payload(), ts, h.hash, hash, false
        );
    }

    // SCENARIO 1: Query audit events
    public List<AuditEventResponse> query(
        String actor,
        String rt,
        String rid,
        String type,
        Instant from,
        Instant to,
        int page,
        int size
    ) {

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
        String v
    ) {
        if (v != null && !v.isBlank()) {
            q.append(" AND ").append(col).append("=?");
            a.add(v);
        }
    }

    // SCENARIO 1 and 2: Verify all records, including archived records.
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
                    false, e.seq, "SEQUENCE_GAP_OR_REORDER", expected - 1
                );
            }

            if (!Objects.equals(e.prev, prev)) {
                return new VerificationResponse(
                    false, e.seq, "PREVIOUS_HASH_MISMATCH", expected - 1
                );
            }

            String calculatedHash;

            // New records use the immutable payload commitment.
            if (e.commitment != null && !e.commitment.isBlank()) {

                calculatedHash = Hashing.hashRecordWithCommitment(
                    e.prev, e.seq, e.id, e.type, e.actor,
                    e.rt, e.rid, e.commitment, e.time.toString()
                );

            } else {
                // Backward compatibility for older Scenario 1 records.
                calculatedHash = Hashing.hashRecord(
                    e.prev, e.seq, e.id, e.type, e.actor,
                    e.rt, e.rid, e.payload, e.time.toString()
                );
            }

            if (!calculatedHash.equals(e.hash)) {
                return new VerificationResponse(
                    false, e.seq, "RECORD_CONTENT_HASH_MISMATCH", expected - 1
                );
            }

            prev = e.hash;
            expected++;
        }

        return new VerificationResponse(
            true, null, null, rows.size()
        );
    }

    // SCENARIO 2: Export records by actor.
    public Map<String, Object> exportActor(String actor) {

        List<Map<String, Object>> rows = jdbc.query(
            "SELECT * FROM audit_event WHERE actor_id=? ORDER BY sequence_no",
            exportMapper(),
            actor
        );

        return bundle("actorId", actor, rows);
    }

    // SCENARIO 2: Export records by resource.
    public Map<String, Object> exportResource(String rid) {

        List<Map<String, Object>> rows = jdbc.query(
            "SELECT * FROM audit_event WHERE resource_id=? ORDER BY sequence_no",
            exportMapper(),
            rid
        );

        return bundle("resourceId", rid, rows);
    }

    // SCENARIO 2: Build a self-contained chain export.
    private Map<String, Object> bundle(
        String field,
        String value,
        List<Map<String, Object>> matchingRows
    ) {

        Map<String, Object> b = new LinkedHashMap<>();

        b.put("formatVersion", 3);
        b.put("hashAlgorithm", "SHA-256");
        b.put("commitmentAlgorithm", "HMAC-SHA256");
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

        // Includes preceding records so the recipient can
        // independently recalculate the chain through the last match.
        b.put("chainRecords", chainRecords);

        b.put(
            "verificationNote",
            "Verify chainRecords from GENESIS through the last matching " +
            "record using the previousHash, recordHash and payloadCommitment " +
            "fields. The bundle includes preceding records because omitted " +
            "records cannot be independently verified using hashes alone."
        );

        b.put(
            "privacyLimitation",
            "The chainRecords section may contain unrelated audit data. " +
            "Protect this export as confidential information."
        );

        return b;
    }

    // SCENARIO 2: Archive records older than the retention period.
    @Transactional
    public int archiveExpired() {

        if (retentionDays < 1) {
            throw new IllegalArgumentException(
                "Retention days must be at least 1"
            );
        }

        Instant cutoff = Instant.now().minus(
            retentionDays, ChronoUnit.DAYS
        );

        return jdbc.update(
            "UPDATE audit_event SET archived=TRUE " +
            "WHERE occurred_at < ? AND archived=FALSE",
            Timestamp.from(cutoff)
        );
    }

    // SCENARIO 2: Redact selected top-level payload fields.
    @Transactional
    public AuditEventResponse redactPayload(
        long sequence,
        List<String> fields
    ) {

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

        // The original commitment and record hash remain unchanged.
        jdbc.update(
            "UPDATE audit_event SET payload_json=? WHERE sequence_no=?",
            updatedPayload, sequence
        );

        return jdbc.queryForObject(
            "SELECT * FROM audit_event WHERE sequence_no=?",
            eventMapper(),
            sequence
        );
    }

    // SCENARIO 3: Basic account-access compliance report.
    // Assumption: ACCOUNT_ACCESS events use resourceType ACCOUNT.
    @Transactional(readOnly = true)
    public Map<String, Object> accountAccessReport(
        Instant from,
        Instant to
    ) {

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
        report.put("assumption",
            "Only ACCOUNT_ACCESS events with resourceType ACCOUNT are included.");
        report.put("results", results);

        return report;
    }

    // Map database rows for independently verifiable exports.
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
            rs.getString("payload_commitment")
        );
    }

    private Map<String, Object> parse(String s) {
        try {
            return mapper.readValue(
                s, new TypeReference<Map<String, Object>>() {}
            );
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private record Head(long sequence, String hash) {}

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
        String commitment
    ) {}
}
