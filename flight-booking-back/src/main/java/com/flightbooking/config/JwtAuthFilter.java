package com.flightbooking.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.flightbooking.common.R;
import com.flightbooking.utils.JwtUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * JWT 认证过滤器
 * <p>
 * 继承 OncePerRequestFilter，确保每个请求只执行一次过滤逻辑。
 * 从请求头 Authorization 中提取 Bearer Token，验证并解析 JWT，
 * 将用户信息（ID、用户名、角色权限）写入 Spring Security 上下文，
 * 使后续的 Controller 和 Service 层能通过 Authentication 获取当前用户。
 */
@Component
@RequiredArgsConstructor
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtUtil jwtUtil;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 执行过滤逻辑的核心方法
     * <p>处理流程：
     * <ol>
     *   <li>从请求头中提取 Bearer Token</li>
     *   <li>验证 Token 有效性和完整性</li>
     *   <li>解析 JWT Claims，获取用户 ID、用户名、角色</li>
     *   <li>构建 Authentication 对象并设置到 SecurityContextHolder</li>
     * </ol>
     *
     * @param request     HTTP 请求
     * @param response    HTTP 响应
     * @param filterChain 过滤器链，处理完成后传递给下一个过滤器
     * @throws ServletException Servlet 异常
     * @throws IOException      IO 异常
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        // 步骤1：从请求头提取 Token
        String token = getTokenFromRequest(request);
        // 步骤2：Token 存在且有效时进行解析
        if (StringUtils.hasText(token) && jwtUtil.validateToken(token)) {
            try {
                // 步骤3：解析 JWT Claims
                var claims = jwtUtil.parseToken(token);
                Long userId = Long.parseLong(claims.getSubject());
                String username = claims.get("username", String.class);
                String role = claims.get("role", String.class);

                // 步骤4：构建认证对象，写入安全上下文
                var authorities = List.of(new SimpleGrantedAuthority(role));
                var authentication = new UsernamePasswordAuthenticationToken(
                        userId, username, authorities);
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } catch (Exception e) {
                // Token 解析失败时清除上下文，确保安全
                SecurityContextHolder.clearContext();
            }
        }
        // 继续过滤器链的处理
        filterChain.doFilter(request, response);
    }

    /**
     * 从 HTTP 请求头中提取 JWT Token
     * <p>标准的 Bearer Token 格式: "Authorization: Bearer <token>"</p>
     *
     * @param request HTTP 请求
     * @return 提取到的 Token 字符串；如果请求头不存在或格式不正确则返回 null
     */
    private String getTokenFromRequest(HttpServletRequest request) {
        String bearer = request.getHeader("Authorization");
        if (StringUtils.hasText(bearer) && bearer.startsWith("Bearer ")) {
            // 截去 "Bearer " 前缀（7个字符）获取纯 Token
            return bearer.substring(7);
        }
        return null;
    }
}
