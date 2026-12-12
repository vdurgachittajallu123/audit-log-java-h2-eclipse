
package com.example.auditlog.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HashingTest {

    @Test
    void sha256IsStable() {
        String hash = Hashing.sha256("audit");

        assertEquals(64, hash.length());
        assertEquals(hash, Hashing.sha256("audit"));
    }

    @Test
    void fieldBoundariesMatter() {
        assertNotEquals(
            Hashing.hashRecord(
                "p", 1, "id", "ab", "c", "d", "e", "{}", "t"
            ),
            Hashing.hashRecord(
                "p", 1, "id", "a", "bc", "d", "e", "{}", "t"
            )
        );
    }

    @Test
    void payloadCommitmentIsStable() {
        String secret = "TestOnly-HMAC-Secret-At-Least-32-Bytes";

        String first = Hashing.payloadCommitment(
            "{\"action\":\"viewed\"}", secret
        );

        String second = Hashing.payloadCommitment(
            "{\"action\":\"viewed\"}", secret
        );

        assertEquals(64, first.length());
        assertEquals(first, second);
    }

    @Test
    void differentSecretsProduceDifferentCommitments() {
        String payload = "{\"action\":\"viewed\"}";

        String first = Hashing.payloadCommitment(
            payload, "First-Test-Secret-At-Least-32-Bytes"
        );

        String second = Hashing.payloadCommitment(
            payload, "Second-Test-Secret-At-Least-32-Bytes"
        );

        assertNotEquals(first, second);
    }

    @Test
    void differentPayloadsProduceDifferentCommitments() {
        String secret = "TestOnly-HMAC-Secret-At-Least-32-Bytes";

        String first = Hashing.payloadCommitment(
            "{\"action\":\"viewed\"}", secret
        );

        String second = Hashing.payloadCommitment(
            "{\"action\":\"deleted\"}", secret
        );

        assertNotEquals(first, second);
    }

    @Test
    void emptySecretIsRejected() {
        assertThrows(
            IllegalArgumentException.class,
            () -> Hashing.payloadCommitment("payload", "")
        );
    }

    @Test
    void nullSecretIsRejected() {
        assertThrows(
            IllegalArgumentException.class,
            () -> Hashing.payloadCommitment("payload", null)
        );
    }

    @Test
    void commitmentBasedRecordHashIsStable() {
        String hash = Hashing.hashRecordWithCommitment(
            "previous",
            1,
            "event-id",
            "ACCOUNT_ACCESS",
            "test-user",
            "ACCOUNT",
            "ACC-101",
            "test-commitment",
            "2026-12-13T10:00:00Z"
        );

        assertEquals(64, hash.length());

        assertEquals(
            hash,
            Hashing.hashRecordWithCommitment(
                "previous",
                1,
                "event-id",
                "ACCOUNT_ACCESS",
                "test-user",
                "ACCOUNT",
                "ACC-101",
                "test-commitment",
                "2026-12-13T10:00:00Z"
            )
        );
    }
}
