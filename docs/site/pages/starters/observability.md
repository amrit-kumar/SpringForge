# Observability - correlation and tracing

```xml
<dependency>
    <groupId>com.springforge</groupId>
    <artifactId>springforge-observability</artifactId>
</dependency>
```

## Correlation ids

Every request to a Spring MVC application gets a correlation id:

- a caller's own `X-Correlation-Id` header is kept as it is;
- otherwise, with tracing on, it is the **trace id** - so the id a client quotes is the id the tracing UI finds;
- otherwise a random id.

The id goes back in the `X-Correlation-Id` response header, into the MDC as `correlationId` for every log line the
request produces, and onto the current span as the tag `correlation.id`, so a caller-supplied id can be searched for in
the tracing UI too.

Log lines only show it if the pattern asks for it:

```yaml
logging:
  pattern:
    console: "%d{HH:mm:ss.SSS} %-5level [%X{correlationId:-no-correlation-id}] %logger{25} - %msg%n"
```

| Property | Default | |
|---|---|---|
| `springforge.observability.correlation.enabled` | `true` | `false` removes the filter |
| `springforge.observability.correlation.order` | `Ordered.HIGHEST_PRECEDENCE + 10` | the default runs ahead of Spring Security, so authentication failures are correlated too |

## Tracing defaults

The starter brings Spring Boot's OpenTelemetry support and adds two defaults as the last property source, so any value
the application sets wins:

| Property | Default set by the starter |
|---|---|
| `management.opentelemetry.tracing.export.otlp.endpoint` | `http://localhost:4318/v1/traces` - a local Jaeger or collector |
| `management.otlp.metrics.export.enabled` | `false` |

Spring Boot samples a tenth of requests by default. For a demo, or to see every request, set
`management.tracing.sampling.probability: 1.0`.
