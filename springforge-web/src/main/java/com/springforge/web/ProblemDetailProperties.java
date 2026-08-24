package com.springforge.web;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings for the error contract.
 *
 * @param enabled           turn the starter off without removing the dependency
 * @param includeStackTrace never in production; occasionally invaluable locally
 * @param typeBaseUri       base for the {@code type} URI in a problem document, so an error points
 *                          at documentation a client can actually read
 */
@ConfigurationProperties("springforge.web.problem")
public record ProblemDetailProperties(
        Boolean enabled,
        Boolean includeStackTrace,
        String typeBaseUri) {

    /**
     * Defaults applied in the compact constructor rather than by annotation, so they hold however
     * the record is built - including when a consumer constructs one directly in a test.
     */
    public ProblemDetailProperties {
        enabled = enabled == null || enabled;
        includeStackTrace = includeStackTrace != null && includeStackTrace;
        typeBaseUri = typeBaseUri == null ? "https://errors.example.local/" : typeBaseUri;
    }
}
