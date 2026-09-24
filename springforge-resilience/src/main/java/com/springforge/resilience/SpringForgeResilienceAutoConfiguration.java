package com.springforge.resilience;

import java.net.http.HttpClient;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.restclient.RestClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.validation.annotation.Validated;

/**
 * Finite timeouts on every {@code RestClient} built from Boot's builder.
 *
 * <p>A client with no read timeout lends its calling thread to the dependency for as long as the dependency
 * likes, and a chain of such callers turns one slow service into an outage. ReliabilityHub measured the trap on
 * this exact stack: {@code spring.http.client.read-timeout} forced to 300 ms, and a 2.5 s dependency still
 * completed, because the property never reached the builder. So this does not rely on that property. It puts a
 * request factory with a connect and a read timeout on every builder directly.
 *
 * <p>A client that sets its own request factory still wins - the customizer runs when the builder is created,
 * before application code touches it. This only decides what happens when nobody decided.
 */
@AutoConfiguration
@ConditionalOnProperty(prefix = "springforge.resilience", name = "enabled",
        havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(SpringForgeResilienceAutoConfiguration.HttpTimeouts.class)
public class SpringForgeResilienceAutoConfiguration {

    // Validated at startup like every SpringForge property (SF-17). A zero read timeout does not mean "no
    // timeout" - the JDK client rejects a non-positive timeout, so every single call would fail.
    @ConfigurationProperties("springforge.resilience.http")
    @Validated
    public record HttpTimeouts(
            @DurationMin(millis = 1) Duration connectTimeout,
            @DurationMin(millis = 1) Duration readTimeout) {

        public HttpTimeouts {
            connectTimeout = connectTimeout == null ? Duration.ofSeconds(1) : connectTimeout;
            readTimeout = readTimeout == null ? Duration.ofSeconds(5) : readTimeout;
        }
    }

    @Bean
    @ConditionalOnMissingBean(name = "springForgeRestClientTimeouts")
    public RestClientCustomizer springForgeRestClientTimeouts(HttpTimeouts timeouts) {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(timeouts.connectTimeout()).build());
        factory.setReadTimeout(timeouts.readTimeout());
        // One factory for every builder, so clients share one connection pool instead of each opening its own.
        return builder -> builder.requestFactory(factory);
    }
}
