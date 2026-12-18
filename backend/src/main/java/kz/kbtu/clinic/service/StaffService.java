package kz.kbtu.clinic.service;

import jakarta.persistence.criteria.Predicate;
import kz.kbtu.clinic.dto.ClinicDtos.*;
import kz.kbtu.clinic.entity.Role;
import kz.kbtu.clinic.entity.User;
import kz.kbtu.clinic.exception.ApiException;
import kz.kbtu.clinic.repository.RefreshTokenRepository;
import kz.kbtu.clinic.repository.UserRepository;
import kz.kbtu.clinic.security.AuthUser;
import kz.kbtu.clinic.util.*;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class StaffService {

    public static final Map<String, String> SORT = Map.of("name", "fullName", "role", "role", "createdAt", "createdAt");

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder encoder;
    private final AuditService audit;

    public StaffService(UserRepository users, RefreshTokenRepository refreshTokens,
                        PasswordEncoder encoder, AuditService audit) {
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.encoder = encoder;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public PageResponse<UserDto> list(AuthUser user, String q, Role role, Boolean active,
                                      Integer page, Integer size, String sort) {
        Specification<User> spec = (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            p.add(cb.equal(root.get("clinicId"), user.clinicId()));
            if (role != null) p.add(cb.equal(root.get("role"), role));
            if (active != null) p.add(cb.equal(root.get("active"), active));
            if (q != null && !q.isBlank()) {
                String like = Texts.likeContains(q);
                p.add(cb.or(
                        cb.like(cb.lower(root.get("fullName")), like, '\\'),
                        cb.like(cb.lower(root.get("email")), like, '\\'),
                        cb.like(cb.lower(cb.coalesce(root.<String>get("specialty"), "")), like, '\\')));
            }
            return cb.and(p.toArray(new Predicate[0]));
        };
        Pageable pageable = PageRequests.of(page, size, sort, SORT, Sort.by("fullName").and(Sort.by("id")));
        return PageResponse.of(users.findAll(spec, pageable), Mapper::user);
    }

    @Transactional(readOnly = true)
    public UserDto get(AuthUser user, Long id) {
        return Mapper.user(find(user, id));
    }

    @Transactional
    public UserDto create(AuthUser actor, StaffCreateRequest req) {
        String email = req.email().trim().toLowerCase();
        if (users.existsByEmailIgnoreCase(email)) throw ApiException.conflict("An account with this email already exists");
        Passwords.validate(req.password());
        if (req.role() == Role.OWNER) throw ApiException.badRequest("A clinic has exactly one owner; create ADMIN or DOCTOR accounts");
        User u = new User();
        u.setClinicId(actor.clinicId());
        u.setEmail(email);
        u.setPasswordHash(encoder.encode(req.password()));
        u.setFullName(req.fullName().trim());
        u.setPhone(Texts.trimToNull(req.phone()));
        u.setRole(req.role());
        u.setSpecialty(Texts.trimToNull(req.specialty()));
        u = users.save(u);
        audit.record(actor, "CREATE", "STAFF", u.getId(), u.getEmail() + " as " + u.getRole());
        return Mapper.user(u);
    }

    @Transactional
    public UserDto update(AuthUser actor, Long id, StaffUpdateRequest req) {
        User u = find(actor, id);
        boolean self = u.getId().equals(actor.id());
        if (u.getRole() == Role.OWNER && req.role() != Role.OWNER) throw ApiException.conflict("The owner's role cannot be changed");
        if (u.getRole() != Role.OWNER && req.role() == Role.OWNER) throw ApiException.badRequest("A clinic has exactly one owner");
        if (self && !req.active()) throw ApiException.conflict("You cannot deactivate your own account");
        u.setFullName(req.fullName().trim());
        u.setPhone(Texts.trimToNull(req.phone()));
        u.setRole(req.role());
        u.setSpecialty(Texts.trimToNull(req.specialty()));
        boolean wasActive = u.isActive();
        u.setActive(req.active());
        if (req.password() != null && !req.password().isBlank()) {
            Passwords.validate(req.password());
            u.setPasswordHash(encoder.encode(req.password()));
            refreshTokens.revokeAllForUser(u.getId());
        }
        if (wasActive && !u.isActive()) refreshTokens.revokeAllForUser(u.getId());
        audit.record(actor, "UPDATE", "STAFF", u.getId(), u.getEmail());
        return Mapper.user(u);
    }

    /** DELETE deactivates: appointments reference the doctor, so rows are kept for history. */
    @Transactional
    public void deactivate(AuthUser actor, Long id) {
        User u = find(actor, id);
        if (u.getId().equals(actor.id())) throw ApiException.conflict("You cannot deactivate your own account");
        if (u.getRole() == Role.OWNER) throw ApiException.conflict("The owner cannot be deactivated");
        u.setActive(false);
        refreshTokens.revokeAllForUser(u.getId());
        audit.record(actor, "DEACTIVATE", "STAFF", u.getId(), u.getEmail());
    }

    private User find(AuthUser actor, Long id) {
        return users.findByIdAndClinicId(id, actor.clinicId()).orElseThrow(() -> ApiException.notFound("Staff member"));
    }
}
