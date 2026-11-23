# Idempotency

```xml
<dependency>
    <groupId>com.springforge</groupId>
    <artifactId>springforge-idempotency</artifactId>
</dependency>
```

```java
@Idempotent
@PostMapping("/accounts")
public AccountResponse create(@Valid @RequestBody CreateAccountRequest request) {
    ...
}
```

A client that retries sends the same `Idempotency-Key` header each time. The first request with a key runs the method
and its result is remembered; a later request with the same key gets that result back, and the method does not run
again.

- Only successful results are remembered. A failure is not cached, so the retry that follows a transient error is
  allowed to work.
- A request without a key runs normally. `@Idempotent(required = true)` turns a missing key into a 400, and
  `@Idempotent(header = "X-Request-Key")` reads a different header.

## What it does not do

There is no lock between looking a key up and remembering its result, so two genuinely simultaneous requests with the
same key can both miss and both run. This is retry protection, not a distributed lock. Closing that window needs a store
that can claim a key atomically - `SET key NX` in Valkey, or a unique constraint on a key column.

## The store

The default store is in memory: per instance, lost on restart, and no protection at all behind a load balancer. The
starter says so in a warning at startup. Declare an `IdempotencyStore` bean backed by Valkey or a database before running
more than one instance, and the in-memory store and its warning go away.

| Property | Default | Checked at startup |
|---|---|---|
| `springforge.idempotency.enabled` | `true` | |
| `springforge.idempotency.retention` | `24h` | at least 1 s |

`retention` is how long the in-memory store keeps a remembered result.
