# ADR-0001: Independent starters plus a BOM, not one fat starter

- Status: accepted
- Decided: in the 2026-09-09 build plan; in effect since SF-01
- Written: 2026-09-13, after the fact

## Context

A service that wants consistent error responses should not have to take Kafka, OAuth2 and OpenTelemetry along with
them. One starter carrying every cross-cutting concern would put all of those on every classpath, and auto-configuration
that switches on from the classpath would then switch them all on.

## Decision

One Maven module per concern - web, validation, observability, security, kafka, resilience, audit, idempotency - and
no starter depends on another. `springforge-bom` pins them to one version; a service imports the BOM and lists the
starters it wants. The example application does exactly that.

As of SF-11 the rule holds: no starter's pom lists another starter, and no starter's code imports another starter's
package.

## Consequences

- A service's dependency list says which conventions it has opted into.
- Anything two starters both need is duplicated rather than shared. The correlation id's header name and MDC key are
  declared in springforge-observability and again in springforge-kafka. A shared core module would remove that, and
  couple every starter to it.
- `mvn verify` enforces it: SF-16's architecture check fails the build when one starter's classes use another's. A
  shared `static final` constant slips past it, because javac copies the value and leaves no dependency behind.
