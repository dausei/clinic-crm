package kz.kbtu.clinic.repository;

import kz.kbtu.clinic.entity.ClinicService;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ClinicServiceRepository extends JpaRepository<ClinicService, Long>, JpaSpecificationExecutor<ClinicService> {
    @EntityGraph(attributePaths = "category")
    Page<ClinicService> findAll(Specification<ClinicService> spec, Pageable pageable);

    @EntityGraph(attributePaths = "category")
    List<ClinicService> findAll(Specification<ClinicService> spec, org.springframework.data.domain.Sort sort);

    @EntityGraph(attributePaths = "category")
    Optional<ClinicService> findByIdAndClinicId(Long id, Long clinicId);

    @Query("select count(s) from ClinicService s where s.category.id = :categoryId")
    long countByCategory(@Param("categoryId") Long categoryId);
}
