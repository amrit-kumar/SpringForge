package com.springforge.kafka;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.time.Duration;
import org.apache.kafka.common.TopicPartition;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;
import org.springframework.validation.annotation.Validated;

/**
 * One failure policy for every listener: retry with backoff, then park the record on a dead-letter topic.
 *
 * <p>Without a policy, a listener that throws gets Spring Kafka's default handling, and each service ends up writing
 * its own - some retrying forever, some dropping the record, most not noticing which. Here the answer is the same
 * everywhere and a record is never simply lost: after the last attempt it is published to {@code <topic>-dlt} with
 * the failure recorded in its headers, where it can be inspected and replayed.
 *
 * <p>Some failures are not worth retrying at all. Spring Kafka already sends records that cannot be deserialised or
 * converted straight to the recoverer - retrying a malformed message only delays the dead letter - and that list is
 * kept as it is.
 *
 * <p>The dead-letter record is published without a partition, so the dead-letter topic does not have to match the
 * original's partition count. The default recoverer reuses the original partition, which fails the moment the two
 * topics were created differently.
 */
@AutoConfiguration
@ConditionalOnClass(KafkaTemplate.class)
@ConditionalOnProperty(prefix = "springforge.kafka", name = "enabled", havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(SpringForgeKafkaRetryAutoConfiguration.RetryPolicy.class)
public class SpringForgeKafkaRetryAutoConfiguration {

    // Validated at startup (SF-17): a negative attempt count or a zero interval is a misconfiguration, not a policy.
    @ConfigurationProperties("springforge.kafka.retry")
    @Validated
    public record RetryPolicy(
            @Min(0) Integer attempts,
            @DurationMin(millis = 1) Duration initialInterval,
            @DecimalMin("1.0") Double multiplier,
            @DurationMin(millis = 1) Duration maxInterval,
            @NotBlank String deadLetterSuffix) {

        public RetryPolicy {
            attempts = attempts == null ? 3 : attempts;
            initialInterval = initialInterval == null ? Duration.ofMillis(500) : initialInterval;
            multiplier = multiplier == null ? 2.0 : multiplier;
            maxInterval = maxInterval == null ? Duration.ofSeconds(10) : maxInterval;
            deadLetterSuffix = deadLetterSuffix == null ? "-dlt" : deadLetterSuffix;
        }
    }

    @Bean
    @ConditionalOnMissingBean(CommonErrorHandler.class)
    public DefaultErrorHandler springForgeKafkaErrorHandler(KafkaOperations<?, ?> kafka, RetryPolicy policy) {
        DeadLetterPublishingRecoverer toDeadLetter = new DeadLetterPublishingRecoverer(kafka,
                (record, failure) -> new TopicPartition(record.topic() + policy.deadLetterSuffix(), -1));

        ExponentialBackOffWithMaxRetries backOff = new ExponentialBackOffWithMaxRetries(policy.attempts());
        backOff.setInitialInterval(policy.initialInterval().toMillis());
        backOff.setMultiplier(policy.multiplier());
        backOff.setMaxInterval(policy.maxInterval().toMillis());

        return new DefaultErrorHandler(toDeadLetter, backOff);
    }
}
