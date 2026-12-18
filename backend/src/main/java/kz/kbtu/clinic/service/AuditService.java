package kz.kbtu.clinic.service;

import kz.kbtu.clinic.dto.MiscDtos.AuditDto;
import kz.kbtu.clinic.entity.AuditLog;
import kz.kbtu.clinic.repository.AuditLogRepository;
import kz.kbtu.clinic.security.AuthUser;
import kz.kbtu.clinic.util.PageRequests;
import kz.kbtu.clinic.util.PageResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Append-only journal of who changed what. Written in the same transaction as the change itself. */
@Service
public class AuditService {

    public static final Map<String, String> SORT = Map.of("createdAt", "createdAt");

    private final AuditLogRepository repo;

    public AuditService(AuditLogRepository repo) {
        this.repo = repo;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(AuthUser actor, String action, String entityType, Long entityId, String details) {
        write(actor.clinicId(), actor.id(), actor.email(), action, entityType, entityId, details);
    }

    /** For actions without a logged-in user (online booking, signup before the first token). */
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordSystem(Long clinicId, Long userId, String actor, String action, String entityType, Long entityId, String details) {
        write(clinicId, userId, actor, action, entityType, entityId, details);
    }

    private void write(Long clinicId, Long userId, String actor, String action, String entityType, Long entityId, String details) {
        AuditLog a = new AuditLog();
        a.setClinicId(clinicId);
        a.setUserId(userId);
        a.setActor(actor);
        a.setAction(action);
        a.setEntityType(entityType);
        a.setEntityId(entityId);
        a.setDetails(details);
        repo.save(a);
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditDto> list(AuthUser user, String entityType, String action, Long userId,
                                       LocalDate from, LocalDate to, ZoneId zone,
                                       Integer page, Integer size, String sort) {
        Specification<AuditLog> spec = (root, q, cb) -> {
            List<jakarta.persistence.criteria.Predicate> p = new ArrayList<>();
            p.add(cb.equal(root.get("clinicId"), user.clinicId()));
            if (entityType != null && !entityType.isBlank()) p.add(cb.equal(root.get("entityType"), entityType));
            if (action != null && !action.isBlank()) p.add(cb.equal(root.get("action"), action));
            if (userId != null) p.add(cb.equal(root.get("userId"), userId));
            if (from != null) p.add(cb.greaterThanOrEqualTo(root.<Instant>get("createdAt"), from.atStartOfDay(zone).toInstant()));
            if (to != null) p.add(cb.lessThan(root.<Instant>get("createdAt"), to.plusDays(1).atStartOfDay(zone).toInstant()));
            return cb.and(p.toArray(new jakarta.persistence.criteria.Predicate[0]));
        };
        Pageable pageable = PageRequests.of(page, size, sort, SORT, Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id")));
        return PageResponse.of(repo.findAll(spec, pageable),
                a -> new AuditDto(a.getId(), a.getUserId(), a.getActor(), a.getAction(), a.getEntityType(),
                        a.getEntityId(), a.getDetails(), a.getCreatedAt()));
    }
}
