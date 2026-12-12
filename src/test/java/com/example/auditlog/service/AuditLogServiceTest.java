
package com.example.auditlog.service;

import com.example.auditlog.api.CreateAuditEventRequest;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:auditlogtest;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.sql.init.mode=always",
    "audit.retention.days=1",
    "audit.redaction.secret=TestOnly-HMAC-Secret-At-Least-32-Bytes",
    "audit.security.read.username=audituser",
    "audit.security.read.password=ReadOnlyTest123!",
    "audit.security.admin.username=auditadmin",
    "audit.security.admin.password=AdminTest123!"
})
class AuditLogServiceTest {

    @Autowired
    private AuditLogService service;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ObjectMapper mapper;

    @BeforeEach
    void cleanTestDatabase() {
        jdbc.update("DELETE FROM audit_event");

        jdbc.update(
            "UPDATE chain_state SET last_sequence=0, last_hash='GENESIS' WHERE id=1"
        );
    }

    private CreateAuditEventRequest createEvent(
            String actor,
            String resource,
            Instant timestamp,
            Map<String, Object> payload) {

        return new CreateAuditEventRequest(
            "ACCOUNT_ACCESS",
            actor,
            "ACCOUNT",
            resource,
            payload,
            timestamp
        );
    }

    @Test
    void redactionDoesNotBreakHashChain() {

        var event = service.append(createEvent(
            "test-user",
            "ACC-TEST-1",
            Instant.now(),
            Map.of(
                "accountNumber", "1234567890",
                "action", "viewed"
            )
        ));

        service.redactPayload(
            event.sequence(),
            List.of("accountNumber")
        );

        Map<String, Object> export =
            service.exportActor("test-user");

        assertEquals(
            1,
            ((List<?>) export.get("records")).size()
        );

        Map<?, ?> record =
            (Map<?, ?>) ((List<?>) export.get("records")).get(0);

        Map<?, ?> payload =
            (Map<?, ?>) record.get("payload");

        assertEquals("[REDACTED]", payload.get("accountNumber"));
        assertNotNull(record.get("payloadIntegrity"));

        Map<?, ?> verification =
            mapper.convertValue(service.verify(), Map.class);

        assertEquals(true, verification.get("intact"));
    }

    @Test
    void expiredRecordsAreArchivedAndHiddenFromQueries() {

        service.append(createEvent(
            "old-user",
            "OLD-ACCOUNT",
            Instant.parse("2020-01-01T10:00:00Z"),
            Map.of("action", "old access")
        ));

        int archivedCount = service.archiveExpired();

        assertEquals(1, archivedCount);

        Boolean archived = jdbc.queryForObject(
            "SELECT archived FROM audit_event WHERE sequence_no=1",
            Boolean.class
        );

        assertTrue(archived);

        var results = service.query(
            "old-user",
            null,
            "OLD-ACCOUNT",
            null,
            null,
            null,
            0,
            50
        );

        assertTrue(results.isEmpty());
    }

    @Test
    void archivedRecordsAreIncludedInVerification() {

        service.append(createEvent(
            "old-user",
            "OLD-ACCOUNT",
            Instant.parse("2020-01-01T10:00:00Z"),
            Map.of("action", "old access")
        ));

        service.archiveExpired();

        Map<?, ?> verification =
            mapper.convertValue(service.verify(), Map.class);

        assertEquals(true, verification.get("intact"));

        assertEquals(
            1L,
            ((Number) verification.get("recordsChecked")).longValue()
        );
    }

