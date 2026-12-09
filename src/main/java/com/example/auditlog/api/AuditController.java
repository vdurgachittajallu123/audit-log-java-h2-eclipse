
package com.example.auditlog.api;

import com.example.auditlog.service.AuditLogService;

import jakarta.validation.Valid;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/audit")
public class AuditController {

    private final AuditLogService service;

    public AuditController(AuditLogService service) {
        this.service = service;
    }

    // SCENARIO 1: Create a new audit event
    @PostMapping
    public ResponseEntity<AuditEventResponse> append(
            @Valid @RequestBody CreateAuditEventRequest request) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(service.append(request));
    }

    // SCENARIO 1: Query audit events
    @GetMapping
    public List<AuditEventResponse> query(
            @RequestParam(required = false) String actorId,
            @RequestParam(required = false) String resourceType,
            @RequestParam(required = false) String resourceId,
            @RequestParam(required = false) String eventType,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            Instant from,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            Instant to,

            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {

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

    // SCENARIO 1: Verify the complete hash chain
    @GetMapping("/verify")
    public VerificationResponse verify() {
        return service.verify();
    }

    // SCENARIO 2: Export records by actor
    @GetMapping("/export/actor/{actorId}")
    public Map<String, Object> exportActor(
            @PathVariable String actorId) {

        return service.exportActor(actorId);
    }

    // SCENARIO 2: Export records by resource
    @GetMapping("/export/resource/{resourceId}")
    public Map<String, Object> exportResource(
            @PathVariable String resourceId) {

        return service.exportResource(resourceId);
    }

    // SCENARIO 2: Archive expired records
    @PostMapping("/retention/archive")
    public Map<String, Object> archiveExpired() {

        int count = service.archiveExpired();

        return Map.of(
                "archivedRecords", count,
                "message", "Expired records archived successfully"
        );
    }

    // SCENARIO 2: Redact selected payload fields
    @PostMapping("/{sequence}/redact")
    public AuditEventResponse redact(
            @PathVariable long sequence,
            @RequestBody List<String> fields) {

        return service.redactPayload(sequence, fields);
    }

    // SCENARIO 3: Generate account access compliance report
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
