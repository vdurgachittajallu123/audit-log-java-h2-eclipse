# ATTESTATION

## 1. Personal Information

**Full Name:** Venkata Durga Chittajallu  
**Email:** vdurga.chittajallu@gmail.com  
**Assignment:** Build an AI-Assisted Software Engineering System — Audit Log Service  
**Start Date:** 2026-12-08  
**Submission Date:** 2026-12-10  
**Review / Update Date:** 2026-12-13  

## 2. Repository Information

**GitHub Repository:** https://github.com/vdurgachittajallu123/audit-log-java-h2-eclipse  
**Branch:** main  
**Reviewed Commit ID:** 2ae52cd87de6ea2502716be162c7a3845c7ab5b1

The commit ID identifies the exact version of the project covered by this attestation.

## 3. Declaration of Ownership

I, Venkata Durga Chittajallu, attest that this submission is my own individual work, completed on my own machine and accounts.

I take responsibility for the design decisions, implementation, testing, documentation, and final submitted code. I have reviewed the implementation and made changes based on testing results and identified issues.

## 4. Scope of Implementation

The Audit Log Service includes the following implemented capabilities:

- Audit event creation and retrieval.
- Append-only audit records with sequential numbering.
- SHA-256 hash-chain integrity verification.
- HMAC-SHA256 payload commitments.
- Filtering and pagination.
- Audit record export by actor and resource.
- Payload redaction.
- Retention-based archiving.
- Account access compliance reporting.
- Role-based access control using READ and ADMIN users.
- BCrypt password encoding.
- Idempotency-key-based duplicate request protection for audit event creation.

## 5. Evidence and Claim Mapping

The following table maps the implemented features to their corresponding source-code and documentation evidence.

**1. Audit Event Creation and Querying**
- Evidence: `AuditController.java`
- Evidence: `AuditLogService.java`

**2. Hash-Chain Integrity**
- Evidence: `Hashing.java`
- Evidence: `AuditLogServiceTest.java`

**3. Payload Commitments**
- Evidence: `Hashing.java`

**4. Redaction and Archiving**
- Evidence: `AuditLogService.java`
- Evidence: `AuditLogServiceTest.java`

**5. Export Functionality**
- Evidence: `AuditController.java`
- Evidence: `AuditLogServiceTest.java`

**6. Role-Based Access Control**
- Evidence: `SecurityConfig.java`
- Evidence: `AuditSecurityTest.java`

**7. Automated Testing**
- Evidence: `AuditLogServiceTest.java`
- Evidence: `AuditSecurityTest.java`
- Evidence: `HashingTest.java`

**8. Architecture and Design**
- Evidence: `docs/ARCHITECTURE.md`

**9. Scenario Implementation**
- Evidence: `docs/SCENARIO_A.md`
- Evidence: `docs/SCENARIO_B.md`
- Evidence: `docs/SCENARIO_C.md`

**10. AI Usage Disclosure**
- Evidence: `docs/AI_USAGE_LOG.md`

## 6. Testing and Validation

The complete Maven test suite was executed successfully on 2026-12-11.

**Test Results:**
- Total tests: 32
- Passed: 32
- Failures: 0
- Errors: 0
- Skipped: 0
- Build result: BUILD SUCCESS

Manual Postman validation was also performed for:
- READ user authentication.
- ADMIN user authentication.
- READ user restrictions on create and export operations.
- ADMIN create and export permissions.
- Audit hash-chain verification.
- READ and ADMIN archive permissions.

## 7. AI Assistance Disclosure

AI tools were used as development assistance during requirement analysis, code generation, debugging, test development, documentation preparation, and review.

AI-generated suggestions were reviewed, modified where required, and validated through code inspection and testing.

I remain responsible for the final implementation, technical decisions, and submitted work. The AI usage log documents the development interactions and assistance received.

## 8. Known Limitations

This project is an assessment prototype and is not claimed to be fully production-ready.

Known limitations include:
- Authentication currently uses in-memory users.
- External identity-provider integration is not implemented.
- Production TLS and deployment configuration require additional work.
- Rate limiting and replay protection require further implementation.
- Authorization does not currently implement tenant-level or resource-ownership checks.
- Additional concurrency, failure-recovery, and security testing is required.

## 9. Final Declaration

I, Venkata Durga Chittajallu, confirm that this submission represents my individual development work. I have used AI tools as assistance during requirement analysis, implementation, debugging, testing, and documentation.

I have reviewed and validated the submitted implementation to the best of my ability. I take responsibility for the final code, technical decisions, testing results, and documented limitations.

I confirm that the project documentation and AI usage log honestly reflect the development process and the assistance received.

**Name:** Venkata Durga Chittajallu  
**Date:** 2026-12-13
