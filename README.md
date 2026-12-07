# Atlas Assist

A Spring Boot microservice that lets support agents investigate a customer's payment and open a support case when the outcome allows it. It's built for multiple tenants: each agent token belongs to one tenant, and agents can only see their own tenant's accounts, payments and cases.

**Stack:** Java 21, Spring Boot 3.5, Spring Web, Spring Data JPA, Jakarta Validation, PostgreSQL 16, Flyway, springdoc-openapi (Swagger UI), JUnit 5, Testcontainers, Docker Compose.

---

## Quick start

Requirements: Docker (with Compose). Java and Maven are only needed to run the tests or run outside Docker.

```bash
docker compose up --build
```

- API: http://localhost:8080
- Swagger UI: http://localhost:8080/swagger-ui.html (click **Authorize** and paste a demo token)
- Health: http://localhost:8080/actuator/health

If ports 8080 or 5433 are taken on your machine: `APP_PORT=8081 DB_PORT=5434 docker compose up --build`.

### Run outside Docker

```bash
docker compose up -d postgres        # database only, on localhost:5433
mvn spring-boot:run
```

### Run the tests

```bash
mvn test
```

Integration tests start their own PostgreSQL container with Testcontainers, so Docker must be running. No other setup is needed.

---

## Demo tokens

| Tenant | Bearer token |
|---|---|
| `tenant-ke` | `demo-agent-token-ke` |
| `tenant-ug` | `demo-agent-token-ug` |

Tokens are configuration (`atlas.security.agents` in `application.yml`) and can be overridden with the `ATLAS_TOKEN_KE` and `ATLAS_TOKEN_UG` environment variables.

## Sample data

All data is fictional.

**Accounts** (loaded by the Flyway migration in `db/demo`):

| Tenant | Account | Customer |
|---|---|---|
| tenant-ke | `ACC-KE-1001` | Amina Otieno |
| tenant-ke | `ACC-KE-1002` | Brian Kamau (the mock SMS gateway always fails for this account) |
| tenant-ug | `ACC-UG-2001` | Grace Nakato |
| tenant-ug | `ACC-UG-2002` | Peter Ssemwogerere |

**Mock provider payments** (`src/main/resources/mock-provider/payments.json`):

| Account | Payment reference | Provider result | Investigation outcome |
|---|---|---|---|
| ACC-KE-1001 | `PAY-APPLIED-001` | Applied, token issued | `APPLIED_TOKEN_AVAILABLE`, token returned, no case |
| ACC-KE-1001 | `PAY-NOTOKEN-002` | Applied, no token | `APPLIED_TOKEN_MISSING`, review case allowed |
| ACC-KE-1001 | `PAY-PENDING-003` | Pending | `PENDING`, advise waiting, no case |
| ACC-KE-1001 | `PAY-REVERSED-004` | Reversed | `REVERSED`, review case allowed, no token |
| ACC-KE-1002 | `PAY-APPLIED-005` | Applied, token issued | `APPLIED_TOKEN_AVAILABLE` |
| ACC-UG-2001 | `PAY-APPLIED-101` | Applied, token issued | `APPLIED_TOKEN_AVAILABLE` |
| ACC-UG-2001 | `PAY-REVERSED-102` | Reversed | `REVERSED` |
| any | any other reference | Not found | `NOT_FOUND`, missing-payment case allowed |
| any | reference starting `PAY-DOWN` | Provider outage | `PROVIDER_UNAVAILABLE`, advise retry, no case |

---

## API

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/accounts/{accountNumber}` | Find a customer account |
| POST | `/api/payment-investigations` | Investigate a payment reference |
| POST | `/api/support-cases` | Create a case from an eligible investigation (requires `Idempotency-Key`) |
| GET | `/api/support-cases/{id}` | Get a case |
| GET | `/api/support-cases?page=0&size=20` | List cases, newest first (`size` 1-100) |

Errors use RFC 7807 problem JSON (`application/problem+json`). Validation errors include a field-by-field `errors` map.

| Status | When |
|---|---|
| 400 | Invalid body, path, paging or `Idempotency-Key` |
| 401 | Missing or unknown bearer token |
| 404 | Not found **or belongs to another tenant** (the two look identical on purpose) |
| 409 | `Idempotency-Key` reused with a different request, or the investigation already has a case |
| 422 | The investigation's outcome doesn't allow a case |

A Postman collection is in `postman/atlas-assist.postman_collection.json`.

## Sample requests

```bash
TOKEN="Authorization: Bearer demo-agent-token-ke"

