package com.chengyi.controller;

import com.chengyi.security.PublicApi;

// 导入 Web 层注解与返回类型，构建一个简单的 REST 接口
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.Map;

/**
 * PingController —— 健康检查接口
 * 作用：提供 GET /api/ping，返回服务状态，用于验证后端是否成功启动
 * 说明：阶段一最小骨架先用它确认环境与依赖可用，后续再实现业务接口。
 */
@PublicApi
@RestController
@RequestMapping("/ping")
public class PingController {

    // 无参 GET 接口，返回一个简单状态对象
    @GetMapping
    public Map<String, String> ping() {
        // 返回服务名与状态，便于前端/测试快速确认后端在线
        return Map.of("service", "chengyi-backend", "status", "ok");
    }
}
