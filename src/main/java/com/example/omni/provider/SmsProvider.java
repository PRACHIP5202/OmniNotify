package com.example.omni.provider;

import org.springframework.stereotype.Component;

@Component
public class SmsProvider {

    public void send(String message) {
        System.out.println("SMS SENT: " + message);

        if (Math.random() < 0.3) {
            throw new RuntimeException("Random failure");
        }
    }
}