# Find an account
curl -H "$TOKEN" http://localhost:8080/api/accounts/ACC-KE-1001

# Investigate a payment that was applied but never produced a token
curl -H "$TOKEN" -H "Content-Type: application/json" \
  -d '{"accountNumber":"ACC-KE-1001","paymentReference":"PAY-NOTOKEN-002"}' \
  http://localhost:8080/api/payment-investigations
# -> "outcome":"APPLIED_TOKEN_MISSING", "caseEligible":true, "investigationId":"<id>"

# Create a case from that investigation
curl -i -H "$TOKEN" -H "Content-Type: application/json" -H "Idempotency-Key: 3f9c2a7e-case-0001" \
  -d '{"investigationId":"<id>","notes":"Customer paid on Friday; lamp still locked."}' \
  http://localhost:8080/api/support-cases
# -> 201 Created

# Send exactly the same request again (a retry)
# -> 200 OK, same case id, header "Idempotent-Replayed: true"

# Same Idempotency-Key, different notes
# -> 409 Conflict

# Get and list cases
curl -H "$TOKEN" http://localhost:8080/api/support-cases/<case-id>
curl -H "$TOKEN" "http://localhost:8080/api/support-cases?page=0&size=10"

# Tenant isolation: the Uganda agent can't see the Kenyan account
curl -i -H "Authorization: Bearer demo-agent-token-ug" http://localhost:8080/api/accounts/ACC-KE-1001
# -> 404

# Provider outage is never reported as a missing payment
curl -H "$TOKEN" -H "Content-Type: application/json" \
  -d '{"accountNumber":"ACC-KE-1001","paymentReference":"PAY-DOWN-001"}' \
  http://localhost:8080/api/payment-investigations
# -> "outcome":"PROVIDER_UNAVAILABLE", "retryable":true, "caseEligible":false
```

---

## Screenshots

Captured from the running service (Swagger UI at `/swagger-ui.html`), in case you'd rather not start it. All requests use the Kenya agent token unless noted.

**API overview**

![Swagger UI overview](docs/images/01-swagger-overview.png)

**Account lookup.** The phone number is masked in the response.

![Account lookup](docs/images/02-account-lookup.png)

### Investigation outcomes

**Applied, token available:** the existing token is returned and no case is allowed.

![Investigation: token available](docs/images/03-investigation-token-available.png)

**Provider unavailable:** the client is told to retry; the payment is never reported as missing.

![Investigation: provider unavailable](docs/images/04-investigation-provider-unavailable.png)

**Applied, token missing:** a payment review case is allowed.

![Investigation: review case allowed](docs/images/05-investigation-review-case.png)

### Support cases and idempotency

**Create a case:** `201 Created`, and the customer notification is sent.

![Support case created](docs/images/06-support-case-created.png)

**Retry with the same `Idempotency-Key` and body:** `200` with the same case and `Idempotent-Replayed: true`.

![Support case replayed](docs/images/07-support-case-replayed.png)

**Same key, different body:** `409 Conflict`.

![Support case conflict](docs/images/08-support-case-conflict.png)

**List cases** (paginated, newest first, only the caller's tenant):

![Support case list](docs/images/09-support-case-list.png)

### Tenant isolation

**The Uganda agent asks for the Kenya case above:** `404 Not Found`, so another tenant's data isn't even confirmed to exist.

![Tenant isolation](docs/images/10-tenant-isolation.png)

### Tests

![All 51 tests passing](docs/images/11-tests-passing.png)

## Project structure

Standard layered Spring Boot layout under `src/main/java/com/atlas/assist`:

```
controller/      REST endpoints (accounts, investigations, support cases)
service/         business logic: InvestigationPolicy (the rules), investigation and case services, CaseNotifier
repository/      Spring Data JPA repositories, all queries scoped by tenant
entity/          JPA entities: CustomerAccount, PaymentInvestigation, SupportCase
dto/request/     validated request bodies
dto/response/    API responses (sensitive fields masked)
model/           internal domain types: PaymentLookup, InvestigationDecision, ProviderPayment, ...
enums/           outcomes, case types and statuses
exception/       custom exceptions and the global RFC 7807 handler
client/          external integrations: payment provider and SMS notification (mock implementations)
security/        bearer-token filter, tenant resolution and TenantContext
scheduler/       NotificationRetryJob
config/          OpenAPI, clock, scheduling and security properties
util/            masking and request hashing
```

Tests mirror this layout: unit tests in `service/`, `security/` and `util/`, and Testcontainers-based integration tests in `integration/`. Database migrations are in `src/main/resources/db/migration`.

## How it works

```
Request ─> BearerTokenFilter ─> Controller ─> Service ─> Repository ─> PostgreSQL
           (token -> tenant,      (DTOs,       (rules,     (every query
            request id, MDC)       validation)  tenancy)    scoped by tenant)
                                                  │
                                                  ├─> PaymentProviderClient (mock)
                                                  └─> NotificationClient (mock)
