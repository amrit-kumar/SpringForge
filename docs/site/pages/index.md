# SpringForge

Spring Boot 4.1 starters that give every service the same conventions without each team rebuilding them: one error
shape, a correlation id on every log line and trace, JWT validation that checks issuer and audience, Kafka messages that
keep their correlation and park their failures, and HTTP clients that cannot wait forever.

Each starter stands alone - take one, several or all - and every default steps aside for a bean of your own.

## Add SpringForge to a service

SpringForge is not published to any repository. Build it and install it into your local Maven repository first:

```bash
mvn clean install
```

Import the BOM, so every starter comes at the same version:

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
```

Then add the starters you want, without versions:

```xml
<dependency>
    <groupId>com.springforge</groupId>
    <artifactId>springforge-web</artifactId>
</dependency>
```

## The starters

| Starter | What a service gets |
|---|---|
| [springforge-web](starters/web.md) | RFC 9457 problem details for every error, invalid input named field by field, no leaked exception messages |
| [springforge-validation](starters/validation.md) | `@CurrencyCode`, checked against the JDK's own currency list |
| [springforge-observability](starters/observability.md) | a correlation id on every request, response and log line - the trace id when tracing is on - and OTLP export defaults |
| [springforge-security](starters/security.md) | a JWT resource server that will not start without an issuer and an audience |
| [springforge-kafka](starters/kafka.md) | correlation ids and traces across Kafka, retries with backoff, then a dead-letter topic |
| [springforge-resilience](starters/resilience.md) | finite timeouts on every `RestClient`, circuit-breaker defaults that can actually trip |
| [springforge-audit](starters/audit.md) | `@Audited`: what was done, by whom, and whether it worked, to a sink you can replace |
| [springforge-idempotency](starters/idempotency.md) | `@Idempotent`: a retried request with the same key gets the first result back |
| [springforge-testing](starters/testing.md) | the starters' infrastructure as Testcontainers wired with `@ServiceConnection`, for tests and local runs |

Starters with behaviour worth switching off have an `enabled` property, and every bean a starter declares backs off
when the application declares its own ([architecture rules](architecture.md)). To see all of them working at once, run
[the example and its demo](example.md).
