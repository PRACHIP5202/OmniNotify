package com.example.omni.service;

import lombok.Data;

@Data
public class NotificationRequest {
    private String clientRequestId;
    private String userId;
    private String recipientEmail;
    private String subject;
    private String message;
    private String priority;
}