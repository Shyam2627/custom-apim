package com.example.apim.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "api_definitions")
public class ApiDefinitionEntity {

    @Id
    @Column(name = "id", length = 64, nullable = false)
    private String id;
    @Column(name = "route_path", length = 256, nullable = false, unique = true)
    private String path;
    @Column(name = "gateway_context_path", length = 128)
    private String gatewayContextPath;
    @Column(name = "upstream_uri", length = 2048, nullable = false)
    private String uri;
    @Column(name = "upstream_context_path", length = 512)
    private String upstreamContextPath;
    @Column(name = "strip_prefix", nullable = false)
    private int stripPrefix;
    @Column(name = "required_scope", length = 128, nullable = false)
    private String requiredScope;
    @Column(name = "remove_authorization_header", nullable = false)
    private boolean removeAuthorizationHeader;

    public ApiDefinitionEntity() {
    }

    public ApiDefinitionEntity(String id, String path, String uri, int stripPrefix,
                               String requiredScope, boolean removeAuthorizationHeader) {
        this(id, path, inferGatewayContext(path), uri,
                inferUpstreamContext(uri), stripPrefix, requiredScope, removeAuthorizationHeader);
    }

    public ApiDefinitionEntity(String id, String path, String gatewayContextPath, String uri,
                               String upstreamContextPath, int stripPrefix,
                               String requiredScope, boolean removeAuthorizationHeader) {
        this.id = id;
        this.path = path;
        this.gatewayContextPath = gatewayContextPath;
        this.uri = uri;
        this.upstreamContextPath = upstreamContextPath;
        this.stripPrefix = stripPrefix;
        this.requiredScope = requiredScope;
        this.removeAuthorizationHeader = removeAuthorizationHeader;
    }

    private static String inferGatewayContext(String path) {
        if (path == null) return "";
        String[] parts = path.split("/");
        return parts.length > 3 ? parts[3] : "";
    }

    private static String inferUpstreamContext(String uri) {
        if (uri == null) return "";
        try {
            String parsedPath = java.net.URI.create(uri).getRawPath();
            return parsedPath == null || parsedPath.isBlank() || "/".equals(parsedPath) ? "" : parsedPath;
        } catch (RuntimeException ignored) {
            return "";
        }
    }

    public String getId() { return id; }

    public void setId(String id) { this.id = id; }

    public String getPath() { return path; }

    public void setPath(String path) { this.path = path; }

    public String getGatewayContextPath() { return gatewayContextPath; }

    public void setGatewayContextPath(String gatewayContextPath) { this.gatewayContextPath = gatewayContextPath; }

    public String getUri() { return uri; }

    public void setUri(String uri) { this.uri = uri; }

    public String getUpstreamContextPath() { return upstreamContextPath; }

    public void setUpstreamContextPath(String upstreamContextPath) { this.upstreamContextPath = upstreamContextPath; }

    public int getStripPrefix() { return stripPrefix; }

    public void setStripPrefix(int stripPrefix) { this.stripPrefix = stripPrefix; }

    public String getRequiredScope() { return requiredScope; }

    public void setRequiredScope(String requiredScope) { this.requiredScope = requiredScope; }

    public boolean isRemoveAuthorizationHeader() { return removeAuthorizationHeader; }

    public void setRemoveAuthorizationHeader(boolean removeAuthorizationHeader) { this.removeAuthorizationHeader = removeAuthorizationHeader; }
}