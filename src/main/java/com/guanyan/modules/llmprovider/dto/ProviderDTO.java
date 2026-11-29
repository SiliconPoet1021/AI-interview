package com.guanyan.modules.llmprovider.dto;

import lombok.Builder;

@Builder
public record ProviderDTO (
    String id,
    String baseUrl,
    String maskedApiKey,
    String embeddingModel,
    String embeddingDimensions,
    boolean supportsEmbedding,
    Double temperature,
    boolean defaultChatProvider,
    boolean defaultEmbeddingProvider

){}
