package com.guanyan.modules.llmprovider.dto;

import jakarta.persistence.criteria.CriteriaBuilder;

public record UpdateProviderRequest(
        String baseUrl,
        String apiKey,
        String model,
        String embeddingModel,
        Integer embeddingDimensions,
        Boolean supportsEmbedding,
        Double temperature
) {
}
