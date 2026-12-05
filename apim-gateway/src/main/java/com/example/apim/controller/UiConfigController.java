package com.example.apim.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Gives the sign-in page the Entra identifiers it needs. These are public identifiers
 * (visible in every login redirect), not secrets, so the endpoint is open.
 */
@RestController
public class UiConfigController {

    private final String tenantId;
    private final String clientId;
    private final String apiAppId;

    public UiConfigController(
            @Value("${app.ui.tenant-id:}") String tenantId,
            @Value("${app.ui.client-id:}") String clientId,
            @Value("${app.ui.api-app-id:}") String apiAppId) {
        this.tenantId = tenantId;
        this.clientId = clientId;
        this.apiAppId = apiAppId;
    }

    @GetMapping("/ui-config")
    public Map<String, String> config() {
        return Map.of("tenantId", tenantId, "clientId", clientId, "apiAppId", apiAppId);
    }
}
