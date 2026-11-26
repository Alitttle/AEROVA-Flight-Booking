package com.flightbooking.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.flightbooking.entity.User;
import com.flightbooking.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * 数据初始化器 - 在应用启动时确保必要的基础数据存在
 * <p>
 * 实现 CommandLineRunner 接口，在 Spring Boot 应用启动后、开始接收请求之前执行。
 * 主要功能：检查并创建默认管理员账号，确保系统首次启动后能正常登录后台。
 */
@Slf4j
@Component
@Profile("!demo")
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    /**
     * 应用启动后执行的数据初始化逻辑
     * <p>检查 admin 管理员账号是否存在，若不存在则创建默认管理员：
     * <ul>
     *   <li>用户名：admin</li>
     *   <li>密码：admin123（经 BCrypt 加密存储）</li>
     *   <li>角色：admin</li>
     *   <li>状态：active</li>
     * </ul>
     *
     * @param args 命令行参数（未使用）
     */
    @Override
    public void run(String... args) {
        // 查询 admin 用户是否已存在
        Long count = userMapper.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, "admin"));
        if (count == 0) {
            // 创建默认管理员账号
            User admin = new User();
            admin.setUsername("admin");
            admin.setPassword(passwordEncoder.encode("admin123"));
            admin.setPhone("13800000000");
            admin.setRole("admin");
            admin.setStatus("active");
            userMapper.insert(admin);
            log.info("管理员账号已创建：admin / admin123");
        }
    }
}
