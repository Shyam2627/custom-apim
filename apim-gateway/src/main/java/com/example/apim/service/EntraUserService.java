package com.example.apim.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Manages who may use the API by using Microsoft Entra as the source of truth:
 * add = (invite guest if needed) + assign an app role on the API's enterprise application,
 * remove = delete that role assignment, list = read the assignments back from Microsoft Graph.
 */
@Service
public class EntraUserService {

    private static final Logger log = LoggerFactory.getLogger(EntraUserService.class);
    private static final String GRAPH = "https://graph.microsoft.com/v1.0";
    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+'-]{1,64}@[A-Za-z0-9.-]{1,253}\\.[A-Za-z]{2,63}");
    private static final Pattern GUID = Pattern.compile("[0-9a-fA-F-]{36}");
    private static final ParameterizedTypeReference<Map<String, Object>> MAP = new ParameterizedTypeReference<>() { };

    public record UserView(String id, String email, String displayName, String role, String status) { }
    public record RoleView(String value, String name, String description) { }
    public record AddRequest(String email, String role) { }
    private record Sp(String id, Map<String, String> roleIdByValue, Map<String, String> roleValueById, List<RoleView> roles) { }

    private final WebClient web = WebClient.create();
    private final GraphTokenProvider tokens;
    private final String apiAppId;
    private final String inviteRedirectUrl;
    private final Mono<Sp> servicePrincipal;

    public EntraUserService(
            GraphTokenProvider tokens,
            @Value("${app.ui.api-app-id:}") String apiAppId,
            @Value("${app.entra.invite-redirect-url:https://myapplications.microsoft.com}") String inviteRedirectUrl) {
        this.tokens = tokens;
        this.apiAppId = apiAppId;
        this.inviteRedirectUrl = inviteRedirectUrl;
        // cache the enterprise application and its roles for 10 minutes; never cache errors
        this.servicePrincipal = Mono.defer(this::loadServicePrincipal)
                .cache(v -> Duration.ofMinutes(10), e -> Duration.ZERO, () -> Duration.ZERO);
    }

    public Mono<List<RoleView>> roles() {
        return servicePrincipal.map(Sp::roles);
    }

    public Mono<List<UserView>> list() {
        return servicePrincipal.flatMap(sp -> send(HttpMethod.GET,
                        GRAPH + "/servicePrincipals/{sp}/appRoleAssignedTo?$top=200", Map.of("sp", sp.id()), null)
                .flatMapMany(body -> Flux.fromIterable(list(body.get("value"))))
                .filter(a -> "User".equals(str(a, "principalType")))
                .flatMap(a -> user(str(a, "principalId")).map(u -> new UserView(
                        str(a, "id"),
                        emailOf(u, a),
                        str(a, "principalDisplayName"),
                        sp.roleValueById().getOrDefault(str(a, "appRoleId"), "default access"),
                        "PendingAcceptance".equals(str(u, "externalUserState")) ? "Invitation pending" : "Active")), 4)
                .collectSortedList(Comparator.comparing(UserView::email)));
    }

