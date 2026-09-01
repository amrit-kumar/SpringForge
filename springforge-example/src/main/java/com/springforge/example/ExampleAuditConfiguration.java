package com.springforge.example;

import com.springforge.audit.AuditSink;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Replaces the audit starter's default sink.
 *
 * <p>This class existing <i>is</i> the demonstration. {@code springforge-audit} declares its logging
 * sink with {@code @ConditionalOnMissingBean}, so defining one here makes the starter stand down
 * without a word. That property - a starter you can always override - is what the whole toolkit
 * rests on; without it these are not starters, they are constraints.
 *
 * <p>Separate from {@code ExampleApplication} because a {@code @Bean} method on a class that also
 * injects that bean forms a cycle, which Spring prohibits by default.
 */
@Configuration
public class ExampleAuditConfiguration {

    @Bean
    AuditSink recordingAuditSink() {
        return new AuditSink.Recording();
    }
}
