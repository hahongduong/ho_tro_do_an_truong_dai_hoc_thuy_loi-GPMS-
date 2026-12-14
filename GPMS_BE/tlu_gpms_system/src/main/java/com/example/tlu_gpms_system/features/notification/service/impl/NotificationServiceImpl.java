package com.example.tlu_gpms_system.features.notification.service.impl;

import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionSynchronization;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.notification.dto.response.NotificationResponse;
import com.example.tlu_gpms_system.features.notification.entity.Notification;
import com.example.tlu_gpms_system.features.notification.mapper.NotificationMapping;
import com.example.tlu_gpms_system.features.notification.repository.NotificationRepository;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    private final Map<Long, List<SseEmitter>> emitterMap = new ConcurrentHashMap<>();
    private final NotificationRepository notificationRepository;
    private final AuthenticationService authenticationService;
    private final NotificationMapping notificationMapping;

    // Lấy các kết nối mà User chưa đọc
    @Override
    @Transactional(readOnly = true)
    public List<NotificationResponse> getNotification(Boolean isRead) {
        Account account = authenticationService.getAccountInfo();
        List<Notification> notification = notificationRepository.findNotifications(account.getId(), isRead);
        return notificationMapping.toNotiListResponse(notification);
    }

    @Override
    public SseEmitter getConnection() {
        // Thông tin kết nối user
        Account account = authenticationService.getAccountInfo();

        SseEmitter emitter = new SseEmitter(30 * 60 * 1000L);
        emitterMap.computeIfAbsent(account.getId(), k -> new CopyOnWriteArrayList<>()).add(emitter);

        Runnable cleanup = () -> {
            List<SseEmitter> list = emitterMap.get(account.getId());
            if (list != null) {
                list.remove(emitter);
                if (list.isEmpty()) {
                    emitterMap.remove(account.getId());
                }
            }
        };
        // Dọn dẹp SseEmitter khi client ngắt / timeout / lỗi
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(e -> cleanup.run());
        try {
            emitter.send(SseEmitter.event().name("connected")
                    .data("to client " + account.getId()));
        } catch (IOException e) {
            cleanup.run();
        }
        return emitter;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void pushNotification(String message, Account recipient) {
        // Người nhận: recipient
        Notification notification = new Notification();
        notification.setContent(message);
        notification.setCreatedAt(LocalDateTime.now());
        notification.setAccount(recipient);
        notification.setRead(false);
        notificationRepository.save(notification);
        // KIỂM TRA account ONLINE ĐỂ ĐẨY QUA SSE
        List<SseEmitter> online = emitterMap.get(recipient.getId());
        if (online != null && !online.isEmpty()) {
            // Chuyển sang DTO ngay khi còn trong transaction; việc gửi thì đợi commit
            NotificationResponse response = notificationMapping.toNotiResponse(notification);
            Long recipientId = recipient.getId();
            Long notificationId = notification.getId();
            runAfterCommit(() -> sendToOnlineClients(recipientId, notificationId, response));
        }
    }

    // Đang trong transaction thì chỉ gửi sau khi commit: rollback không để lại thông báo "ma" trên màn hình người nhận
    private void runAfterCommit(Runnable task) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            task.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                task.run();
            }
        });
    }

    // Lỗi gửi SSE không được lan ra ngoài: thông báo đã lưu DB, người nhận vẫn thấy khi tải lại danh sách
    private void sendToOnlineClients(Long recipientId, Long notificationId, NotificationResponse response) {
        List<SseEmitter> emitters = emitterMap.get(recipientId);
        if (emitters == null) {
            return;
        }
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event()
                        .id(String.valueOf(notificationId))
                        .name("notification")
                        .data(response));
            } catch (IOException | RuntimeException e) {
                // RuntimeException: emitter đã đóng / hết hạn (IllegalStateException)
                emitters.remove(emitter);
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void readNotification() {
        Account account = authenticationService.getAccountInfo();
        // Update toàn bộ thông báo chưa đọc theo AccountId
        notificationRepository.updateNotification(account.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteAllOfAccount(Long accountId) {
        notificationRepository.deleteAllByAccountId(accountId);
    }

    @Scheduled(fixedRate = 20_000)
    public void heartbeat() {
        emitterMap.values().forEach(
                list -> list.forEach(em -> {
                    try {
                        em.send(SseEmitter.event().comment("ping"));
                    } catch (IOException | RuntimeException e) {
                        list.remove(em);
                    }
                }));
    }
}
