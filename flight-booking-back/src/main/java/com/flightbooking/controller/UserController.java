package com.flightbooking.controller;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.flightbooking.common.R;
import com.flightbooking.dto.LoginDTO;
import com.flightbooking.dto.RegisterDTO;
import com.flightbooking.entity.User;
import com.flightbooking.service.UserService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/**
 * 用户控制器 - 处理用户注册、登录和个人信息管理相关的 HTTP 请求
 * <p>
 * 提供用户认证和基本信息管理的 RESTful API，
 * 包括用户注册、登录获取 Token、个人信息查询与更新等功能。
 */
@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    public record ProfileUpdate(
            @Pattern(regexp = "^$|^1[3-9]\\d{9}$", message = "请输入有效的手机号") String phone,
            @Email(message = "请输入有效的邮箱地址") @Size(max = 100) String email) {}

    /**
     * 用户登录接口
     * <p>请求路径: POST /api/user/login</p>
     * <p>功能: 根据用户名和密码进行身份验证，验证通过后返回 JWT Token 和用户信息</p>
     *
     * @param dto 登录请求体，包含用户名和密码
     * @return 包含 JWT Token 和用户信息的统一响应
     */
    @PostMapping("/login")
    public R<?> login(@Valid @RequestBody LoginDTO dto) {
        return R.ok("登录成功", userService.login(dto));
    }

    /**
     * 用户注册接口
     * <p>请求路径: POST /api/user/register</p>
     * <p>功能: 创建新用户账号，对密码进行 BCrypt 加密存储</p>
     *
     * @param dto 注册请求体，包含用户名、密码、手机号等信息
     * @return 注册成功的统一响应
     */
    @PostMapping("/register")
    public R<?> register(@Valid @RequestBody RegisterDTO dto) {
        userService.register(dto);
        return R.ok("注册成功", null);
    }

    /**
     * 获取当前登录用户信息
     * <p>请求路径: GET /api/user/info</p>
     * <p>功能: 从 Spring Security 认证上下文中提取用户 ID，查询并返回用户详细信息（密码字段已脱敏）</p>
     *
     * @param authentication Spring Security 提供的当前认证信息，Principal 为用户 ID
     * @return 包含用户信息的统一响应
     */
    @GetMapping("/info")
    public R<?> getUserInfo(Authentication authentication) {
        Long userId = (Long) authentication.getPrincipal();
        return R.ok(userService.getUserInfo(userId));
    }

    /**
     * 更新用户个人信息
     * <p>请求路径: PUT /api/user/info</p>
     * <p>功能: 更新当前登录用户的手机号等个人信息</p>
     *
     * @param dto            更新请求体，包含要修改的字段
     * @param authentication 当前认证信息
     * @return 更新成功的统一响应
     */
    @PutMapping("/info")
    public R<?> updateUserInfo(@Valid @RequestBody ProfileUpdate dto, Authentication authentication) {
        Long userId = (Long) authentication.getPrincipal();
        if (dto.phone() != null || dto.email() != null) {
            boolean updated = userService.update(new LambdaUpdateWrapper<User>()
                    .eq(User::getId, userId)
                    .set(dto.phone() != null, User::getPhone, emptyToNull(dto.phone()))
                    .set(dto.email() != null, User::getEmail, emptyToNull(dto.email())));
            if (!updated) return R.fail(404, "用户不存在");
        }
        return R.ok("更新成功", null);
    }

    private static String emptyToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
