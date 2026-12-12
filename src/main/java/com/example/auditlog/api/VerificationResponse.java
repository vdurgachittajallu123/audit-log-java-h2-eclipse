package com.example.auditlog.api;

public record VerificationResponse(
    boolean intact,
    Long firstInvalidSequence,
    String violation,
    long recordsChecked
) {
}