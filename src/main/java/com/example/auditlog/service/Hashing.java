
package com.example.auditlog.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

public final class Hashing {

    private Hashing() {
    }

    public static String sha256(String s) {
        try {
            return HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256")
                    .digest(s.getBytes(StandardCharsets.UTF_8))
            );
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String p(String s) {
        return s.length() + ":" + s;
    }

    // Creates a keyed commitment to the original payload.
    public static String payloadCommitment(String payload, String secret) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalArgumentException(
                "Payload commitment secret must not be empty"
            );
        }

        try {
            Mac mac = Mac.getInstance("HmacSHA256");

            SecretKeySpec key = new SecretKeySpec(
                secret.getBytes(StandardCharsets.UTF_8),
                "HmacSHA256"
            );

            mac.init(key);

            byte[] result = mac.doFinal(
                payload.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(result);

        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    // Original hash method: retained for existing Scenario 1 records.
    public static String hashRecord(
        String prev,
        long seq,
        String id,
        String type,
        String actor,
        String rt,
        String rid,
        String payload,
        String time
    ) {
        return sha256(
            p(prev) + p(Long.toString(seq)) + p(id) +
            p(type) + p(actor) + p(rt) + p(rid) +
            p(payload) + p(time)
        );
    }

    // New hash method: uses the payload commitment instead of mutable payload.
    public static String hashRecordWithCommitment(
        String prev,
        long seq,
        String id,
        String type,
        String actor,
        String rt,
        String rid,
        String commitment,
        String time
    ) {
        return sha256(
            p(prev) + p(Long.toString(seq)) + p(id) +
            p(type) + p(actor) + p(rt) + p(rid) +
            p(commitment) + p(time)
        );
    }
}
