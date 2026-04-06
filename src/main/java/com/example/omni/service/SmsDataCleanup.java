package com.example.omni.service;

import com.example.omni.model.DeliveryLog;
import com.example.omni.repository.DeliveryLogRepository;
import com.example.omni.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class SmsDataCleanup implements ApplicationRunner {

    private final DeliveryLogRepository deliveryLogRepository;
    private final NotificationRepository notificationRepository;
    private final StringRedisTemplate redis;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        clearSmsRows();
        clearSmsRedisQueues();
    }

    private void clearSmsRows() {
        Set<UUID> notificationIds = deliveryLogRepository.findAllByChannelIgnoreCase("sms")
                .stream()
                .map(DeliveryLog::getNotificationId)
                .filter(id -> id != null)
                .collect(Collectors.toSet());

        deliveryLogRepository.deleteByChannelIgnoreCase("sms");

        if (!notificationIds.isEmpty()) {
            notificationRepository.deleteAllByIdIn(notificationIds);
        }
    }

    private void clearSmsRedisQueues() {
        try {
            Set<String> smsKeys = redis.keys("sms:*");
            if (smsKeys != null && !smsKeys.isEmpty()) {
                redis.delete(smsKeys);
            }
        } catch (Exception e) {
            // Avoid failing app startup when Redis is still warming up.
            System.err.println("Skipping SMS Redis cleanup: " + e.getMessage());
        }
    }
}