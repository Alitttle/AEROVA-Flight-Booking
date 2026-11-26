package com.flightbooking.service;

import java.util.Map;

/**
 * AI 助手服务接口
 * <p>
 * 提供基于 DeepSeek 大模型的智能航班查询对话功能。
 * 支持自然语言输入解析、航班推荐、天气查询和多轮对话上下文记忆。
 */
public interface AiService {

    /**
     * AI 对话处理
     * <p>根据用户的自然语言消息智能识别意图：
     * <ul>
     *   <li>航班查询：解析出发地、目的地、日期、偏好，返回推荐航班</li>
     *   <li>天气查询：解析城市和日期，返回天气信息</li>
     *   <li>闲聊对话：返回友好互动回复</li>
     * </ul>
     * 支持多轮对话，通过 Redis 缓存维护每个用户的上下文状态
     *
     * @param userId      用户标识（登录用户为 ID，匿名用户为 "anonymous"）
     * @param userMessage 用户输入的自然语言消息
     * @return 包含 reply（AI 回复文本）、flights（推荐航班列表）、parsed（解析结果）的 Map
     */
    Map<String, Object> chat(String userId, String userMessage);
}
