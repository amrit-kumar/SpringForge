# Audit

```xml
<dependency>
    <groupId>com.springforge</groupId>
    <artifactId>springforge-audit</artifactId>
</dependency>
```

```java
@Audited("PAYMENT_CREATE")
@PostMapping("/payments")
public PaymentResponse create(@Valid @RequestBody CreatePayment request) {
    ...
}
```

Each call records an `AuditEvent` with `action`, `actor`, `correlationId`, `succeeded`, `failure`, `durationMillis` and
`at`. Failed attempts are recorded as well as successful ones; `@Audited(value = "PAYMENT_CREATE", includeFailures =
false)` records successes only. The actor is the MDC's `actor` value when the application has put one there, and
`anonymous` otherwise.

## Where events go

By default, to a dedicated logger named `springforge.audit`, one line per event in this format:

```
action=<action> actor=<actor> outcome=SUCCESS|FAILURE failure=<message or -> durationMs=<n> correlationId=<id or ->
```

The logger name is fixed, so an operator can route audit lines to their own appender and retention without touching
anything else. For a table, a topic or a SIEM, declare an `AuditSink` bean - it has one method, `write(AuditEvent)` - and
the logging sink steps aside:

```java
@Bean
AuditSink auditSink(AuditEventRepository repository) {
    return repository::save;
}
```

`springforge.audit.enabled: false` switches auditing off.
