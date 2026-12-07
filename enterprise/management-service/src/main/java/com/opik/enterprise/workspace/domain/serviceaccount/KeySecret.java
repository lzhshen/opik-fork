package com.opik.enterprise.workspace.domain.serviceaccount;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;

/** How a key's secret looks ({@code opik_sa_} and 32 random hex digits), its shown prefix and its kept digest. */
final class KeySecret {

    private static final String MARK = "opik_sa_";
    private static final int PREFIX_LENGTH = MARK.length() + 4;
    private static final SecureRandom RANDOM = new SecureRandom();

    private KeySecret() {
    }

    static String generate() {
        byte[] random = new byte[16];
        RANDOM.nextBytes(random);
        return MARK + HexFormat.of().formatHex(random);
    }

    static String prefixOf(String secret) {
        return secret.substring(0, PREFIX_LENGTH);
    }

    static String digestOf(String secret) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(secret.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is always available", e);
        }
    }
}
