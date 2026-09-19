package com.springforge.observability;

import io.micrometer.tracing.Tracer;
import org.springframework.beans.factory.ObjectProvider;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.core.Ordered;

/**
 * Gives a service correlation ids without it having to know it asked for them.
 *
 * <p>That is the whole point of the toolkit: a team adds one dependency and every log line in their
 * service becomes traceable, rather than reading a convention document and implementing it slightly
 * differently from the last team who read it.
 */
@AutoConfiguration
@ConditionalOnWebApplication
@ConditionalOnProperty(prefix = "springforge.observability.correlation", name = "enabled",
        havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(SpringForgeObservabilityAutoConfiguration.CorrelationProperties.class)
public class SpringForgeObservabilityAutoConfiguration {

    /**
     * @param enabled switch the filter off without removing the dependency
     * @param order   filter order; the default sits ahead of Spring Security so that authentication
     *                failures are correlated too - those are the ones people actually ask about
     */
    @ConfigurationProperties("springforge.observability.correlation")
    public record CorrelationProperties(Boolean enabled, Integer order) {

        public CorrelationProperties {
            enabled = enabled == null || enabled;
            order = order == null ? Ordered.HIGHEST_PRECEDENCE + 10 : order;
        }
    }

    @Bean
    @ConditionalOnMissingBean
    public CorrelationIdFilter springForgeCorrelationIdFilter(CorrelationProperties properties,
            ObjectProvider<Tracer> tracer) {
        // Optional: with tracing switched off the filter falls back to random ids, exactly as it did before.
        return new CorrelationIdFilter(properties.order(), tracer.getIfAvailable());
    }
}
