package com.flagforge.common.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;

public final class ApiKeyGenerator {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final String BASE62 = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";

    private ApiKeyGenerator() {
    }

    public record GeneratedApiKey(String plaintextKey, String prefix, String sha256Hash) {}

    public static GeneratedApiKey generate(String envKey) {
        // 32 random characters (~190 bits entropy) from SecureRandom
        StringBuilder sb = new StringBuilder(32);
        for (int i = 0; i < 32; i++) {
            sb.append(BASE62.charAt(SECURE_RANDOM.nextInt(BASE62.length())));
        }
        String randomPart = sb.toString();

        // format: ff_<envKey>_<random>
        String sanitizedEnv = envKey.toLowerCase().replaceAll("[^a-z0-9]", "");
        String plaintext = "ff_" + sanitizedEnv + "_" + randomPart;

        // Prefix: e.g. "ff_dev_a1b2c" (max 12 chars)
        String prefix = plaintext.substring(0, Math.min(12, plaintext.length()));
        String hash = sha256(plaintext);

        return new GeneratedApiKey(plaintext, prefix, hash);
    }

    public static String sha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm not available", e);
        }
    }
}
