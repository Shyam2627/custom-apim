package com.example.apim.repository;

import com.example.apim.model.ApiAllowedHostEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApiAllowedHostJpaRepository extends JpaRepository<ApiAllowedHostEntity, String> {
}
