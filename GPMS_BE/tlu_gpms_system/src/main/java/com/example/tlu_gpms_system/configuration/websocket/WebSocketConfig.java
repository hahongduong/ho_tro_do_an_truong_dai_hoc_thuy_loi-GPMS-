package com.example.tlu_gpms_system.configuration.websocket;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * WebSocket + STOMP cho bảng điểm bảo vệ realtime (Bước 14 – Pha 1c). SSE vẫn dùng cho thông báo.
 * - Endpoint handshake: /ws (không SockJS). Xác thực JWT ở frame CONNECT, kiểm tra quyền ở frame SUBSCRIBE
 *   trong WebSocketAuthChannelInterceptor.
 * - Simple in-memory broker (/topic, /queue), kênh riêng theo user qua tiền tố /user.
 *   Chỉ đúng khi BE chạy 1 instance; scale nhiều instance cần chuyển sang broker relay (RabbitMQ / Redis).
 */
@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    // Cùng danh sách origin với CORS trong SecurityConfiguration (app.allowed-origins)
    @Value("${app.allowed-origins:http://localhost:5173,http://localhost:5174}")
    private String[] allowedOrigins;

    private final WebSocketAuthChannelInterceptor authChannelInterceptor;

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns(allowedOrigins)
                .addInterceptors(new AccessTokenHandshakeInterceptor());
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic", "/queue");
        registry.setApplicationDestinationPrefixes("/app");
        registry.setUserDestinationPrefix("/user");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(authChannelInterceptor);
    }
}