    public Mono<UserView> add(AddRequest request) {
        String email = validateEmail(request == null ? null : request.email());
        String roleValue = request.role() == null ? "" : request.role().trim();
        if (roleValue.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a role for this user");
        }
        return servicePrincipal.flatMap(sp -> {
            String roleId = sp.roleIdByValue().get(roleValue);
            if (roleId == null) {
                return Mono.<UserView>error(new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown role"));
            }
            return findUserId(email)
                    .switchIfEmpty(Mono.defer(() -> invite(email)))
                    .flatMap(userId -> send(HttpMethod.POST, GRAPH + "/servicePrincipals/{sp}/appRoleAssignedTo",
                            Map.of("sp", sp.id()),
                            Map.of("principalId", userId, "resourceId", sp.id(), "appRoleId", roleId)))
                    .map(a -> new UserView(str(a, "id"), email, str(a, "principalDisplayName"), roleValue, "Added"))
                    .doOnSuccess(v -> log.info("Granted role={} to email={}", roleValue, email));
        });
    }

    public Mono<Void> remove(String assignmentId) {
        if (assignmentId == null || !GUID.matcher(assignmentId).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid assignment id");
        }
        return servicePrincipal.flatMap(sp -> send(HttpMethod.DELETE,
                        GRAPH + "/servicePrincipals/{sp}/appRoleAssignedTo/{a}",
                        Map.of("sp", sp.id(), "a", assignmentId), null))
                .doOnSuccess(v -> log.info("Removed role assignment id={}", assignmentId))
                .then();
    }

    // ---------------------------------------------------------------- Graph helpers

    private Mono<Sp> loadServicePrincipal() {
        if (apiAppId.isBlank()) {
            return Mono.error(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Entra user management is not configured on this gateway"));
        }
        return send(HttpMethod.GET, GRAPH + "/servicePrincipals?$filter=appId eq '{app}'&$select=id,appRoles",
                Map.of("app", apiAppId), null)
                .map(body -> {
                    List<Map<String, Object>> found = list(body.get("value"));
                    if (found.isEmpty()) {
                        throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                                "The API's enterprise application was not found in Microsoft Entra");
                    }
                    Map<String, Object> sp = found.get(0);
                    Map<String, String> idByValue = new HashMap<>();
                    Map<String, String> valueById = new HashMap<>();
                    List<RoleView> roles = new java.util.ArrayList<>();
                    for (Map<String, Object> role : list(sp.get("appRoles"))) {
                        boolean enabled = Boolean.TRUE.equals(role.get("isEnabled"));
                        boolean forUsers = role.get("allowedMemberTypes") instanceof List<?> t && t.contains("User");
                        String value = str(role, "value");
                        if (enabled && forUsers && !value.isBlank()) {
                            idByValue.put(value, str(role, "id"));
                            valueById.put(str(role, "id"), value);
                            roles.add(new RoleView(value, str(role, "displayName"), str(role, "description")));
                        }
                    }
                    roles.sort(Comparator.comparing(RoleView::value));
                    return new Sp(str(sp, "id"), idByValue, valueById, roles);
                });
    }

    private Mono<String> findUserId(String email) {
        String escaped = email.replace("'", "''");
        String filter = "mail eq '" + escaped + "' or userPrincipalName eq '" + escaped + "'";
        return send(HttpMethod.GET, GRAPH + "/users?$filter={f}&$select=id", Map.of("f", filter), null)
                .flatMap(body -> {
                    List<Map<String, Object>> users = list(body.get("value"));
                    return users.isEmpty() ? Mono.<String>empty() : Mono.just(str(users.get(0), "id"));
                });
    }

    private Mono<String> invite(String email) {
        return send(HttpMethod.POST, GRAPH + "/invitations", Map.of(),
                Map.of("invitedUserEmailAddress", email, "inviteRedirectUrl", inviteRedirectUrl, "sendInvitationMessage", true))
                .map(body -> body.get("invitedUser") instanceof Map<?, ?> m ? String.valueOf(m.get("id")) : "")
                .filter(id -> !id.isBlank())
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "The invitation did not return a user")));
    }

    private Mono<Map<String, Object>> user(String id) {
        return send(HttpMethod.GET, GRAPH + "/users/{id}?$select=displayName,mail,userPrincipalName,externalUserState",
                Map.of("id", id), null)
                .onErrorResume(e -> Mono.just(Map.<String, Object>of()));
    }

    private Mono<Map<String, Object>> send(HttpMethod method, String uri, Map<String, ?> vars, Object body) {
        return tokens.token().flatMap(token -> {
            WebClient.RequestBodySpec spec = web.method(method).uri(uri, vars).headers(h -> h.setBearerAuth(token));
            WebClient.RequestHeadersSpec<?> ready = body == null ? spec : spec.bodyValue(body);
            return ready.retrieve()
                    .onStatus(HttpStatusCode::isError, response -> response.bodyToMono(String.class)
                            .defaultIfEmpty("")
                            .flatMap(text -> Mono.<Throwable>error(graphError(response.statusCode().value(), text))))
                    .bodyToMono(MAP)
                    .defaultIfEmpty(Map.of());
        });
    }

    private ResponseStatusException graphError(int status, String text) {
        log.error("Microsoft Graph call failed status={} body={}", status, text);
        if (status == 403) {
            return new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Microsoft Graph refused the request. Check the gateway identity's Graph permissions and that guest invitations are allowed");
        }
        if (status == 400 && text.contains("already exists")) {
            return new ResponseStatusException(HttpStatus.CONFLICT, "This user already has that role");
        }
        if (status == 404) {
            return new ResponseStatusException(HttpStatus.NOT_FOUND, "Not found in Microsoft Entra");
        }
        if (status == 400) {
            return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Microsoft Entra rejected the request");
        }
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Microsoft Graph request failed (" + status + ")");
    }

    private static String validateEmail(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "An email address is required");
        }
        String email = raw.trim().toLowerCase(Locale.ROOT);
        if (!EMAIL.matcher(email).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a valid email address");
        }
        return email;
    }

    private static String emailOf(Map<String, Object> user, Map<String, Object> assignment) {
        String mail = str(user, "mail");
        if (!mail.isBlank()) return mail.toLowerCase(Locale.ROOT);
        String upn = str(user, "userPrincipalName");
        return upn.isBlank() ? str(assignment, "principalDisplayName") : upn.toLowerCase(Locale.ROOT);
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> list(Object value) {
        return value instanceof List<?> l ? (List<Map<String, Object>>) l : List.of();
    }

    private static String str(Map<String, Object> map, String key) {
        Object v = map.get(key);
        return v == null ? "" : v.toString();
    }
}
