package com.example.omni.worker;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.example.omni.model.DeliveryLog;
import com.example.omni.model.MailAudit;
import com.example.omni.model.Notification;
import com.example.omni.model.NotificationStatus;
import com.example.omni.provider.EmailProvider;
import com.example.omni.repository.DeliveryLogRepository;
import com.example.omni.repository.MailAuditRepository;
import com.example.omni.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
public class EmailWorker {

    private final StringRedisTemplate redis;
    private final EmailProvider provider;
    private final NotificationRepository repo;
    private final DeliveryLogRepository deliveryLogRepo;
    private final MailAuditRepository mailAuditRepo;
    private final ObjectMapper mapper;

    @Async
    @Scheduled(fixedDelay = 200)
    public void process() {
        String job = getJob();
        if (job == null) return;

        Notification n = null;
        try {
            n = mapper.readValue(job, Notification.class);

            n.setStatus(NotificationStatus.PROCESSING);
            repo.save(n);

            rateLimit();
            provider.send(n.getRecipientEmail(), n.getSubject(), n.getMessage());

            n.setStatus(NotificationStatus.DELIVERED);
            repo.save(n);

            saveOutgoingAudit(n, "SENT", null);

            deliveryLogRepo.save(
                    DeliveryLog.builder()
                            .notificationId(n.getId())
                            .channel("email")
                            .status("SUCCESS")
                            .timestamp(LocalDateTime.now())
                            .build()
            );

            redis.opsForList().remove("email:processing", 1, job);
        } catch (Exception e) {
            handleFailure(job, n, e);
        }
    }

    private String getJob() {
        String[] priorities = {"high", "normal", "low"};
        for (String p : priorities) {
            String job = redis.opsForList()
                    .rightPopAndLeftPush("email:queue:" + p, "email:processing");
            if (job != null) return job;
        }
        return null;
    }

    private void handleFailure(String job, Notification n, Exception e) {
        try {
            if (n == null) {
                n = mapper.readValue(job, Notification.class);
            }

            int retry = n.getRetryCount();
            if (retry < 3) {
                n.setRetryCount(retry + 1);
                repo.save(n);
                long delay = (long) Math.pow(2, retry) * 1000;
                Thread.sleep(delay);

                redis.opsForList().leftPush(
                        "email:queue:normal",
                        mapper.writeValueAsString(n)
                );
            } else {
                n.setStatus(NotificationStatus.FAILED);
                repo.save(n);
            }

            saveOutgoingAudit(n, retry < 3 ? "RETRY_FAILED" : "FAILED", e.getMessage());

            deliveryLogRepo.save(
                    DeliveryLog.builder()
                            .notificationId(n.getId())
                            .channel("email")
                            .status("FAILED")
                            .errorMessage(e.getMessage())
                            .timestamp(LocalDateTime.now())
                            .build()
            );

            redis.opsForList().remove("email:processing", 1, job);
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    private void rateLimit() {
        try {
            Thread.sleep(100);
        } catch (Exception ignored) {
        }
    }

    private void saveOutgoingAudit(Notification n, String status, String errorMessage) {
        mailAuditRepo.save(
                MailAudit.builder()
                        .notificationId(n.getId())
                        .direction("OUTGOING")
                        .recipientEmail(n.getRecipientEmail())
                        .subject(n.getSubject())
                        .body(n.getMessage())
                        .status(status)
                        .errorMessage(errorMessage)
                        .timestamp(LocalDateTime.now())
                        .build()
        );
    }
}