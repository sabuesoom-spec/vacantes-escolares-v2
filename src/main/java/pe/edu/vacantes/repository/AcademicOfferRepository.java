package pe.edu.vacantes.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.edu.vacantes.model.AcademicOffer;

import java.util.List;
import java.util.Optional;

public interface AcademicOfferRepository extends JpaRepository<AcademicOffer, Long> {
    List<AcademicOffer> findByActiveTrueOrderByIdAsc();

    List<AcademicOffer> findAllByOrderByIdAsc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from AcademicOffer o where o.id = :id")
    Optional<AcademicOffer> findLockedById(@Param("id") Long id);
}