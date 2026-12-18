package kz.kbtu.clinic.repository;

import kz.kbtu.clinic.entity.Clinic;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ClinicRepository extends JpaRepository<Clinic, Long> {
    Optional<Clinic> findBySlug(String slug);
    boolean existsBySlug(String slug);
}
