package com.example.tlu_gpms_system.configuration.websocket;

import com.example.tlu_gpms_system.configuration.security.CustomJwtDecoder;
import com.example.tlu_gpms_system.features.defense.enums.ScoreBoardAccess;
import com.example.tlu_gpms_system.features.defense.service.DefenseScoreBoardService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.stereotype.Component;

import java.security.Principal;
import java.util.Map;
import java.util.UUID;

/**
 * Bảo vệ kênh WebSocket bảng điểm bảo vệ (Bước 14 – Pha 1c):
 * - CONNECT: đọc JWT từ header "Authorization: Bearer ..." hoặc cookie access_token lúc handshake, decode bằng
 *   CustomJwtDecoder (có kiểm tra blacklist). Principal = account.id (subject). Token sai / hết hạn -> từ chối.
 * - SUBSCRIBE: chỉ cho /topic/defense-score/{id} (thành viên Hội đồng, TBM đúng ngành, ADMIN)
 *   và /user/queue/defense-score/{id} (chỉ người được xem đầy đủ). Quyền kiểm tra động qua DefenseScoreBoardService.
 * - SEND: không cho phép (client chỉ nhận cập nhật, nhập điểm vẫn đi qua REST).
 * Không ghi log token / dữ liệu cá nhân.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WebSocketAuthChannelInterceptor implements ChannelInterceptor {

    private static final String TOPIC_PREFIX = "/topic/defense-score/";
    private static final String USER_QUEUE_PREFIX = "/user/queue/defense-score/";
    private static final String BEARER = "Bearer ";

    private final CustomJwtDecoder jwtDecoder;
    private final JwtAuthenticationConverter jwtAuthenticationConverter;
    // Lazy: tránh vòng phụ thuộc với SimpMessagingTemplate do cấu hình broker tạo ra
    private final ObjectProvider<DefenseScoreBoardService> scoreBoardService;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) {
            return message;
        }
        StompCommand command = accessor.getCommand();
        if (command == StompCommand.CONNECT) {
            accessor.setUser(authenticate(accessor));
        } else if (command == StompCommand.SUBSCRIBE) {
            authorizeSubscribe(accessor);
        } else if (command == StompCommand.SEND) {
            throw new MessageDeliveryException("Không hỗ trợ gửi dữ liệu qua WebSocket");
        }
        return message;
    }

    private Authentication authenticate(StompHeaderAccessor accessor) {
        String token = null;
        String header = accessor.getFirstNativeHeader("Authorization");
        if (header != null && header.startsWith(BEARER)) {
            token = header.substring(BEARER.length());
        }
        Map<String, Object> attributes = accessor.getSessionAttributes();
        if (token == null && attributes != null) {
            Object cookieToken = attributes.get(AccessTokenHandshakeInterceptor.ACCESS_TOKEN_ATTRIBUTE);
            token = cookieToken instanceof String s ? s : null;
        }
        if (token == null || token.isBlank()) {
            throw new MessageDeliveryException("Chưa đăng nhập");
        }
        try {
            Jwt jwt = jwtDecoder.decode(token);
            AbstractAuthenticationToken authentication = jwtAuthenticationConverter.convert(jwt);
            if (authentication == null) {
                throw new MessageDeliveryException("Token không hợp lệ");
            }
            return authentication;
        } catch (JwtException ex) {
            throw new MessageDeliveryException("Token không hợp lệ hoặc đã hết hạn");
        }
    }

    private void authorizeSubscribe(StompHeaderAccessor accessor) {
        Principal user = accessor.getUser();
        if (!(user instanceof Authentication authentication)) {
            throw new MessageDeliveryException("Chưa đăng nhập");
        }
        String destination = accessor.getDestination() != null ? accessor.getDestination() : "";
        boolean fullChannel;
        String idText;
        if (destination.startsWith(TOPIC_PREFIX)) {
            fullChannel = false;
            idText = destination.substring(TOPIC_PREFIX.length());
        } else if (destination.startsWith(USER_QUEUE_PREFIX)) {
            fullChannel = true;
            idText = destination.substring(USER_QUEUE_PREFIX.length());
        } else {
            throw new MessageDeliveryException("Kênh không được phép đăng ký");
        }

        UUID assignmentPublicId;
        try {
            assignmentPublicId = UUID.fromString(idText);
        } catch (IllegalArgumentException ex) {
            throw new MessageDeliveryException("Kênh không hợp lệ");
        }

        // Đặt tạm SecurityContext để dùng lại @PreAuthorize, AuthenticationService, MajorScopeResolver như REST
        SecurityContextHolder.getContext().setAuthentication(authentication);
        try {
            ScoreBoardAccess access = scoreBoardService.getObject().resolveAccess(assignmentPublicId);
            if (fullChannel && access != ScoreBoardAccess.FULL) {
                throw new MessageDeliveryException("Không có quyền xem đầy đủ bảng điểm");
            }
        } catch (MessageDeliveryException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            log.debug("Từ chối SUBSCRIBE bảng điểm bảo vệ {}: {}", assignmentPublicId, ex.getMessage());
            throw new MessageDeliveryException("Không có quyền xem bảng điểm bảo vệ");
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
