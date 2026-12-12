package com.example.auditlog.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.Map;

public record CreateAuditEventRequest(

    @NotBlank
    @Size(max = 120)
    String eventType,

    @NotBlank
    @Size(max = 200)
    String actorId,

    @NotBlank
    @Size(max = 120)
    String resourceType,

    @NotBlank
    @Size(max = 200)
    String resourceId,

    @NotEmpty
    @Size(max = 100)
    Map<String, Object> payload,

    Instant timestamp

) {
}