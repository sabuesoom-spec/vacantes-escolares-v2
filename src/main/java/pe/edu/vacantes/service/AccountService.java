package pe.edu.vacantes.service;

import jakarta.validation.Validator;
import java.time.Instant;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.vacantes.dto.RegistrationForm;
import pe.edu.vacantes.model.Role;
import pe.edu.vacantes.model.UserAccount;
import pe.edu.vacantes.repository.UserAccountRepository;

@Service
public class AccountService {
    private final UserAccountRepository users;
    private final PasswordEncoder encoder;
    private final Validator validator;
    private final AuditService audit;
    private final CryptoService crypto;

    public AccountService(UserAccountRepository users, PasswordEncoder encoder,
                          Validator validator, AuditService audit, CryptoService crypto) {
        this.users = users;
        this.encoder = encoder;
        this.validator = validator;
        this.audit = audit;
        this.crypto = crypto;
    }

    @Transactional
    public UserAccount register(RegistrationForm form) {
        if (form == null || !validator.validate(form).isEmpty()) {
            throw new IllegalArgumentException("Revisa los datos de registro.");
        }
        if (!form.getPassword().equals(form.getConfirmPassword())) {
            throw new IllegalArgumentException("Las contraseñas no coinciden.");
        }
        String email = form.getEmail().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmailIgnoreCase(email)) {
            throw new IllegalArgumentException("Ya existe una cuenta con ese correo.");
        }

        CryptoService.EncryptedData encryptedPhone = crypto.encrypt(form.getPhone().trim());

        UserAccount user = new UserAccount();
        user.setEmail(email);
        user.setFullName(form.getFullName().trim());
        user.setPhone(encryptedPhone.cipherText());
        user.setPhoneIv(encryptedPhone.iv());
        user.setPasswordHash(encoder.encode(form.getPassword()));
        // Public registration never accepts a role from the request.
        user.setRole(Role.APODERADO);
        user.setEnabled(true);
        user.setCreatedAt(Instant.now());
        try {
            user = users.saveAndFlush(user);
        } catch (DataIntegrityViolationException duplicate) {
            throw new IllegalArgumentException("No se pudo crear la cuenta. Revisa el correo e inténtalo nuevamente.");
        }
        audit.recordAfterCommit(user.getEmail(), "CUENTA_REGISTRADA", user.getId().toString(),
                "Se creó una cuenta de apoderado.");
        return user;
    }
}