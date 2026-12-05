package com.example.apim;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.util.Map;

/** Checks the wiring and security of the Entra user endpoints without calling Microsoft Graph. */
@SpringBootTest
@AutoConfigureWebTestClient
@ActiveProfiles("local")
@TestPropertySource(properties = "LOCAL_ADMIN_TOKEN=test-local-admin-token")
class EntraUserAdminTests {

    private static final String ADMIN = "test-local-admin-token";

    @Autowired
    private WebTestClient webTestClient;

    @Test
    void userEndpointsRequireAnAdminToken() {
        webTestClient.get().uri("/admin/users").exchange().expectStatus().isUnauthorized();
        webTestClient.get().uri("/admin/roles").exchange().expectStatus().isUnauthorized();
    }

    @Test
    void reportsNotConfiguredWhenEntraSettingsAreMissing() {
        webTestClient.get().uri("/admin/users").headers(h -> h.setBearerAuth(ADMIN))
                .exchange().expectStatus().isEqualTo(503);
    }

    @Test
    void invalidInputIsRejectedBeforeCallingGraph() {
        webTestClient.post().uri("/admin/users").headers(h -> h.setBearerAuth(ADMIN))
                .bodyValue(Map.of("email", "not-an-email", "role", "api.read"))
                .exchange().expectStatus().isBadRequest();
        webTestClient.post().uri("/admin/users").headers(h -> h.setBearerAuth(ADMIN))
                .bodyValue(Map.of("email", "asha@example.com", "role", ""))
                .exchange().expectStatus().isBadRequest();
        webTestClient.delete().uri("/admin/users/not-a-guid").headers(h -> h.setBearerAuth(ADMIN))
                .exchange().expectStatus().isBadRequest();
    }
}
