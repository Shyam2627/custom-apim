package com.example.apim.repository;

import com.example.apim.model.ApiAllowedHostEntity;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.Objects;

@Repository
public class ApiAllowedHostRepository {

    private final ApiAllowedHostJpaRepository jpaRepository;

    public ApiAllowedHostRepository(ApiAllowedHostJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    public Flux<ApiAllowedHostEntity> findAll() {
        return JpaReactiveExecutor.flux(jpaRepository::findAll);
    }

    public Mono<Boolean> existsById(String host) {
        return JpaReactiveExecutor.mono(
                () -> jpaRepository.existsById(Objects.requireNonNull(host, "host")));
    }

    public Mono<ApiAllowedHostEntity> save(ApiAllowedHostEntity entity) {
        return JpaReactiveExecutor.mono(
                () -> jpaRepository.save(Objects.requireNonNull(entity, "entity")));
    }

    public Mono<Void> deleteById(String host) {
        return JpaReactiveExecutor.mono(() -> {
            jpaRepository.deleteById(Objects.requireNonNull(host, "host"));
            return Boolean.TRUE;
        }).then();
    }
}
