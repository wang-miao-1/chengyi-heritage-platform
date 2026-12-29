package com.chengyi.controller;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chengyi.bootstrap.DemoAccounts;
import com.chengyi.common.Result;
import com.chengyi.dto.DemoAccountVO;
import com.chengyi.entity.User;
import com.chengyi.mapper.UserMapper;
import com.chengyi.security.PublicApi;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Objects;

/**
 * DemoAccountController —— 演示账号接口
 * 仅 demo profile 生效：登录页的「一键填入」从后端读取真实存在的演示账号，
 * 角色标签按库里的实际角色生成，生产环境该接口与演示入口都不存在。
 */
@Tag(name = "演示账号")
@Profile("demo")
@RestController
@RequestMapping("/auth")
public class DemoAccountController {

    private final UserMapper userMapper;

    public DemoAccountController(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @PublicApi
    @Operation(summary = "演示账号列表（仅 demo 环境）")
    @GetMapping("/demo-accounts")
    public Result<List<DemoAccountVO>> list() {
        List<DemoAccountVO> accounts = DemoAccounts.SEEDS.stream()
                .map(this::toVO)
                .filter(Objects::nonNull)
                .toList();
        return Result.ok(accounts);
    }

    private DemoAccountVO toVO(DemoAccounts.Seed seed) {
        User user = userMapper.selectOne(Wrappers.<User>lambdaQuery()
                .eq(User::getPhone, seed.phone())
                .last("LIMIT 1"));
        if (user == null || !"ACTIVE".equals(user.getStatus())) {
            return null;
        }
        return new DemoAccountVO(roleLabel(user.getRole()), seed.phone(), seed.password());
    }

    private String roleLabel(String role) {
        if (role == null) {
            return "用户";
        }
        return switch (role) {
            case "ADMIN" -> "管理员";
            case "MASTER" -> "传承人";
            case "LEARNER" -> "学员";
            default -> "用户";
        };
    }
}
