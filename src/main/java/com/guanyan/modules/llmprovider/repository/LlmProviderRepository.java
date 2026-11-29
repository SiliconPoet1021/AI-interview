package com.guanyan.modules.llmprovider.repository;

import com.guanyan.modules.llmprovider.model.LlmProviderEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LlmProviderRepository extends JpaRepository<LlmProviderEntity, String> {
    List<LlmProviderEntity> findByEnabledTrueOrderByIdAsc();
}
