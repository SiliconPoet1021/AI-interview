package com.guanyan.infrastructure.file;

import com.guanyan.common.exception.BusinessException;
import com.guanyan.common.exception.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;


@Slf4j
@Service
public class FileHashService {
    private static final String HASH_ALGORITHM = "SHA-256";
    private static final int BUFFER_SIZE = 8192;

    public String calculateHash(MultipartFile file) {
        try {
            return calculateHash(file.getBytes());
        }catch (IOException e){
            log.error("读取文件内容失败",e);
            throw new BusinessException(ErrorCode.INTERNAL_ERROR,"计算文件哈希失败");
        }
    }

    public String calculateHash(byte[] date){
        try {
            MessageDigest digest = MessageDigest.getInstance(HASH_ALGORITHM);
            byte[] hashBytes = digest.digest(date);
            return bytesToHex(hashBytes);
        }catch (NoSuchAlgorithmException e){
            log.error("哈希算法不支持:{}",HASH_ALGORITHM,e);
            throw new BusinessException(ErrorCode.INTERNAL_ERROR,"计算文件哈希失败");
        }
    }

    public String calculateHash(InputStream inputStream){
        try {
            MessageDigest digest = MessageDigest.getInstance(HASH_ALGORITHM);
            byte[] buffer = new byte[BUFFER_SIZE];
            int bytesRead;
            while ((bytesRead = inputStream.read(buffer)) != -1){
                digest.update(buffer, 0, bytesRead);
            }
            return bytesToHex(digest.digest());
        }catch (NoSuchAlgorithmException | IOException e){
            log.error("计算文件哈希失败",e);
            throw new BusinessException(ErrorCode.INTERNAL_ERROR,"计算文件哈希失败");
        }
    }


    private String bytesToHex(byte[] bytes){
        StringBuilder result = new StringBuilder(bytes.length * 2);
        for(byte b : bytes){
            result.append(String.format("%02x", b));
        }
        return result.toString();
    }
}
