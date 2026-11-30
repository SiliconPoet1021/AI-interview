package com.guanyan.modules.llmprovider.service;

import com.guanyan.common.exception.BusinessException;
import com.guanyan.common.exception.ErrorCode;
import com.guanyan.modules.llmprovider.dto.CreateProviderRequest;
import com.guanyan.modules.llmprovider.dto.ProviderDTO;
import com.guanyan.modules.llmprovider.dto.UpdateProviderRequest;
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
    private final ApiKeyEncryptionService encryptionService;
    @Transactional(readOnly = true)
    public List<ProviderDTO> listProviders() {
        return providerRepository.findByEnabledTrueOrderByIdAsc()
                .stream()
                .map(p->ProviderDTO.builder()
                        .id(p.getId())
                        .baseUrl(p.getBaseUrl())
                        .maskedApiKey(maskApiKey(encryptionService.decrypt(
                                p.getApiKeyNonce(),p.getApiKeyCiphertext())))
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
                .maskedApiKey(maskApiKey(encryptionService.decrypt(
                        entity.getApiKeyNonce(),entity.getApiKeyCiphertext())))
                .model(entity.getModel())
                .embeddingModel(entity.getEmbeddingModel())
                .embeddingDimensions(entity.getEmbeddingDimensions())
                .supportsEmbedding(entity.isSupportsEmbedding())
                .temperature(entity.getTemperature())
                .build();
    }

    @Transactional
    public void createProvider(CreateProviderRequest request) {
        String providerId = requireNonBlank(request.id(), "id");
        if (providerRepository.existsById(providerId)) {
            throw new BusinessException(ErrorCode.PROVIDER_ALREADY_EXISTS,
                    "Provider '" + providerId + "' 已存在");
        }
        String baseUrl = requireNonBlank(request.baseUrl(), "baseUrl");
        String model = requireNonBlank(request.model(), "model");
        String apiKey = requireNonBlank(request.apiKey(), "apiKey");

        ApiKeyEncryptionService.EncryptedValue encrypted = encryptionService.encrypt(apiKey);
        providerRepository.save(LlmProviderEntity.builder()
                .id(providerId)
                .baseUrl(baseUrl)
                .apiKeyNonce(encrypted.nonce())
                .apiKeyCiphertext(encrypted.cipherText())
                .model(model)
                .embeddingModel(request.embeddingModel())
                .embeddingDimensions(request.embeddingDimensions())
                .supportsEmbedding(Boolean.TRUE.equals(request.supportsEmbedding()))
                .temperature(request.temperature())
                .enabled(true)
                .builtin(false)
                .build());
    }
    @Transactional
    public void updateProvider(String id, UpdateProviderRequest request) {
        LlmProviderEntity entity = providerRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.PROVIDER_NOT_FOUND,
                "Provider '" + id + "' 不存在"));
        if (request.baseUrl() != null) {entity.setBaseUrl(requireNonBlank(request.baseUrl(), "baseUrl"));}
        if (request.model() != null) {entity.setModel(requireNonBlank(request.model(), "model"));}
        if (request.apiKey() != null){
            ApiKeyEncryptionService.EncryptedValue encrypted = encryptionService.encrypt(request.apiKey());
            entity.setApiKeyNonce(encrypted.nonce());
            entity.setApiKeyCiphertext(encrypted.cipherText());
        }
        if (request.embeddingModel() != null) {entity.setEmbeddingModel(request.embeddingModel());}
        if (request.embeddingDimensions() != null) {entity.setEmbeddingDimensions(request.embeddingDimensions());}
        if (request.supportsEmbedding() != null){entity.setSupportsEmbedding(request.supportsEmbedding());}
        if (request.temperature() != null) {entity.setTemperature(request.temperature());}
        providerRepository.save(entity);

    }

    @Transactional
    public void deleteProvider(String id) {
        if (!providerRepository.existsById(id)){
            throw new BusinessException(ErrorCode.PROVIDER_NOT_FOUND,"Provider '" + id + "' 不存在");
        }
        providerRepository.deleteById(id);
    }

    private String requireNonBlank(String value, String field){
        if (value == null || value.isBlank()){
            throw new BusinessException(ErrorCode.BAD_REQUEST,field+"不能为空");
        }
        return value.trim();
    }

    private String maskApiKey(String apiKey){
        if (apiKey == null || apiKey.length() <=6){
            return "***";
        }
        return apiKey.substring(0,3)+"***"+apiKey.substring(apiKey.length()-3);
    }
}
