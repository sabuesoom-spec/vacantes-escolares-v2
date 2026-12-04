package pe.edu.vacantes.service;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Service;
import pe.edu.vacantes.config.CryptoProperties;

@Service
public class CryptoService {

    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final int IV_LENGTH = 12;
    private static final int TAG_LENGTH = 128;

    private final SecretKey secretKey;
    private final SecretKeySpec hmacKeySpec;
    private final SecureRandom secureRandom = new SecureRandom();

    public CryptoService(CryptoProperties cryptoProperties) {
        byte[] keyBytes = Base64.getDecoder().decode(cryptoProperties.getAesKeyBase64().trim());
        int keyLength = keyBytes.length * 8;
        if (keyLength != 128 && keyLength != 192 && keyLength != 256) {
            throw new IllegalArgumentException("La clave AES debe ser de 128, 192 o 256 bits");
        }
        this.secretKey = new SecretKeySpec(keyBytes, "AES");
        this.hmacKeySpec = new SecretKeySpec(
                cryptoProperties.getHashSecret().trim().getBytes(StandardCharsets.UTF_8),
                HMAC_ALGORITHM);
    }

    public EncryptedData encrypt(String plainText) {
        try {
            byte[] iv = new byte[IV_LENGTH];
            secureRandom.nextBytes(iv);

            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            GCMParameterSpec gcmSpec = new GCMParameterSpec(TAG_LENGTH, iv);
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, gcmSpec);

            byte[] cipherText = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
            return new EncryptedData(
                    Base64.getEncoder().encodeToString(cipherText),
                    Base64.getEncoder().encodeToString(iv)
            );
        } catch (Exception e) {
            throw new RuntimeException("Error al cifrar la información", e);
        }
    }

    public String decrypt(String cipherTextBase64, String ivBase64) {
        if (cipherTextBase64 == null || cipherTextBase64.isBlank()
                || ivBase64 == null || ivBase64.isBlank()) {
            return cipherTextBase64;
        }
        try {
            byte[] cipherText = Base64.getDecoder().decode(cipherTextBase64);
            byte[] iv = Base64.getDecoder().decode(ivBase64);

            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            GCMParameterSpec gcmSpec = new GCMParameterSpec(TAG_LENGTH, iv);
            cipher.init(Cipher.DECRYPT_MODE, secretKey, gcmSpec);

            byte[] plainText = cipher.doFinal(cipherText);
            return new String(plainText, StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new RuntimeException("Error al descifrar la información", e);
        }
    }

    public String hashDocument(String normalizedDocument) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(hmacKeySpec);
            byte[] digest = mac.doFinal(normalizedDocument.trim().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw new RuntimeException("Error al calcular el hash del documento", e);
        }
    }

    public record EncryptedData(String cipherText, String iv) {
    }
}