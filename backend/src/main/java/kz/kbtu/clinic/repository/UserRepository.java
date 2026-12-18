package kz.kbtu.clinic.repository;

import kz.kbtu.clinic.entity.Role;
import kz.kbtu.clinic.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {
    Optional<User> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
    Optional<User> findByIdAndClinicId(Long id, Long clinicId);
    List<User> findByClinicIdAndRoleAndActiveTrueOrderByFullNameAsc(Long clinicId, Role role);
}