    @Test
    void actorAndResourceExportsContainChainMetadata() {

        service.append(createEvent(
            "test-user",
            "ACC-EXPORT-1",
            Instant.now(),
            Map.of("action", "viewed")
        ));

        Map<String, Object> actorExport =
            service.exportActor("test-user");

        Map<String, Object> resourceExport =
            service.exportResource("ACC-EXPORT-1");

        assertEquals(3, actorExport.get("formatVersion"));

        assertEquals(
            1,
            ((List<?>) actorExport.get("records")).size()
        );

        assertEquals(
            1,
            ((List<?>) resourceExport.get("records")).size()
        );

        Map<?, ?> record =
            (Map<?, ?>) ((List<?>) actorExport.get("records")).get(0);

        assertNotNull(record.get("payloadCommitment"));
        assertNotNull(record.get("payloadIntegrity"));
        assertNotNull(record.get("recordHash"));

        assertEquals(
            1,
            ((List<?>) actorExport.get("chainRecords")).size()
        );
    }

    @Test
    void negativePageNumberIsRejected() {

        assertThrows(IllegalArgumentException.class, () ->
            service.query(
                null, null, null, null,
                null, null, -1, 50
            )
        );
    }

    @Test
    void zeroPageSizeIsRejected() {

        assertThrows(IllegalArgumentException.class, () ->
            service.query(
                null, null, null, null,
                null, null, 0, 0
            )
        );
    }

    @Test
    void pageSizeAbove200IsRejected() {

        assertThrows(IllegalArgumentException.class, () ->
            service.query(
                null, null, null, null,
                null, null, 0, 201
            )
        );
    }

    @Test
    void tamperedRecordIsDetectedByVerification() {

        service.append(createEvent(
            "test-user",
            "ACC-TAMPER-1",
            Instant.now(),
            Map.of("action", "viewed")
        ));

        jdbc.update(
            "UPDATE audit_event SET record_hash=? WHERE sequence_no=1",
            "tampered-hash"
        );

        Map<?, ?> verification =
            mapper.convertValue(service.verify(), Map.class);

        assertEquals(false, verification.get("intact"));

        assertEquals(
            "RECORD_CONTENT_HASH_MISMATCH",
            verification.get("violation")
        );
    }

    @Test
    void tamperedPayloadIsDetectedByVerification() {

        service.append(createEvent(
            "test-user",
            "ACC-TAMPER-2",
            Instant.now(),
            Map.of("action", "viewed")
        ));

        jdbc.update(
            "UPDATE audit_event SET payload_json=? WHERE sequence_no=1",
            "{\"action\":\"modified\"}"
        );

        Map<?, ?> verification =
            mapper.convertValue(service.verify(), Map.class);

        assertEquals(false, verification.get("intact"));

        assertEquals(
            "PAYLOAD_INTEGRITY_MISMATCH",
            verification.get("violation")
        );
    }

    @Test
    void tamperedChainStateIsDetectedByVerification() {

        service.append(createEvent(
            "test-user",
            "ACC-TAMPER-3",
            Instant.now(),
            Map.of("action", "viewed")
        ));

        jdbc.update(
            "UPDATE chain_state SET last_hash=? WHERE id=1",
            "tampered-chain-head"
        );

        Map<?, ?> verification =
            mapper.convertValue(service.verify(), Map.class);

        assertEquals(false, verification.get("intact"));

        assertEquals(
            "CHAIN_STATE_MISMATCH",
            verification.get("violation")
        );
    }

    @Test
    void accountAccessReportGroupsEventsCorrectly() {

        service.append(createEvent(
            "user-1",
            "ACC-100",
            Instant.parse("2026-01-10T10:00:00Z"),
            Map.of("action", "viewed")
        ));

        service.append(createEvent(
            "user-1",
            "ACC-100",
            Instant.parse("2026-01-11T10:00:00Z"),
            Map.of("action", "updated")
        ));

        Map<String, Object> report =
            service.accountAccessReport(null, null);

        List<?> results =
            (List<?>) report.get("results");

        assertEquals(1, results.size());

        Map<?, ?> result =
            (Map<?, ?>) results.get(0);

        assertEquals("user-1", result.get("actor_id"));
        assertEquals("ACC-100", result.get("resource_id"));

        assertEquals(
            2L,
            ((Number) result.get("access_count")).longValue()
        );
    }
}
