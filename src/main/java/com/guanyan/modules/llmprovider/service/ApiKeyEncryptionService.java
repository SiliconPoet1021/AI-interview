package com.guanyan.modules.llmprovider.service;

import com.guanyan.common.config.LlmProviderProperties;
import com.guanyan.common.exception.BusinessException;
import com.guanyan.common.exception.ErrorCode;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;



@Slf4j
@Service
public class ApiKeyEncryptionService {
    private static final int NONCE_BYTES = 12;
    private static final int GCM_TAG_BITS = 128;
    private static final String CIPHER = "AES/GCM/NoPadding";
    private static final String DEV_FALLBACK_KEY =
            "ai-interview-dev-only-provider-key-encryption";
    private final LlmProviderProperties properties;
    private final SecureRandom secureRandom = new SecureRandom();
    private SecretKeySpec secretKey;
    public ApiKeyEncryptionService(LlmProviderProperties properties) {
        this.properties = properties;
    }
    @PostConstruct
    void init() {
        String configured = properties.getSecurity().getApiKeyEncryptionKey();
        if (configured == null || configured.isBlank()) {
            if (properties.getSecurity().isAllowFallbackEncryptionKey()){
                log.warn("未配置API KEY 加密密钥，使用开发 fallback key");
                configured = DEV_FALLBACK_KEY;
            }else {
                throw new BusinessException(ErrorCode.PROVIDER_CONFIG_READ_FAILED,
                        "API_AI_CONFIG_ENCRYPTION_KEY 未配置");
            }
        }
        secretKey = new SecretKeySpec(sha256(configured.trim()), "AES");
    }
//    private String resolveConfiguredKey(LlmProviderProperties.SecurityConfig security){
//        String configuredKey = security != null ? security.getApiKeyEncryptionKey() : null;
//        if (configuredKey != null && !configuredKey.isBlank()){
//            return configuredKey;
//        }
//        boolean requireEncryptionKey = security == null || security.isR
//    }
    public EncryptedValue encrypt(String plainText){
        try {
            byte[] nonce = new byte[NONCE_BYTES];
            secureRandom.nextBytes(nonce);
            Cipher cipher = Cipher.getInstance(CIPHER);
            cipher.init(Cipher.ENCRYPT_MODE,secretKey,new GCMParameterSpec(GCM_TAG_BITS, nonce));
            byte[] ciphertext = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
            return new EncryptedValue(
                    Base64.getEncoder().encodeToString(nonce),
                    Base64.getEncoder().encodeToString(ciphertext));
        }catch (Exception e){
            throw new BusinessException(ErrorCode.PROVIDER_CONFIG_WRITE_FAILED,"加密 API Key 失败",e);
        }
    }
    public String decrypt(String nonceBase64, String cipherTextBase64){
        try {
            byte[] nonce = Base64.getDecoder().decode(nonceBase64);
            byte[] cipherText = Base64.getDecoder().decode(cipherTextBase64);
            Cipher cipher = Cipher.getInstance(CIPHER);
            cipher.init(Cipher.DECRYPT_MODE,secretKey,new GCMParameterSpec(GCM_TAG_BITS,nonce));
            return new String(cipher.doFinal(cipherText),StandardCharsets.UTF_8);
        }catch (Exception e){
            throw new BusinessException(ErrorCode.PROVIDER_CONFIG_READ_FAILED,"解密 API Key 失败",e);
        }
    }
    private byte[] sha256(String value){
        try {
            return MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
        }catch (Exception e){
            throw new BusinessException(ErrorCode.PROVIDER_CONFIG_READ_FAILED,
                    "初始化 Provider API Key 加密密钥失败",e);
        }
    }

    public record EncryptedValue(String nonce, String cipherText){}
}
