package kz.kbtu.clinic.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import kz.kbtu.clinic.dto.AppointmentDtos.*;
import kz.kbtu.clinic.entity.AppointmentSource;
import kz.kbtu.clinic.entity.AppointmentStatus;
import kz.kbtu.clinic.security.AuthUser;
import kz.kbtu.clinic.service.AppointmentsService;
import kz.kbtu.clinic.util.PageResponse;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/appointments")
@Tag(name = "Appointments")
public class AppointmentController {

    private final AppointmentsService appointments;

    public AppointmentController(AppointmentsService appointments) {
        this.appointments = appointments;
    }

    @Operation(summary = "List appointments. Filters: from/to (dates, inclusive), doctorId, clientId, serviceId, branchId, "
            + "status (repeatable or comma-separated), source, q (client name/phone). Sort: startsAt, createdAt, status. "
            + "Doctors only see their own appointments.")
    @GetMapping
    public PageResponse<AppointmentDto> list(@AuthenticationPrincipal AuthUser user,
                                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                             @RequestParam(required = false) Long doctorId,
                                             @RequestParam(required = false) Long clientId,
                                             @RequestParam(required = false) Long serviceId,
                                             @RequestParam(required = false) Long branchId,
                                             @RequestParam(required = false) List<AppointmentStatus> status,
                                             @RequestParam(required = false) AppointmentSource source,
                                             @RequestParam(required = false) String q,
                                             @RequestParam(required = false) Integer page,
                                             @RequestParam(required = false) Integer size,
                                             @RequestParam(required = false) String sort) {
        return appointments.list(user, from, to, doctorId, clientId, serviceId, branchId, status, source, q, page, size, sort);
    }

    @Operation(summary = "Free start times of a doctor for a service on a date (owner, admin)")
    @GetMapping("/availability")
    @PreAuthorize(Perm.MANAGER)
    public List<SlotDto> availability(@AuthenticationPrincipal AuthUser user,
                                      @RequestParam Long doctorId, @RequestParam Long serviceId,
                                      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return appointments.availability(user, doctorId, serviceId, date);
    }

    @Operation(summary = "Get one appointment")
    @GetMapping("/{id}")
    public AppointmentDto get(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return appointments.get(user, id);
    }

    @Operation(summary = "Book an appointment (owner, admin). 409 if the doctor is busy.")
    @PostMapping
    @PreAuthorize(Perm.MANAGER)
    @ResponseStatus(HttpStatus.CREATED)
    public AppointmentDto create(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody AppointmentRequest req) {
        return appointments.create(user, req);
    }

    @Operation(summary = "Reschedule or change an appointment while it is requested/confirmed (owner, admin)")
    @PutMapping("/{id}")
    @PreAuthorize(Perm.MANAGER)
    public AppointmentDto update(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                 @Valid @RequestBody AppointmentRequest req) {
        return appointments.update(user, id, req);
    }

    @Operation(summary = "Move an appointment through its lifecycle. Doctors may only set ARRIVED/COMPLETED on their own visits.")
    @PatchMapping("/{id}/status")
    public AppointmentDto status(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                 @Valid @RequestBody StatusRequest req) {
        return appointments.changeStatus(user, id, req.status());
    }

    @Operation(summary = "Delete an appointment (owner, admin). Prefer CANCELLED to keep history.")
    @DeleteMapping("/{id}")
    @PreAuthorize(Perm.MANAGER)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        appointments.delete(user, id);
    }
}
