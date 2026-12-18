package kz.kbtu.clinic.service;

import kz.kbtu.clinic.dto.MiscDtos.DashboardDto;
import kz.kbtu.clinic.entity.Appointment;
import kz.kbtu.clinic.entity.AppointmentStatus;
import kz.kbtu.clinic.entity.Clinic;
import kz.kbtu.clinic.repository.AppointmentRepository;
import kz.kbtu.clinic.repository.ClientRepository;
import kz.kbtu.clinic.security.AuthUser;
import kz.kbtu.clinic.util.Times;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

@Service
public class DashboardService {

    private final AppointmentRepository appointments;
    private final ClientRepository clients;
    private final SettingsService settings;

    public DashboardService(AppointmentRepository appointments, ClientRepository clients, SettingsService settings) {
        this.appointments = appointments;
        this.clients = clients;
        this.settings = settings;
    }

    @Transactional(readOnly = true)
    public DashboardDto overview(AuthUser user) {
        Clinic clinic = settings.requireClinic(user.clinicId());
        ZoneId zone = clinic.zone();
        LocalDate today = LocalDate.now(zone);
        Instant from = Times.startOfDay(today, zone), to = Times.endOfDay(today, zone), now = Instant.now();
        long doctorFilter = user.isDoctor() ? user.id() : 0L;

        Map<AppointmentStatus, Long> counts = new EnumMap<>(AppointmentStatus.class);
        for (Object[] row : appointments.countByStatus(user.clinicId(), from, to, doctorFilter)) {
            counts.put((AppointmentStatus) row[0], (Long) row[1]);
        }
        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (AppointmentStatus s : AppointmentStatus.values()) byStatus.put(s.name(), counts.getOrDefault(s, 0L));
        long total = counts.values().stream().mapToLong(Long::longValue).sum();

        Set<AppointmentStatus> upcoming = Set.of(AppointmentStatus.REQUESTED, AppointmentStatus.CONFIRMED, AppointmentStatus.ARRIVED);
        Specification<Appointment> spec = (root, q, cb) -> cb.and(
                cb.equal(root.get("clinicId"), user.clinicId()),
                cb.greaterThanOrEqualTo(root.<Instant>get("endsAt"), now),
                cb.lessThan(root.<Instant>get("startsAt"), to),
                root.get("status").in(upcoming),
                user.isDoctor() ? cb.equal(root.get("doctor").get("id"), user.id()) : cb.conjunction());
        var next = appointments.findAll(spec, PageRequest.of(0, 5, Sort.by("startsAt").and(Sort.by("id"))))
                .map(a -> Mapper.appointment(a, zone)).getContent();

        LocalDate monthStart = today.withDayOfMonth(1);
        return new DashboardDto(total, byStatus,
                appointments.countPendingRequests(user.clinicId(), now, doctorFilter),
                clients.countByClinicId(user.clinicId()),
                clients.countByClinicIdAndCreatedAtGreaterThanEqual(user.clinicId(), Times.startOfDay(monthStart, zone)),
                next);
    }
}
