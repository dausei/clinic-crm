package kz.kbtu.clinic.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import kz.kbtu.clinic.dto.ClinicDtos.*;
import kz.kbtu.clinic.entity.Role;
import kz.kbtu.clinic.security.AuthUser;
import kz.kbtu.clinic.service.StaffService;
import kz.kbtu.clinic.util.PageResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/staff")
@Tag(name = "Staff")
public class StaffController {

    private final StaffService staff;

    public StaffController(StaffService staff) {
        this.staff = staff;
    }

    @Operation(summary = "List staff. Filters: q (name/email/specialty), role, active. Sort: name, role, createdAt")
    @GetMapping
    public PageResponse<UserDto> list(@AuthenticationPrincipal AuthUser user,
                                      @RequestParam(required = false) String q,
                                      @RequestParam(required = false) Role role,
                                      @RequestParam(required = false) Boolean active,
                                      @RequestParam(required = false) Integer page,
                                      @RequestParam(required = false) Integer size,
                                      @RequestParam(required = false) String sort) {
        return staff.list(user, q, role, active, page, size, sort);
    }

    @Operation(summary = "Get one staff member")
    @GetMapping("/{id}")
    public UserDto get(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return staff.get(user, id);
    }

    @Operation(summary = "Create an admin or doctor account (owner)")
    @PostMapping
    @PreAuthorize(Perm.OWNER)
    @ResponseStatus(HttpStatus.CREATED)
    public UserDto create(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody StaffCreateRequest req) {
        return staff.create(user, req);
    }

    @Operation(summary = "Update a staff member, optionally resetting the password (owner)")
    @PutMapping("/{id}")
    @PreAuthorize(Perm.OWNER)
    public UserDto update(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                          @Valid @RequestBody StaffUpdateRequest req) {
        return staff.update(user, id, req);
    }

    @Operation(summary = "Deactivate a staff member (owner). History is kept.")
    @DeleteMapping("/{id}")
    @PreAuthorize(Perm.OWNER)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivate(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        staff.deactivate(user, id);
    }
}
