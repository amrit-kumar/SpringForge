package com.springforge.kafka;

import java.nio.charset.StandardCharsets;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.slf4j.MDC;
import org.springframework.kafka.listener.RecordInterceptor;

/**
 * Puts the correlation id a record arrived with into the MDC while the listener handles it.
 *
 * <p>So a line logged inside {@code @KafkaListener} carries the same id as the request that produced the message,
 * without the listener reading headers itself.
 *
 * <p>Cleared after every record, not only on failure. Listener threads are pooled and live for the life of the
 * application, so an id left behind would label the logs of the next record that thread handles - quietly attaching
 * one customer's request to another customer's message.
 */
public class CorrelationIdRecordInterceptor implements RecordInterceptor<Object, Object> {

    @Override
    public ConsumerRecord<Object, Object> intercept(ConsumerRecord<Object, Object> record,
            Consumer<Object, Object> consumer) {
        Header header = record.headers().lastHeader(CorrelationIdProducerInterceptor.HEADER);
        if (header != null) {
            MDC.put(CorrelationIdProducerInterceptor.MDC_KEY, new String(header.value(), StandardCharsets.UTF_8));
        }
        return record;
    }

    @Override
    public void afterRecord(ConsumerRecord<Object, Object> record, Consumer<Object, Object> consumer) {
        MDC.remove(CorrelationIdProducerInterceptor.MDC_KEY);
    }
}
