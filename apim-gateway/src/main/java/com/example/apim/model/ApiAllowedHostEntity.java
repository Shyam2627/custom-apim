package com.example.apim.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "api_allowed_hosts")
public class ApiAllowedHostEntity {

    @Id
    @Column(name = "host", length = 253, nullable = false)
    private String host;

    public ApiAllowedHostEntity() {
    }

    public ApiAllowedHostEntity(String host) {
        this.host = host;
    }

    public String getId() {
        return host;
    }

    public String getHost() {
        return host;
    }

    public void setHost(String host) {
        this.host = host;
    }
}