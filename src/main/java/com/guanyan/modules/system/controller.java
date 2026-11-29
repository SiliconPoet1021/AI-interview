package com.guanyan.modules.system;

import com.guanyan.common.result.Result;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class controller {
    @RequestMapping("/health")
    public Result health() {
        return Result.success(Map.of("status", "ok"));
    }
}
