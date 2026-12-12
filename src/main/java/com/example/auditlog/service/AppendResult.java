package com.example.auditlog.service;

import com.example.auditlog.api.AuditEventResponse;

public record AppendResult(AuditEventResponse response, boolean created) {
}