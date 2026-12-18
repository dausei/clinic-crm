package kz.kbtu.clinic.service;

import kz.kbtu.clinic.dto.AppointmentDtos.SlotDto;
import kz.kbtu.clinic.dto.PublicDtos.*;
import kz.kbtu.clinic.entity.*;
import kz.kbtu.clinic.exception.ApiException;
import kz.kbtu.clinic.repository.*;
import kz.kbtu.clinic.util.Texts;
import kz.kbtu.clinic.util.Times;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/** The guest side of the product: what an anonymous visitor may see and do. */
@Service
public class PublicBookingService {

    private static final int MAX_DAYS_AHEAD = 90;
    private static final int MAX_PENDING_PER_PHONE = 3;

    private final ClinicRepository clinics;
    private final BranchRepository branches;
    private final UserRepository users;
    private final ClinicServiceRepository services;
    private final ClientRepository clients;
    private final AppointmentRepository appointments;
    private final AppointmentsService scheduling;
    private final AuditService audit;

    public PublicBookingService(ClinicRepository clinics, BranchRepository branches, UserRepository users,
                                ClinicServiceRepository services, ClientRepository clients,
                                AppointmentRepository appointments, AppointmentsService scheduling, AuditService audit) {
        this.clinics = clinics;
        this.branches = branches;
        this.users = users;
        this.services = services;
        this.clients = clients;
        this.appointments = appointments;
        this.scheduling = scheduling;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public PublicClinic clinic(String slug) {
        Clinic c = clinic0(slug);
        var bs = branches.findByClinicIdAndActiveTrueOrderByNameAsc(c.getId()).stream()
                .map(b -> new PublicBranch(b.getId(), b.getName(), b.getAddress(), b.getPhone())).toList();
        return new PublicClinic(c.getName(), c.getSlug(), c.getTimezone(), c.getCurrency(), c.getOpenTime(), c.getCloseTime(),
                c.isOnlineBookingEnabled(), bs);
    }

    @Transactional(readOnly = true)
    public List<PublicService> services(String slug, Long categoryId, String q) {
        Clinic c = clinic0(slug);
        var page = services.findAll((root, query, cb) -> {
            var p = new java.util.ArrayList<jakarta.persistence.criteria.Predicate>();
            p.add(cb.equal(root.get("clinicId"), c.getId()));
            p.add(cb.isTrue(root.get("active")));
            if (categoryId != null) p.add(cb.equal(root.get("category").get("id"), categoryId));
            if (q != null && !q.isBlank()) p.add(cb.like(cb.lower(root.get("name")), Texts.likeContains(q), '\\'));
            return cb.and(p.toArray(new jakarta.persistence.criteria.Predicate[0]));
        }, org.springframework.data.domain.Sort.by("name"));
        return page.stream().map(s -> new PublicService(s.getId(), s.getName(), s.getDescription(), s.getPrice(),
                s.getDurationMinutes(), s.getCategory() == null ? null : s.getCategory().getId(),
                s.getCategory() == null ? null : s.getCategory().getName())).toList();
    }

    @Transactional(readOnly = true)
    public List<PublicDoctor> doctors(String slug) {
        Clinic c = clinic0(slug);
        return users.findByClinicIdAndRoleAndActiveTrueOrderByFullNameAsc(c.getId(), Role.DOCTOR).stream()
                .map(d -> new PublicDoctor(d.getId(), d.getFullName(), d.getSpecialty())).toList();
    }

    @Transactional(readOnly = true)
    public List<SlotDto> slots(String slug, Long doctorId, Long serviceId, LocalDate date) {
        Clinic c = clinic0(slug);
        checkDate(c, date);
        User doctor = scheduling.requireDoctor(c.getId(), doctorId);
        ClinicService s = activeService(c, serviceId);
        return scheduling.freeSlots(c, doctor.getId(), s.getDurationMinutes(), date);
    }

    /** Creates a REQUESTED appointment (and the client if the phone is new). Staff then confirm or reject it. */
    @Transactional
    public BookingResponse request(String slug, BookingRequest req) {
        Clinic c = clinic0(slug);
        ZoneId zone = c.zone();
        String phone = Texts.normalizePhone(req.phone());
        if (phone == null) throw ApiException.badRequest("phone: enter a valid phone number, e.g. +7 701 123 45 67");
        checkDate(c, req.startsAt().toLocalDate());

        User doctor = scheduling.requireDoctor(c.getId(), req.doctorId());
        ClinicService service = activeService(c, req.serviceId());
        Branch branch = scheduling.resolveBranch(c.getId(), req.branchId());

        boolean offered = scheduling.freeSlots(c, doctor.getId(), service.getDurationMinutes(), req.startsAt().toLocalDate())
                .stream().anyMatch(s -> s.startsAt().equals(req.startsAt()));
        if (!offered) throw ApiException.conflict("This time is no longer available. Please choose another slot.");

        Client client = clients.findByClinicIdAndPhone(c.getId(), phone).orElse(null);
        if (client == null) {
            client = new Client();
            client.setClinicId(c.getId());
            client.setFullName(req.fullName().trim());
            client.setPhone(phone);
            client.setEmail(Texts.trimToNull(req.email()));
            client.setSource("online");
            client = clients.save(client);
        } else if (appointments.countByClientIdAndStatusAndStartsAtAfter(client.getId(), AppointmentStatus.REQUESTED, Instant.now())
                >= MAX_PENDING_PER_PHONE) {
            throw ApiException.tooMany("There are already several pending requests for this phone number. We will contact you soon.");
        }

        Instant start = Times.toInstant(req.startsAt(), zone);
        Appointment a = new Appointment();
        a.setClinicId(c.getId());
        a.setBranch(branch);
        a.setClient(client);
        a.setDoctor(doctor);
        a.setService(service);
        a.setStartsAt(start);
        a.setEndsAt(start.plusSeconds(service.getDurationMinutes() * 60L));
        a.setStatus(AppointmentStatus.REQUESTED);
        a.setSource(AppointmentSource.ONLINE);
        a.setComment(Texts.trimToNull(req.comment()));
        a.setPrice(service.getPrice());
        a = appointments.saveAndFlush(a);

        audit.recordSystem(c.getId(), null, "online", "ONLINE_REQUEST", "APPOINTMENT", a.getId(),
                client.getFullName() + " / " + service.getName() + " / " + req.startsAt());
        return new BookingResponse(a.getId(), a.getStatus(), req.startsAt(), Times.toLocal(a.getEndsAt(), zone),
                c.getName(), service.getName(), doctor.getFullName());
    }

    private Clinic clinic0(String slug) {
        Clinic c = clinics.findBySlug(slug).orElseThrow(() -> ApiException.notFound("Clinic"));
        return c;
    }

    private ClinicService activeService(Clinic c, Long id) {
        return services.findByIdAndClinicId(id, c.getId()).filter(ClinicService::isActive)
                .orElseThrow(() -> ApiException.badRequest("serviceId: no active service with this id"));
    }

    private void checkDate(Clinic c, LocalDate date) {
        if (!c.isOnlineBookingEnabled()) throw ApiException.forbidden("Online booking is disabled for this clinic");
        LocalDate today = LocalDate.now(c.zone());
        if (date.isBefore(today)) throw ApiException.badRequest("The date is in the past");
        if (date.isAfter(today.plusDays(MAX_DAYS_AHEAD))) throw ApiException.badRequest("Booking is open up to " + MAX_DAYS_AHEAD + " days ahead");
    }
}
