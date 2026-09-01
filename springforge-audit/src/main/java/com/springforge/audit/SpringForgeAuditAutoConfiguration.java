package com.springforge.audit;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
@ConditionalOnProperty(prefix = "springforge.audit", name = "enabled",
        havingValue = "true", matchIfMissing = true)
public class SpringForgeAuditAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public AuditSink springForgeAuditSink() {
        return new AuditSink.Logging();
    }

    @Bean
    @ConditionalOnMissingBean
    public AuditAspect springForgeAuditAspect(AuditSink sink) {
        return new AuditAspect(sink);
    }
}
