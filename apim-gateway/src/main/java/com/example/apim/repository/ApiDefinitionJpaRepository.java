package com.example.apim.repository;

import com.example.apim.model.ApiDefinitionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ApiDefinitionJpaRepository extends JpaRepository<ApiDefinitionEntity, String> {

    Optional<ApiDefinitionEntity> findByPath(String path);
}
