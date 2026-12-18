package kz.kbtu.clinic.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import kz.kbtu.clinic.entity.AppointmentSource;
import kz.kbtu.clinic.entity.AppointmentStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Set;

/** All appointment times are LOCAL to the clinic's timezone (no offset), e.g. 2026-12-17T14:30:00. */
public final class AppointmentDtos {
    private AppointmentDtos() {}

    public record ClientRef(Long id, String fullName, String phone) {}
    public record DoctorRef(Long id, String fullName, String specialty) {}
    public record ServiceRef(Long id, String name, int durationMinutes) {}
    public record BranchRef(Long id, String name) {}

    public record AppointmentDto(Long id, AppointmentStatus status, AppointmentSource source,
                                 LocalDateTime startsAt, LocalDateTime endsAt, String comment, BigDecimal price,
                                 ClientRef client, DoctorRef doctor, ServiceRef service, BranchRef branch,
                                 Set<AppointmentStatus> allowedNextStatuses, boolean editable, Instant createdAt) {}

    public record AppointmentRequest(
            @NotNull Long clientId,
            @NotNull Long doctorId,
            @NotNull Long serviceId,
            Long branchId,
            @NotNull LocalDateTime startsAt,
            @Size(max = 2000) String comment) {}

    public record StatusRequest(@NotNull AppointmentStatus status) {}

    public record SlotDto(LocalDateTime startsAt, LocalDateTime endsAt) {}
}
