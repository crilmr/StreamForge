package com.streamforge.backend.services;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class TokenEncryptionTest implements CommandLineRunner {

    private final TokenEncryptionService encryptionService;

    public TokenEncryptionTest(TokenEncryptionService encryptionService) {
        this.encryptionService = encryptionService;
    }

    @Override
    public void run(String... args) {

        String originalToken = "StreamForge-Test-Token-123";

        String encryptedToken = encryptionService.encrypt(originalToken);

        String decryptedToken = encryptionService.decrypt(encryptedToken);

        boolean successful = originalToken.equals(decryptedToken);

        System.out.println("================================");
        System.out.println("STREAMFORGE ENCRYPTION TEST");
        System.out.println("Encryption successful: " + !encryptedToken.equals(originalToken));
        System.out.println("Decryption successful: " + successful);
        System.out.println("================================");

        if (!successful) {
            throw new IllegalStateException("Encryption test failed!");
        }
    }
}

