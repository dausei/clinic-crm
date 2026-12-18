package kz.kbtu.clinic.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import kz.kbtu.clinic.dto.ClinicDtos.*;
import kz.kbtu.clinic.security.AuthUser;
import kz.kbtu.clinic.service.SettingsService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@Tag(name = "Clinic settings")
public class ClinicController {

    private final SettingsService settings;

    public ClinicController(SettingsService settings) {
        this.settings = settings;
    }

    @Operation(summary = "Clinic settings")
    @GetMapping("/clinic")
    public ClinicDto clinic(@AuthenticationPrincipal AuthUser user) {
        return settings.get(user);
    }

    @Operation(summary = "Update clinic settings (owner)")
    @PutMapping("/clinic")
    @PreAuthorize(Perm.OWNER)
    public ClinicDto update(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody ClinicUpdateRequest req) {
        return settings.update(user, req);
    }

    @Operation(summary = "List branches")
    @GetMapping("/branches")
    public List<BranchDto> branches(@AuthenticationPrincipal AuthUser user,
                                    @RequestParam(defaultValue = "false") boolean activeOnly) {
        return settings.listBranches(user, activeOnly);
    }

    @Operation(summary = "Create a branch (owner)")
    @PostMapping("/branches")
    @PreAuthorize(Perm.OWNER)
    @ResponseStatus(HttpStatus.CREATED)
    public BranchDto createBranch(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody BranchRequest req) {
        return settings.createBranch(user, req);
    }

    @Operation(summary = "Update or deactivate a branch (owner)")
    @PutMapping("/branches/{id}")
    @PreAuthorize(Perm.OWNER)
    public BranchDto updateBranch(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                  @Valid @RequestBody BranchRequest req) {
        return settings.updateBranch(user, id, req);
    }
}
