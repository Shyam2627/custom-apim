package com.example.apim.security;

import com.example.apim.model.ApiDefinitionEntity;
import com.example.apim.repository.ApiDefinitionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.server.PathContainer;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.ReactiveAuthorizationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.server.authorization.AuthorizationContext;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;
import reactor.core.publisher.Mono;

import java.util.Comparator;
import java.util.Optional;

/** Checks that the caller's scope or app role matches the API's required scope. */
@Component
public class ApiScopeAuthorizationManager implements ReactiveAuthorizationManager<AuthorizationContext> {

    public static final String DECISION_HEADER = "X-Auth-Decision";

    private static final Logger log = LoggerFactory.getLogger(ApiScopeAuthorizationManager.class);

    private final ApiDefinitionRepository apiDefinitions;
    private final PathPatternParser pathPatternParser = new PathPatternParser();

    public ApiScopeAuthorizationManager(ApiDefinitionRepository apiDefinitions) {
        this.apiDefinitions = apiDefinitions;
    }

    @Override
    public Mono<AuthorizationDecision> check(Mono<Authentication> authentication, AuthorizationContext context) {
        ServerWebExchange exchange = context.getExchange();
        String requestPath = exchange.getRequest().getPath().pathWithinApplication().value();

        return authentication
                .filter(auth -> auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken))
                .flatMap(authenticated -> apiDefinitions.findAll()
                        .filter(definition -> matches(definition, requestPath))
                        .collectList()
                        .map(definitions -> {
                            Optional<ApiDefinitionEntity> best = definitions.stream()
                                    .max(Comparator.comparingInt(definition -> definition.getPath().length()));
                            if (best.isEmpty()) {
                                log.warn("No API definition found for request path: {}", requestPath);
                            } else {
                                log.info("Matched API definition {} for request path {}", best.get().getId(), requestPath);
                            }
                            boolean allowed = best.isPresent() && hasScope(authenticated, best.get());
                            if (!allowed && !exchange.getResponse().isCommitted()) {
                                exchange.getResponse().getHeaders().set(DECISION_HEADER, "scope-missing");
                            }
                            return allowed;
                        }))
                .doOnSuccess(authorized -> {
                    if (Boolean.TRUE.equals(authorized)) {
                        log.info("Authorization granted for request path: {}", requestPath);
                    } else {
                        log.warn("Authorization denied for request path: {}", requestPath);
                    }
                })
                .map(AuthorizationDecision::new)
                .defaultIfEmpty(new AuthorizationDecision(false))
                .doOnError(error -> log.error("Error occurred during authorization check for request path: {}", requestPath, error));
    }

    private boolean matches(ApiDefinitionEntity definition, String requestPath) {
        PathPattern pattern = pathPatternParser.parse(definition.getPath());
        return pattern.matches(PathContainer.parsePath(requestPath));
    }

    private boolean hasScope(Authentication authentication, ApiDefinitionEntity definition) {
        String requiredAuthority = "SCOPE_" + definition.getRequiredScope();
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> requiredAuthority.equals(authority.getAuthority()));
    }
}
