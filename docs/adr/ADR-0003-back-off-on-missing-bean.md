# ADR-0003: Every starter backs off via @ConditionalOnMissingBean

- Status: accepted
- Decided: in the 2026-09-09 build plan; in effect since SF-02
- Written: 2026-09-13, after the fact

## Context

A starter supplies defaults. The moment a service needs something different - an audit sink writing to its own store,
its own Kafka error handler - it must be able to replace that one piece without forking the starter or excluding its
whole auto-configuration.

## Decision

Every `@Bean` a starter's auto-configuration declares is `@ConditionalOnMissingBean`. By default that matches the
bean's own type. Two kinds of bean condition on something else:

- Where Spring uses only one bean of a broader type, the condition is on that type. The Kafka starter's
  `RecordInterceptor` and `DefaultErrorHandler` step aside for any `RecordInterceptor` or `CommonErrorHandler`, because
  Boot's listener container factory takes a single one.
- Where many beans of a type are normal, the condition is on the name. An application has several
  `RestClientCustomizer`s, so the resilience starter's timeouts step aside only for a bean named
  `springForgeRestClientTimeouts`.

Defaults that are properties rather than beans - set by the observability, resilience and Kafka starters' environment
post-processors - are added as the last property source, so any value the application sets wins.

As of SF-11 all nine beans the starters declare follow this. The example application relies on it: it declares its own
`AuditSink`, and the audit starter's default steps aside.

## Consequences

- Replacing a default is one bean in the application, with no exclusions.
- The replacement is silent. A `CommonErrorHandler` bean declared for any reason switches off the retry and dead-letter
  policy (SF-11) without a warning.
- A missing condition would not fail anything here; it would surface later as a duplicate-bean error in a consumer.
  SF-16's ArchUnit rules are meant to catch it first.
