package com.flightbooking.utils;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;

/**
 * JWT（JSON Web Token）工具类。
 * 提供令牌的生成、解析和验证功能，用于实现无状态的用户认证。
 *
 * <p>JWT 令牌包含三部分：Header（算法信息）、Payload（用户数据）、Signature（签名）。
 * 本工具类基于 JJWT 库实现，使用 HMAC-SHA 算法进行签名。
 *
 * <p>令牌中存储的关键信息（Claims）：
 * <ul>
 *   <li>subject：用户 ID</li>
 *   <li>username：用户名</li>
 *   <li>role：用户角色（USER/ADMIN）</li>
 *   <li>issuedAt：签发时间</li>
 *   <li>expiration：过期时间</li>
 * </ul>
 *
 * @author flightbooking
 */
@Component
public class JwtUtil {

    /**
     * JWT 签名密钥，从配置文件（application.yml）的 jwt.secret 属性注入。
     * 密钥需要足够长度（HMAC-SHA256 至少 256 位）以保证安全性，
     * 生产环境中应使用独立的安全配置管理密钥。
     */
    @Value("${jwt.secret}")
    private String secret;

    /**
     * JWT 令牌过期时间（毫秒），从配置文件的 jwt.expiration 属性注入。
     * 如 86400000 表示 24 小时
     */
    @Value("${jwt.expiration}")
    private long expiration;

    /**
     * 获取 HMAC-SHA 签名密钥。
     * 将配置中的字符串密钥转换为 JJWT 库所需的 SecretKey 对象。
     *
     * @return 用于签名的 SecretKey 实例
     */
    private SecretKey getKey() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 生成 JWT 令牌。
     * 令牌包含用户 ID（作为 subject）、用户名、角色等声明信息，
     * 以及签发时间和过期时间。
     *
     * @param userId   用户唯一标识
     * @param username 用户登录名
     * @param role     用户角色（USER 或 ADMIN）
     * @return 生成的 JWT 令牌字符串
     */
    public String generateToken(Long userId, String username, String role) {
        return Jwts.builder()
                // 设置令牌主题为 userId
                .subject(userId.toString())
                // 添加自定义声明信息
                .claims(Map.of("username", username, "role", role))
                // 设置签发时间为当前时间
                .issuedAt(new Date())
                // 设置过期时间 = 当前时间 + 配置的过期时长
                .expiration(new Date(System.currentTimeMillis() + expiration))
                // 使用密钥进行签名
                .signWith(getKey())
                // 生成紧凑的 JWT 字符串
                .compact();
    }

    /**
     * 解析 JWT 令牌，提取其中的声明信息（Claims）。
     * 解析过程中会自动验证签名的合法性和令牌是否过期。
     *
     * @param token JWT 令牌字符串
     * @return 包含令牌中所有声明信息的 Claims 对象
     * @throws JwtException 如果令牌签名无效、已过期或格式不正确
     */
    public Claims parseToken(String token) {
        return Jwts.parser()
                // 设置验证签名的密钥
                .verifyWith(getKey())
                .build()
                // 解析并验证签名
                .parseSignedClaims(token)
                // 返回令牌中的声明信息
                .getPayload();
    }

    /**
     * 验证 JWT 令牌是否有效。
     * 尝试解析令牌，如果解析过程不抛出 JwtException 异常则表示有效。
     *
     * @param token JWT 令牌字符串
     * @return true 表示令牌有效（签名正确且未过期），false 表示无效
     */
    public boolean validateToken(String token) {
        try {
            parseToken(token);
            return true;
        } catch (JwtException e) {
            // 令牌无效：可能的原因包括签名不匹配、令牌过期、格式错误等
            return false;
        }
    }

    /**
     * 从 JWT 令牌中提取用户 ID。
     * 令牌的 subject 字段存储了 userId 的字符串表示。
     *
     * @param token JWT 令牌字符串
     * @return 用户 ID
     * @throws NumberFormatException 如果 subject 不是有效的数字格式
     * @throws JwtException          如果令牌无效
     */
    public Long getUserId(String token) {
        // 解析令牌获取 subject（即 userId），转换为 Long 类型
        return Long.parseLong(parseToken(token).getSubject());
    }
}
