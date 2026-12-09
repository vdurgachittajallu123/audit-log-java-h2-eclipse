package com.example.auditlog.api;

import com.example.auditlog.service.AuditLogService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/audit")
public class AuditController {
	private final AuditLogService service;

	public AuditController(AuditLogService service) {
		this.service = service;
	}

	@PostMapping
	public ResponseEntity<AuditEventResponse> append(@Valid @RequestBody CreateAuditEventRequest r) {
		return ResponseEntity.status(HttpStatus.CREATED).body(service.append(r));
	}

	@GetMapping
	public List<AuditEventResponse> query(@RequestParam(required = false) String actorId,
			@RequestParam(required = false) String resourceType, @RequestParam(required = false) String resourceId,
			@RequestParam(required = false) String eventType,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size) {
		return service.query(actorId, resourceType, resourceId, eventType, from, to, page, size);
	}

	@GetMapping("/verify")
	public VerificationResponse verify() {
		return service.verify();
	}

	@GetMapping("/export/actor/{actorId}")
	public Map<String, Object> exportActor(@PathVariable String actorId) {
		return service.exportActor(actorId);
	}

	@GetMapping("/export/resource/{resourceId}")
	public Map<String, Object> exportResource(@PathVariable String resourceId) {
		return service.exportResource(resourceId);
	}
}