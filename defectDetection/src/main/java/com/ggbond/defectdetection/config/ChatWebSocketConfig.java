package com.ggbond.defectdetection.config;

import com.ggbond.defectdetection.service.ChatWebSocketHandler;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

import jakarta.annotation.Resource;

/**
 * 协同对话 WebSocket 端点注册。
 * 前端连 ws://<后端>/ws/chat；经 vue devServer 的 /api 代理时走 /api/ws/chat，故两个路径都映射。
 */
@Slf4j
@Configuration
@EnableWebSocket
public class ChatWebSocketConfig implements WebSocketConfigurer {

    @Resource
    private ChatWebSocketHandler chatWebSocketHandler;

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(chatWebSocketHandler, "/ws/chat", "/api/ws/chat")
                .setAllowedOriginPatterns("*");
        log.info("✅ 协同对话 WebSocket 已启用：/ws/chat");
    }
}
