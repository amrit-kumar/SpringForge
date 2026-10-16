package com.springforge.example;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * SF-10 and SF-11, with the {@code kafka} profile: a request publishes an event and a listener consumes it.
 *
 * <p>Neither side mentions correlation ids, headers, tracing, retries or dead letters. The listener's log line carries
 * the request's correlation id anyway, the trace carries on across the broker, and an event the listener keeps failing
 * on ends up on {@code springforge-demo-dlt} instead of being lost.
 */
@Profile("kafka")
@RestController
class KafkaDemo {

    static final String TOPIC = "springforge-demo";

    private static final Logger log = LoggerFactory.getLogger(KafkaDemo.class);

    private final KafkaTemplate<String, String> kafka;

    // Deliveries seen per event, so a failure can be made to happen a set number of times and then stop.
    private final Map<String, AtomicInteger> deliveries = new ConcurrentHashMap<>();

    KafkaDemo(KafkaTemplate<String, String> kafka) {
        this.kafka = kafka;
    }

    @Bean
    NewTopic demoTopic() {
        return TopicBuilder.name(TOPIC).partitions(3).build();
    }

    // One partition against the source topic's three, on purpose: a dead letter must not need a matching partition.
    @Bean
    NewTopic demoDeadLetterTopic() {
        return TopicBuilder.name(TOPIC + "-dlt").partitions(1).build();
    }

    /** {@code failures} is how many deliveries of this event the listener fails before it succeeds. */
    @PostMapping("/events")
    Map<String, String> publish(@RequestParam(defaultValue = "0") int failures) throws Exception {
        String event = UUID.randomUUID().toString();
        // Wait for the broker's acknowledgement, so a 200 means the event really is on the topic.
        kafka.send(TOPIC, event, String.valueOf(failures)).get(10, TimeUnit.SECONDS);
        log.info("published event {}", event);
        return Map.of("event", event);
    }

    @KafkaListener(topics = TOPIC, groupId = "springforge-example")
    void handle(ConsumerRecord<String, String> record) {
        int delivery = deliveries.computeIfAbsent(record.key(), key -> new AtomicInteger()).incrementAndGet();
        log.info("handling event {} from partition {}, delivery {}", record.key(), record.partition(), delivery);
        if (delivery <= Integer.parseInt(record.value())) {
            throw new IllegalStateException("simulated failure on delivery " + delivery);
        }
    }

    /** Reads back what the dead-letter recoverer wrote into the record's headers about where it failed and why. */
    @KafkaListener(topics = TOPIC + "-dlt", groupId = "springforge-example-dlt")
    void deadLetter(ConsumerRecord<String, String> record) {
        Header partition = record.headers().lastHeader(KafkaHeaders.DLT_ORIGINAL_PARTITION);
        log.warn("dead letter {} from {} partition {}: {}", record.key(), text(record, KafkaHeaders.DLT_ORIGINAL_TOPIC),
                partition == null ? "?" : ByteBuffer.wrap(partition.value()).getInt(),
                text(record, KafkaHeaders.DLT_EXCEPTION_CAUSE_FQCN));
    }

    private static String text(ConsumerRecord<?, ?> record, String name) {
        Header header = record.headers().lastHeader(name);
        return header == null ? "?" : new String(header.value(), StandardCharsets.UTF_8);
    }
}
