package com.example.omni.repository;

import com.example.omni.model.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.Collection;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {
    Optional<Notification> findByClientRequestId(String clientRequestId);
    void deleteAllByIdIn(Collection<UUID> ids);
}