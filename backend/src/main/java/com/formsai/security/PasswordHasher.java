package com.formsai.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.text.Normalizer;
import java.util.Base64;
import org.bouncycastle.crypto.generators.SCrypt;
import org.springframework.stereotype.Component;

@Component
public class PasswordHasher {

    private static final String ALGORITHM = "scrypt";
    private static final int COST = 16_384;
    private static final int BLOCK_SIZE = 8;
    private static final int PARALLELISM = 1;
    private static final int KEY_LENGTH = 64;
    private static final int SALT_LENGTH = 16;

    private final SecureRandom random = new SecureRandom();

    public String hash(String password) {
        byte[] salt = new byte[SALT_LENGTH];
        random.nextBytes(salt);
        byte[] derived = derive(password, salt, COST, BLOCK_SIZE, PARALLELISM);
        Base64.Encoder encoder = Base64.getEncoder();
        return String.join("$", ALGORITHM, String.valueOf(COST), String.valueOf(BLOCK_SIZE), String.valueOf(PARALLELISM),
                encoder.encodeToString(salt), encoder.encodeToString(derived));
    }

    public boolean verify(String password, String passwordHash) {
        String[] parts = passwordHash.split("\\$");
        if (parts.length != 6 || !parts[0].equals(ALGORITHM)) {
            return false;
        }
        Base64.Decoder decoder = Base64.getDecoder();
        byte[] derived = derive(password, decoder.decode(parts[4]),
                Integer.parseInt(parts[1]), Integer.parseInt(parts[2]), Integer.parseInt(parts[3]));
        return MessageDigest.isEqual(derived, decoder.decode(parts[5]));
    }

    private byte[] derive(String password, byte[] salt, int cost, int blockSize, int parallelism) {
        byte[] normalized = Normalizer.normalize(password, Normalizer.Form.NFKC).getBytes(StandardCharsets.UTF_8);
        return SCrypt.generate(normalized, salt, cost, blockSize, parallelism, KEY_LENGTH);
    }
}
