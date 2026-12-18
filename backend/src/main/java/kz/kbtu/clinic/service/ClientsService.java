package kz.kbtu.clinic.service;

import jakarta.persistence.criteria.Predicate;
import kz.kbtu.clinic.dto.ClientDtos.*;
import kz.kbtu.clinic.entity.Client;
import kz.kbtu.clinic.exception.ApiException;
import kz.kbtu.clinic.repository.AppointmentRepository;
import kz.kbtu.clinic.repository.ClientRepository;
import kz.kbtu.clinic.security.AuthUser;
import kz.kbtu.clinic.util.*;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class ClientsService {

    public static final Map<String, String> SORT = Map.of("name", "fullName", "createdAt", "createdAt", "phone", "phone");

    private final ClientRepository clients;
    private final AppointmentRepository appointments;
    private final SettingsService settings;
    private final AuditService audit;

    public ClientsService(ClientRepository clients, AppointmentRepository appointments, SettingsService settings,
                          AuditService audit) {
        this.clients = clients;
        this.appointments = appointments;
        this.settings = settings;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public PageResponse<ClientDto> list(AuthUser user, String q, String tag, String source,
                                        Integer page, Integer size, String sort) {
        Specification<Client> spec = (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            p.add(cb.equal(root.get("clinicId"), user.clinicId()));
            if (source != null && !source.isBlank()) p.add(cb.equal(cb.lower(root.get("source")), source.trim().toLowerCase()));
            if (tag != null && !tag.isBlank()) p.add(cb.equal(root.join("tags"), tag.trim()));
            if (q != null && !q.isBlank()) {
                String like = Texts.likeContains(q);
                String digits = q.replaceAll("[^0-9]", "");
                List<Predicate> any = new ArrayList<>();
                any.add(cb.like(cb.lower(root.get("fullName")), like, '\\'));
                any.add(cb.like(cb.lower(cb.coalesce(root.<String>get("email"), "")), like, '\\'));
                if (digits.length() >= 3) any.add(cb.like(root.get("phone"), "%" + digits + "%"));
                p.add(cb.or(any.toArray(new Predicate[0])));
            }
            return cb.and(p.toArray(new Predicate[0]));
        };
        Pageable pageable = PageRequests.of(page, size, sort, SORT, Sort.by("fullName").and(Sort.by("id")));
        return PageResponse.of(clients.findAll(spec, pageable), Mapper::client);
    }

    @Transactional(readOnly = true)
    public ClientDetailDto get(AuthUser user, Long id) {
        Client c = find(user.clinicId(), id);
        ZoneId zone = settings.requireClinic(user.clinicId()).zone();
        long visits = appointments.countByClientId(id);
        Instant last = appointments.lastCompletedVisit(id);
        Instant next = appointments.nextVisit(id, Instant.now());
        return new ClientDetailDto(Mapper.client(c), new ClientStats(visits, Times.toLocal(last, zone), Times.toLocal(next, zone)));
    }

    @Transactional
    public ClientDto create(AuthUser user, ClientRequest req) {
        String phone = requirePhone(req.phone());
        if (clients.existsByClinicIdAndPhone(user.clinicId(), phone)) {
            throw ApiException.conflict("A client with this phone number already exists");
        }
        Client c = new Client();
        c.setClinicId(user.clinicId());
        apply(c, req, phone);
        c = clients.save(c);
        audit.record(user, "CREATE", "CLIENT", c.getId(), c.getFullName());
        return Mapper.client(c);
    }

    @Transactional
    public ClientDto update(AuthUser user, Long id, ClientRequest req) {
        Client c = find(user.clinicId(), id);
        String phone = requirePhone(req.phone());
        if (!phone.equals(c.getPhone()) && clients.existsByClinicIdAndPhone(user.clinicId(), phone)) {
            throw ApiException.conflict("A client with this phone number already exists");
        }
        apply(c, req, phone);
        c.setUpdatedAt(Instant.now());
        audit.record(user, "UPDATE", "CLIENT", c.getId(), c.getFullName());
        return Mapper.client(c);
    }

    @Transactional
    public void delete(AuthUser user, Long id) {
        Client c = find(user.clinicId(), id);
        if (appointments.countByClientId(id) > 0) {
            throw ApiException.conflict("This client has appointments and cannot be deleted. Remove or cancel them first.");
        }
        clients.delete(c);
        audit.record(user, "DELETE", "CLIENT", id, c.getFullName());
    }

    @Transactional(readOnly = true)
    public List<String> tags(AuthUser user) {
        return clients.findDistinctTags(user.clinicId());
    }

    public Client find(Long clinicId, Long id) {
        return clients.findByIdAndClinicId(id, clinicId).orElseThrow(() -> ApiException.notFound("Client"));
    }

    private static String requirePhone(String raw) {
        String phone = Texts.normalizePhone(raw);
        if (phone == null) throw ApiException.badRequest("phone: enter a valid phone number, e.g. +7 701 123 45 67");
        return phone;
    }

    private static void apply(Client c, ClientRequest req, String phone) {
        c.setFullName(req.fullName().trim());
        c.setPhone(phone);
        c.setEmail(Texts.trimToNull(req.email()));
        c.setBirthDate(req.birthDate());
        c.setSource(Texts.trimToNull(req.source()));
        c.setNotes(Texts.trimToNull(req.notes()));
        Set<String> tags = new HashSet<>();
        if (req.tags() != null) req.tags().forEach(t -> tags.add(t.trim().toLowerCase()));
        c.getTags().clear();
        c.getTags().addAll(tags);
    }
}
