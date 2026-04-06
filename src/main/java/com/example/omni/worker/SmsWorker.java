package com.example.omni.worker;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.example.omni.model.*;
import com.example.omni.provider.SmsProvider;
import com.example.omni.provider.EmailProvider;
import com.example.omni.repository.NotificationRepository;
import com.example.omni.repository.DeliveryLogRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.*;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
public class SmsWorker {

    private final StringRedisTemplate redis;
    private final SmsProvider provider;
    private final NotificationRepository repo;
    private final DeliveryLogRepository deliveryLogRepo;

    @Autowired
    private EmailProvider emailProvider;

    private final ObjectMapper mapper = new ObjectMapper();

    @Async
    @Scheduled(fixedDelay = 200)
    public void process() {

        String job = getJob();

        if (job == null) return;

        try {
            Notification n = mapper.readValue(job, Notification.class);

            // 🔹 mark processing
            n.setStatus(NotificationStatus.PROCESSING);
            repo.save(n);

            rateLimit();

            // 🔹 send SMS
            provider.send(n.getMessage());

            // 🔹 success
            n.setStatus(NotificationStatus.DELIVERED);
            repo.save(n);

            // 🔹 log success
            deliveryLogRepo.save(
                    DeliveryLog.builder()
                            .notificationId(n.getId())
                            .channel("sms")
                            .status("SUCCESS")
                            .timestamp(LocalDateTime.now())
                            .build()
            );

            // 🔹 remove from processing queue
            redis.opsForList().remove("sms:processing", 1, job);

        } catch (Exception e) {
            handleFailure(job, e);
        }
    }

    // 🔥 SAFE QUEUE
    private String getJob() {
        String[] priorities = {"high", "normal", "low"};

        for (String p : priorities) {
            String job = redis.opsForList()
                    .rightPopAndLeftPush("sms:queue:" + p, "sms:processing");

            if (job != null) return job;
        }
        return null;
    }

    // 🔥 FAILURE HANDLER (ALL RETRY LOGIC HERE)
    private void handleFailure(String job, Exception e) {
        try {
            Notification n = mapper.readValue(job, Notification.class);

            int retry = n.getRetryCount();

            // 🔁 RETRY LOGIC
            if (retry < 3) {

                n.setRetryCount(retry + 1);

                long delay = (long) Math.pow(2, retry) * 1000;
                Thread.sleep(delay);

                redis.opsForList().leftPush(
                        "sms:queue:normal",
                        mapper.writeValueAsString(n)
                );

            } else {
                // 🔻 FINAL FAILURE → FALLBACK
                fallbackToEmail(n);
            }

            // 🔹 log failure
            deliveryLogRepo.save(
                    DeliveryLog.builder()
                            .notificationId(n.getId())
                            .channel("sms")
                            .status("FAILED")
                            .errorMessage(e.getMessage())
                            .timestamp(LocalDateTime.now())
                            .build()
            );

            // 🔹 remove from processing queue
            redis.opsForList().remove("sms:processing", 1, job);

        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    // 🔥 FALLBACK
    private void fallbackToEmail(Notification n) {
        try {
            emailProvider.send(n.getMessage());
            n.setStatus(NotificationStatus.DELIVERED);
        } catch (Exception e) {
            n.setStatus(NotificationStatus.FAILED);
        }
        repo.save(n);
    }

    // 🔥 RATE LIMIT
    private void rateLimit() {
        try {
            Thread.sleep(100);
        } catch (Exception ignored) {}
    }
}