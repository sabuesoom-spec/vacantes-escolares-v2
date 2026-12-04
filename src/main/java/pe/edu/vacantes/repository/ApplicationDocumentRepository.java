package pe.edu.vacantes.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import pe.edu.vacantes.model.ApplicationDocument;

import java.util.List;
import java.util.Optional;

public interface ApplicationDocumentRepository extends JpaRepository<ApplicationDocument, Long> {
    List<ApplicationDocument> findByApplicationIdOrderByUploadedAtAsc(String applicationId);

    Optional<ApplicationDocument> findByIdAndApplicationId(Long id, String applicationId);
}