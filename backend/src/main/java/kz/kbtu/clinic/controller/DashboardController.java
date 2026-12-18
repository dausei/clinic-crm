package kz.kbtu.clinic.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import kz.kbtu.clinic.dto.MiscDtos.AuditDto;
import kz.kbtu.clinic.dto.MiscDtos.DashboardDto;
import kz.kbtu.clinic.security.AuthUser;
import kz.kbtu.clinic.service.AuditService;
import kz.kbtu.clinic.service.DashboardService;
import kz.kbtu.clinic.service.SettingsService;
import kz.kbtu.clinic.util.PageResponse;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api")
@Tag(name = "Dashboard & audit")
public class DashboardController {

    private final DashboardService dashboard;
    private final AuditService audit;
    private final SettingsService settings;

    public DashboardController(DashboardService dashboard, AuditService audit, SettingsService settings) {
        this.dashboard = dashboard;
        this.audit = audit;
        this.settings = settings;
    }

    @Operation(summary = "Today at a glance (doctors see only their own numbers)")
    @GetMapping("/dashboard")
    public DashboardDto dashboard(@AuthenticationPrincipal AuthUser user) {
        return dashboard.overview(user);
    }

    @Operation(summary = "Audit journal (owner). Filters: entityType, action, userId, from, to. Sort: createdAt")
    @GetMapping("/audit")
    @PreAuthorize(Perm.OWNER)
    public PageResponse<AuditDto> audit(@AuthenticationPrincipal AuthUser user,
                                        @RequestParam(required = false) String entityType,
                                        @RequestParam(required = false) String action,
                                        @RequestParam(required = false) Long userId,
                                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                        @RequestParam(required = false) Integer page,
                                        @RequestParam(required = false) Integer size,
                                        @RequestParam(required = false) String sort) {
        return audit.list(user, entityType, action, userId, from, to, settings.requireClinic(user.clinicId()).zone(), page, size, sort);
    }
}
