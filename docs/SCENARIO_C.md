# Scenario C — compliance reporting clarification

Questions before implementation:
- Does access include successful and denied reads, writes, exports, and admin access?
- Which identities are in scope: employees, services, vendors?
- Which account identifiers and source context may be recorded without copying sensitive account data?
- What retention period, legal hold, jurisdictions, and regulator export format apply?
- What search latency, availability, and authorization requirements apply?

Proposed normalized requirement:
“Record each successful and denied read of client account data with actor identity, client/account reference, action, outcome, event time, ingestion time, request/correlation ID, and source context. Records must be searchable by actor, account, action, and time; tamper-evident; access-controlled; and exportable for authorized compliance review.”

The prototype can represent the core event using the existing event fields. Confirm scope with product, security, and compliance before claiming regulatory completeness.
