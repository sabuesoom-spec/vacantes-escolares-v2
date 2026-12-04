package pe.edu.vacantes.config;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Getter
@Setter
@Component
@Validated
@ConfigurationProperties(prefix = "crypto")
public class CryptoProperties {

    @NotBlank
    private String aesKeyBase64;

    @NotBlank
    private String hashSecret;
}