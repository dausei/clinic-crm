package kz.kbtu.clinic.service;

import kz.kbtu.clinic.dto.AuthDtos.*;
import kz.kbtu.clinic.entity.*;
import kz.kbtu.clinic.exception.ApiException;
import kz.kbtu.clinic.repository.*;
import kz.kbtu.clinic.security.AuthUser;
import kz.kbtu.clinic.security.JwtService;
import kz.kbtu.clinic.util.Passwords;
import kz.kbtu.clinic.util.Texts;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class AuthService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository users;
    private final ClinicRepository clinics;
    private final BranchRepository branches;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final AuditService audit;
    private final Duration refreshTtl;
    /** Precomputed hash so a login for an unknown email costs the same time as a wrong password. */
    private final String dummyHash;

    public AuthService(UserRepository users, ClinicRepository clinics, BranchRepository branches,
                       RefreshTokenRepository refreshTokens, PasswordEncoder encoder, JwtService jwt,
                       AuditService audit, @Value("${app.jwt.refresh-ttl-days}") long refreshDays) {
        this.users = users;
        this.clinics = clinics;
        this.branches = branches;
        this.refreshTokens = refreshTokens;
        this.encoder = encoder;
        this.jwt = jwt;
        this.audit = audit;
        this.refreshTtl = Duration.ofDays(refreshDays);
        this.dummyHash = encoder.encode("not-a-real-password-1");
    }

    /** Creates a new clinic (tenant) with its first branch and the owner account. */
    @Transactional
    public AuthResponse signup(SignupRequest req) {
        String email = req.email().trim().toLowerCase();
        Passwords.validate(req.password());
        if (users.existsByEmailIgnoreCase(email)) throw ApiException.conflict("An account with this email already exists");

        Clinic clinic = new Clinic();
        clinic.setName(req.clinicName().trim());
        clinic.setSlug(uniqueSlug(Texts.slugify(req.clinicName())));
        clinic = clinics.save(clinic);

        Branch branch = new Branch();
        branch.setClinicId(clinic.getId());
        branch.setName("Main branch");
        branches.save(branch);

        User owner = new User();
        owner.setClinicId(clinic.getId());
        owner.setEmail(email);
        owner.setPasswordHash(encoder.encode(req.password()));
        owner.setFullName(req.fullName().trim());
        owner.setPhone(Texts.trimToNull(req.phone()));
        owner.setRole(Role.OWNER);
        owner = users.save(owner);

        audit.recordSystem(clinic.getId(), owner.getId(), owner.getEmail(), "SIGNUP", "CLINIC", clinic.getId(), clinic.getName());
        return issue(owner, clinic);
    }

    @Transactional
    public AuthResponse login(LoginRequest req) {
        User u = users.findByEmailIgnoreCase(req.email().trim()).orElse(null);
        boolean ok = encoder.matches(req.password(), u == null ? dummyHash : u.getPasswordHash());
        if (u == null || !ok) throw ApiException.unauthorized("Invalid email or password");
        if (!u.isActive()) throw ApiException.forbidden("This account is deactivated. Contact the clinic owner.");
        Clinic clinic = clinics.findById(u.getClinicId()).orElseThrow();
        audit.recordSystem(u.getClinicId(), u.getId(), u.getEmail(), "LOGIN", "USER", u.getId(), null);
        return issue(u, clinic);
    }

    /** Rotates the refresh token. Presenting an already-used token revokes every session of that user. */
    @Transactional(noRollbackFor = ApiException.class)
    public AuthResponse refresh(String rawToken) {
        RefreshToken stored = refreshTokens.findByTokenHash(hash(rawToken))
                .orElseThrow(() -> ApiException.unauthorized("Invalid refresh token"));
        if (stored.isRevoked()) {
            refreshTokens.revokeAllForUser(stored.getUserId());
            throw ApiException.unauthorized("Refresh token was already used. Please log in again.");
        }
        if (stored.getExpiresAt().isBefore(Instant.now())) throw ApiException.unauthorized("Refresh token expired");
        User u = users.findById(stored.getUserId()).filter(User::isActive)
                .orElseThrow(() -> ApiException.unauthorized("Account is not active"));
        stored.setRevoked(true);
        refreshTokens.save(stored);
        return issue(u, clinics.findById(u.getClinicId()).orElseThrow());
    }

    @Transactional
    public void logout(String rawToken) {
        refreshTokens.findByTokenHash(hash(rawToken)).ifPresent(t -> {
            t.setRevoked(true);
            refreshTokens.save(t);
        });
    }

    @Transactional(readOnly = true)
    public MeResponse me(AuthUser auth) {
        User u = users.findById(auth.id()).orElseThrow();
        return new MeResponse(Mapper.user(u), Mapper.clinic(clinics.findById(u.getClinicId()).orElseThrow()));
    }

    @Transactional
    public MeResponse updateProfile(AuthUser auth, UpdateProfileRequest req) {
        User u = users.findById(auth.id()).orElseThrow();
        u.setFullName(req.fullName().trim());
        u.setPhone(Texts.trimToNull(req.phone()));
        audit.record(auth, "UPDATE", "USER", u.getId(), "profile");
        return new MeResponse(Mapper.user(u), Mapper.clinic(clinics.findById(u.getClinicId()).orElseThrow()));
    }

    @Transactional
    public void changePassword(AuthUser auth, ChangePasswordRequest req) {
        User u = users.findById(auth.id()).orElseThrow();
        if (!encoder.matches(req.currentPassword(), u.getPasswordHash())) {
            throw ApiException.badRequest("Current password is incorrect");
        }
        Passwords.validate(req.newPassword());
        u.setPasswordHash(encoder.encode(req.newPassword()));
        refreshTokens.revokeAllForUser(u.getId());
        audit.record(auth, "CHANGE_PASSWORD", "USER", u.getId(), null);
    }

    private AuthResponse issue(User u, Clinic clinic) {
        byte[] raw = new byte[32];
        RANDOM.nextBytes(raw);
        String refresh = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        RefreshToken t = new RefreshToken();
        t.setUserId(u.getId());
        t.setTokenHash(hash(refresh));
        t.setExpiresAt(Instant.now().plus(refreshTtl));
        refreshTokens.save(t);
        return new AuthResponse(jwt.createAccessToken(u.getId()), refresh, jwt.accessTtlSeconds(), "Bearer",
                Mapper.user(u), Mapper.clinic(clinic));
    }

    private String uniqueSlug(String base) {
        String slug = base;
        int i = 2;
        while (clinics.existsBySlug(slug)) slug = base + "-" + i++;
        return slug;
    }

    static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
