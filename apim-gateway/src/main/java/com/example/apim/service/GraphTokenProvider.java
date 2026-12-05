package com.example.apim.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.Map;

/**
 * Gets a Microsoft Graph token for the gateway itself (not for the signed-in user).
 * In Azure it uses the Container App's managed identity (no secret). For local testing it can
 * use a client secret (app.entra.client-id / client-secret).
 */
@Component
public class GraphTokenProvider {

    private static final Logger log = LoggerFactory.getLogger(GraphTokenProvider.class);
    private static final ParameterizedTypeReference<Map<String, Object>> MAP = new ParameterizedTypeReference<>() { };

    private final WebClient web = WebClient.create();
    private final String identityEndpoint;
    private final String identityHeader;
    private final String tenantId;
    private final String clientId;
    private final String clientSecret;

    private volatile String cached;
    private volatile Instant expiresAt = Instant.EPOCH;

    public GraphTokenProvider(
            @Value("${IDENTITY_ENDPOINT:}") String identityEndpoint,
            @Value("${IDENTITY_HEADER:}") String identityHeader,
            @Value("${app.ui.tenant-id:}") String tenantId,
            @Value("${app.entra.client-id:}") String clientId,
            @Value("${app.entra.client-secret:}") String clientSecret) {
        this.identityEndpoint = identityEndpoint;
        this.identityHeader = identityHeader;
        this.tenantId = tenantId;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    public Mono<String> token() {
        String current = cached;
        if (current != null && Instant.now().isBefore(expiresAt.minusSeconds(120))) {
            return Mono.just(current);
        }
        Mono<Map<String, Object>> request;
        if (!identityEndpoint.isBlank() && !identityHeader.isBlank()) {
            request = web.get()
                    .uri(identityEndpoint + "?resource={r}&api-version=2019-08-01", Map.of("r", "https://graph.microsoft.com"))
                    .header("X-IDENTITY-HEADER", identityHeader)
                    .retrieve().bodyToMono(MAP);
        } else if (!clientId.isBlank() && !clientSecret.isBlank() && !tenantId.isBlank()) {
            request = web.post()
                    .uri("https://login.microsoftonline.com/{tenant}/oauth2/v2.0/token", tenantId)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(BodyInserters.fromFormData("client_id", clientId)
                            .with("client_secret", clientSecret)
                            .with("scope", "https://graph.microsoft.com/.default")
                            .with("grant_type", "client_credentials"))
                    .retrieve().bodyToMono(MAP);
        } else {
            return Mono.error(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Entra user management is not configured on this gateway"));
        }
        return request.map(this::remember).onErrorMap(
                e -> !(e instanceof ResponseStatusException),
                e -> {
                    log.error("Could not get a Microsoft Graph token reason={}", e.getMessage());
                    return new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Could not get a Microsoft Graph token");
                });
    }

    private String remember(Map<String, Object> body) {
        String token = String.valueOf(body.get("access_token"));
        Instant expiry = Instant.now().plusSeconds(3000);
        try {
            if (body.get("expires_on") != null) {
                expiry = Instant.ofEpochSecond(Long.parseLong(String.valueOf(body.get("expires_on"))));
            } else if (body.get("expires_in") != null) {
                expiry = Instant.now().plusSeconds(Long.parseLong(String.valueOf(body.get("expires_in"))));
            }
        } catch (NumberFormatException ignored) {
            // keep the default
        }
        this.cached = token;
        this.expiresAt = expiry;
        return token;
    }
}
