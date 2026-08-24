package com.springforge.web;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/**
 * Wires the error contract into any web application with this starter on the classpath.
 *
 * <p>Three conditions, each earning its place:
 *
 * <ul>
 *   <li>{@code @ConditionalOnWebApplication} - a batch job that picks this up transitively should
 *       not be handed web infrastructure it has no use for.
 *   <li>{@code @ConditionalOnProperty} - a consumer can switch the behaviour off without removing
 *       the dependency, which matters when the dependency arrives through a BOM.
 *   <li>{@code @ConditionalOnMissingBean} - <b>the important one.</b> If the application defines its
 *       own advice, this backs off silently. A starter that cannot be overridden is a trap rather
 *       than a convenience, and this single rule is what stops the toolkit becoming one.
 * </ul>
 *
 * <p>Note this is an {@code @AutoConfiguration}, discovered through
 * {@code META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports}. The old
 * {@code spring.factories} mechanism no longer applies.
 */
@AutoConfiguration
@ConditionalOnWebApplication
@ConditionalOnProperty(prefix = "springforge.web.problem", name = "enabled",
        havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(ProblemDetailProperties.class)
public class SpringForgeWebAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public ProblemDetailAdvice springForgeProblemDetailAdvice(ProblemDetailProperties properties) {
        return new ProblemDetailAdvice(properties);
    }
}
