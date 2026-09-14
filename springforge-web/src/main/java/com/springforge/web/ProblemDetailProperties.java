package com.springforge.web;

import jakarta.validation.constraints.Pattern;
import org.springframework.validation.annotation.Validated;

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
// Validated at startup (SF-17). A base URI without a scheme or a trailing slash binds without complaint and
// then produces a malformed "type" on every error response the service sends - found by whichever client first
// tries to follow one. A bad value stops the application starting instead, with the property named.
@Validated
public record ProblemDetailProperties(
        Boolean enabled,
        Boolean includeStackTrace,
        @Pattern(regexp = "https?://[^ ]+/", message = "must be an absolute http or https URI ending in /")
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
