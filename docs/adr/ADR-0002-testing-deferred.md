# ADR-0002: Automated tests deferred; verification via the example app

- Status: accepted
- Decided: 2026-09-09, for the whole portfolio; in effect since SF-01
- Written: 2026-09-13, after the fact

## Context

The portfolio specification asks for unit, integration and architecture tests on every feature. The priority for now
is working features, one at a time, each shown running. A starter's behaviour also only means something inside a Spring
application, so the honest check is an application.

## Decision

No unit, integration or end-to-end tests for SpringForge itself for now. Each feature is verified by running
`springforge-example` - from a clean build, since an editor compiling into `target/` has spoiled jars before - and
triggering the behaviour: the request, the log line, the trace in Jaeger, the startup refusal. The output goes into the
worklog, and the README's evidence column reports what was seen.

`springforge-testing` (SF-15) is outside this decision. Test utilities for consumers are a product feature; the deferral
is about tests of SpringForge.

## Consequences

Regressions are not caught automatically. A change to one starter means re-running the example scenarios near it by
hand, and that cost grows with every starter.

The natural point to revisit this is before SF-20 produces a release: a released starter without tests makes a promise
nobody is checking.
