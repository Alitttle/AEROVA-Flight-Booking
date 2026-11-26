package com.flightbooking.controller;

import com.flightbooking.common.R;
import com.flightbooking.service.AiService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * AI 助手控制器 - 处理 AI 对话聊天的 HTTP 请求
 * <p>
 * 提供智能航班查询助手功能，用户可通过自然语言查询航班和天气信息，
 * 支持匿名用户和登录用户两种访问方式。
 */
@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiController {

    private final AiService aiService;

    /**
     * AI 对话接口
     * <p>请求路径: POST /api/ai/chat</p>
     * <p>功能: 接收用户自然语言消息，调用 DeepSeek AI 进行意图解析，
     * 返回航班推荐结果或天气查询结果，并支持多轮对话上下文记忆</p>
     * <p>支持的操作: 航班查询（如"北京飞上海"）、天气查询（如"北京今天天气"）、闲聊对话</p>
     *
     * @param body 包含 message 字段的请求体，message 为用户输入的自然语言
     * @return 包含 AI 回复、航班列表、解析结果等信息的统一响应
     */
    @PostMapping("/chat")
    public R<?> chat(@RequestBody Map<String, String> body) {
        String message = body.getOrDefault("message", "");
        if (message.isBlank()) return R.fail("请输入您的问题");

        // 获取当前用户身份：优先从认证上下文获取，未登录则为"anonymous"
        String userId = "anonymous";
        try {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getPrincipal() != null && !"anonymousUser".equals(auth.getPrincipal())) {
                userId = String.valueOf(auth.getPrincipal());
            }
        } catch (Exception ignored) {}

        return R.ok(aiService.chat(userId, message));
    }
}
