package com.example.omni.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DeliveryLog {

    @Id
    @GeneratedValue
    private UUID id;

    private UUID notificationId;
    private String channel;
    private String status;
    private String errorMessage;

    private LocalDateTime timestamp;
}