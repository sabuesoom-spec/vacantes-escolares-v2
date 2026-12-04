package pe.edu.vacantes.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;

@Entity
@Table(name = "academic_offers",
        uniqueConstraints = @UniqueConstraint(columnNames = {"modality", "grade", "school_year", "campus"}))
@Getter @Setter @NoArgsConstructor
public class AcademicOffer {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR)
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EducationModality modality = EducationModality.REGULAR;

    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR)
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    private Grade grade;

    @Column(name = "school_year", nullable = false)
    private int schoolYear = 2027;

    @Column(nullable = false, length = 100)
    private String campus = "Sede de referencia";

    @Column(nullable = false)
    private int capacity = 25;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "enrollment_open_date")
    private LocalDate enrollmentOpenDate;

    @Column(name = "enrollment_close_date")
    private LocalDate enrollmentCloseDate;

    public boolean isOpenOn(LocalDate date) {
        if (!active) return false;
        if (enrollmentOpenDate != null && date.isBefore(enrollmentOpenDate)) return false;
        if (enrollmentCloseDate != null && date.isAfter(enrollmentCloseDate)) return false;
        return true;
    }
}