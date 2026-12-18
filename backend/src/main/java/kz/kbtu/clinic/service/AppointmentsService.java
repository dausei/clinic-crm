package kz.kbtu.clinic.service;

import jakarta.persistence.criteria.Predicate;
import kz.kbtu.clinic.dto.AppointmentDtos.*;
import kz.kbtu.clinic.entity.*;
import kz.kbtu.clinic.exception.ApiException;
import kz.kbtu.clinic.repository.AppointmentRepository;
import kz.kbtu.clinic.repository.BranchRepository;
import kz.kbtu.clinic.repository.UserRepository;
import kz.kbtu.clinic.security.AuthUser;
import kz.kbtu.clinic.util.*;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Scheduling: the core of the CRM. All times in/out are clinic-local; storage is UTC instants. */
@Service
public class AppointmentsService {

    public static final Map<String, String> SORT = Map.of("startsAt", "startsAt", "createdAt", "createdAt", "status", "status");
    private static final Set<AppointmentStatus> DOCTOR_MAY_SET = Set.of(AppointmentStatus.ARRIVED, AppointmentStatus.COMPLETED);

    private final AppointmentRepository appointments;
    private final UserRepository users;
    private final BranchRepository branches;
    private final ClientsService clients;
    private final CatalogService catalog;
    private final SettingsService settings;
    private final AuditService audit;

    public AppointmentsService(AppointmentRepository appointments, UserRepository users, BranchRepository branches,
                               ClientsService clients, CatalogService catalog, SettingsService settings, AuditService audit) {
        this.appointments = appointments;
        this.users = users;
        this.branches = branches;
        this.clients = clients;
        this.catalog = catalog;
        this.settings = settings;
        this.audit = audit;
    }

    // ---------- queries ----------

    @Transactional(readOnly = true)
    public PageResponse<AppointmentDto> list(AuthUser user, LocalDate from, LocalDate to, Long doctorId, Long clientId,
                                             Long serviceId, Long branchId, List<AppointmentStatus> statuses,
                                             AppointmentSource source, String q,
                                             Integer page, Integer size, String sort) {
        if (from != null && to != null && to.isBefore(from)) throw ApiException.badRequest("'to' must not be before 'from'");
        ZoneId zone = settings.requireClinic(user.clinicId()).zone();
        Long effectiveDoctor = user.isDoctor() ? user.id() : doctorId; // doctors only ever see their own schedule

        Specification<Appointment> spec = (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            p.add(cb.equal(root.get("clinicId"), user.clinicId()));
            if (from != null) p.add(cb.greaterThanOrEqualTo(root.<Instant>get("startsAt"), Times.startOfDay(from, zone)));
            if (to != null) p.add(cb.lessThan(root.<Instant>get("startsAt"), Times.endOfDay(to, zone)));
            if (effectiveDoctor != null) p.add(cb.equal(root.get("doctor").get("id"), effectiveDoctor));
            if (clientId != null) p.add(cb.equal(root.get("client").get("id"), clientId));
            if (serviceId != null) p.add(cb.equal(root.get("service").get("id"), serviceId));
            if (branchId != null) p.add(cb.equal(root.get("branch").get("id"), branchId));
            if (statuses != null && !statuses.isEmpty()) p.add(root.get("status").in(statuses));
            if (source != null) p.add(cb.equal(root.get("source"), source));
            if (q != null && !q.isBlank()) {
                var client = root.join("client");
                String like = Texts.likeContains(q);
                String digits = q.replaceAll("[^0-9]", "");
                List<Predicate> any = new ArrayList<>();
                any.add(cb.like(cb.lower(client.get("fullName")), like, '\\'));
                if (digits.length() >= 3) any.add(cb.like(client.get("phone"), "%" + digits + "%"));
                p.add(cb.or(any.toArray(new Predicate[0])));
            }
            return cb.and(p.toArray(new Predicate[0]));
        };
        Pageable pageable = PageRequests.of(page, size, sort, SORT, Sort.by("startsAt").and(Sort.by("id")));
        return PageResponse.of(appointments.findAll(spec, pageable), a -> Mapper.appointment(a, zone));
    }

    @Transactional(readOnly = true)
    public AppointmentDto get(AuthUser user, Long id) {
        ZoneId zone = settings.requireClinic(user.clinicId()).zone();
        return Mapper.appointment(find(user, id), zone);
    }

    /** Free start times for one doctor and one service on a given day (staff view). */
    @Transactional(readOnly = true)
    public List<SlotDto> availability(AuthUser user, Long doctorId, Long serviceId, LocalDate date) {
        Clinic clinic = settings.requireClinic(user.clinicId());
        User doctor = requireDoctor(user.clinicId(), doctorId);
        ClinicService service = catalog.findService(user.clinicId(), serviceId);
        return freeSlots(clinic, doctor.getId(), service.getDurationMinutes(), date);
    }

    // ---------- commands ----------

    @Transactional
    public AppointmentDto create(AuthUser user, AppointmentRequest req) {
        Clinic clinic = settings.requireClinic(user.clinicId());
        Appointment a = new Appointment();
        a.setClinicId(user.clinicId());
        a.setStatus(AppointmentStatus.CONFIRMED);
        a.setSource(AppointmentSource.STAFF);
        a.setCreatedBy(user.id());
        fill(a, user.clinicId(), clinic.zone(), req, true);
        a = appointments.saveAndFlush(a);
        audit.record(user, "CREATE", "APPOINTMENT", a.getId(), describe(a, clinic.zone()));
        return Mapper.appointment(a, clinic.zone());
    }

