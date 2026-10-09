package com.springforge.example;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * SF-10, with the {@code kafka} profile: a request publishes an event and a listener consumes it.
 *
 * <p>Neither side mentions correlation ids, headers or tracing. The listener's log line carries the request's
 * correlation id anyway, and the trace that started with the request carries on across the broker.
 */
@Profile("kafka")
@RestController
class KafkaDemo {

    static final String TOPIC = "springforge-demo";

    private static final Logger log = LoggerFactory.getLogger(KafkaDemo.class);

    private final KafkaTemplate<String, String> kafka;

    KafkaDemo(KafkaTemplate<String, String> kafka) {
        this.kafka = kafka;
    }

    @Bean
    NewTopic demoTopic() {
        return TopicBuilder.name(TOPIC).partitions(3).build();
    }

    @PostMapping("/events")
    Map<String, String> publish() throws Exception {
        String event = UUID.randomUUID().toString();
        // Wait for the broker's acknowledgement, so a 200 means the event really is on the topic.
        kafka.send(TOPIC, event, "created").get(10, TimeUnit.SECONDS);
        log.info("published event {}", event);
        return Map.of("event", event);
    }

    @KafkaListener(topics = TOPIC, groupId = "springforge-example")
    void handle(ConsumerRecord<String, String> record) {
        log.info("handling event {} from partition {}", record.key(), record.partition());
    }
}
