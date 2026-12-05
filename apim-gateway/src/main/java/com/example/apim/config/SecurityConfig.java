package com.example.apim.config;

import com.example.apim.security.ApiScopeAuthorizationManager;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.server.SecurityWebFilterChain;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    public SecurityWebFilterChain securityWebFilterChain(
            ServerHttpSecurity http,
            ApiScopeAuthorizationManager apiScopeAuthorizationManager) {
        http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .authorizeExchange(exchanges -> exchanges
                        .pathMatchers("/actuator/health", "/actuator/info").permitAll()
                        .pathMatchers("/fallback/**").permitAll()
                        .pathMatchers("/admin.html").permitAll()
                        // Sign-in page and its assets. The page is public; every API call it makes still needs a token.
                        .pathMatchers("/tryit.html", "/msal-browser.min.js", "/ui-config").permitAll()
                        .pathMatchers("/admin/apis", "/admin/apis/**").hasAuthority("SCOPE_apim.admin")
                        .pathMatchers("/admin/hosts", "/admin/hosts/**").hasAuthority("SCOPE_apim.admin")
                        .pathMatchers("/admin/users", "/admin/users/**", "/admin/roles").hasAuthority("SCOPE_apim.admin")
                        .pathMatchers("/api/v1/**").access(apiScopeAuthorizationManager)
                        .anyExchange().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())));

        return http.build();
    }

    @Bean
    @Profile("test")
    @ConditionalOnMissingBean(ReactiveJwtDecoder.class)
    public ReactiveJwtDecoder testJwtDecoder() {
        return token -> Mono.just(Jwt.withTokenValue(token)
                .header("alg", "none")
                .header("typ", "JWT")
                .claim("scp", "api.read")
                .claim("aud", "apim-gateway")
                .issuer("https://localhost")
                .subject("test-user")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .notBefore(Instant.now())
                .build());
    }

    @Bean
    @Profile("local")
    @ConditionalOnMissingBean(ReactiveJwtDecoder.class)
    public ReactiveJwtDecoder localJwtDecoder(
            @Value("${LOCAL_ADMIN_TOKEN:local-admin-token}") String localAdminToken) {
        return token -> {
            if (!localAdminToken.equals(token)) {
                return Mono.error(new BadJwtException("Invalid local development token"));
            }
            return Mono.just(Jwt.withTokenValue(token)
                    .header("alg", "none")
                    .header("typ", "JWT")
                    .claim("scp", "api.read order.read external.read apim.admin")
                    .claim("aud", "apim-gateway")
                    .issuer("https://localhost")
                    .subject("local-admin")
                    .issuedAt(Instant.now())
                    .expiresAt(Instant.now().plusSeconds(3600))
                    .notBefore(Instant.now())
                    .build());
        };
    }

    /**
     * Turns a validated JWT into authorities. Delegated (user sign-in) tokens carry permissions
     * in "scp"; app roles and client-credentials tokens carry them in "roles". Both become
     * SCOPE_<name>, so ApiScopeAuthorizationManager and the admin rules work for either.
     */
    private Converter<Jwt, Mono<AbstractAuthenticationToken>> jwtAuthenticationConverter() {
        JwtAuthenticationConverter delegate = new JwtAuthenticationConverter();

        delegate.setJwtGrantedAuthoritiesConverter(
                SecurityConfig::extractAuthorities
        );

        return jwt -> Mono.just(delegate.convert(jwt));
    }

    public static Collection<GrantedAuthority> extractAuthorities(Jwt jwt) {
        Set<String> names = new LinkedHashSet<>();

        Object scp = jwt.getClaim("scp");
        if (scp instanceof String text) {
            for (String s : text.split(" ")) {
                if (!s.isBlank()) names.add(s);
            }
        } else if (scp instanceof Collection<?> items) {
            items.forEach(item -> names.add(String.valueOf(item)));
        }

        List<String> roles = jwt.getClaimAsStringList("roles");
        if (roles != null) names.addAll(roles);

        List<GrantedAuthority> authorities = new ArrayList<>();
        names.forEach(name -> authorities.add(new SimpleGrantedAuthority("SCOPE_" + name)));
        return authorities;
    }
}
