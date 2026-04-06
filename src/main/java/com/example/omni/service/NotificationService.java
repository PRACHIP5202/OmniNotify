package com.example.omni.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.example.omni.model.*;
import com.example.omni.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository repo;
    private final StringRedisTemplate redis;
    private final ObjectMapper mapper = new ObjectMapper();

    public Notification create(NotificationRequest req) {

        Notification n = Notification.builder()
                .clientRequestId(req.getClientRequestId())
                .userId(req.getUserId())
                .message(req.getMessage())
                .priority(req.getPriority())
                .status(NotificationStatus.PENDING)
                .createdAt(LocalDateTime.now())
                .build();

        repo.save(n);

        for (String channel : req.getChannels()) {
            pushToQueue(channel, req.getPriority(), n);
        }

        return n;
    }

    private void pushToQueue(String channel, String priority, Notification n) {
        try {
            String key = channel + ":queue:" + priority;
            redis.opsForList().leftPush(key, mapper.writeValueAsString(n));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}