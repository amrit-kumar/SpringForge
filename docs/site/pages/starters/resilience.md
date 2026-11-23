# Resilience - timeouts and breakers

```xml
<dependency>
    <groupId>com.springforge</groupId>
    <artifactId>springforge-resilience</artifactId>
</dependency>
```

## Timeouts on every `RestClient`

A `RestClient` built from Spring Boot's `RestClient.Builder` with no timeout set waits for as long as the other side
takes. This starter puts a connect and a read timeout on every builder Boot hands out, through a `RestClientCustomizer`
bean named `springForgeRestClientTimeouts`:

| Property | Default | Checked at startup |
|---|---|---|
| `springforge.resilience.http.connect-timeout` | `1s` | at least 1 ms |
| `springforge.resilience.http.read-timeout` | `5s` | at least 1 ms |

A zero timeout is refused at startup rather than read as "no timeout".

## Circuit breakers that can trip

Resilience4j's own defaults judge a breaker only after 100 calls and keep it open for a minute; on a service with modest
traffic that is a breaker that never opens. The starter sets these for Resilience4j's `default` configuration, as the
last property source:

| Under `resilience4j.circuitbreaker.configs.default.` | Value |
|---|---|
| `sliding-window-size` | `20` |
| `minimum-number-of-calls` | `10` |
| `failure-rate-threshold` | `50` |
| `wait-duration-in-open-state` | `10s` |
| `permitted-number-of-calls-in-half-open-state` | `3` |
| `automatic-transition-from-open-to-half-open-enabled` | `true` |

Any `resilience4j.*` value the application sets - for the default configuration or for a named instance - wins.

In the example, `GET /call-slow` reaches a dependency that sleeps, through a `RestClient` whose code sets no timeout. The
call comes back degraded at the read timeout, and after ten such calls the breaker refuses the next one without trying.

`springforge.resilience.enabled: false` switches off both the timeouts and the breaker defaults, and Resilience4j's own
defaults apply again.
