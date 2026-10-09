package com.springforge.kafka;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.apache.kafka.clients.producer.ProducerInterceptor;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.slf4j.MDC;

/**
 * Stamps the caller's correlation id onto every record it sends.
 *
 * <p>A Kafka client interceptor rather than a wrapper around {@code KafkaTemplate}, so it applies to every producer
 * built from the application's Kafka properties - Boot's template or a hand-made one. It reads the MDC on the thread
 * that calls {@code send()}, which in the ordinary case is the request thread. A send made from some other thread
 * carries whatever that thread's MDC holds, usually nothing, and then no header is added rather than an invented one.
 *
 * <p>A record that already carries the header keeps it. A service forwarding a message should pass on the id the
 * message arrived with, not replace it with its own.
 *
 * <p>The header and MDC names match springforge-observability's filter. They are repeated here rather than shared,
 * because starters do not depend on one another.
 */
public class CorrelationIdProducerInterceptor implements ProducerInterceptor<Object, Object> {

    static final String HEADER = "X-Correlation-Id";
    static final String MDC_KEY = "correlationId";

    @Override
    public ProducerRecord<Object, Object> onSend(ProducerRecord<Object, Object> record) {
        String correlationId = MDC.get(MDC_KEY);
        if (correlationId != null && record.headers().lastHeader(HEADER) == null) {
            record.headers().add(HEADER, correlationId.getBytes(StandardCharsets.UTF_8));
        }
        return record;
    }

    @Override
    public void onAcknowledgement(RecordMetadata metadata, Exception exception) {
        // Nothing to do per acknowledgement; failures are the producer callback's business.
    }

    @Override
    public void close() {
    }

    @Override
    public void configure(Map<String, ?> configs) {
    }
}
