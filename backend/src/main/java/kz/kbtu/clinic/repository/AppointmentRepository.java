package kz.kbtu.clinic.repository;

import kz.kbtu.clinic.entity.Appointment;
import kz.kbtu.clinic.entity.AppointmentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AppointmentRepository extends JpaRepository<Appointment, Long>, JpaSpecificationExecutor<Appointment> {

    @EntityGraph(attributePaths = {"client", "doctor", "service", "branch"})
    Page<Appointment> findAll(Specification<Appointment> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"client", "doctor", "service", "branch"})
    List<Appointment> findAll(Specification<Appointment> spec, org.springframework.data.domain.Sort sort);

    @EntityGraph(attributePaths = {"client", "doctor", "service", "branch"})
    Optional<Appointment> findByIdAndClinicId(Long id, Long clinicId);

    /** Is the doctor busy at any moment of [start, end)? Pass excludeId = -1 when creating. */
    @Query("""
            select count(a) > 0 from Appointment a
            where a.doctor.id = :doctorId
              and a.status in :occupying
              and a.startsAt < :end and a.endsAt > :start
              and a.id <> :excludeId
            """)
    boolean existsOverlap(@Param("doctorId") Long doctorId,
                          @Param("start") Instant start,
                          @Param("end") Instant end,
                          @Param("excludeId") Long excludeId,
                          @Param("occupying") Collection<AppointmentStatus> occupying);

    /** Busy intervals of a doctor that touch [from, to). */
    @Query("""
            select a from Appointment a
            where a.doctor.id = :doctorId
              and a.status in :occupying
              and a.startsAt < :to and a.endsAt > :from
            order by a.startsAt
            """)
    List<Appointment> findBusy(@Param("doctorId") Long doctorId,
                               @Param("from") Instant from,
                               @Param("to") Instant to,
                               @Param("occupying") Collection<AppointmentStatus> occupying);

    long countByClientId(Long clientId);
    long countByServiceId(Long serviceId);
    long countByDoctorId(Long doctorId);
    long countByBranchId(Long branchId);
    long countByClientIdAndStatusAndStartsAtAfter(Long clientId, AppointmentStatus status, Instant after);

    @Query("select max(a.startsAt) from Appointment a where a.client.id = :clientId and a.status = 'COMPLETED'")
    Instant lastCompletedVisit(@Param("clientId") Long clientId);

    @Query("""
            select min(a.startsAt) from Appointment a
            where a.client.id = :clientId and a.startsAt > :now and a.status in ('REQUESTED','CONFIRMED')
            """)
    Instant nextVisit(@Param("clientId") Long clientId, @Param("now") Instant now);

    @Query("""
            select a.status, count(a) from Appointment a
            where a.clinicId = :clinicId and a.startsAt >= :from and a.startsAt < :to
              and (:doctorId = 0 or a.doctor.id = :doctorId)
            group by a.status
            """)
    List<Object[]> countByStatus(@Param("clinicId") Long clinicId,
                                 @Param("from") Instant from,
                                 @Param("to") Instant to,
                                 @Param("doctorId") Long doctorId);

    @Query("""
            select count(a) from Appointment a
            where a.clinicId = :clinicId and a.status = 'REQUESTED' and a.startsAt >= :now
              and (:doctorId = 0 or a.doctor.id = :doctorId)
            """)
    long countPendingRequests(@Param("clinicId") Long clinicId, @Param("now") Instant now, @Param("doctorId") Long doctorId);
}
