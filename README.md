# SpringForge

Production Spring Boot engineering toolkit — a set of starters that give every service the same
logging, error contract, security defaults, Kafka conventions, telemetry, idempotency, audit and
resilience behaviour, with one dependency instead of one convention document.

> **Status: 20 of 20 features working** (SF-01 … SF-20). Verified by running the example
> application, which configures none of the starters — that is the point of them.

---

## Problem

In an organisation with a dozen Spring services, the same cross-cutting concerns get solved a dozen
times, differently:

- **Error responses** — one service returns `{"error": "..."}`, another a stack trace, a third an HTML
  page. Clients write per-service parsing.
- **Logging** — some JSON, some plaintext, correlation IDs propagated in three different header names,
  so a request cannot be followed across services.
- **Security** — JWT validation configured slightly differently each time; one service forgets to
  validate the audience.
- **Kafka** — every team invents its own retry and dead-letter handling, and some invent none.
- **Idempotency** — implemented once properly, copy-pasted twice with the bug intact.
- **Audit** — bolted on late, inconsistently, exactly where compliance later asks for it.

Documentation does not fix this, because the convention is not the path of least resistance. A
dependency is.

## Purpose

Build the infrastructure behind annotations, so a service author writes intent and the starter provides
the behaviour:

```java
@Idempotent
@Audited("PAYMENT_CREATE")
@PostMapping("/payments")
public PaymentResponse createPayment(@Valid @RequestBody PaymentRequest request) { ... }
```

This is the repository that shows Spring knowledge **below** the application layer: auto-configuration,
conditional beans, configuration properties binding, AOP, and the discipline of a library that must not
surprise its consumers.

## Skills demonstrated

Spring Boot internals · auto-configuration and conditional bean design · starter and BOM development ·
AOP · custom annotations · configuration properties with validation · framework API design · Kafka
conventions · OpenTelemetry · ArchUnit · release engineering.

---

## Architecture

```mermaid
flowchart TB
    BOM[springforge-bom<br/>dependency management] -.governs.-> All

    subgraph All["Starters"]
        Web[springforge-web<br/>API config, problem details, validation]
        Sec[springforge-security<br/>JWT / OAuth2 resource server defaults]
        Obs[springforge-observability<br/>OTel, structured logging, correlation IDs]
        Kaf[springforge-kafka<br/>producer/consumer conventions, retry, DLT]
        Res[springforge-resilience<br/>circuit breakers, timeouts]
        Aud[springforge-audit<br/>@Audited + persistence]
        Idem[springforge-idempotency<br/>@Idempotent + store]
        Test[springforge-testing<br/>Testcontainers, fixtures]
    end

    All --> Example[springforge-example<br/>demonstrates every starter]
    Arch[ArchUnit rules] -.enforce.-> Example
    Example --> Docs[Documentation site]
```

Each starter is independently usable. A service that wants only structured logging takes
`springforge-observability` and nothing else follows it in.

**The design constraint that matters:** every starter must back off cleanly. If the consuming
application defines its own bean, the starter's `@ConditionalOnMissingBean` yields. A starter that
cannot be overridden is a trap, not a convenience.

---

## Technology & rationale

| Technology | Why it is here |
|---|---|
| Java 21 | The portfolio baseline; records and sealed types shape clean library APIs |
| Spring Boot 4.1.x | Auto-configuration is the subject matter, not an incidental choice |
| Maven multi-module + BOM | A BOM is how dependency alignment is actually distributed to consumers |
| Spring AOP | The mechanism behind `@Idempotent` and `@Audited` |
| Micrometer + OpenTelemetry | Telemetry that consumers get without configuring anything |
| Spring Kafka 4.1.x | Retry and dead-letter conventions, aligned with Kafka 4.2 clients |
| Resilience4j | Circuit breakers and timeouts, exposed through sane defaults |
| ArchUnit | Enforces the library's own boundaries — a starter must not depend on a sibling starter |
| springdoc 3.x | The example app documents itself |

