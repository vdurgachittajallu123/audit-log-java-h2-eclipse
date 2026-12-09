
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
import java.util.*;

@Service
public class AuditLogService {

    private static final String GENESIS = "GENESIS";

    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    @Value("${audit.retention.days:365}")
    private int retentionDays;

    public AuditLogService(JdbcTemplate jdbc, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    // Append a new audit event
    @Transactional
    public AuditEventResponse append(CreateAuditEventRequest r) {

        Head h = jdbc.queryForObject(
            "SELECT last_sequence,last_hash FROM chain_state WHERE id=1 FOR UPDATE",
            (rs, n) -> new Head(rs.getLong(1), rs.getString(2))
        );

        long seq = h.sequence + 1;
        String id = UUID.randomUUID().toString();

        Instant ts = (r.timestamp() == null ? Instant.now() : r.timestamp())
            .truncatedTo(java.time.temporal.ChronoUnit.MICROS);

        String payload = CanonicalJson.canonicalize(r.payload(), mapper);
        String time = ts.toString();

        String hash = Hashing.hashRecord(
            h.hash, seq, id, r.eventType(), r.actorId(),
            r.resourceType(), r.resourceId(), payload, time
        );

        jdbc.update(
            "INSERT INTO audit_event(sequence_no,event_id,event_type,actor_id," +
            "resource_type,resource_id,payload_json,occurred_at,previous_hash," +
            "record_hash,archived) VALUES(?,?,?,?,?,?,?,?,?,?,FALSE)",
            seq, id, r.eventType(), r.actorId(), r.resourceType(),
            r.resourceId(), payload, Timestamp.from(ts), h.hash, hash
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

    // Query audit events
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

    // Verify the complete hash chain, including archived records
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

            String calc = Hashing.hashRecord(
                e.prev, e.seq, e.id, e.type, e.actor,
                e.rt, e.rid, e.payload, e.time.toString()
            );

            if (!calc.equals(e.hash)) {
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

    // Export records by actor
    public Map<String, Object> exportActor(String actor) {

        List<AuditEventResponse> rows = jdbc.query(
            "SELECT * FROM audit_event WHERE actor_id=? ORDER BY sequence_no",
            eventMapper(),
            actor
        );

        return bundle("actorId", actor, rows);
    }

    // Export records by resource
    public Map<String, Object> exportResource(String rid) {

        List<AuditEventResponse> rows = jdbc.query(
            "SELECT * FROM audit_event WHERE resource_id=? ORDER BY sequence_no",
            eventMapper(),
            rid
        );

        return bundle("resourceId", rid, rows);
    }

    // Build export bundle
    private Map<String, Object> bundle(
        String field,
        String value,
        List<AuditEventResponse> rows
    ) {

        Map<String, Object> b = new LinkedHashMap<>();

        b.put("formatVersion", 1);
        b.put("hashAlgorithm", "SHA-256");
        b.put("filter", Map.of("field", field, "value", value));
        b.put("records", rows);

        b.put(
            "note",
            "Filtered export preserves original chain metadata; " +
            "independent proof of omitted links requires a full chain " +
            "segment or signed checkpoint."
        );

        return b;
    }

    // Archive records older than the configured retention period
    @Transactional
    public int archiveExpired() {

        if (retentionDays < 1) {
            throw new IllegalArgumentException(
                "Retention days must be at least 1"
            );
        }

        Instant cutoff = Instant.now().minus(
            retentionDays,
            java.time.temporal.ChronoUnit.DAYS
        );

        return jdbc.update(
            "UPDATE audit_event SET archived=TRUE " +
            "WHERE occurred_at < ? AND archived=FALSE",
            Timestamp.from(cutoff)
        );
    }

    // Map database rows to API responses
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

    // Map database rows for verification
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
            rs.getString("record_hash")
        );
    }

    private Map<String, Object> parse(String s) {
        try {
            return mapper.readValue(s, new TypeReference<>() {});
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
        String hash
    ) {}
}
