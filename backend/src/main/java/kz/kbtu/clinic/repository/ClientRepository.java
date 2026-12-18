package kz.kbtu.clinic.repository;

import kz.kbtu.clinic.entity.Client;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface ClientRepository extends JpaRepository<Client, Long>, JpaSpecificationExecutor<Client> {
    Optional<Client> findByIdAndClinicId(Long id, Long clinicId);
    Optional<Client> findByClinicIdAndPhone(Long clinicId, String phone);
    boolean existsByClinicIdAndPhone(Long clinicId, String phone);
    long countByClinicId(Long clinicId);
    long countByClinicIdAndCreatedAtGreaterThanEqual(Long clinicId, Instant since);

    @Query("select distinct t from Client c join c.tags t where c.clinicId = :clinicId order by t")
    List<String> findDistinctTags(@Param("clinicId") Long clinicId);
}