**No frontend.** For this project, Swagger, the example application, its logs and its tests are
stronger evidence than a bespoke UI. That is a deliberate decision, not an omission.

---

## Feature matrix

| ID | Feature | Status | Evidence |
|---|---|---|---|
| SF-01 | Maven parent / BOM — central dependency management | ✅ done | example consumes via BOM |
| SF-02 | Auto-configuration foundation | ✅ done | zero-config example app |
| SF-03 | Web starter — consistent API configuration | ✅ done | running on :8095 |
| SF-04 | Global exception starter — RFC 9457 problem details | ✅ done | 400 names the fields, 500 leaks nothing |
| SF-05 | Validation framework — common validation patterns | ✅ done | **`@CurrencyCode`; bad query params named like body fields** |
| SF-06 | Correlation IDs across every log line | ✅ done | generated + caller-supplied preserved |
| SF-07 | Observability starter — OpenTelemetry auto-setup | ✅ done | **correlation id = trace id; caller ids searchable in Jaeger** |
| SF-08 | Security starter — JWT / OAuth2 resource-server defaults | ✅ done | **another service's token → 401; no issuer or audience → no startup** |
| SF-09 | Audit starter — `@Audited` + pluggable sink | ✅ done | records success and failure |
| SF-10 | Kafka starter — producer/consumer conventions | ✅ done | **listener logs the request's correlation id; one trace across the broker** |
| SF-11 | Retry / DLT abstraction — standardised failure handling | ✅ done | **retries 0.5 → 1 → 2 s apart, then `-dlt`; without it, 10 tries and dropped** |
| SF-12 | Resilience starter — circuit breakers, timeouts | ✅ done | **unconfigured client: 3.4 s wait → cut at the read timeout (5 s default, 1 s in the demo); breaker opens after 10** |
| SF-13 | `@Idempotent` annotation | ✅ done | same key → body ran once |
| SF-14 | Custom AOP — two working aspects | ✅ done | `@Idempotent` + `@Audited` |
| SF-15 | Testing starter — Testcontainers and test utilities | ✅ done | **example's Kafka demo on a Testcontainers broker, compose Kafka stopped** |
| SF-16 | ArchUnit rules — architecture enforcement | ✅ done | **`mvn verify` fails on a starter using another, or a bean that won't back off** |
| SF-17 | Configuration validation — fail-fast configuration | ✅ done | **bad URI or retention stops startup, property named** |
| SF-18 | Sample application — demonstrates all starters | ✅ done | **`scripts/demo.sh`: every starter in one run, 18 checks ok** |
| SF-19 | Documentation site — developer usage guide | ✅ done | **11 pages, `mkdocs build --strict` clean; examples captured from the running app** |
| SF-20 | Release pipeline — versioning and packaging | ✅ done | **`release.sh 0.1.0` stages parent, BOM, 8 starters and springforge-testing; publishes nothing; poms restored byte-for-byte** |

Legend: ⏳ planned · 🚧 in progress · ✅ done

---

## Build plan

### M1 — Foundation (SF-01 … SF-05) · no infrastructure required

Parent POM and BOM. The auto-configuration mechanism itself: `AutoConfiguration` classes registered in
`META-INF/spring/...AutoConfiguration.imports`, `@ConditionalOnMissingBean` and
`@ConditionalOnProperty` throughout, `@ConfigurationProperties` with validation. The web starter's
consistent API configuration, an RFC 9457 problem-details exception handler, and shared validation
patterns.
*Verify*: the example app picks up the starter with zero configuration; a thrown domain exception comes
back as a well-formed problem-details body; the example app overrides one bean and the starter backs off.

### M2 — Cross-cutting behaviour (SF-06 … SF-09)

JSON structured logging with correlation IDs propagated through MDC across threads and Kafka headers.
OpenTelemetry configured automatically from properties. JWT resource-server defaults that validate
issuer, audience and expiry rather than just signature. `@Audited` capturing who did what, when, to
which resource, persisted through a pluggable store.

### M3 — Messaging & resilience (SF-10 … SF-14)

