# Kafka - correlation, retries, dead letters

```xml
<dependency>
    <groupId>com.springforge</groupId>
    <artifactId>springforge-kafka</artifactId>
</dependency>
```

## Correlation across the broker

- Every record a producer sends carries the sender's correlation id in an `X-Correlation-Id` header, taken from the MDC
  (where [springforge-observability](observability.md) puts it), unless the record already has one.
- A listener handling the record has the id back in its MDC, so its log lines show the same id as the request that
  produced the message. The id is removed again after every record.
- `KafkaTemplate` and listener observations are switched on, so a trace carries on through the broker: `http post
  /events`, then `springforge-demo send`, then `springforge-demo process`, in one trace.

The producer side is a Kafka client interceptor registered through
`spring.kafka.producer.properties[interceptor.classes]`. An application that sets its own `interceptor.classes` replaces
that list and loses the header - list both if both are wanted.

## Failures: retries, then a dead-letter topic

A listener that throws is retried with exponential backoff. After the last retry the record is published to
`<topic>-dlt`, with the failure written into its headers: `kafka_dlt-exception-fqcn`, `kafka_dlt-exception-cause-fqcn`,
`kafka_dlt-exception-message`, `kafka_dlt-original-topic` and the rest of Spring Kafka's `kafka_dlt-*` set. The dead
letter's partition is left to the producer, so the dead-letter topic does not need as many partitions as the original.

| Property | Default | Checked at startup |
|---|---|---|
| `springforge.kafka.retry.attempts` | `3` | at least 0 |
| `springforge.kafka.retry.initial-interval` | `500ms` | at least 1 ms |
| `springforge.kafka.retry.multiplier` | `2.0` | at least 1.0 |
| `springforge.kafka.retry.max-interval` | `10s` | at least 1 ms |
| `springforge.kafka.retry.dead-letter-suffix` | `-dlt` | not blank |

Without this policy, Spring Kafka's default tries a failing record ten times with no backoff, then logs it and skips it.

## Switching it off, or part of it

`springforge.kafka.enabled: false` removes all of it. To keep the correlation but use a different failure policy, declare
a `CommonErrorHandler` bean; to handle correlation on the consuming side yourself, declare a `RecordInterceptor`. Either
makes the starter's bean step aside - including one declared for an unrelated reason, so check for both before relying on
the defaults.
