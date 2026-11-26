package com.flightbooking.config;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Spring Security 安全配置类
 * <p>
 * 配置应用的安全策略：定义公开端点、权限控制规则、JWT 过滤器集成和密码加密器。
 * 采用无状态会话管理策略，适用于 RESTful API 的 Token 认证模式。
 */
@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;

    /**
     * 注册密码编码器 Bean
     * <p>使用 BCrypt 哈希算法对密码进行加密，保证密码存储安全</p>
     *
     * @return BCrypt 密码编码器实例
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * 配置安全过滤链
     * <p>核心安全策略配置：
     * <ul>
     *   <li>禁用 CSRF 保护（适用于前后端分离的无状态 API）</li>
     *   <li>采用 STATELESS 无状态会话管理</li>
     *   <li>将自定义 JWT 认证过滤器添加到 UsernamePasswordAuthenticationFilter 之前</li>
     *   <li>配置公开端点白名单（登录、注册、航班查询、AI 对话等）</li>
     *   <li>管理员端点需要 admin 权限</li>
     *   <li>其余所有请求都需要认证</li>
     * </ul>
     *
     * @param http Spring Security 的 HttpSecurity 配置对象
     * @return 构建好的 SecurityFilterChain
     * @throws Exception 配置过程中可能抛出的异常
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(
                    "/api/ai/**",
                    "/api/user/login",
                    "/api/user/register",
                    "/api/flights/**",
                    "/api/flight/**",
                    "/api/cities",
                    "/api/airlines",
                    "/api/refund-policy/**",
                    "/doc.html",
                    "/webjars/**",
                    "/v3/api-docs/**",
                    "/swagger-resources/**"
                ).permitAll()
                .requestMatchers("/api/admin/**").hasAuthority("admin")
                .anyRequest().authenticated()
            );
        return http.build();
    }
}
