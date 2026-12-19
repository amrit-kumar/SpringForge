# SpringForge

A set of Spring Boot 4.1 starters that give every service in a team the same error format, correlation ids and tracing,
JWT validation, Kafka retry and dead-letter handling, timeouts and circuit breakers, idempotent endpoints and audit
logging, by adding a dependency instead of following a conventions document. Each starter is its own module, versions
come from a BOM, and every starter steps aside when the application defines its own bean.

## Why

With a dozen Spring services, the same cross-cutting problems get solved a dozen slightly different ways. One service
returns `{"error": ...}` and another a stack trace, correlation ids travel under three different header names, one
service forgets to check a token's audience, and Kafka failures are retried forever or not at all. SpringForge puts
those decisions into starters, so the agreed behaviour is what a service gets by default.

## What using it looks like

From the example application:

```java
@Audited("ACCOUNT_CREATE")
@Idempotent
@PostMapping("/accounts")
public AccountResponse create(@Valid @RequestBody CreateAccountRequest request) {
    ...
}
```

A request with an `Idempotency-Key` header runs the method once, and a repeat with the same key gets the remembered
result. Without the header the method runs normally, unless the annotation marks the header as required, in which case
the request gets a 400. The call is audited whether it succeeds or fails.

After `mvn install`, a service imports the BOM and picks the starters it wants:

```xml
<dependencyManagement>
  <dependencies>
    <dependency>
      <groupId>com.springforge</groupId>
      <artifactId>springforge-bom</artifactId>
      <version>0.1.0-SNAPSHOT</version>
      <type>pom</type>
      <scope>import</scope>
    </dependency>
  </dependencies>
</dependencyManagement>

<dependencies>
  <dependency>
    <groupId>com.springforge</groupId>
    <artifactId>springforge-web</artifactId>
  </dependency>
</dependencies>
```

## The starters

| Module | What a service gets |
|---|---|
| `springforge-web` | RFC 9457 problem details for every error. Validation failures name each field, a 500 reveals nothing about the internals, and the base of the `type` URI is configurable and checked at startup |
| `springforge-validation` | `@CurrencyCode`, with invalid query parameters reported the same way as invalid body fields |
| `springforge-observability` | an `X-Correlation-Id` on every request and log line, generated or kept from the caller, plus OpenTelemetry tracing where the correlation id matches the trace id |
| `springforge-security` | JWT resource-server defaults that refuse to start without an issuer and at least one audience, so a token issued for another service is rejected |
| `springforge-kafka` | the correlation id carried through Kafka headers into listeners, and retries with exponential backoff that end in a dead-letter topic (3 retries starting at 500 ms by default, validated at startup) |
| `springforge-resilience` | read timeouts on HTTP clients, and Resilience4j circuit breakers with tighter defaults: judged after 10 calls instead of 100, open for 10 s instead of a minute |
| `springforge-idempotency` | `@Idempotent`, backed by a pluggable `IdempotencyStore` (in memory by default) |
| `springforge-audit` | `@Audited`, with a pluggable `AuditSink` and logging and recording implementations |
| `springforge-testing` | Testcontainers with `@ServiceConnection`, for tests and for running an app against throwaway containers |
| `springforge-bom` | versions for all of the above |

Rules every starter follows:

- Beans are registered through `AutoConfiguration.imports` and guarded with `@ConditionalOnMissingBean`, so an
  application's own bean always wins ([ADR-0003](docs/adr/ADR-0003-back-off-on-missing-bean.md))
- No starter depends on another. A service that only wants correlation ids takes `springforge-observability` and
  nothing else comes with it ([ADR-0001](docs/adr/ADR-0001-independent-starters.md))
- Settings are bound to validated `@ConfigurationProperties`, so a bad value, such as a malformed URI, stops startup
  with the property named instead of failing on the first request
- `springforge-architecture`, an ArchUnit check that runs on every `mvn verify`, fails the build if a starter uses
  another starter's classes or registers a bean without `@ConditionalOnMissingBean`

## Checked by running the example

`springforge-example` uses every starter and was the way each one was verified:

- Errors: a 400 named each invalid field, and a 500 from an exception whose message held a database user and address
  leaked none of it
- Correlation ids: generated when missing, kept when the caller sends one, and present on every log line
- Tracing across Kafka: one trace covered `http post /events`, `springforge-demo send` and `springforge-demo process`,
  and the listener's log line carried the request's correlation id
- Security, with the `secure` profile: a token for the realm's other client, `billing-service`, got 401, and removing
  the issuer or the audience stopped the app from starting
