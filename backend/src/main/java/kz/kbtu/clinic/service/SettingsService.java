package kz.kbtu.clinic.service;

import kz.kbtu.clinic.dto.ClinicDtos.*;
import kz.kbtu.clinic.entity.Branch;
import kz.kbtu.clinic.entity.Clinic;
import kz.kbtu.clinic.exception.ApiException;
import kz.kbtu.clinic.repository.BranchRepository;
import kz.kbtu.clinic.repository.ClinicRepository;
import kz.kbtu.clinic.security.AuthUser;
import kz.kbtu.clinic.util.Texts;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.List;

/** Per-clinic settings and branches. Settings live in the database, never in code. */
@Service
public class SettingsService {

    private final ClinicRepository clinics;
    private final BranchRepository branches;
    private final AuditService audit;

    public SettingsService(ClinicRepository clinics, BranchRepository branches, AuditService audit) {
        this.clinics = clinics;
        this.branches = branches;
        this.audit = audit;
    }

    public Clinic requireClinic(Long clinicId) {
        return clinics.findById(clinicId).orElseThrow(() -> ApiException.notFound("Clinic"));
    }

    @Transactional(readOnly = true)
    public ClinicDto get(AuthUser user) {
        return Mapper.clinic(requireClinic(user.clinicId()));
    }

    @Transactional
    public ClinicDto update(AuthUser user, ClinicUpdateRequest req) {
        if (!req.openTime().isBefore(req.closeTime())) throw ApiException.badRequest("openTime must be before closeTime");
        try {
            ZoneId.of(req.timezone());
        } catch (DateTimeException e) {
            throw ApiException.badRequest("Unknown timezone '" + req.timezone() + "'");
        }
        Clinic c = requireClinic(user.clinicId());
        c.setName(req.name().trim());
        c.setTimezone(req.timezone());
        c.setCurrency(req.currency());
        c.setOpenTime(req.openTime());
        c.setCloseTime(req.closeTime());
        c.setSlotMinutes(req.slotMinutes());
        c.setOnlineBookingEnabled(req.onlineBookingEnabled());
        audit.record(user, "UPDATE", "CLINIC", c.getId(), "settings");
        return Mapper.clinic(c);
    }

    @Transactional(readOnly = true)
    public List<BranchDto> listBranches(AuthUser user, boolean activeOnly) {
        var list = activeOnly ? branches.findByClinicIdAndActiveTrueOrderByNameAsc(user.clinicId())
                : branches.findByClinicIdOrderByNameAsc(user.clinicId());
        return list.stream().map(Mapper::branch).toList();
    }

    @Transactional
    public BranchDto createBranch(AuthUser user, BranchRequest req) {
        Branch b = new Branch();
        b.setClinicId(user.clinicId());
        apply(b, req);
        b = branches.save(b);
        audit.record(user, "CREATE", "BRANCH", b.getId(), b.getName());
        return Mapper.branch(b);
    }

    @Transactional
    public BranchDto updateBranch(AuthUser user, Long id, BranchRequest req) {
        Branch b = branches.findByIdAndClinicId(id, user.clinicId()).orElseThrow(() -> ApiException.notFound("Branch"));
        boolean deactivating = b.isActive() && Boolean.FALSE.equals(req.active());
        if (deactivating && branches.findByClinicIdAndActiveTrueOrderByNameAsc(user.clinicId()).size() <= 1) {
            throw ApiException.conflict("The clinic must keep at least one active branch");
        }
        apply(b, req);
        audit.record(user, "UPDATE", "BRANCH", b.getId(), b.getName());
        return Mapper.branch(b);
    }

    private void apply(Branch b, BranchRequest req) {
        b.setName(req.name().trim());
        b.setAddress(Texts.trimToNull(req.address()));
        b.setPhone(Texts.trimToNull(req.phone()));
        if (req.active() != null) b.setActive(req.active());
    }
}
