package com.springforge.kafka;

import java.util.Map;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Kafka conventions applied beneath everything else.
 *
 * <ul>
 *   <li><b>Every producer stamps the correlation id</b> - {@link CorrelationIdProducerInterceptor} registered as a client
 *       interceptor. An application that sets its own {@code interceptor.classes} replaces this list rather than adding
 *       to it, and loses the header; list both if both are wanted.
 *   <li><b>Templates and listeners are observed</b>, so with springforge-observability on the classpath a trace carries
 *       on across the broker instead of stopping at {@code send()} and starting again in the listener.
 * </ul>
 *
 * <p>Added last, so any value the application sets wins, and skipped entirely when {@code springforge.kafka.enabled}
 * is false.
 */
public class SpringForgeKafkaDefaults implements EnvironmentPostProcessor {

    static final String SOURCE = "springforgeKafkaDefaults";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        if (!environment.getProperty("springforge.kafka.enabled", Boolean.class, true)) {
            return;
        }
        environment.getPropertySources().addLast(new MapPropertySource(SOURCE, Map.of(
                "spring.kafka.producer.properties[interceptor.classes]", CorrelationIdProducerInterceptor.class.getName(),
                "spring.kafka.template.observation-enabled", "true",
                "spring.kafka.listener.observation-enabled", "true")));
    }
}
