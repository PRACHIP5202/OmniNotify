package com.example.omni.service;

import lombok.Data;
import java.util.List;

@Data
public class NotificationRequest {
    private String clientRequestId;
    private String userId;
    private String message;
    private String priority;
    private List<String> channels;
}