package com.springforge.idempotency;

import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
@ConditionalOnWebApplication
@ConditionalOnProperty(prefix = "springforge.idempotency", name = "enabled",
        havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(SpringForgeIdempotencyAutoConfiguration.IdempotencyProperties.class)
public class SpringForgeIdempotencyAutoConfiguration {

    private static final Logger log =
            LoggerFactory.getLogger(SpringForgeIdempotencyAutoConfiguration.class);

    /** @param retention how long a remembered result stays valid */
    @ConfigurationProperties("springforge.idempotency")
    public record IdempotencyProperties(Boolean enabled, Duration retention) {

        public IdempotencyProperties {
            enabled = enabled == null || enabled;
            retention = retention == null ? Duration.ofHours(24) : retention;
        }
    }

    /**
     * The fallback store, and it announces its own inadequacy.
     *
     * <p>A team that deploys two instances and assumes they have idempotency has a bug that will
     * surface at the worst possible moment. A warning at startup is cheap and gives them a chance to
     * notice before that happens. This is what {@code @ConditionalOnMissingBean} is for: the moment
     * they define a real store, this bean and its warning disappear.
     */
    @Bean
    @ConditionalOnMissingBean
    public IdempotencyStore springForgeIdempotencyStore(IdempotencyProperties properties) {
        log.warn("springforge-idempotency is using the in-memory store: per-instance and lost on "
                + "restart. Define an IdempotencyStore bean backed by Valkey or a database before "
                + "running more than one instance.");
        return new IdempotencyStore.InMemory(properties.retention());
    }

    @Bean
    @ConditionalOnMissingBean
    public IdempotencyAspect springForgeIdempotencyAspect(IdempotencyStore store) {
        return new IdempotencyAspect(store);
    }
}
