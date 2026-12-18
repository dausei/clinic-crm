package kz.kbtu.clinic.repository;

import kz.kbtu.clinic.entity.ServiceCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ServiceCategoryRepository extends JpaRepository<ServiceCategory, Long> {
    List<ServiceCategory> findByClinicIdOrderBySortOrderAscNameAsc(Long clinicId);
    Optional<ServiceCategory> findByIdAndClinicId(Long id, Long clinicId);
    boolean existsByClinicIdAndNameIgnoreCase(Long clinicId, String name);
}
