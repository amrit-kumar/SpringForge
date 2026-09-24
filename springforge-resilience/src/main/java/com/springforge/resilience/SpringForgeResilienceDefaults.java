package com.springforge.resilience;

import java.util.Map;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Circuit-breaker defaults that can trip on a service's real traffic, applied beneath everything else.
 *
 * <p>Resilience4j's own defaults wait for 100 calls before judging the failure rate and stay open for a minute.
 * On a service handling a few requests a minute, a breaker that needs 100 calls to decide anything never opens:
 * it is configuration that looks like protection. These lower the bar to 10 calls with half failing, then ten
 * seconds open and three trial calls before closing again.
 *
 * <p>Added last, so an application's own {@code resilience4j.*} settings - for the default config or for a named
 * instance - win. These are defaults in the literal sense: what happens when nobody said.
 */
public class SpringForgeResilienceDefaults implements EnvironmentPostProcessor {

    static final String SOURCE = "springforgeResilienceDefaults";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        // Switched off together with the rest of the starter, so a service that opts out gets Resilience4j's own
        // defaults back rather than half of this starter's opinions.
        if (!environment.getProperty("springforge.resilience.enabled", Boolean.class, true)) {
            return;
        }
        String base = "resilience4j.circuitbreaker.configs.default.";
        environment.getPropertySources().addLast(new MapPropertySource(SOURCE, Map.of(
                base + "sliding-window-size", "20",
                base + "minimum-number-of-calls", "10",
                base + "failure-rate-threshold", "50",
                base + "wait-duration-in-open-state", "10s",
                base + "permitted-number-of-calls-in-half-open-state", "3",
                base + "automatic-transition-from-open-to-half-open-enabled", "true")));
    }
}
