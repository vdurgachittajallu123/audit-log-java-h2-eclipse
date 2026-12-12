
package com.example.auditlog.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:securitytest;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.sql.init.mode=always",
    "audit.redaction.secret=TestOnly-HMAC-Secret-At-Least-32-Bytes",
    "audit.security.read.username=audituser",
    "audit.security.read.password=ReadOnlyTest123!",
    "audit.security.admin.username=auditadmin",
    "audit.security.admin.password=AdminTest123!"
})
@AutoConfigureMockMvc
class AuditSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    private static final String REQUEST = """
        {
            "eventType": "ACCOUNT_ACCESS",
            "actorId": "test-user",
            "resourceType": "ACCOUNT",
            "resourceId": "ACC-101",
            "payload": {
                "action": "viewed"
            }
        }
        """;

    @Test
    void unauthenticatedUserCannotAccessAuditApi() throws Exception {
        mockMvc.perform(get("/audit"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void readOnlyUserCanViewAuditRecords() throws Exception {
        mockMvc.perform(get("/audit")
                .with(httpBasic("audituser", "ReadOnlyTest123!"))
                .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk());
    }

    @Test
    void readOnlyUserCanVerifyAuditRecords() throws Exception {
        mockMvc.perform(get("/audit/verify")
                .with(httpBasic("audituser", "ReadOnlyTest123!")))
            .andExpect(status().isOk());
    }

    @Test
    void readOnlyUserCannotCreateAuditEvent() throws Exception {
        mockMvc.perform(post("/audit")
                .with(httpBasic("audituser", "ReadOnlyTest123!"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(REQUEST))
            .andExpect(status().isForbidden());
    }

    @Test
    void readOnlyUserCannotExportAuditRecords() throws Exception {
        mockMvc.perform(get("/audit/export/actor/test-user")
                .with(httpBasic("audituser", "ReadOnlyTest123!")))
            .andExpect(status().isForbidden());
    }

    @Test
    void readOnlyUserCannotArchiveAuditRecords() throws Exception {
        mockMvc.perform(post("/audit/retention/archive")
                .with(httpBasic("audituser", "ReadOnlyTest123!")))
            .andExpect(status().isForbidden());
    }

    @Test
    void adminUserCanCreateAuditEvent() throws Exception {
        mockMvc.perform(post("/audit")
                .with(httpBasic("auditadmin", "AdminTest123!"))
                .header("Idempotency-Key", "admin-test-key")
                .contentType(MediaType.APPLICATION_JSON)
                .content(REQUEST))
            .andExpect(status().isCreated());
    }

    @Test
    void adminUserCanExportAuditRecords() throws Exception {
        mockMvc.perform(get("/audit/export/actor/test-user")
                .with(httpBasic("auditadmin", "AdminTest123!")))
            .andExpect(status().isOk());
    }

    @Test
    void missingIdempotencyKeyIsRejected() throws Exception {
        mockMvc.perform(post("/audit")
                .with(httpBasic("auditadmin", "AdminTest123!"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(REQUEST))
            .andExpect(status().isBadRequest());
    }

    @Test
    void blankIdempotencyKeyIsRejected() throws Exception {
        mockMvc.perform(post("/audit")
                .with(httpBasic("auditadmin", "AdminTest123!"))
                .header("Idempotency-Key", "")
                .contentType(MediaType.APPLICATION_JSON)
                .content(REQUEST))
            .andExpect(status().isBadRequest());
    }

    @Test
    void repeatedRequestWithSameIdempotencyKeyDoesNotCreateDuplicate()
            throws Exception {

        mockMvc.perform(post("/audit")
                .with(httpBasic("auditadmin", "AdminTest123!"))
                .header("Idempotency-Key", "duplicate-test-key")
                .contentType(MediaType.APPLICATION_JSON)
                .content(REQUEST))
            .andExpect(status().isCreated());

        mockMvc.perform(post("/audit")
                .with(httpBasic("auditadmin", "AdminTest123!"))
                .header("Idempotency-Key", "duplicate-test-key")
                .contentType(MediaType.APPLICATION_JSON)
                .content(REQUEST))
            .andExpect(status().isOk());
    }

    @Test
    void blankEventTypeIsRejected() throws Exception {

        String request = """
            {
                "eventType": "",
                "actorId": "test-user",
                "resourceType": "ACCOUNT",
                "resourceId": "ACC-101",
                "payload": {
                    "action": "viewed"
                }
            }
            """;

        mockMvc.perform(post("/audit")
                .with(httpBasic("auditadmin", "AdminTest123!"))
                .header("Idempotency-Key", "invalid-event-key")
                .contentType(MediaType.APPLICATION_JSON)
                .content(request))
            .andExpect(status().isBadRequest());
    }

    @Test
    void nullPayloadIsRejected() throws Exception {

        String request = """
            {
                "eventType": "ACCOUNT_ACCESS",
                "actorId": "test-user",
                "resourceType": "ACCOUNT",
                "resourceId": "ACC-101",
                "payload": null
            }
            """;

        mockMvc.perform(post("/audit")
                .with(httpBasic("auditadmin", "AdminTest123!"))
                .header("Idempotency-Key", "invalid-payload-key")
                .contentType(MediaType.APPLICATION_JSON)
                .content(request))
            .andExpect(status().isBadRequest());
    }
}
