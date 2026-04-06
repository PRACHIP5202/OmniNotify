package com.example.omni.provider;

import org.springframework.stereotype.Component;

@Component
public class EmailProvider {

    public void send(String message) {
        System.out.println("EMAIL SENT: " + message);
    }
}