# Web - problem details

Every error a Spring MVC application returns becomes an [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457) problem
document: the same shape from every service, so a client parses errors once.

```xml
<dependency>
    <groupId>com.springforge</groupId>
    <artifactId>springforge-web</artifactId>
</dependency>
```

## What a caller sees

**Invalid input** - a request body, a query parameter or a path variable - is a 400 whose `errors` names each field
with its first complaint. From the example, `POST /accounts` with an empty name and a malformed email:

```json
{
  "detail": "one or more fields are invalid",
  "instance": "/accounts",
  "status": 400,
  "title": "Bad Request",
  "type": "https://errors.example.local/springforge/validation-failed",
  "errors": {
    "name": "must not be blank",
    "email": "must be a well-formed email address"
  },
  "correlationId": "dde1ee5a93b26c347ace66a024cb9250",
  "timestamp": "2026-09-13T17:43:45.092350400Z"
}
```

**Anything unhandled** is a 500 that says nothing about the cause. The exception goes to the log instead, on a line that
carries the same correlation id. From the example, `GET /boom`, whose exception message names a database user:

```json
{
  "detail": "the request could not be completed",
  "instance": "/boom",
  "status": 500,
  "title": "Internal Server Error",
  "type": "https://errors.example.local/springforge/internal-error",
  "correlationId": "d69c36ff59a663ebb9b392e7db24c4a2",
  "timestamp": "2026-09-13T17:43:45.253031800Z"
}
```

Every problem document carries:

| Field | Value |
|---|---|
| `type` | `type-base-uri` followed by `validation-failed` or `internal-error` |
| `correlationId` | the request's correlation id when [springforge-observability](observability.md) set one - the same id as the `X-Correlation-Id` response header and the log lines - otherwise a fresh one |
| `timestamp` | when the error was produced |

## Configuration

| Property | Default | |
|---|---|---|
| `springforge.web.problem.enabled` | `true` | `false` switches the starter off |
| `springforge.web.problem.include-stack-trace` | `false` | adds the exception's class and message to a 500 - local use only |
| `springforge.web.problem.type-base-uri` | `https://errors.example.local/` | must be an absolute http or https URI ending in `/`, or the application does not start |

## Replacing it

Declare your own `ProblemDetailAdvice` bean and the starter's steps aside.
