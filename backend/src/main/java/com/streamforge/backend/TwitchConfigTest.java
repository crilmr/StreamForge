package com.streamforge.backend;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class TwitchConfigTest implements CommandLineRunner {

    @Value("${twitch.client-id}")
    private String clientId;

    @Value("${twitch.client-secret}")
    private String clientSecret;

    @Override
    public void run(String... args) {
        System.out.println("================================");
        System.out.println("STREAMFORGE TWITCH CONFIG CHECK");
        System.out.println("Client ID loaded: " + !clientId.isBlank());
        System.out.println("Client Secret loaded: " + !clientSecret.isBlank());
        System.out.println("================================");
    }
}
