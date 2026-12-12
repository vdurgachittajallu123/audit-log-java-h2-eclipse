
package com.example.auditlog.api;

import com.example.auditlog.service.AuditLogService;
import com.example.auditlog.service.AppendResult;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/audit")
@Validated
public class AuditController {

    private final AuditLogService service;

    public AuditController(AuditLogService service) {
        this.service = service;
    }

    // Create an audit event with duplicate-request protection
    @PostMapping
    public ResponseEntity<AuditEventResponse> append(
            @Valid @RequestBody CreateAuditEventRequest request,
            @RequestHeader("Idempotency-Key")
            @NotBlank
            @Size(max = 100)
            String idempotencyKey) {

        AppendResult result = service.append(request, idempotencyKey);

        return ResponseEntity
                .status(result.created()
                        ? HttpStatus.CREATED
                        : HttpStatus.OK)
                .body(result.response());
    }

    // Query audit events
    @GetMapping
    public List<AuditEventResponse> query(
            @RequestParam(required = false)
            @Size(max = 200) String actorId,

            @RequestParam(required = false)
            @Size(max = 120) String resourceType,

            @RequestParam(required = false)
            @Size(max = 200) String resourceId,

            @RequestParam(required = false)
            @Size(max = 120) String eventType,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            Instant from,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            Instant to,

            @RequestParam(defaultValue = "0")
            @PositiveOrZero int page,

            @RequestParam(defaultValue = "50")
            @Positive int size) {

        return service.query(
                actorId,
                resourceType,
                resourceId,
                eventType,
                from,
                to,
                page,
                size
        );
    }

    // Verify audit log integrity
    @GetMapping("/verify")
    public VerificationResponse verify() {
        return service.verify();
    }

    // Export audit events by actor
    @GetMapping("/export/actor/{actorId}")
    public Map<String, Object> exportActor(
            @PathVariable
            @NotBlank
            @Size(max = 200)
            String actorId) {

        return service.exportActor(actorId);
    }

    // Export audit events by resource
    @GetMapping("/export/resource/{resourceId}")
    public Map<String, Object> exportResource(
            @PathVariable
            @NotBlank
            @Size(max = 200)
            String resourceId) {

        return service.exportResource(resourceId);
    }

    // Archive expired audit records
    @PostMapping("/retention/archive")
    public Map<String, Object> archiveExpired() {

        int count = service.archiveExpired();

        return Map.of(
                "archivedRecords", count,
                "message", "Expired records archived successfully"
        );
    }

    // Redact selected fields from an audit event
    @PostMapping("/{sequence}/redact")
    public AuditEventResponse redact(
            @PathVariable
            @Positive long sequence,

            @RequestBody
            @NotNull
            @NotEmpty
            @Size(max = 100)
            List<@NotBlank @Size(max = 200) String> fields) {

        return service.redactPayload(sequence, fields);
    }

    // Generate compliance access report
    @GetMapping("/compliance/access-report")
    public Map<String, Object> accountAccessReport(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            Instant from,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            Instant to) {

        return service.accountAccessReport(from, to);
    }
}
