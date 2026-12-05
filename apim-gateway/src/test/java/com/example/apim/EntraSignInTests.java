package com.example.apim;

import com.example.apim.config.JwtDecoderConfig;
import com.example.apim.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@AutoConfigureWebTestClient
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "app.ui.tenant-id=tenant-123", "app.ui.client-id=client-456", "app.ui.api-app-id=api-789"})
class EntraSignInTests {

    @Autowired
    private WebTestClient webTestClient;

    @Test
    void uiConfigIsPublicAndReturnsIdentifiers() {
        webTestClient.get().uri("/ui-config").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.tenantId").isEqualTo("tenant-123")
                .jsonPath("$.clientId").isEqualTo("client-456")
                .jsonPath("$.apiAppId").isEqualTo("api-789");
    }

    @Test
    void tryItPageIsPublicButApisStillNeedAToken() {
        webTestClient.get().uri("/tryit.html").exchange().expectStatus().isOk();
        webTestClient.get().uri("/api/v1/users/").exchange().expectStatus().isUnauthorized();
    }

    @Test
    void audienceValidatorAcceptsOnlyListedAudiences() {
        OAuth2TokenValidator<Jwt> validator = JwtDecoderConfig.audienceValidator(List.of("api-789", "api://api-789"));
        assertFalse(validator.validate(token("aud", List.of("api-789"))).hasErrors());
        assertFalse(validator.validate(token("aud", List.of("api://api-789"))).hasErrors());
        assertTrue(validator.validate(token("aud", List.of("some-other-app"))).hasErrors());
        assertTrue(validator.validate(token("sub", "no-audience")).hasErrors());
    }

    @Test
    void scopesAndRolesBothBecomeScopeAuthorities() {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "none")
                .claim("scp", "api.read order.read")
                .claim("roles", List.of("apim.admin"))
                .build();
        List<String> names = SecurityConfig.extractAuthorities(jwt).stream()
                .map(GrantedAuthority::getAuthority).toList();
        assertEquals(List.of("SCOPE_api.read", "SCOPE_order.read", "SCOPE_apim.admin"), names);
    }

    private static Jwt token(String claim, Object value) {
        return Jwt.withTokenValue("t").header("alg", "none").claim(claim, value).build();
    }
}
