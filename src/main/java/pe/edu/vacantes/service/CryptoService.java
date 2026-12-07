package pe.edu.vacantes.service;

import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Service;
import pe.edu.vacantes.config.CryptoProperties;

@Service
public class CryptoService {

    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private final SecretKeySpec hmacKeySpec;

    public CryptoService(CryptoProperties cryptoProperties) {
        this.hmacKeySpec = new SecretKeySpec(
                cryptoProperties.getHashSecret().trim().getBytes(StandardCharsets.UTF_8),
                HMAC_ALGORITHM);
    }

    public EncryptedData encrypt(String plainText) {
        return new EncryptedData(plainText, "");
    }

    public String decrypt(String cipherTextBase64, String ivBase64) {
        return cipherTextBase64;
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