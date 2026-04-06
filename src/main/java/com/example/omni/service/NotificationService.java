package com.example.omni.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.example.omni.model.MailAudit;
import com.example.omni.model.Notification;
import com.example.omni.model.NotificationStatus;
import com.example.omni.repository.MailAuditRepository;
import com.example.omni.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository repo;
    private final MailAuditRepository mailAuditRepo;
    private final StringRedisTemplate redis;
    private final ObjectMapper mapper;

    public Notification create(NotificationRequest req) {
        validateRequest(req);

        String normalizedPriority = normalizePriority(req.getPriority());
        String normalizedRecipient = req.getRecipientEmail().trim().toLowerCase(Locale.ROOT);

        Notification existing = repo.findByClientRequestId(req.getClientRequestId()).orElse(null);
        if (existing != null) {
            existing.setRecipientEmail(normalizedRecipient);
            existing.setSubject(req.getSubject());
            existing.setMessage(req.getMessage());
            existing.setPriority(normalizedPriority);
            existing.setRetryCount(0);
            existing.setStatus(NotificationStatus.PENDING);
            repo.save(existing);

            saveIncomingAudit(existing, "DUPLICATE_REQUEST_REQUEUED", null);
            pushToEmailQueue(existing.getPriority(), existing);
            return existing;
        }

        Notification n = Notification.builder()
                .clientRequestId(req.getClientRequestId())
                .userId(req.getUserId())
                .recipientEmail(normalizedRecipient)
                .subject(req.getSubject())
                .message(req.getMessage())
                .priority(normalizedPriority)
                .status(NotificationStatus.PENDING)
                .createdAt(LocalDateTime.now())
                .build();

        repo.save(n);
        saveIncomingAudit(n, "RECEIVED", null);
        pushToEmailQueue(n.getPriority(), n);

        return n;
    }

    public Notification resend(UUID id) {
        Notification n = repo.findById(id).orElseThrow();

        n.setRetryCount(0);
        n.setStatus(NotificationStatus.PENDING);
        repo.save(n);

        saveIncomingAudit(n, "RESEND_REQUESTED", null);
        pushToEmailQueue(n.getPriority(), n);

        return n;
    }

    public Notification getById(UUID id) {
        return repo.findById(id).orElseThrow();
    }

    public Map<String, Object> getHistory(UUID id) {
        Notification n = getById(id);
        List<MailAudit> events = mailAuditRepo.findAllByNotificationIdOrderByTimestampAsc(id);
        long sentCount = mailAuditRepo
                .countByNotificationIdAndDirectionIgnoreCaseAndStatusIgnoreCase(id, "OUTGOING", "SENT");

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", n.getId());
        response.put("status", n.getStatus());
        response.put("retry", n.getRetryCount());
        response.put("recipientEmail", n.getRecipientEmail());
        response.put("subject", n.getSubject());
        response.put("sentCount", sentCount);
        response.put("history", events);

        return response;
    }

    private void validateRequest(NotificationRequest req) {
        if (isBlank(req.getClientRequestId())) {
            throw new RuntimeException("clientRequestId is required");
        }
        if (isBlank(req.getRecipientEmail())) {
            throw new RuntimeException("recipientEmail is required");
        }
        if (isBlank(req.getMessage())) {
            throw new RuntimeException("message is required");
        }
    }

    private String normalizePriority(String priority) {
        if (priority == null || priority.isBlank()) {
            return "normal";
        }
        String normalized = priority.trim().toLowerCase(Locale.ROOT);
        if (normalized.equals("high") || normalized.equals("normal") || normalized.equals("low")) {
            return normalized;
        }
        return "normal";
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private void saveIncomingAudit(Notification n, String status, String errorMessage) {
        mailAuditRepo.save(
                MailAudit.builder()
                        .notificationId(n.getId())
                        .direction("INCOMING")
                        .recipientEmail(n.getRecipientEmail())
                        .subject(n.getSubject())
                        .body(n.getMessage())
                        .status(status)
                        .errorMessage(errorMessage)
                        .timestamp(LocalDateTime.now())
                        .build()
        );
    }

    private void pushToEmailQueue(String priority, Notification n) {
        try {
            String key = "email:queue:" + priority;
            String payload = mapper.writeValueAsString(n);
            redis.opsForList().leftPush(key, payload);
        } catch (Exception e) {
            e.printStackTrace();
            throw new RuntimeException("Failed to push to Redis");
        }
    }
}