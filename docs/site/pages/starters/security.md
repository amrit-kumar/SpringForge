# Security - JWT resource server

```xml
<dependency>
    <groupId>com.springforge</groupId>
    <artifactId>springforge-security</artifactId>
</dependency>
```

Spring Boot's resource server starts with nothing but a JWK set URI. The token's signature is then checked, and a token
the same identity provider issued to any other client is accepted. This starter makes the two checks that close that gap
mandatory: once a resource server is configured - `issuer-uri` or `jwk-set-uri` set - both of these must be set too, or
the application does not start.

```yaml
spring:
  security:
    oauth2:
      resourceserver:
        jwt:
          issuer-uri: http://localhost:8081/realms/springforge
          audiences: springforge-example
```

Leaving either out stops startup, naming the property and the reason:

```
Property: spring.security.oauth2.resourceserver.jwt.audiences
Reason: must list at least one audience - without one, tokens issued for other services are accepted
```

```
Property: spring.security.oauth2.resourceserver.jwt.issuerUri
Reason: must be set - without an issuer only the token's signature is checked
```

With both set, Spring Boot validates the issuer, the audience and the expiry. In the example, a token issued to
`springforge-example` gets a 200, and one issued to `billing-service` - same realm, same user - gets a 401.
