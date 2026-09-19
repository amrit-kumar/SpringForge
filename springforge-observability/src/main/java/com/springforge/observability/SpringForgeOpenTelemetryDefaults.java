package com.springforge.observability;

import java.util.Map;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * The OpenTelemetry defaults a service gets for depending on this starter, applied beneath everything else.
 *
 * <p>Added last, so any value the application sets - in {@code application.yml}, an environment variable or a
 * command-line argument - wins. These are defaults in the literal sense: what happens when nobody said.
 *
 * <ul>
 *   <li><b>Traces are exported to a local OTLP collector</b> at {@code localhost:4318}, the address a local
 *       Jaeger or OpenTelemetry Collector listens on.
 *   <li><b>Metrics are not pushed over OTLP.</b> The OpenTelemetry starter pushes them by default, and in
 *       ReliabilityHub that push went to a collector that accepts traces only and failed once a minute in every
 *       service. Metrics here are for scraping.
 * </ul>
 *
 * <p>Sampling is deliberately left at Boot's default. Tracing every request is right for a demo and a bill in
 * production, and a starter should not make that choice silently for every service that uses it.
 */
public class SpringForgeOpenTelemetryDefaults implements EnvironmentPostProcessor {

    static final String SOURCE = "springforgeOpenTelemetryDefaults";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        environment.getPropertySources().addLast(new MapPropertySource(SOURCE, Map.of(
                "management.opentelemetry.tracing.export.otlp.endpoint", "http://localhost:4318/v1/traces",
                "management.otlp.metrics.export.enabled", "false")));
    }
}
