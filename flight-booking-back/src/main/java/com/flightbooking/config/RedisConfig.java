package com.flightbooking.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;

/**
 * Redis 配置类
 * <p>
 * 配置 Redis 的序列化方式，使 Redis 中存储的 Key 和 Value 具有更好的可读性。
 * 提供两个 Template Bean：
 * <ul>
 *   <li>RedisTemplate&lt;String, Object&gt; - 用于存储复杂对象，支持 JSON 序列化</li>
 *   <li>StringRedisTemplate - 用于存储纯字符串数据</li>
 * </ul>
 */
@Configuration
public class RedisConfig {

    /**
     * 注册通用的 RedisTemplate Bean
     * <p>Key 使用 String 序列化器，Value 使用 JSON 序列化器，
     * 确保在 Redis 客户端中可读，同时支持任意 Java 对象的存取</p>
     *
     * @param factory Redis 连接工厂，由 Spring Boot 自动注入
     * @return 配置好的 RedisTemplate 实例
     */
    @Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory factory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(factory);
        // Key 序列化：使用字符串序列化器，在 Redis 中显示为可读文本
        template.setKeySerializer(new StringRedisSerializer());
        // Value 序列化：使用 JSON 序列化器，将 Java 对象转为 JSON 存储
        template.setValueSerializer(new GenericJackson2JsonRedisSerializer());
        // Hash Key 序列化
        template.setHashKeySerializer(new StringRedisSerializer());
        // Hash Value 序列化
        template.setHashValueSerializer(new GenericJackson2JsonRedisSerializer());
        return template;
    }

    /**
     * 注册 StringRedisTemplate Bean
     * <p>专门用于操作字符串类型的 Redis 数据，如分布式锁、计数器等</p>
     *
     * @param factory Redis 连接工厂
     * @return StringRedisTemplate 实例
     */
    @Bean
    public StringRedisTemplate stringRedisTemplate(RedisConnectionFactory factory) {
        return new StringRedisTemplate(factory);
    }
}
