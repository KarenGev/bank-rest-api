package com.example.bankcards.util;

import lombok.extern.slf4j.Slf4j;
import org.mapstruct.Named;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;

@Slf4j
@Component
public class CardNumberUtils {
    private static final String ALGO = "AES";
    private static final String HASH_ALGO = "SHA-256";
    private static final int AES_KEY_SIZE = 32;

    @Value("${app.encryption.secret-key}")
    private String secretKey;

    @Named("encrypt")
    public String encryptCardNumber(String cardNumber) {
        log.debug("Encrypting card (len={}): {}", cardNumber.length(), maskCardNumber(cardNumber));
        try {
            byte[] keyBytes = secretKey.getBytes(StandardCharsets.UTF_8);
            byte[] fixedKey = new byte[AES_KEY_SIZE];

            System.arraycopy(keyBytes, 0, fixedKey, 0, Math.min(keyBytes.length, AES_KEY_SIZE));
            if (keyBytes.length < AES_KEY_SIZE) {
                Arrays.fill(fixedKey, keyBytes.length, AES_KEY_SIZE, (byte) 0);
            }

            log.debug("SecretKey len={} → fixed={} bytes ({} bits)",
                    keyBytes.length, fixedKey.length, fixedKey.length * 8);

            SecretKeySpec keySpec = new SecretKeySpec(fixedKey, ALGO);
            Cipher cipher = Cipher.getInstance(ALGO + "/ECB/PKCS5Padding");
            cipher.init(Cipher.ENCRYPT_MODE, keySpec);

            byte[] encrypted = cipher.doFinal(cardNumber.getBytes(StandardCharsets.UTF_8));
            String result = Base64.getEncoder().encodeToString(encrypted);

            log.debug("Encryption OK: {} → {} chars", cardNumber.length(), result.length());
            return result;

        } catch (Exception e) {
            log.error("Encryption FAILED for {}: {}", maskCardNumber(cardNumber), e.getMessage());
            throw new RuntimeException("Encryption failed: " + e.getMessage(), e);
        }
    }

    @Named("decrypt")
    public String decryptCardNumber(String encryptedCardNumber) {
        log.debug("Decrypting card (len={}): {}",
                encryptedCardNumber.length(), maskCardNumber(encryptedCardNumber));

        try {
            byte[] keyBytes = secretKey.getBytes(StandardCharsets.UTF_8);
            byte[] fixedKey = new byte[AES_KEY_SIZE];

            System.arraycopy(keyBytes, 0, fixedKey, 0, Math.min(keyBytes.length, AES_KEY_SIZE));
            if (keyBytes.length < AES_KEY_SIZE) {
                Arrays.fill(fixedKey, keyBytes.length, AES_KEY_SIZE, (byte) 0);
            }

            SecretKeySpec keySpec = new SecretKeySpec(fixedKey, ALGO);
            Cipher cipher = Cipher.getInstance(ALGO + "/ECB/PKCS5Padding");
            cipher.init(Cipher.DECRYPT_MODE, keySpec);

            byte[] decoded = Base64.getDecoder().decode(encryptedCardNumber);
            byte[] decrypted = cipher.doFinal(decoded);
            String result = new String(decrypted, StandardCharsets.UTF_8);

            log.debug("Decryption OK: {} → {} chars",
                    encryptedCardNumber.length(), result.length());
            return result;

        } catch (Exception e) {
            log.error("Decryption FAILED for {}: {}",
                    maskCardNumber(encryptedCardNumber), e.getMessage());
            throw new RuntimeException("Decryption failed: " + e.getMessage(), e);
        }
    }

    @Named("hash")
    public String hashCardNumber(String cardNumber) {
        log.trace("Hashing card number (length={})", cardNumber.length());
        try {
            MessageDigest digest = MessageDigest.getInstance(HASH_ALGO);
            byte[] hash = digest.digest(cardNumber.getBytes(StandardCharsets.UTF_8));
            String result = HexFormat.of().formatHex(hash);
            log.trace("Hash success: {} → {}", cardNumber.length(), result.length());
            return result;
        } catch (NoSuchAlgorithmException e) {
            log.error("Hashing FAILED", e);
            throw new RuntimeException("Hashing failed", e);
        }
    }

    @Named("maskHash")
    public String maskCardNumber(String cardNumberOrHash) {
        if (cardNumberOrHash == null || cardNumberOrHash.length() < 4) {
            return "**** **** **** ****";
        }
        return "**** **** **** " + cardNumberOrHash.substring(cardNumberOrHash.length() - 4);
    }

}
