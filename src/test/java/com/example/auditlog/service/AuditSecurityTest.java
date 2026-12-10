
package com.example.auditlog.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:securitytest;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.sql.init.mode=always",
    "audit.redaction.secret=TestSecretForAutomatedTests",
    "audit.security.username=audituser",
    "audit.security.password=TestOnlyPassword123!"
})
@AutoConfigureMockMvc
class AuditSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void unauthenticatedUserCannotAccessAuditApi() throws Exception {
        mockMvc.perform(get("/audit"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void authenticatedUserCanAccessAuditApi() throws Exception {
        mockMvc.perform(get("/audit")
                .with(httpBasic("audituser", "TestOnlyPassword123!"))
                .accept(MediaType.APPLICATION_JSON))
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

        mockMvc.perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                    .post("/audit")
                    .with(httpBasic("audituser", "TestOnlyPassword123!"))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(request)
            )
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

        mockMvc.perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                    .post("/audit")
                    .with(httpBasic("audituser", "TestOnlyPassword123!"))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(request)
            )
            .andExpect(status().isBadRequest());
    }


}
