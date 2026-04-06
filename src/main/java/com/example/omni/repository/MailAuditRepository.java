package com.example.omni.repository;

import com.example.omni.model.MailAudit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface MailAuditRepository extends JpaRepository<MailAudit, UUID> {
    List<MailAudit> findAllByNotificationIdOrderByTimestampAsc(UUID notificationId);
    long countByNotificationIdAndDirectionIgnoreCaseAndStatusIgnoreCase(UUID notificationId, String direction, String status);
}