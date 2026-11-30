package com.guanyan.modules.llmprovider.dto;

public record CreateProviderRequest(
        String id,
        String baseUrl,
        String apiKey,
        String model,
        String embeddingModel,
        Integer embeddingDimensions,
        Boolean supportsEmbedding,
        Double temperature

) {
}
