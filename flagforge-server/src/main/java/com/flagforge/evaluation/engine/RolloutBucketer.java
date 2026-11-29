package com.flagforge.evaluation.engine;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

public final class RolloutBucketer {

    private RolloutBucketer() {
    }

    /**
     * Hashes flagKey + userKey into a stable 0-9999 bucket using SHA-256.
     * Monotonic: users in bucket at 10% (0-999) are guaranteed to be in at 20% (0-1999).
     */
    public static int getBucket(String flagKey, String userKey) {
        String input = (flagKey != null ? flagKey : "") + ":" + (userKey != null ? userKey : "");
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            // Read first 4 bytes as unsigned int
            long val = ((hash[0] & 0xFFL) << 24)
                    | ((hash[1] & 0xFFL) << 16)
                    | ((hash[2] & 0xFFL) << 8)
                    | (hash[3] & 0xFFL);
            return (int) (val % 10000L);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    public static boolean isInRollout(String flagKey, String userKey, int rolloutPercentage) {
        if (rolloutPercentage <= 0) return false;
        if (rolloutPercentage >= 100) return true;
        int threshold = rolloutPercentage * 100; // e.g. 10% -> 1000
        return getBucket(flagKey, userKey) < threshold;
    }
}
