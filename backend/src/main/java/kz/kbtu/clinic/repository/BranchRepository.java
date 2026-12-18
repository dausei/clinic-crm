package kz.kbtu.clinic.repository;

import kz.kbtu.clinic.entity.Branch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BranchRepository extends JpaRepository<Branch, Long> {
    List<Branch> findByClinicIdOrderByNameAsc(Long clinicId);
    List<Branch> findByClinicIdAndActiveTrueOrderByNameAsc(Long clinicId);
    Optional<Branch> findByIdAndClinicId(Long id, Long clinicId);
}