```

Packages are organised by feature: `account`, `investigation`, `supportcase`, plus `provider` and `notification` for the external boundaries, and `security`, `common` and `config`.

### Tenant isolation
- `BearerTokenFilter` resolves the tenant once per request from the bearer token and binds it to a request-scoped `TenantContext`. It is **always cleared in a `finally` block**, because servlet threads are reused.
- Services read the tenant from the context; there is no default tenant, so code fails closed if one is missing.
- Every repository query includes the tenant. Lookups by id use `findByIdAndTenantId`.
- **Another tenant's resource returns 404, not 403**, so callers can't use the API to discover what exists in other tenants.
- The mock provider keys payments by tenant and account, so a payment reference from another tenant is "not found".
- Token comparison is constant-time (`MessageDigest.isEqual`).

### Investigation rules
`InvestigationPolicy` is a pure function from the provider's answer to a decision, with one unit test per row of the rules table. The provider's answer is modelled as a sealed type: `Found`, `NotFound` or `Unavailable`. An outage and a missing payment are different types, so one can't be mistaken for the other. The service also maps **any** exception from the provider to `Unavailable`: when the state is unknown, the service never claims a payment is missing.

Unlock tokens are returned to the agent but **never stored or logged**. `ProviderPayment.toString()` hides it as well.

### Idempotent case creation
- `POST /api/support-cases` requires an `Idempotency-Key` header. The service stores the key and a SHA-256 hash of the request.
- **Same key and same body:** returns the original case (200, `Idempotent-Replayed: true`).
- **Same key and different body:** 409.
- **Concurrency:** the database enforces it with `unique (tenant_id, idempotency_key)` and `unique (tenant_id, investigation_id)`. If two identical requests race, one insert wins, and the loser catches the constraint violation, re-reads, and returns the winner's case. `ConcurrencyIntegrationTest` fires 12 simultaneous requests over HTTP and checks that exactly one case is created.
- A different key for an investigation that already has a case returns 409 (one case per investigation).

### Notification failure
- The case is committed **before** the customer notification (a mock SMS) is sent.
- If sending fails, the request still succeeds. The case is saved with `notificationStatus: FAILED`, and `NotificationRetryJob` retries it on a schedule, up to a maximum number of attempts.
- The job also picks up cases left `PENDING`, for example if the app stopped between saving and sending.
- To see it fail on purpose, use account `ACC-KE-1002`.

### Database
Flyway migrations (`db/migration`) create the schema, with check constraints on every status column and a constraint that a case type is recorded exactly when a case is allowed. Hibernate only validates the schema (`ddl-auto: validate`). Demo data lives in a separate repeatable migration (`db/demo`); remove it from `spring.flyway.locations` for a real deployment.

### Logging
Every log line carries the tenant and a request id (`X-Request-Id` is accepted or generated, and returned). Account numbers and phone numbers are masked (`*******1001`). Bearer tokens, unlock tokens and case notes are never logged.

---

## Tests

`mvn test` runs 51 tests:

| Area | Tests |
|---|---|
| Investigation rules, every outcome | `InvestigationPolicyTest` (unit), `InvestigationIntegrationTest` |
| Tenant isolation | `AccountIntegrationTest`, `InvestigationIntegrationTest`, `SupportCaseIntegrationTest` |
| Authentication | `AuthenticationIntegrationTest`, `StaticTokenTenantResolverTest` |
| Idempotency, duplicates, conflicts | `SupportCaseIntegrationTest`, `RequestHasherTest` |
| Concurrent requests | `ConcurrencyIntegrationTest` |
| Notification failure and retry | `NotificationFailureIntegrationTest` |
| Validation, pagination, error format | `SupportCaseIntegrationTest`, `AccountIntegrationTest` |
| Masking | `MaskingTest` |

Integration tests run the whole application against a real PostgreSQL (Testcontainers), not an in-memory database, so the constraints and locking behave as in production.

---

## Trade-offs and what I'd do next

- **Static tokens instead of an identity provider.** The brief asks for two predefined tokens, so `TenantResolver` maps them from configuration. In production I'd validate OAuth2/OIDC JWTs (e.g. Keycloak or Cognito) and read the tenant from a claim. Only the `TenantResolver` implementation would change.
- **Shared tables with a tenant column**, rather than a schema or database per tenant. It's the simplest model that meets the requirement, with isolation enforced in every query and covered by tests. For stronger guarantees I'd add PostgreSQL row-level security as a second line of defence, or route large tenants to their own database.
- **Notifications are sent in the request, after commit,** with a retry job as the safety net. With real volumes I'd use the **transactional outbox** pattern: write an event row in the same transaction as the case, and have a relay publish it (e.g. to Kafka) for a notification service. The retry job would also need `SELECT ... FOR UPDATE SKIP LOCKED` if several instances ran it at once.
- **Idempotency keys are kept forever** on the case row. A real system would expire them after a retention period.
- **The mock provider is synchronous.** A real provider client would need timeouts, a circuit breaker and limited retries. The service already treats any provider failure as "unavailable", so those would slot in at the client.
- **Investigations are not idempotent.** Each call records a new investigation, which keeps an audit trail of what the agent saw and when.
- **The account snapshot on a case** (account number and payment reference) is copied on purpose, so a case always shows what was investigated.

## Bonus: AI voice investigation (not implemented)

I focused on core correctness, as the brief recommends. The design I'd use:
- Asterisk routes a local extension to a small voice service (through AudioSocket or a SIP media bridge), and Zoiper dials the extension.
- The voice service streams audio to a speech provider (speech-to-text, an LLM for the conversation, text-to-speech). Credentials come from environment variables.
- **The call is bound to a tenant configured on the server**, with its own service token. Spoken details are inputs, never authentication.
- The assistant collects the account number and payment reference, confirms them back to the caller, and calls the existing `POST /api/payment-investigations`. It explains only the outcome and message the API returned, and never invents a result.
- **Unclear speech:** it asks again, spells back what it heard, and transfers to an agent after repeated failures.
- **Provider outage:** it says the status is unknown and asks the caller to try later.
- **Case creation:** if the outcome is eligible, it asks for explicit confirmation, then calls `POST /api/support-cases` with an idempotency key derived from the call id, so a repeated "yes" or a retried request never creates two cases.

## Use of AI tools

I built this project with substantial help from Claude Code (an AI coding assistant), mostly on the ideation stage of this project, then later on it came in handy with the tests and making sure all cases are covered and documentation. I reviewed the code, ran the tests and the application myself, and can walk through every design decision: tenant isolation, the investigation rules, idempotency under concurrency, and notification failure handling.
