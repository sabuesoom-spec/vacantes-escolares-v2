package pe.edu.vacantes.config;

import java.time.LocalDate;
import java.util.Arrays;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.vacantes.dto.ApplicationForm;
import pe.edu.vacantes.dto.ReviewForm;
import pe.edu.vacantes.model.AcademicOffer;
import pe.edu.vacantes.model.ApplicationStatus;
import pe.edu.vacantes.model.EducationModality;
import pe.edu.vacantes.model.Grade;
import pe.edu.vacantes.model.Role;
import pe.edu.vacantes.model.SchoolApplication;
import pe.edu.vacantes.model.UserAccount;
import pe.edu.vacantes.repository.AcademicOfferRepository;
import pe.edu.vacantes.repository.SchoolApplicationRepository;
import pe.edu.vacantes.repository.UserAccountRepository;
import pe.edu.vacantes.service.ApplicationService;
import pe.edu.vacantes.service.CryptoService;

@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class DemoSeeder implements ApplicationRunner {

    private static final int SCHOOL_YEAR = 2027;

    private final UserAccountRepository users;
    private final AcademicOfferRepository offers;
    private final SchoolApplicationRepository applications;
    private final PasswordEncoder encoder;
    private final ApplicationService service;
    private final CryptoService crypto;

    @Value("${app.seed.admin-password:}")
    private String adminPassword;

    @Value("${app.seed.admissions-password:}")
    private String admissionsPassword;

    @Value("${app.seed.guardian-password:}")
    private String guardianPassword;

    @Value("${app.seed.other-password:}")
    private String otherPassword;

    public DemoSeeder(UserAccountRepository users,
                      AcademicOfferRepository offers,
                      SchoolApplicationRepository applications,
                      PasswordEncoder encoder,
                      ApplicationService service,
                      CryptoService crypto) {
        this.users = users;
        this.offers = offers;
        this.applications = applications;
        this.encoder = encoder;
        this.service = service;
        this.crypto = crypto;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments arguments) {
        account("admin@colegio.test", "Administración del portal", Role.ADMIN, adminPassword);
        account("admisiones@colegio.test", "Equipo de admisiones", Role.ADMISION, admissionsPassword);
        account("apoderado@colegio.test", "María Torres Demo", Role.APODERADO, guardianPassword);
        account("otro@colegio.test", "Carlos Rojas Demo", Role.APODERADO, otherPassword);

        if (offers.count() == 0) {
            Arrays.stream(Grade.values()).forEach(grade -> {
                AcademicOffer regularOffer = new AcademicOffer();
                regularOffer.setModality(EducationModality.REGULAR);
                regularOffer.setGrade(grade);
                regularOffer.setSchoolYear(SCHOOL_YEAR);
                regularOffer.setActive(true);
                offers.save(regularOffer);

                if (grade.isSecondary()) {
                    AcademicOffer cebaOffer = new AcademicOffer();
                    cebaOffer.setModality(EducationModality.CEBA);
                    cebaOffer.setGrade(grade);
                    cebaOffer.setSchoolYear(SCHOOL_YEAR);
                    cebaOffer.setActive(true);
                    offers.save(cebaOffer);
                }
            });
            offers.flush();
        }

        if (applications.count() == 0) {
            AcademicOffer primary = offers.findByActiveTrueOrderByIdAsc().stream()
                    .filter(o -> o.getModality() == EducationModality.REGULAR && o.getGrade() == Grade.PRIMARIA_1)
                    .findFirst()
                    .orElseThrow();

            SchoolApplication created = service.create(
                    form(primary, "Lucía", "Torres Demo", "00000001",
                            LocalDate.of(2020, 5, 10), "Av. Universitaria 1230, Lima"),
                    "apoderado@colegio.test");

            applications.flush();
            SchoolApplication persisted = applications.findById(created.getId()).orElse(created);

            ReviewForm review = new ReviewForm();
            review.setStatus(ApplicationStatus.OBSERVADA);
            review.setVersion(persisted.getVersion());
            review.setNote("Revisa los apellidos del estudiante antes de reenviar la solicitud.");
            service.review(persisted.getId(), review, "admisiones@colegio.test");

            AcademicOffer secondary = offers.findByActiveTrueOrderByIdAsc().stream()
                    .filter(o -> o.getModality() == EducationModality.REGULAR && o.getGrade() == Grade.SECUNDARIA_1)
                    .findFirst()
                    .orElseThrow();

            service.create(
                    form(secondary, "Mateo", "Torres Demo", "00000002",
                            LocalDate.of(2014, 7, 12), "Av. Universitaria 1230, Lima"),
                    "apoderado@colegio.test");

            service.create(
                    form(primary, "Sofía", "Rojas Demo", "00000003",
                            LocalDate.of(2020, 8, 20), "Jr. Las Flores 450, Lima"),
                    "otro@colegio.test");
        }
    }

    private void account(String email, String name, Role role, String password) {
        if (users.existsByEmailIgnoreCase(email)) {
            return;
        }
        if (password == null || password.length() < 10) {
            throw new IllegalStateException(
                    "Configura las variables DEMO_* con contraseñas de al menos 10 caracteres. Consulta README.md.");
        }
        CryptoService.EncryptedData encryptedPhone = crypto.encrypt("900000000");

        UserAccount user = new UserAccount();
        user.setEmail(email);
        user.setFullName(name);
        user.setPhone(encryptedPhone.cipherText());
        user.setPhoneIv(encryptedPhone.iv());
        user.setPasswordHash(encoder.encode(password));
        user.setRole(role);
        users.saveAndFlush(user);
    }

    private ApplicationForm form(AcademicOffer offer, String names, String surnames,
                                 String document, LocalDate birth, String address) {
        ApplicationForm form = new ApplicationForm();
        form.setModality(offer.getModality());
        form.setOfferId(offer.getId());
        form.setStudentFirstNames(names);
        form.setStudentLastNames(surnames);
        form.setStudentDocument(document);
        form.setBirthDate(birth);
        form.setAddress(address);
        form.setGuardianMessage("Solicitud de ejemplo con datos ficticios para la demostración académica.");
        return form;
    }
}