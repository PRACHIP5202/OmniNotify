package com.example.omni.model;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MailAudit {

    @Id
    @GeneratedValue
    private UUID id;

    private UUID notificationId;
    private String direction; // INCOMING or OUTGOING
    private String recipientEmail;
    private String subject;
    private String body;
    private String status;
    private String errorMessage;
    private LocalDateTime timestamp;
}