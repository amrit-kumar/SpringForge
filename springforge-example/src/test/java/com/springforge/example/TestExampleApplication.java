package com.springforge.example;

import com.springforge.testing.SpringForgeContainers;
import org.springframework.boot.SpringApplication;

/**
 * The example against containers instead of compose (SF-15). Kafka comes from springforge-testing's
 * {@link SpringForgeContainers}, and its address reaches the application through {@code @ServiceConnection} - so the
 * {@code kafka} profile's {@code bootstrap-servers} is overridden rather than obeyed.
 *
 * <p>A launcher, not a test: tests are deferred for this portfolio (ADR-0002). It sits on the test classpath because
 * that is where container support belongs.
 *
 * <pre>
 * mvn -pl springforge-example spring-boot:test-run -Dspring-boot.run.profiles=kafka
 * </pre>
 */
public class TestExampleApplication {

    public static void main(String[] args) {
        SpringApplication.from(ExampleApplication::main).with(SpringForgeContainers.class).run(args);
    }
}
