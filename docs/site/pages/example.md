# The example and its demo

`springforge-example` is a small application that uses every starter and configures almost none of them. It listens on
port 8095.

```bash
mvn clean verify
docker compose up -d
java -jar springforge-example/target/springforge-example-0.1.0-SNAPSHOT.jar
```

`docker compose up -d` starts Kafka on 49092, Jaeger on 16686 and 4318, and Keycloak on 8081 with the example's realm
imported. The application runs without any of them; each profile says what it needs.

| Profile | Adds | Needs |
|---|---|---|
| none | the web, validation, observability, audit, idempotency and resilience endpoints | nothing, or Jaeger to see the traces |
| `kafka` | `POST /events`, a listener and a dead-letter listener | Kafka and Jaeger |
| `secure` | the JWT resource server in front of every endpoint | Keycloak |

| Endpoint | Shows |
|---|---|
| `POST /accounts` | validation, `@Idempotent`, `@Audited` |
| `POST /quotes` | `@CurrencyCode` on a body field and on query parameters |
| `GET /boom` | an unhandled exception becoming a 500 problem detail |
| `GET /audit-trail` | what the audit sink recorded |
| `GET /call-slow?ms=` | a slow dependency behind the starter's timeouts and a circuit breaker |
| `POST /events?failures=` | Kafka correlation, retries and the dead-letter topic (`kafka` profile) |

## The demo

`scripts/demo.sh` starts the example, walks through every starter and reports each check as ok, FAIL or SKIPPED. A step
whose infrastructure is not running is skipped and says so; it is never counted as a pass.

```bash
./scripts/demo.sh
```

The Keycloak realm's credentials are synthetic: user `ada`, password `password`.