Kafka producer and consumer conventions — serialisation, headers, error handling. A standard retry and
dead-letter topic abstraction, so failure handling is uniform. Resilience4j behind sane defaults.
`@Idempotent`, backed by a pluggable store, with a documented answer to the hard question: what does a
concurrent duplicate request see while the first is still in flight.

### M4 — Quality gates & release (SF-15 … SF-20)

The testing starter (shipped as a capability for *consumers*, even while this portfolio's own tests are
paused). ArchUnit rules enforcing that starters do not depend on each other. Fail-fast configuration
validation at startup rather than a `NullPointerException` on first request. The example application
exercising every starter. A documentation site with copy-pasteable usage. A release pipeline producing
versioned artifacts — **published nowhere without explicit instruction**.

---

## Repository layout

```
springforge/
├── springforge-bom/             dependency management
├── springforge-web/             API config, problem details
├── springforge-validation/      shared constraints such as @CurrencyCode
├── springforge-security/        JWT / OAuth2 defaults
├── springforge-observability/   OTel, structured logging, correlation IDs
├── springforge-kafka/           producer/consumer conventions, retry, DLT
├── springforge-resilience/      circuit breakers, timeouts
├── springforge-audit/           @Audited + persistence
├── springforge-idempotency/     @Idempotent + store
├── springforge-testing/         Testcontainers with @ServiceConnection, for tests and local runs
├── springforge-architecture/    ArchUnit check of the starters, run by mvn verify
├── springforge-example/         demonstrates every starter
├── docs/
│   ├── adr/  diagrams/  site/
│   └── screenshots/   api · architecture · testing
├── scripts/
└── .github/workflows/
```

## Local setup

**Prerequisites** — Java 21 (Temurin), Maven 3.9+. Docker for Kafka, Jaeger and Keycloak ([`compose.yaml`](compose.yaml)).

```bash
mvn clean verify
```

`verify` also runs the architecture check (SF-16); `package` alone skips it.

```bash
java -jar springforge-example/target/springforge-example-0.1.0-SNAPSHOT.jar
```

| Surface | URL |
|---|---|
| Example app | http://localhost:8095 |
| Health | http://localhost:8095/actuator/health |
| Swagger UI | not built |
| Docs site | http://localhost:8000 - see below |

**The `secure` profile (SF-08)** needs Keycloak with the springforge realm on localhost:8081. `docker compose up -d
keycloak` starts one and imports
[`springforge-example/keycloak/springforge-realm.json`](springforge-example/keycloak/springforge-realm.json).
Without the profile, Spring Security stays off and nothing needs Keycloak.

```bash
java -jar springforge-example/target/springforge-example-0.1.0-SNAPSHOT.jar --spring.profiles.active=secure
```

```bash
curl -s -X POST http://localhost:8081/realms/springforge/protocol/openid-connect/token -d "client_id=springforge-example&grant_type=password&username=ada&password=password"
```

Send its `access_token` as `Authorization: Bearer <token>`. A token issued to the realm's other client,
`billing-service`, gets a 401: the audience check the starter will not let a service start without.

**The `kafka` profile (SF-10)** needs Kafka and Jaeger from this repo's [`compose.yaml`](compose.yaml): Kafka on
localhost:49092, the Jaeger UI on http://localhost:16686.

```bash
docker compose up -d kafka jaeger
```

```bash
java -jar springforge-example/target/springforge-example-0.1.0-SNAPSHOT.jar --spring.profiles.active=kafka
```

```bash
curl -i -X POST http://localhost:8095/events
```

The listener's log line carries the response's `X-Correlation-Id`, and Jaeger shows that id as one trace:
`http post /events`, `springforge-demo send`, `springforge-demo process`.

Without compose, the same profile runs against a Kafka container that springforge-testing starts and removes
(SF-15). The profile's `bootstrap-servers` is overridden by the container's address. It needs `mvn install` first:

```bash
mvn -pl springforge-example spring-boot:test-run -Dspring-boot.run.profiles=kafka
```

