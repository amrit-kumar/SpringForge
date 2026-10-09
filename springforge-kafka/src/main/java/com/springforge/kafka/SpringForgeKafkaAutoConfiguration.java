package com.springforge.kafka;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.RecordInterceptor;

/**
 * The consuming half of correlation-id propagation.
 *
 * <p>Boot's listener container factory picks up a {@code RecordInterceptor} bean on its own, so declaring one is the
 * whole wiring. The producing half is a Kafka client interceptor, registered through properties by
 * {@link SpringForgeKafkaDefaults}, because producers are built from properties rather than from beans.
 */
@AutoConfiguration
@ConditionalOnClass(KafkaTemplate.class)
@ConditionalOnProperty(prefix = "springforge.kafka", name = "enabled", havingValue = "true", matchIfMissing = true)
public class SpringForgeKafkaAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean(RecordInterceptor.class)
    public RecordInterceptor<Object, Object> springForgeCorrelationIdRecordInterceptor() {
        return new CorrelationIdRecordInterceptor();
    }
}
