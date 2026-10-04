package com.springforge.security;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Refuses to run a JWT resource server that only checks signatures.
 *
 * <p>Boot validates a token's issuer and expiry once an issuer URI is set, and its audience only when audiences are
 * listed. Leave the audiences out and every token the identity provider signs is accepted - including tokens it
 * issued for an entirely different service. That is the confused-deputy hole: a token a user obtained for the
 * billing service works against this one too, and nothing logs it, because as far as this service can tell the token
 * is perfectly valid. A JWK set URI on its own is worse again: the signature is checked and the issuer never is.
 *
 * <p>So whenever an application configures JWT validation at all, this binds Boot's own properties a second time and
 * requires two of them - an issuer and at least one audience. Missing either stops the application at startup, with
 * the property named, through Boot's own failure analysis. Nothing is added to the token validation itself: Boot
 * already does that correctly once it is configured, and the starter's only job is to make not configuring it
 * impossible to miss.
 */
@AutoConfiguration
@ConditionalOnExpression("'${spring.security.oauth2.resourceserver.jwt.issuer-uri:}' != ''"
        + " or '${spring.security.oauth2.resourceserver.jwt.jwk-set-uri:}' != ''")
@EnableConfigurationProperties(SpringForgeSecurityAutoConfiguration.JwtRequirements.class)
public class SpringForgeSecurityAutoConfiguration {

    @ConfigurationProperties("spring.security.oauth2.resourceserver.jwt")
    @Validated
    public record JwtRequirements(
            @NotBlank(message = "must be set - without an issuer only the token's signature is checked")
            String issuerUri,
            @NotEmpty(message = "must list at least one audience - without one, tokens issued for other services are accepted")
            List<String> audiences) {
    }
}