`POST /events?failures=N` makes the listener fail that event's first N deliveries (SF-11). With `failures=2` the
third delivery succeeds; with `failures=9` the event lands on `springforge-demo-dlt` after three retries, the failure
recorded in its headers. The policy is set under `springforge.kafka.retry` - `attempts`, `initial-interval`,
`multiplier`, `max-interval`, `dead-letter-suffix` - and checked at startup.

**The whole tour (SF-18).** With the containers up and the jar built, one script walks the example through every
starter - the error contract, correlation ids and traces, validation, idempotency, audit, the circuit breaker, Kafka
retries and dead letters, a refused configuration, and the audience check - and reports each check as ok, FAIL or
SKIPPED. Missing infrastructure is reported as skipped, never as a pass.

```bash
./scripts/demo.sh
```

**The documentation site (SF-19)** - a usage guide for every starter - is MkDocs, built and served from the MkDocs
Material image, so nothing but Docker is needed:

```bash
docker run --rm -p 8000:8000 -v "$PWD/docs/site:/docs" squidfunk/mkdocs-material:9.7.7
```

With `build --strict` after the image name it writes the static site to `docs/site/build` instead, and fails on a
broken link.

**Releasing (SF-20).** `scripts/release.sh` builds and verifies every module at a release version and stages the
parent, the BOM and the starters in a Maven repository layout under `target/staging`. It publishes nothing - no
registry, no tag, no push - and puts every pom back exactly as it was, uncommitted edits included.

```bash
./scripts/release.sh 0.1.0
```

[`.github/workflows/release.yml`](.github/workflows/release.yml) runs the same script on a pushed `v*.*.*` tag and
keeps the staged files as the run's artifact. It has never run: this repository has no remote.

## Demo credentials

**Synthetic only.** The `secure` profile's Keycloak realm has one user, `ada` / `password` (`ada@example.local`).

## API documentation & Postman

Not built yet: the example application does not expose OpenAPI, and the collection below is a plan. It would
demonstrate each starter's observable behaviour rather than a business domain:

```
SpringForge Example
├── 00 - Health              ├── 03 - Idempotency (duplicate POST returns the original)
├── 01 - Error contract      ├── 04 - Audit trail
├── 02 - Validation failure  └── 99 - End-to-End Demo
```

## Verification approach

**Automated tests are deferred for this portfolio** — see `docs/adr/ADR-0002-testing-deferred.md`.
Note the distinction: `springforge-testing` still ships test *utilities for consumers*, because that is
a product feature. The deferral applies to writing tests for SpringForge itself.

Verification is the example application: start it, trigger the behaviour, read the log line carrying
its correlation ID, POST the same idempotency key twice and confirm one record was created.

The architecture is checked on every build: `mvn verify` runs `springforge-architecture`, which fails the build
if one starter uses another's classes (ADR-0001) or an auto-configured bean has no `@ConditionalOnMissingBean`
(ADR-0003).

## Screenshots

`docs/screenshots/` → `api/ architecture/ testing/`. None exist yet.

## Architecture Decision Records

| ADR | Decision | Status |
|---|---|---|
| [ADR-0001](docs/adr/ADR-0001-independent-starters.md) | Independent starters plus a BOM, not one fat starter | in effect since SF-01, written 2026-09-13 |
| [ADR-0002](docs/adr/ADR-0002-testing-deferred.md) | Automated tests deferred; verification via the example app | decided 2026-09-09, written 2026-09-13 |
| [ADR-0003](docs/adr/ADR-0003-back-off-on-missing-bean.md) | Every starter backs off via `@ConditionalOnMissingBean` | in effect since SF-02, written 2026-09-13 |

## Conventions

- **Git** — one feature ID per commit, conventional format, **never `git push`**, and no artifact
  published to any registry without an explicit instruction.
- **Comments** — Javadoc on every public type and annotation, because these are consumed by other
  developers who will not read the implementation. Explain the *contract*, including what happens on
  failure and what can be overridden.
- **Backwards compatibility** — a starter's public surface is an API. Breaking it needs a version bump
  and a note.

---
