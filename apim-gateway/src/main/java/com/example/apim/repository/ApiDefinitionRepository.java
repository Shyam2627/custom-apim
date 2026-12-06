package com.example.apim.repository;

import com.example.apim.model.ApiDefinitionEntity;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.Objects;

@Repository
public class ApiDefinitionRepository {

    private final ApiDefinitionJpaRepository jpaRepository;

    public ApiDefinitionRepository(ApiDefinitionJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    public Flux<ApiDefinitionEntity> findAll() {
        return JpaReactiveExecutor.flux(jpaRepository::findAll);
    }

    public Mono<ApiDefinitionEntity> findById(String id) {
        return JpaReactiveExecutor.mono(
                () -> jpaRepository.findById(Objects.requireNonNull(id, "id")).orElse(null));
    }

    public Mono<ApiDefinitionEntity> findByPath(String path) {
        return JpaReactiveExecutor.mono(
                () -> jpaRepository.findByPath(Objects.requireNonNull(path, "path")).orElse(null));
    }

    public Mono<Boolean> existsById(String id) {
        return JpaReactiveExecutor.mono(
                () -> jpaRepository.existsById(Objects.requireNonNull(id, "id")));
    }

    public Mono<ApiDefinitionEntity> save(ApiDefinitionEntity entity) {
        return JpaReactiveExecutor.mono(
                () -> jpaRepository.save(Objects.requireNonNull(entity, "entity")));
    }

    public Mono<Void> deleteById(String id) {
        return JpaReactiveExecutor.mono(() -> {
            jpaRepository.deleteById(Objects.requireNonNull(id, "id"));
            return Boolean.TRUE;
        }).then();
    }
}
