package com.example.apim.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

/**
 * Production JWT decoder: verifies the signature (Entra JWK set), the issuer,
 * the expiry/not-before times, and that the token was issued for THIS API (audience).
 * Not active in the "local" and "test" profiles, which have their own decoders in SecurityConfig.
 */
@Configuration
@Profile("!local & !test")
public class JwtDecoderConfig {

    private static final Logger log = LoggerFactory.getLogger(JwtDecoderConfig.class);

    @Bean
    public ReactiveJwtDecoder jwtDecoder(
            @Value("${spring.security.oauth2.resourceserver.jwt.jwk-set-uri:}") String jwkSetUri,
            @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri:}") String issuerUri,
            @Value("${app.security.audiences:}") String audiences) {

        if (jwkSetUri.isBlank() || issuerUri.isBlank()) {
            throw new IllegalStateException(
                    "AZURE_ENTRA_JWK_SET_URI and AZURE_ENTRA_ISSUER_URI must be set when the 'local' profile is not active");
        }

        NimbusReactiveJwtDecoder decoder = NimbusReactiveJwtDecoder.withJwkSetUri(jwkSetUri).build();

        List<OAuth2TokenValidator<Jwt>> validators = new ArrayList<>();
        validators.add(JwtValidators.createDefaultWithIssuer(issuerUri));

        List<String> allowed = Arrays.stream(audiences.split(","))
                .map(String::trim).filter(s -> !s.isEmpty()).toList();
        if (allowed.isEmpty()) {
            log.warn("API_AUDIENCES is not set: tokens issued for OTHER applications in your tenant will be accepted. "
                    + "Set API_AUDIENCES to the API app ID (and api://<app-id>).");
        } else {
            validators.add(audienceValidator(allowed));
        }

        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(validators));
        return decoder;
    }

    public static OAuth2TokenValidator<Jwt> audienceValidator(Collection<String> allowed) {
        OAuth2Error error = new OAuth2Error("invalid_token", "The token audience is not accepted by this gateway", null);
        return jwt -> {
            List<String> audience = jwt.getAudience();
            if (audience != null && audience.stream().anyMatch(allowed::contains)) {
                return OAuth2TokenValidatorResult.success();
            }
            return OAuth2TokenValidatorResult.failure(error);
        };
    }
}
