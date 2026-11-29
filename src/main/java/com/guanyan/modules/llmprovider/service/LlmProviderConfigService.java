package com.guanyan.modules.llmprovider.service;

import com.guanyan.common.exception.BusinessException;
import com.guanyan.common.exception.ErrorCode;
import com.guanyan.modules.llmprovider.dto.ProviderDTO;
import com.guanyan.modules.llmprovider.model.LlmProviderEntity;
import com.guanyan.modules.llmprovider.repository.LlmProviderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class LlmProviderConfigService {
    private final LlmProviderRepository providerRepository;
    @Transactional(readOnly = true)
    public List<ProviderDTO> listProviders() {
        return providerRepository.findByEnabledTrueOrderByIdAsc()
                .stream()
                .map(p->ProviderDTO.builder()
                        .id(p.getId())
                        .baseUrl(p.getBaseUrl())
                        .maskedApiKey("***")
                        .model(p.getModel())
                        .embeddingModel(p.getEmbeddingModel())
                        .embeddingDimensions(p.getEmbeddingDimensions())
                        .supportsEmbedding(p.isSupportsEmbedding())
                        .temperature(p.getTemperature())
                        .defaultChatProvider(false)
                        .defaultEmbeddingProvider(false)
                        .build())
                .toList();
    }
    @Transactional(readOnly = true)
    public ProviderDTO getProvider(String id) {
        LlmProviderEntity entity = providerRepository.findById(id)
                .orElseThrow(()->new BusinessException(ErrorCode.PROVIDER_NOT_FOUND,
                        "Provider '" + id + "' 不存在"));
        return ProviderDTO.builder()
                .id(entity.getId())
                .baseUrl(entity.getBaseUrl())
                .maskedApiKey("***")
                .model(entity.getModel())
                .embeddingModel(entity.getEmbeddingModel())
                .embeddingDimensions(entity.getEmbeddingDimensions())
                .supportsEmbedding(entity.isSupportsEmbedding())
                .temperature(entity.getTemperature())
                .build();
    }
}