- Kafka retries, with the `kafka` profile: `POST /events?failures=N` makes the listener fail an event's first N
  deliveries. With `failures=2` the third delivery succeeded; with `failures=9` the event went to `springforge-demo-dlt`
  after retries 0.5, 1 and 2 s apart, with the failure recorded in its headers. Without the starter, Spring Kafka tried
  10 times and then dropped the event
- Timeouts: a call to a slow endpoint that waited 3.4 s with an unconfigured client was cut off at the read timeout
  (5 s by default, 1 s in the demo), and the circuit breaker opened after 10 calls
- Idempotency: the same key sent twice, and the method body ran once
- Audit: successful and failed calls both recorded
- Testcontainers: the Kafka demo ran against a broker started by `springforge-testing`, with the compose Kafka stopped
- Architecture: `mvn verify` failed on a starter that used another's class, and on a bean that wouldn't back off

`scripts/demo.sh` walks through all of this in one run and reports each check as ok, FAIL or SKIPPED. A check whose
infrastructure isn't running is reported as skipped, never as passed. The last full run had 18 checks ok.

## Running it

Needs Java 21 and Maven, and Docker for Kafka, Jaeger and Keycloak.

```bash
mvn clean verify          # builds everything and runs the architecture check
java -jar springforge-example/target/springforge-example-0.1.0-SNAPSHOT.jar
```

The example listens on http://localhost:8095, with health at `/actuator/health`.

With the containers:

```bash
docker compose up -d      # Kafka on localhost:49092, Jaeger on http://localhost:16686, Keycloak on localhost:8081
java -jar springforge-example/target/springforge-example-0.1.0-SNAPSHOT.jar --spring.profiles.active=kafka
curl -i -X POST http://localhost:8095/events
```

The `secure` profile uses the Keycloak realm in `springforge-example/keycloak/springforge-realm.json`, which compose
imports. Its only user, `ada`, is a local throwaway account.

```bash
java -jar springforge-example/target/springforge-example-0.1.0-SNAPSHOT.jar --spring.profiles.active=secure
```

Without compose, the `kafka` profile can run against a container that `springforge-testing` starts and removes. It
needs `mvn install` first.

```bash
mvn -pl springforge-example spring-boot:test-run -Dspring-boot.run.profiles=kafka
```

The whole tour, with the containers up and the jar built:

```bash
./scripts/demo.sh
```

### Documentation site

A usage guide for every starter, built with MkDocs Material from its Docker image, so nothing else needs installing:

```bash
docker run --rm -p 8000:8000 -v "$PWD/docs/site:/docs" squidfunk/mkdocs-material:9.7.7
```

Adding `build --strict` after the image name writes the static site to `docs/site/build` instead, and fails on a broken
link. The examples in the guide were captured from the running app.

### Releasing

```bash
./scripts/release.sh 0.1.0
```

This builds and verifies every module at the release version, then stages the parent, the BOM, the eight starters and
`springforge-testing` in a Maven repository layout under `target/staging`. It publishes nothing and puts every pom back
exactly as it was. [`.github/workflows/release.yml`](.github/workflows/release.yml) runs the same script for a pushed
`v*.*.*` tag and keeps the staged files as the run's artifact; it hasn't run yet, because the repository hasn't been
pushed anywhere.

## A run, end to end

`mvn clean verify` ends with the architecture check, which is the pair of rules the starters rest on:

```
architecture check over 36 classes under com.springforge
  PASS  slices matching 'com.springforge.(*)..' should not depend on each other,
        because each starter must be usable on its own (ADR-0001)
  PASS  methods that are annotated with @Bean and are declared in classes annotated with @AutoConfiguration
        should be annotated with @ConditionalOnMissingBean, because an application must be able to replace
        any default with a bean of its own (ADR-0003)
```

Then `./scripts/demo.sh` walks the example application through every starter in one pass:

