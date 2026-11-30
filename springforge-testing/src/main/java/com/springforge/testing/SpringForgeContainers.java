package com.springforge.testing;

import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.testcontainers.kafka.KafkaContainer;

/**
 * The infrastructure SpringForge's starters talk to, as containers a test or a local run can import (SF-15).
 *
 * <p>{@code @ServiceConnection} hands each container's address to Spring Boot directly, so nothing names a host or a
 * port: a test importing this gets a real broker without a line of Kafka configuration, and a {@code bootstrap-servers}
 * property left in a profile is overridden rather than obeyed.
 *
 * <pre>
 * &#64;SpringBootTest
 * &#64;Import(SpringForgeContainers.class)
 * class OrderEventsIT { ... }
 * </pre>
 *
 * <p>A plain {@code @Configuration} rather than {@code @TestConfiguration}, so the module needs nothing from Spring
 * Boot's test library - it sits outside every application's component scan either way.
 */
@Configuration(proxyBeanMethods = false)
public class SpringForgeContainers {

    // The broker the example's compose file runs, so a test and a local run see the same Kafka.
    static final String KAFKA_IMAGE = "apache/kafka:4.2.1";

    @Bean
    @ServiceConnection
    KafkaContainer kafka() {
        return new KafkaContainer(KAFKA_IMAGE);
    }
}
