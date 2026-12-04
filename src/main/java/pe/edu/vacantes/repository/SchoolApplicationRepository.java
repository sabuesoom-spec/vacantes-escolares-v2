package pe.edu.vacantes.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import pe.edu.vacantes.model.ApplicationStatus;
import pe.edu.vacantes.model.SchoolApplication;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SchoolApplicationRepository extends JpaRepository<SchoolApplication, String> {
    @EntityGraph(attributePaths = {"guardian", "offer"})
    List<SchoolApplication> findByGuardianEmailIgnoreCaseOrderByCreatedAtDesc(String email);

    @EntityGraph(attributePaths = {"guardian", "offer"})
    Optional<SchoolApplication> findByIdAndGuardianEmailIgnoreCase(String id, String email);

    @EntityGraph(attributePaths = {"guardian", "offer"})
    List<SchoolApplication> findAllByOrderByCreatedAtDesc();

    @Override
    @EntityGraph(attributePaths = {"guardian", "offer"})
    Optional<SchoolApplication> findById(String id);

    long countByStatus(ApplicationStatus status);

    long countByOfferIdAndStatus(Long offerId, ApplicationStatus status);

    boolean existsByGuardianIdAndStudentDocumentHashAndOfferSchoolYearAndStatusIn(
            Long guardianId, String studentDocumentHash, int year, Collection<ApplicationStatus> statuses);
}