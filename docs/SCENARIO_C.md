# Scenario C — Compliance Reporting Clarification

## 1. Scope and Requirement Clarification

Before implementing a production compliance-reporting solution, the following questions require confirmation:

- Does access include successful and denied reads, writes, exports, and administrative access?
- Which identities are in scope: employees, services, and vendors?
- Which account identifiers and source context may be recorded without copying sensitive account data?
- What retention period, legal hold, jurisdictions, and regulator export format apply?
- What search latency, availability, and authorization requirements apply?

## 2. Proposed Normalized Requirement

Record each successful and denied read of client account data with:

- Actor identity.
- Client/account reference.
- Action.
- Outcome.
- Event time.
- Ingestion time.
- Request/correlation ID.
- Source context.

Records must be searchable by actor, account, action, and time; tamper-evident; access-controlled; and exportable for authorized compliance review.

This requirement needs confirmation from product, security, and compliance stakeholders.

## 3. Prototype Implementation

The current prototype provides an account-access compliance report through:

`GET /audit/compliance/access-report`

The report uses audit events matching:

- `eventType = ACCOUNT_ACCESS`
- `resourceType = ACCOUNT`

The report supports optional date filters and groups matching events by actor and account/resource. It provides access counts and first and last access timestamps.

The report is based on the existing audit-event fields and does not implement the complete normalized requirement.

## 4. Security, Assumptions, and Limitations

The current prototype assumes that account-access events are represented using the event type `ACCOUNT_ACCESS` and resource type `ACCOUNT`.

The compliance report endpoint is protected by Spring Security:

- `AUDIT_READ` users can access the report.
- `AUDIT_ADMIN` users can access the report.
- Unauthenticated users cannot access the report.

The following capabilities are not fully implemented or confirmed:

- Recording both successful and denied access outcomes.
- Capturing all read, write, export, and administrative actions.
- Explicit client/account reference normalization.
- Separate ingestion timestamps.
- Request and correlation IDs.
- Detailed source context.
- Resource-level ownership authorization.
- Confirmed jurisdiction-specific retention and legal-hold requirements.
- Regulator-specific export formats and service-level requirements.

## 5. Validation

The account-access report should be validated using sample audit events to confirm:

- Events matching the account-access criteria are included.
- Date filters are applied correctly.
- Results are grouped by actor and account/resource.
- Access counts and first/last access times are correct.
- Only authorized users can access the report.

## 6. Summary

Scenario C provides a prototype account-access reporting capability using the existing audit-event model.

The proposed normalized requirement identifies additional information and controls needed for a complete compliance-reporting solution.

Product, security, and compliance stakeholders must confirm the scope and regulatory requirements before the prototype can be considered production-ready or regulatory-compliant.