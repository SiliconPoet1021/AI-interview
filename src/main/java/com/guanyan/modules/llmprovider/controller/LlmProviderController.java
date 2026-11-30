package com.guanyan.modules.llmprovider.controller;

import com.guanyan.common.result.Result;
import com.guanyan.modules.llmprovider.dto.CreateProviderRequest;
import com.guanyan.modules.llmprovider.dto.ProviderDTO;
import com.guanyan.modules.llmprovider.dto.UpdateProviderRequest;
import com.guanyan.modules.llmprovider.service.LlmProviderConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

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

    @PostMapping
    public Result<Void> createProvider(@RequestBody CreateProviderRequest request){
        configService.createProvider(request);
        return Result.success();
    }

    @PutMapping("/{id}")
    public Result<Void> updateProvider(@PathVariable("id") String id, @RequestBody UpdateProviderRequest request){
        configService.updateProvider(id, request);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result<Void> deleteProvider(@PathVariable("id") String id){
        configService.deleteProvider(id);
        return Result.success();
    }
}
