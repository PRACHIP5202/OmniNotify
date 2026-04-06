package com.example.omni.controller;

import com.example.omni.model.Notification;
import com.example.omni.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService service;

    @PostMapping("/notify")
    public ResponseEntity<?> send(@RequestBody NotificationRequest req) {
        Notification n = service.create(req);
        return ResponseEntity.ok(Map.of("id", n.getId()));
    }

    @GetMapping("/notify/{id}/status")
    public ResponseEntity<?> status(@PathVariable UUID id) {
        Notification n = service.getById(id);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("status", n.getStatus());
        response.put("retry", n.getRetryCount());
        response.put("recipientEmail", n.getRecipientEmail());
        response.put("subject", n.getSubject());

        return ResponseEntity.ok(response);
    }

    @PostMapping("/notify/{id}/resend")
    public ResponseEntity<?> resend(@PathVariable UUID id) {
        Notification n = service.resend(id);
        return ResponseEntity.ok(Map.of(
                "id", n.getId(),
                "status", n.getStatus()
        ));
    }

    @GetMapping("/notify/{id}/history")
    public ResponseEntity<?> history(@PathVariable UUID id) {
        return ResponseEntity.ok(service.getHistory(id));
    }
}