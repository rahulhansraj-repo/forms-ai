package com.formsai.security;

import com.formsai.config.AppProperties;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

@Component
public class TokenEncryption {

    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final String FORMAT_VERSION = "v1";
    private static final int KEY_LENGTH = 32;
    private static final int IV_LENGTH = 12;
    private static final int TAG_LENGTH = 16;

    private final SecureRandom random = new SecureRandom();
    private final SecretKeySpec key;

    TokenEncryption(AppProperties properties) {
        byte[] decoded = Base64.getDecoder().decode(properties.tokenEncryptionKey());
        if (decoded.length != KEY_LENGTH) {
            throw new IllegalStateException("TOKEN_ENCRYPTION_KEY must be a base64-encoded 32-byte key.");
        }
        this.key = new SecretKeySpec(decoded, "AES");
    }

    public String encrypt(String plaintext) {
        byte[] iv = new byte[IV_LENGTH];
        random.nextBytes(iv);
        byte[] sealed = run(Cipher.ENCRYPT_MODE, iv, plaintext.getBytes(StandardCharsets.UTF_8));
        int tagStart = sealed.length - TAG_LENGTH;
        Base64.Encoder encoder = Base64.getEncoder();
        return String.join(":", FORMAT_VERSION, encoder.encodeToString(iv),
                encoder.encodeToString(Arrays.copyOfRange(sealed, tagStart, sealed.length)),
                encoder.encodeToString(Arrays.copyOf(sealed, tagStart)));
    }

    public String decrypt(String encrypted) {
        String[] parts = encrypted.split(":", -1);
        if (parts.length != 4 || !parts[0].equals(FORMAT_VERSION)) {
            throw new IllegalStateException("Encrypted token has an unsupported format.");
        }
        Base64.Decoder decoder = Base64.getDecoder();
        byte[] tag = decoder.decode(parts[2]);
        byte[] ciphertext = decoder.decode(parts[3]);
        byte[] sealed = Arrays.copyOf(ciphertext, ciphertext.length + tag.length);
        System.arraycopy(tag, 0, sealed, ciphertext.length, tag.length);
        return new String(run(Cipher.DECRYPT_MODE, decoder.decode(parts[1]), sealed), StandardCharsets.UTF_8);
    }

    private byte[] run(int mode, byte[] iv, byte[] input) {
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(mode, key, new GCMParameterSpec(TAG_LENGTH * Byte.SIZE, iv));
            return cipher.doFinal(input);
        } catch (GeneralSecurityException error) {
            throw new IllegalStateException("The Google token could not be encrypted or decrypted.", error);
        }
    }
}