```
example running on http://localhost:8095

errors and correlation ids (SF-03, SF-04, SF-06)
  ok  an unhandled exception is a 500 problem detail carrying the response's correlation id 78678aa75462ff8b5ec1e0199e14dc45
  ok  the exception's message stays out of the response
  ok  the log carries the same id: ERROR [78678aa75462ff8b5ec1e0199e14dc45] c.s.w.ProblemDetailAdvice - unhandled
  ok  a caller's own id is kept: sent demo-1797603977507, got demo-1797603977507 back

tracing (SF-07)
  ok  Jaeger holds trace 78678aa75462ff8b5ec1e0199e14dc45 - the correlation id is the trace id
  ok  the caller's id demo-1797603977507 finds its trace by tag

validation (SF-04, SF-05)
  ok  a bad body is a 400 naming name, email and openingBalanceMinor
  ok  bad query parameters are named like body fields: currency, settleIn, days

idempotency and audit (SF-09, SF-13, SF-14)
  ok  the same Idempotency-Key twice returns the first response again: {"id":"c9944212-...","name":"Ada","executionCount":1}
  ok  the audit trail records success and failure: DELIBERATE_FAILURE failed; ACCOUNT_CREATE ok; ACCOUNT_CREATE ok

resilience (SF-12)
  ok  a call to an 8 s dependency, with no timeout set by the caller, came back degraded in 1.10 s
  ok  the breaker opened after 10 timed-out calls; the next call came back in 0.027 s without trying

kafka (SF-10, SF-11)
  ok  the listener logged the request's correlation id 94b9b67996b7dfdf7e539e763cf3d871
  ok  a listener that keeps failing: 4 deliveries, then dead letter bcb56712-... from springforge-demo partition

configuration (SF-17)
  ok  idempotency retention of -1h stops startup (exit 1) - Reason: must be longer than or equal to 1 second

security (SF-08)
  ok  a token issued for this service: HTTP 200
  ok  a token issued for billing-service, same realm and user: HTTP 401
  ok  no token: HTTP 401

  18 ok, 0 failed, 0 skipped
```

`executionCount: 1` on the second identical request is `@Idempotent` doing its job: the body ran once. The
`executionCount` field exists only to make that visible.

The correlation id from that Kafka check is also the trace id, so the same string finds the request in Jaeger,
crossing the broker:

![A request traced across the broker in Jaeger](docs/screenshots/jaeger-kafka-trace.png)

Three spans: `http post /events` at 213.9 ms, `springforge-demo send` at 207.1 ms inside it, and
`springforge-demo process` at 1.4 ms where the listener picked the record up.

![Traces listed in Jaeger](docs/screenshots/jaeger-search.png)

The documentation site is a page per starter, built from `docs/site` with MkDocs Material:

![The SpringForge documentation site](docs/screenshots/docs-site.png)

![The idempotency starter's page](docs/screenshots/docs-idempotency.png)

## Design decisions

- [ADR-0001](docs/adr/ADR-0001-independent-starters.md): independent starters plus a BOM, not one large starter
- [ADR-0002](docs/adr/ADR-0002-testing-deferred.md): automated tests deferred; verification through the example
  application
- [ADR-0003](docs/adr/ADR-0003-back-off-on-missing-bean.md): every starter backs off with `@ConditionalOnMissingBean`

## Testing

Tests for SpringForge itself are deferred (see ADR-0002). The example application and `scripts/demo.sh` are how it was
verified, and the architecture check runs on every `mvn verify`. `springforge-testing` is a different thing: a feature
for services that use the starters.

## Project layout

```
springforge/
├── springforge-bom/             dependency versions
├── springforge-web/             problem details
├── springforge-validation/      @CurrencyCode
├── springforge-observability/   correlation ids and OpenTelemetry defaults
├── springforge-security/        JWT resource-server defaults
├── springforge-kafka/           correlation ids over Kafka, retries and dead letters
├── springforge-resilience/      timeouts and circuit breaker defaults
├── springforge-idempotency/     @Idempotent
├── springforge-audit/           @Audited
├── springforge-testing/         Testcontainers for tests and local runs
├── springforge-architecture/    ArchUnit check, run by mvn verify
├── springforge-example/         an application using every starter
├── docs/site/                   MkDocs documentation
└── scripts/                     demo.sh and release.sh
```

## Skills

- Spring Boot internals: auto-configuration, conditional beans, `@ConfigurationProperties` with validation
- Designing libraries for other developers: defaults that fit most services and can always be overridden
- Maven multi-module builds and a BOM
- Spring AOP with custom annotations (`@Idempotent`, `@Audited`)
- RFC 9457 problem details and Bean Validation
- OpenTelemetry tracing and log correlation, including across Kafka
- Spring Security resource servers with Keycloak: issuer and audience validation
- Spring Kafka error handling: retries with backoff and dead-letter topics
- Resilience4j circuit breakers and HTTP client timeouts
- Testcontainers with `@ServiceConnection`
- Architecture rules with ArchUnit
- Documentation with MkDocs, and release automation with a shell script and GitHub Actions
- Java 21
