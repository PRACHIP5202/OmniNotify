package com.example.omni.controller;

import com.example.omni.model.Notification;
import com.example.omni.repository.NotificationRepository;
import com.example.omni.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService service;
    private final NotificationRepository repo;

    @PostMapping("/notify")
    public ResponseEntity<?> send(@RequestBody NotificationRequest req) {

        Optional<Notification> existing =
                repo.findByClientRequestId(req.getClientRequestId());

        if (existing.isPresent()) {
            return ResponseEntity.ok(Map.of("id", existing.get().getId()));
        }

        Notification n = service.create(req);

        return ResponseEntity.ok(Map.of("id", n.getId()));
    }

    @GetMapping("/notify/{id}/status")
    public ResponseEntity<?> status(@PathVariable UUID id) {
        Notification n = repo.findById(id).orElseThrow();

        return ResponseEntity.ok(Map.of(
                "status", n.getStatus(),
                "retry", n.getRetryCount()
        ));
    }
}