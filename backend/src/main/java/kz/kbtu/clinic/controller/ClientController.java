package kz.kbtu.clinic.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import kz.kbtu.clinic.dto.AppointmentDtos.AppointmentDto;
import kz.kbtu.clinic.dto.ClientDtos.*;
import kz.kbtu.clinic.security.AuthUser;
import kz.kbtu.clinic.service.AppointmentsService;
import kz.kbtu.clinic.service.ClientsService;
import kz.kbtu.clinic.util.PageResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/clients")
@Tag(name = "Clients")
public class ClientController {

    private final ClientsService clients;
    private final AppointmentsService appointments;

    public ClientController(ClientsService clients, AppointmentsService appointments) {
        this.clients = clients;
        this.appointments = appointments;
    }

    @Operation(summary = "List clients. Filters: q (name/phone/email), tag, source. Sort: name, createdAt, phone")
    @GetMapping
    public PageResponse<ClientDto> list(@AuthenticationPrincipal AuthUser user,
                                        @RequestParam(required = false) String q,
                                        @RequestParam(required = false) String tag,
                                        @RequestParam(required = false) String source,
                                        @RequestParam(required = false) Integer page,
                                        @RequestParam(required = false) Integer size,
                                        @RequestParam(required = false) String sort) {
        return clients.list(user, q, tag, source, page, size, sort);
    }

    @Operation(summary = "All tags used in the clinic (for filter dropdowns)")
    @GetMapping("/tags")
    public List<String> tags(@AuthenticationPrincipal AuthUser user) {
        return clients.tags(user);
    }

    @Operation(summary = "Client card with visit statistics")
    @GetMapping("/{id}")
    public ClientDetailDto get(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return clients.get(user, id);
    }

    @Operation(summary = "Visit history of a client (newest first)")
    @GetMapping("/{id}/appointments")
    public PageResponse<AppointmentDto> history(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                                @RequestParam(required = false) Integer page,
                                                @RequestParam(required = false) Integer size) {
        clients.get(user, id); // 404 for a foreign or unknown client
        return appointments.list(user, null, null, null, id, null, null, null, null, null, page, size, "startsAt,desc");
    }

    @Operation(summary = "Create a client (owner, admin)")
    @PostMapping
    @PreAuthorize(Perm.MANAGER)
    @ResponseStatus(HttpStatus.CREATED)
    public ClientDto create(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody ClientRequest req) {
        return clients.create(user, req);
    }

    @Operation(summary = "Update a client (owner, admin)")
    @PutMapping("/{id}")
    @PreAuthorize(Perm.MANAGER)
    public ClientDto update(@AuthenticationPrincipal AuthUser user, @PathVariable Long id, @Valid @RequestBody ClientRequest req) {
        return clients.update(user, id, req);
    }

    @Operation(summary = "Delete a client without appointments (owner, admin)")
    @DeleteMapping("/{id}")
    @PreAuthorize(Perm.MANAGER)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        clients.delete(user, id);
    }
}
