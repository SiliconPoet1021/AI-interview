package com.guanyan.modules.llmprovider.controller;

import com.guanyan.common.result.Result;
import com.guanyan.modules.llmprovider.dto.ProviderDTO;
import com.guanyan.modules.llmprovider.service.LlmProviderConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/llm-provider")
@RequiredArgsConstructor
@Slf4j
public class LlmProviderController {
    private final LlmProviderConfigService configService;

    @GetMapping("/list")
    public Result<List<ProviderDTO>> listProviders(){
        return Result.success(configService.listProviders());
    }

    @GetMapping("/{id}")
    public Result<ProviderDTO> getProvider(@PathVariable("id") String id){
        return Result.success(configService.getProvider(id));
    }

}
