package com.example.apim;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.util.Map;

/** In the test profile every token only has api.read, like an ordinary (non-admin) user. */
@SpringBootTest
@AutoConfigureWebTestClient
@ActiveProfiles("test")
class ApiRegistrationAccessTests {

    @Autowired
    private WebTestClient webTestClient;

    @Test
    void ordinaryUsersCannotAddChangeOrRemoveApisHostsOrUsers() {
        Map<String, String> body = Map.of("id", "x");
        webTestClient.post().uri("/admin/apis").headers(h -> h.setBearerAuth("user")).bodyValue(body)
                .exchange().expectStatus().isForbidden();
        webTestClient.put().uri("/admin/apis/x").headers(h -> h.setBearerAuth("user")).bodyValue(body)
                .exchange().expectStatus().isForbidden();
        webTestClient.delete().uri("/admin/apis/x").headers(h -> h.setBearerAuth("user"))
                .exchange().expectStatus().isForbidden();
        webTestClient.post().uri("/admin/hosts").headers(h -> h.setBearerAuth("user")).bodyValue(Map.of("host", "example.com"))
                .exchange().expectStatus().isForbidden();
        webTestClient.post().uri("/admin/users").headers(h -> h.setBearerAuth("user")).bodyValue(Map.of("email", "a@b.com", "role", "api.read"))
                .exchange().expectStatus().isForbidden();
    }

    @Test
    void anonymousCallersCannotRegisterApis() {
        webTestClient.post().uri("/admin/apis").bodyValue(Map.of("id", "x"))
                .exchange().expectStatus().isUnauthorized();
    }
}