    @Transactional
    public AppointmentDto update(AuthUser user, Long id, AppointmentRequest req) {
        Clinic clinic = settings.requireClinic(user.clinicId());
        Appointment a = find(user, id);
        if (!a.getStatus().editable()) {
            throw ApiException.conflict("Only requested or confirmed appointments can be edited (current status: " + a.getStatus() + ")");
        }
        fill(a, user.clinicId(), clinic.zone(), req, false);
        a.setUpdatedAt(Instant.now());
        appointments.flush();
        audit.record(user, "UPDATE", "APPOINTMENT", a.getId(), describe(a, clinic.zone()));
        return Mapper.appointment(a, clinic.zone());
    }

    @Transactional
    public AppointmentDto changeStatus(AuthUser user, Long id, AppointmentStatus next) {
        ZoneId zone = settings.requireClinic(user.clinicId()).zone();
        Appointment a = find(user, id);
        if (user.isDoctor() && !DOCTOR_MAY_SET.contains(next)) {
            throw ApiException.forbidden("Doctors can only mark a visit as arrived or completed");
        }
        if (!a.getStatus().canMoveTo(next)) {
            throw ApiException.conflict("Cannot change status from " + a.getStatus() + " to " + next);
        }
        AppointmentStatus prev = a.getStatus();
        a.setStatus(next);
        a.setUpdatedAt(Instant.now());
        appointments.flush();
        audit.record(user, "STATUS", "APPOINTMENT", a.getId(), prev + " -> " + next);
        return Mapper.appointment(a, zone);
    }

    @Transactional
    public void delete(AuthUser user, Long id) {
        Appointment a = find(user, id);
        appointments.delete(a);
        audit.record(user, "DELETE", "APPOINTMENT", id, a.getStatus().name());
    }

    // ---------- shared logic (also used by public booking) ----------

    /** Slots of [open, close) on the given date for a service of {@code durationMinutes}, minus the doctor's busy time and the past. */
    public List<SlotDto> freeSlots(Clinic clinic, Long doctorId, int durationMinutes, LocalDate date) {
        ZoneId zone = clinic.zone();
        Instant now = Instant.now();
        if (date.isBefore(LocalDate.now(zone))) return List.of();

        LocalDateTime open = date.atTime(clinic.getOpenTime());
        LocalDateTime close = date.atTime(clinic.getCloseTime());
        List<Appointment> busy = appointments.findBusy(doctorId, Times.toInstant(open, zone), Times.toInstant(close, zone),
                AppointmentStatus.OCCUPYING);

        List<SlotDto> result = new ArrayList<>();
        for (LocalDateTime t = open; !t.plusMinutes(durationMinutes).isAfter(close); t = t.plusMinutes(clinic.getSlotMinutes())) {
            Instant start = Times.toInstant(t, zone);
            Instant end = start.plusSeconds(durationMinutes * 60L);
            if (start.isBefore(now)) continue;
            boolean clash = busy.stream().anyMatch(b -> b.getStartsAt().isBefore(end) && b.getEndsAt().isAfter(start));
            if (!clash) result.add(new SlotDto(t, t.plusMinutes(durationMinutes)));
        }
        return result;
    }

    public User requireDoctor(Long clinicId, Long doctorId) {
        return users.findByIdAndClinicId(doctorId, clinicId)
                .filter(u -> u.getRole() == Role.DOCTOR && u.isActive())
                .orElseThrow(() -> ApiException.badRequest("doctorId: no active doctor with this id"));
    }

    public Branch resolveBranch(Long clinicId, Long branchId) {
        if (branchId != null) {
            return branches.findByIdAndClinicId(branchId, clinicId).filter(Branch::isActive)
                    .orElseThrow(() -> ApiException.badRequest("branchId: no active branch with this id"));
        }
        return branches.findByClinicIdAndActiveTrueOrderByNameAsc(clinicId).stream().findFirst()
                .orElseThrow(() -> ApiException.conflict("The clinic has no active branch"));
    }

    private void fill(Appointment a, Long clinicId, ZoneId zone, AppointmentRequest req, boolean creating) {
        Client client = clients.find(clinicId, req.clientId());
        User doctor = requireDoctor(clinicId, req.doctorId());
        ClinicService service = catalog.findService(clinicId, req.serviceId());
        boolean serviceChanged = creating || !service.getId().equals(a.getService().getId());
        if (serviceChanged && !service.isActive()) throw ApiException.badRequest("serviceId: this service is not active");
        Branch branch = resolveBranch(clinicId, req.branchId());

        Instant start = Times.toInstant(req.startsAt(), zone);
        Instant end = start.plusSeconds(service.getDurationMinutes() * 60L);
        Long excludeId = creating ? -1L : a.getId();
        if (appointments.existsOverlap(doctor.getId(), start, end, excludeId, AppointmentStatus.OCCUPYING)) {
            throw ApiException.conflict("The doctor is already booked for this time");
        }
        a.setClient(client);
        a.setDoctor(doctor);
        a.setService(service);
        a.setBranch(branch);
        a.setStartsAt(start);
        a.setEndsAt(end);
        a.setComment(Texts.trimToNull(req.comment()));
        if (creating || serviceChanged) a.setPrice(service.getPrice());
    }

    private Appointment find(AuthUser user, Long id) {
        Appointment a = appointments.findByIdAndClinicId(id, user.clinicId())
                .orElseThrow(() -> ApiException.notFound("Appointment"));
        if (user.isDoctor() && !a.getDoctor().getId().equals(user.id())) throw ApiException.notFound("Appointment");
        return a;
    }

    private static String describe(Appointment a, ZoneId zone) {
        return a.getClient().getFullName() + " / " + a.getService().getName() + " / " + Times.toLocal(a.getStartsAt(), zone);
    }
}
